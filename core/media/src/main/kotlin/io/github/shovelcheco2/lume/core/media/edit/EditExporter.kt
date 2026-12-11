package io.github.shovelcheco2.lume.core.media.edit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorSpace
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import androidx.exifinterface.media.ExifInterface
import io.github.shovelcheco2.lume.core.media.edit.render.AutoTone
import io.github.shovelcheco2.lume.core.media.edit.render.EditImage
import io.github.shovelcheco2.lume.core.media.edit.render.EditRenderer
import io.github.shovelcheco2.lume.core.media.edit.render.EditUniforms
import java.io.File
import java.io.FileOutputStream

/**
 * Bakes a recipe into a new image file at full resolution: the geometry the editor previews ([EditGeometry]),
 * then the adjustments and filter through the same shader the editor previews with ([EditRenderer]), then the
 * markup ([MarkupRenderer]) in the final frame's pixels.
 * Blocking; call off the main thread.
 *
 * HDR gain maps are dropped and the color work outputs sRGB: the result is a plain SDR image.
 */
internal sealed interface MotionOut {
    data object None : MotionOut

    data object Carry : MotionOut

    class Embed(val video: File, val presentationUs: Long) : MotionOut
}

internal object EditExporter {
    private const val QUALITY = 95

    fun render(source: File, recipe: EditRecipe, output: EditOutput, motion: MotionOut, target: File, still: Bitmap? = null) {
        val base = still?.let { fitToShapeOf(source, it) } ?: decodeWithFallback(source)
        val result = withMarkup(draw(base, recipe, output), recipe.markup)
        val width = result.width
        val height = result.height
        try {
            FileOutputStream(target).use { out ->
                val format = when (output) {
                    EditOutput.JPEG -> Bitmap.CompressFormat.JPEG
                    EditOutput.PNG -> Bitmap.CompressFormat.PNG
                    EditOutput.WEBP -> Bitmap.CompressFormat.WEBP_LOSSY
                }
                check(result.compress(format, QUALITY, out)) { "encoder refused the image" }
            }
        } finally {
            result.recycle()
        }
        copyExif(source, target, width, height)
        if (output != EditOutput.JPEG) return
        when (motion) {
            MotionOut.None -> Unit
            MotionOut.Carry -> carryMotion(source, target)
            is MotionOut.Embed -> embedMotion(target, motion)
        }
    }

    fun uprightSize(file: File): Pair<Int, Int>? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val turned = runCatching { ExifInterface(file).rotationDegrees % 180 != 0 }.getOrDefault(false)
        return if (turned) bounds.outHeight to bounds.outWidth else bounds.outWidth to bounds.outHeight
    }

    /**
     * Centre-cuts a video frame to the photo's proportions: cameras often record the clip in another shape than the
     * still, and the recipe's crop is in fractions of the photo.
     */
    private fun fitToShapeOf(source: File, frame: Bitmap): Bitmap {
        val (pw, ph) = uprightSize(source) ?: return frame
        val target = pw.toDouble() / ph
        val current = frame.width.toDouble() / frame.height
        if (kotlin.math.abs(target - current) < 0.01) return frame
        val (w, h) = if (current > target) {
            (frame.height * target).toInt().coerceAtLeast(1) to frame.height
        } else {
            frame.width to (frame.width / target).toInt().coerceAtLeast(1)
        }
        val cut = Bitmap.createBitmap(frame, (frame.width - w) / 2, (frame.height - h) / 2, w, h)
        if (cut !== frame) frame.recycle()
        return cut
    }

    private fun embedMotion(target: File, motion: MotionOut.Embed) {
        val rendered = target.readBytes()
        val length = motion.video.length()
        FileOutputStream(target).use { out ->
            MotionPhotoXmp.assemble(rendered, length, motion.presentationUs, out) { o ->
                motion.video.inputStream().use { it.copyTo(o) }
            }
        }
    }

    private fun decodeWithFallback(source: File): Bitmap = try {
        decode(source, EditGeometry.MAX_PIXELS)
    } catch (_: OutOfMemoryError) {
        decode(source, EditGeometry.MAX_PIXELS / 4)
    }

    /** ImageDecoder applies the EXIF orientation, so the bitmap is upright and the result needs no orientation tag. */
    private fun decode(source: File, maxPixels: Long): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val (w, h) = EditGeometry.decodeSize(info.size.width, info.size.height, maxPixels)
            if (w != info.size.width || h != info.size.height) decoder.setTargetSize(w, h)
        }

    internal fun withMarkup(frame: Bitmap, markup: Markup): Bitmap {
        if (markup.isEmpty) return frame
        val target = if (frame.isMutable) {
            frame
        } else {
            frame.copy(Bitmap.Config.ARGB_8888, true).also { frame.recycle() }
        }
        MarkupRenderer.draw(Canvas(target), markup, target.width.toFloat(), target.height.toFloat())
        return target
    }

    private fun draw(src: Bitmap, recipe: EditRecipe, output: EditOutput): Bitmap {
        val colored = !EditUniforms.from(recipe, AutoTone.Default, 1f, 1f).isIdentity
        // Auto is measured on the whole photo, as the editor does, before the crop changes what is in frame.
        val whole = if (colored) EditImage.from(src) else null
        val framed = try {
            geometry(src, recipe, output)
        } finally {
            src.recycle()
        }
        if (whole == null) return framed
        return try {
            EditRenderer.render(framed, recipe, EditImage.from(framed).withAutoOf(whole))
        } finally {
            framed.recycle()
        }
    }

    private fun geometry(src: Bitmap, recipe: EditRecipe, output: EditOutput): Bitmap {
        val plan = EditGeometry.plan(src.width, src.height, recipe.crop)
        // 8-bit output only takes ICC-describable spaces; HDR and extended-range decodes fall back to sRGB.
        val space = (src.colorSpace as? ColorSpace.Rgb)?.takeIf { it.transferParameters != null }
            ?: ColorSpace.get(ColorSpace.Named.SRGB)
        val out = Bitmap.createBitmap(plan.width, plan.height, Bitmap.Config.ARGB_8888, output.hasAlpha, space)
        val canvas = Canvas(out)
        if (!output.hasAlpha) canvas.drawColor(Color.BLACK)
        canvas.concat(Matrix().apply { setValues(plan.transform.values()) })
        canvas.drawBitmap(src, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG or Paint.DITHER_FLAG))
        return out
    }

    private fun copyExif(source: File, target: File, width: Int, height: Int) {
        val from = runCatching { ExifInterface(source) }.getOrNull() ?: return
        val to = runCatching { ExifInterface(target) }.getOrNull() ?: return
        for (tag in COPIED_TAGS) from.getAttribute(tag)?.let { to.setAttribute(tag, it) }
        to.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
        to.setAttribute(ExifInterface.TAG_PIXEL_X_DIMENSION, width.toString())
        to.setAttribute(ExifInterface.TAG_PIXEL_Y_DIMENSION, height.toString())
        runCatching { to.saveAttributes() }
    }

    private fun carryMotion(source: File, target: File) {
        val original = source.readBytes()
        val end = JpegSplice.primaryEnd(original)
        if (end <= 0 || end >= original.size) return
        val xmp = JpegSplice.xmpSegment(original) ?: return
        val rendered = target.readBytes()
        val at = JpegSplice.insertionPoint(rendered)
        FileOutputStream(target).use { out ->
            out.write(rendered, 0, at)
            out.write(xmp)
            out.write(rendered, at, rendered.size - at)
            out.write(original, end, original.size - end)
        }
    }

    private val COPIED_TAGS = listOf(
        ExifInterface.TAG_DATETIME,
        ExifInterface.TAG_DATETIME_ORIGINAL,
        ExifInterface.TAG_DATETIME_DIGITIZED,
        ExifInterface.TAG_OFFSET_TIME,
        ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
        ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
        ExifInterface.TAG_SUBSEC_TIME,
        ExifInterface.TAG_SUBSEC_TIME_ORIGINAL,
        ExifInterface.TAG_SUBSEC_TIME_DIGITIZED,
        ExifInterface.TAG_GPS_LATITUDE,
        ExifInterface.TAG_GPS_LATITUDE_REF,
        ExifInterface.TAG_GPS_LONGITUDE,
        ExifInterface.TAG_GPS_LONGITUDE_REF,
        ExifInterface.TAG_GPS_ALTITUDE,
        ExifInterface.TAG_GPS_ALTITUDE_REF,
        ExifInterface.TAG_GPS_TIMESTAMP,
        ExifInterface.TAG_GPS_DATESTAMP,
        ExifInterface.TAG_GPS_PROCESSING_METHOD,
        ExifInterface.TAG_GPS_IMG_DIRECTION,
        ExifInterface.TAG_GPS_IMG_DIRECTION_REF,
        ExifInterface.TAG_GPS_SPEED,
        ExifInterface.TAG_GPS_SPEED_REF,
        ExifInterface.TAG_MAKE,
        ExifInterface.TAG_MODEL,
        ExifInterface.TAG_LENS_MAKE,
        ExifInterface.TAG_LENS_MODEL,
        ExifInterface.TAG_F_NUMBER,
        ExifInterface.TAG_APERTURE_VALUE,
        ExifInterface.TAG_EXPOSURE_TIME,
        ExifInterface.TAG_EXPOSURE_BIAS_VALUE,
        ExifInterface.TAG_EXPOSURE_PROGRAM,
        ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
        ExifInterface.TAG_FOCAL_LENGTH,
        ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
        ExifInterface.TAG_FLASH,
        ExifInterface.TAG_WHITE_BALANCE,
        ExifInterface.TAG_METERING_MODE,
        ExifInterface.TAG_ARTIST,
        ExifInterface.TAG_COPYRIGHT,
        ExifInterface.TAG_IMAGE_DESCRIPTION,
        ExifInterface.TAG_USER_COMMENT,
        ExifInterface.TAG_SOFTWARE,
    )
}
