package io.github.shovelcheco2.lume.core.media.edit.render

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.HardwareRenderer
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.graphics.Shader
import android.hardware.HardwareBuffer
import android.media.ImageReader
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import java.nio.ByteBuffer
import kotlin.math.min

object EditRenderer {
    /**
     * Tiles stay well under the smallest GPU texture limit Android devices ship (4096) and keep each readback small;
     * the margin covers the shader's neighborhood taps so tiles join without seams.
     */
    internal const val TILE = 2048
    private const val MARGIN = 8

    fun render(source: Bitmap, recipe: EditRecipe, image: EditImage = EditImage.from(source)): Bitmap =
        render(source, recipe, image, TILE)

    internal fun render(source: Bitmap, recipe: EditRecipe, image: EditImage, tile: Int): Bitmap {
        val w = source.width
        val h = source.height
        val uniforms = EditUniforms.from(recipe, image.auto, w.toFloat(), h.toFloat())
        if (uniforms.isIdentity) return source.copy(Bitmap.Config.ARGB_8888, false)
        val readable = if (source.config == Bitmap.Config.HARDWARE) source.copy(Bitmap.Config.ARGB_8888, false) else source

        val edit = EditShader()
        edit.bind(uniforms, image)
        val tw = min(tile, w)
        val th = min(tile, h)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val outCanvas = Canvas(out)
        val reader = ImageReader.newInstance(
            tw,
            th,
            PixelFormat.RGBA_8888,
            1,
            HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_CPU_READ_OFTEN,
        )
        val node = RenderNode("edit").apply { setPosition(0, 0, tw, th) }
        val renderer = HardwareRenderer().apply {
            isOpaque = false
            setContentRoot(node)
            setSurface(reader.surface)
        }
        try {
            for (y in 0 until h step th) {
                for (x in 0 until w step tw) {
                    val cw = min(tw, w - x)
                    val ch = min(th, h - y)
                    val sx = (x - MARGIN).coerceAtLeast(0)
                    val sy = (y - MARGIN).coerceAtLeast(0)
                    val piece = if (sx == 0 && sy == 0 && w <= tw && h <= th) {
                        readable
                    } else {
                        Bitmap.createBitmap(readable, sx, sy, min(w, x + cw + MARGIN) - sx, min(h, y + ch + MARGIN) - sy)
                    }
                    // Shader coordinates stay in whole-image pixels, so the vignette and the base maps line up.
                    edit.shader.setInputShader(
                        "content",
                        BitmapShader(piece, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                            setLocalMatrix(Matrix().apply { setTranslate(sx.toFloat(), sy.toFloat()) })
                        },
                    )
                    val canvas = node.beginRecording()
                    canvas.translate(-x.toFloat(), -y.toFloat())
                    canvas.drawRect(x.toFloat(), y.toFloat(), (x + cw).toFloat(), (y + ch).toFloat(), Paint().apply { shader = edit.shader })
                    node.endRecording()
                    renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
                    val frame = readFrame(reader, cw, ch)
                    outCanvas.drawBitmap(frame, x.toFloat(), y.toFloat(), null)
                    frame.recycle()
                    if (piece !== readable) piece.recycle()
                }
            }
        } finally {
            renderer.destroy()
            node.discardDisplayList()
            reader.close()
            if (readable !== source) readable.recycle()
        }
        return out
    }

    private fun readFrame(reader: ImageReader, width: Int, height: Int): Bitmap = reader.acquireNextImage().use { frame ->
        val plane = frame.planes[0]
        val rowPixels = plane.rowStride / plane.pixelStride
        val rows = frame.height
        val padded = Bitmap.createBitmap(rowPixels, rows, Bitmap.Config.ARGB_8888)
        val need = plane.rowStride * rows
        // Some drivers leave the last row unpadded, which copyPixelsFromBuffer would reject.
        val pixels = plane.buffer.takeIf { it.remaining() >= need }
            ?: ByteBuffer.allocate(need).put(plane.buffer).rewind()
        padded.copyPixelsFromBuffer(pixels)
        if (rowPixels == width && rows == height) return padded
        Bitmap.createBitmap(padded, 0, 0, width, height).also { padded.recycle() }
    }
}
