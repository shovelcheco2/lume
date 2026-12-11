package io.github.shovelcheco2.lume.core.media.search

internal object SearchSql {

    /** FTS4 query: every term as a prefix, all required (FTS4 joins bare terms with AND). Null when no text applies. */
    fun match(query: SearchQuery): String? {
        val parts = ArrayList<String>()
        query.terms.forEach { term ->
            // Folded terms hold only letters and digits, so nothing in them can break the FTS syntax.
            parts += if (query.ocrOnly) "ocr:$term*" else "$term*"
        }
        if (SearchType.PORTRAITS in query.types) parts += "labels:${SearchType.PORTRAIT_LABEL}"
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    fun where(query: SearchQuery, typeWhere: (SearchType) -> Pair<String, Array<Any>>): Pair<String, Array<Any>> {
        if (query.isEmpty) return "0" to emptyArray()
        val clauses = ArrayList<String>()
        val args = ArrayList<Any>()
        match(query)?.let {
            clauses += "id IN (SELECT rowid FROM search_fts WHERE search_fts MATCH ?)"
            args += it
        }
        query.dates.forEach { spec ->
            if (spec.fromDay != null && spec.toDay != null) {
                clauses += "localDay BETWEEN ? AND ?"
                args += spec.fromDay
                args += spec.toDay
            }
            spec.year?.let { clauses += "localDay / 10000 = ?"; args += it }
            spec.month?.let { clauses += "(localDay / 100) % 100 = ?"; args += it }
            spec.dayOfMonth?.let { clauses += "localDay % 100 = ?"; args += it }
            spec.weekday?.let {
                clauses += "strftime('%w', printf('%04d-%02d-%02d', localDay / 10000, (localDay / 100) % 100, localDay % 100)) = ?"
                args += it.toString()
            }
        }
        query.types.filter { it.filter != null }.forEach { type ->
            val (w, a) = typeWhere(type)
            clauses += "($w)"
            args.addAll(a)
        }
        if (clauses.isEmpty()) return "0" to emptyArray()
        return clauses.joinToString(" AND ") to args.toTypedArray()
    }
}
