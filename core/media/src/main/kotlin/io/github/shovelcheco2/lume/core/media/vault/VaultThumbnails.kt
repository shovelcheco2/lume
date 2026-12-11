package io.github.shovelcheco2.lume.core.media.vault

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Grid previews of vault files, made by the app and kept in its no-backup storage: MediaStore's thumbnail cache must
 * never see these files. One preview per item, about the size MediaStore keeps for its own.
 */
class VaultThumbnails(private val vaultDir: File, private val thumbDir: File) {

    fun load(name: String, isVideo: Boolean): Bitmap {
        val cached = File(thumbDir, "$name$SUFFIX")
        if (!cached.isFile) generate(File(vaultDir, name), isVideo, cached)
        return ImageDecoder.decodeBitmap(ImageDecoder.createSource(cached)) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_HARDWARE
        }
    }

    private fun generate(source: File, isVideo: Boolean, target: File) {
        val bitmap = if (isVideo) videoFrame(source) else image(source)
        thumbDir.mkdirs()
        val part = File(thumbDir, target.name + ".part")
        FileOutputStream(part).use { bitmap.compress(Bitmap.CompressFormat.JPEG, QUALITY, it) }
        bitmap.recycle()
        part.renameTo(target)
    }

    private fun image(source: File): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(source)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val (w, h) = fit(info.size.width, info.size.height)
            decoder.setTargetSize(w, h)
        }

    private fun videoFrame(source: File): Bitmap {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(source.path)
            val w = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: SIDE
            val h = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: SIDE
            val (tw, th) = fit(max(w, h), max(w, h))
            return retriever.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, tw, th)
                ?: throw IllegalStateException("no frame in ${source.name}")
        } finally {
            retriever.release()
        }
    }

    private fun fit(w: Int, h: Int): Pair<Int, Int> {
        if (w <= 0 || h <= 0) return SIDE to SIDE
        val scale = (SIDE.toFloat() / max(w, h)).coerceAtMost(1f)
        return (w * scale).roundToInt().coerceAtLeast(1) to (h * scale).roundToInt().coerceAtLeast(1)
    }

    companion object {
        const val SUFFIX = ".thumb.jpg"
        private const val SIDE = 640
        private const val QUALITY = 85
    }
}
