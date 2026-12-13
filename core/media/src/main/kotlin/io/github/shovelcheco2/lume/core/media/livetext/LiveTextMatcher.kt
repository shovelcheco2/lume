package io.github.shovelcheco2.lume.core.media.livetext

import io.github.shovelcheco2.lume.core.media.search.SearchText

object LiveTextMatcher {
    /**
     * Finds [query] in the text with the search's own folding (case, accents and punctuation ignored). A word
     * matches only as a whole: "banana" marks "banana" in "banana chips" and not "bananinha". Several query words must
     * match consecutive words in reading order. With [prefixLast] the last query word may be the start of a word,
     * as the search does while the user is still typing.
     *
     * A word such as "e-mail" counts as two tokens; ranges are word indices, so it is one range member. Matches do
     * not overlap; the result is in reading order.
     */
    fun match(liveText: LiveText, query: String, prefixLast: Boolean = false): List<WordRange> =
        find(liveText, query, prefixLast).map { it.range }

    /**
     * Like [match] but as the characters to mark: whole words, except that a last word matched only as a prefix is
     * cut after the typed part ("bana" marks four characters of "banana"), as iOS does.
     */
    fun matchSelections(liveText: LiveText, query: String, prefixLast: Boolean = false): List<TextSelection> =
        find(liveText, query, prefixLast).map { hit ->
            val end = if (hit.prefixLength > 0) {
                TextPos(hit.range.last, prefixEnd(liveText.words[hit.range.last], hit.lastOrdinal, hit.prefixLength))
            } else {
                TextPos(hit.range.last, liveText.words[hit.range.last].chars.size)
            }
            TextSelection.of(TextPos(hit.range.first, 0), end)
        }

    private class Hit(val range: WordRange, val lastOrdinal: Int, val prefixLength: Int)

    private fun find(liveText: LiveText, query: String, prefixLast: Boolean): List<Hit> {
        val wanted = SearchText.tokens(query)
        if (wanted.isEmpty() || liveText.isEmpty) return emptyList()
        val tokens = ArrayList<String>()
        val owners = ArrayList<Int>()
        val ordinals = ArrayList<Int>()
        liveText.words.forEachIndexed { i, w ->
            SearchText.tokens(w.text).forEachIndexed { k, t ->
                tokens += t
                owners += i
                ordinals += k
            }
        }
        val out = ArrayList<Hit>()
        var i = 0
        while (i + wanted.size <= tokens.size) {
            if (wanted.indices.all { k -> tokenMatches(tokens[i + k], wanted[k], prefixLast && k == wanted.lastIndex) }) {
                val last = i + wanted.size - 1
                val range = WordRange(owners[i], owners[last])
                if (out.isEmpty() || out.last().range.last < range.first) {
                    val partial = tokens[last].length > wanted.last().length
                    out += Hit(range, ordinals[last], if (partial) wanted.last().length else 0)
                }
                i += wanted.size
            } else {
                i++
            }
        }
        return out
    }

    /**
     * Character offset in [word] just after the first [folded] folded letters of its [ordinal]th token. Folding works
     * per character (accents drop, ligatures may grow), so the walk counts folded letters and never passes the end.
     */
    private fun prefixEnd(word: LiveWord, ordinal: Int, folded: Int): Int {
        var token = -1
        var inToken = false
        var seen = 0
        for ((i, c) in word.chars.withIndex()) {
            if (c.text.all { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }) {
                continue
            }
            val f = SearchText.fold(c.text).replace(" ", "")
            if (f.isEmpty()) {
                inToken = false
                if (token == ordinal && seen > 0) return i
                continue
            }
            if (!inToken) {
                inToken = true
                token++
                seen = 0
            }
            if (token == ordinal) {
                seen += f.length
                if (seen >= folded) {
                    // A combining mark right after belongs to this character.
                    var end = i + 1
                    while (end < word.chars.size && word.chars[end].text.all { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }) end++
                    return end
                }
            }
        }
        return word.chars.size
    }

    private fun tokenMatches(token: String, wanted: String, prefix: Boolean) =
        if (prefix) token.startsWith(wanted) else token == wanted
}
