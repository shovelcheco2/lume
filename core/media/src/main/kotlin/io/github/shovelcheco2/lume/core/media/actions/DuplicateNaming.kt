package io.github.shovelcheco2.lume.core.media.actions

data class DuplicateSpec(
    val displayName: String,
    val mimeType: String,
    val relativePath: String,
    val dateTaken: Long,
)

object DuplicateNaming {
    private val COPY_SUFFIX = Regex(""" \((\d+)\)$""")

    fun root(baseName: String): String = baseName.replace(COPY_SUFFIX, "")

    fun nextNames(names: List<String>, taken: Collection<String>): List<String> {
        val used = taken.mapTo(HashSet()) { it.lowercase() }
        val parts = names.map { split(it) }
        val root = root(parts.first().first)
        var n = 1
        while (true) {
            val candidate = parts.map { (_, ext) -> "$root ($n)$ext" }
            if (candidate.none { it.lowercase() in used }) return candidate
            n++
        }
    }

    /**
     * Same folder as the original when MediaStore accepts it for this type; otherwise the type's default folder.
     * MediaStore only allows images under DCIM/ or Pictures/ and videos under DCIM/, Movies/ or Pictures/.
     */
    fun folder(relativePath: String?, isVideo: Boolean): String {
        val allowed = if (isVideo) VIDEO_DIRS else IMAGE_DIRS
        val path = relativePath?.trim()?.takeIf { it.isNotEmpty() }?.let { if (it.endsWith('/')) it else "$it/" }
        val top = path?.substringBefore('/')
        return if (path != null && allowed.any { it.equals(top, ignoreCase = true) }) path
        else if (isVideo) "$MOVIES/" else "$PICTURES/"
    }

    fun spec(displayName: String, mimeType: String, relativePath: String?, isVideo: Boolean, dateTaken: Long) =
        DuplicateSpec(displayName, mimeType, folder(relativePath, isVideo), dateTaken)

    private fun split(name: String): Pair<String, String> {
        val dot = name.lastIndexOf('.')
        return if (dot > 0) name.substring(0, dot) to name.substring(dot) else name to ""
    }

    // Environment.DIRECTORY_* values, spelled out so the rules run in plain JVM tests.
    private const val DCIM = "DCIM"
    private const val PICTURES = "Pictures"
    private const val MOVIES = "Movies"
    private val IMAGE_DIRS = listOf(DCIM, PICTURES)
    private val VIDEO_DIRS = listOf(DCIM, MOVIES, PICTURES)
}
