package io.github.shovelcheco2.lume.core.media.search

import java.text.Normalizer

object SearchText {
    private val MARKS = Regex("\\p{Mn}+")
    private val SEPARATORS = Regex("[^\\p{L}\\p{N}]+")
    private val CAMEL = Regex("(?<=\\p{Ll})(?=\\p{Lu})|(?<=\\p{L})(?=\\p{N})|(?<=\\p{N})(?=\\p{L})")

    fun fold(text: String?): String {
        if (text.isNullOrBlank()) return ""
        val stripped = MARKS.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "")
        return SEPARATORS.replace(stripped.lowercase(), " ").trim()
    }

    fun tokens(text: String?): List<String> = fold(text).split(' ').filter { it.isNotEmpty() }

    /**
     * File names also break between letters and digits and at camel case ("IMG_20240101" gives "img 20240101",
     * "PXL20240101" gives "pxl 20240101"), keeping the whole stem too, so "IMG_3533" and "3533" both find it.
     */
    fun fileName(displayName: String): String {
        val stem = displayName.substringBeforeLast('.', displayName)
        val parts = LinkedHashSet<String>()
        tokens(stem).forEach(parts::add)
        tokens(CAMEL.replace(stem, " ")).forEach(parts::add)
        stem.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "").takeIf { it.isNotEmpty() }?.let { parts += fold(it) }
        return parts.joinToString(" ")
    }

    fun matchesHead(folded: String, head: List<String>): Boolean = head.isEmpty() || matchesAll(folded, head)

    fun matchesAll(folded: String, query: List<String>): Boolean {
        if (query.isEmpty()) return false
        val words = folded.split(' ')
        return query.all { q -> words.any { it.startsWith(q) } }
    }
}
