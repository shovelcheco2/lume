package io.github.shovelcheco2.lume.core.media.edit

/**
 * The format a rendered edit is written in. The platform encodes only JPEG, PNG and WebP, so everything else (HEIC,
 * AVIF, GIF, RAW) becomes a JPEG and the file takes the matching extension.
 */
enum class EditOutput(val mimeType: String, val extension: String, val hasAlpha: Boolean) {
    JPEG("image/jpeg", "jpg", false),
    PNG("image/png", "png", true),
    WEBP("image/webp", "webp", true),
    ;

    fun rename(displayName: String): String {
        val dot = displayName.lastIndexOf('.')
        val base = if (dot > 0) displayName.substring(0, dot) else displayName
        val ext = if (dot > 0) displayName.substring(dot + 1) else ""
        val keeps = ext.equals(extension, ignoreCase = true) || (this == JPEG && ext.equals("jpeg", ignoreCase = true))
        return if (keeps) displayName else "$base.$extension"
    }

    companion object {
        fun of(mimeType: String): EditOutput = when (mimeType.lowercase()) {
            "image/png" -> PNG
            "image/webp" -> WEBP
            else -> JPEG
        }
    }
}
