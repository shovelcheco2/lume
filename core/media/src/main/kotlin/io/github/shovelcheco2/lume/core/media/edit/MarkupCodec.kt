package io.github.shovelcheco2.lume.core.media.edit

/**
 * The `mu` value of a recipe: `<format>:` then items joined by `|`, fields by `,`. Stroke points are integers on
 * [MarkupPath.GRID], each pair after the first stored as the step from the previous one, which keeps long strokes
 * short. Text is percent-escaped so it can hold the separators. A format this build does not know decodes to no
 * markup rather than to a wrong drawing.
 */
object MarkupCodec {
    const val FORMAT = 1

    fun encode(markup: Markup): String = "$FORMAT:" + markup.items.joinToString("|") { item ->
        when (item) {
            is MarkupStroke -> buildString {
                append("s,").append(item.tool.key).append(',').append(hex(item.color)).append(',').append(item.width)
                var px = 0
                var py = 0
                for (i in 0 until item.pointCount) {
                    val x = grid(item.points[2 * i])
                    val y = grid(item.points[2 * i + 1])
                    append(',').append(x - px).append(',').append(y - py)
                    px = x
                    py = y
                }
            }
            is MarkupShape -> listOf("g", item.kind.key, hex(item.color), item.width, item.x0, item.y0, item.x1, item.y1)
                .joinToString(",")
            is MarkupText -> listOf("t", hex(item.color), item.x, item.y, item.size, escape(item.text)).joinToString(",")
        }
    }

    fun decode(text: String): Markup {
        val colon = text.indexOf(':')
        if (colon <= 0 || text.substring(0, colon).toIntOrNull() != FORMAT) return Markup.Empty
        val body = text.substring(colon + 1)
        if (body.isEmpty()) return Markup.Empty
        return Markup(body.split('|').mapNotNull { runCatching { item(it.split(',')) }.getOrNull() })
    }

    private fun item(f: List<String>): MarkupItem? = when (f[0]) {
        "s" -> {
            val tool = MarkupTool.ofKey(f[1]) ?: return null
            val steps = f.drop(4).map { it.toInt() }
            if (steps.isEmpty() || steps.size % 2 != 0) return null
            var x = 0
            var y = 0
            val points = FloatArray(steps.size)
            for (i in steps.indices step 2) {
                x += steps[i]
                y += steps[i + 1]
                points[i] = x.toFloat() / MarkupPath.GRID
                points[i + 1] = y.toFloat() / MarkupPath.GRID
            }
            MarkupStroke(tool, color(f[2]), f[3].toFloat(), points)
        }
        "g" -> MarkupShape(
            ShapeKind.ofKey(f[1]) ?: return null, color(f[2]), f[3].toFloat(),
            f[4].toFloat(), f[5].toFloat(), f[6].toFloat(), f[7].toFloat(),
        )
        "t" -> MarkupText(unescape(f[5]), color(f[1]), f[2].toFloat(), f[3].toFloat(), f[4].toFloat())
        else -> null
    }

    private fun grid(v: Float): Int = Math.round(v * MarkupPath.GRID)
    private fun hex(c: Int): String = Integer.toHexString(c)
    private fun color(s: String): Int = java.lang.Long.parseLong(s, 16).toInt()

    private const val SPECIAL = "%;|,=\n\r"

    fun escape(s: String): String = buildString {
        for (ch in s) {
            if (ch in SPECIAL) append(String.format(java.util.Locale.ROOT, "%%%02X", ch.code)) else append(ch)
        }
    }

    fun unescape(s: String): String = buildString {
        var i = 0
        while (i < s.length) {
            val ch = s[i]
            if (ch == '%' && i + 2 < s.length) {
                append(s.substring(i + 1, i + 3).toInt(16).toChar())
                i += 3
            } else {
                append(ch)
                i++
            }
        }
    }
}
