package io.github.shovelcheco2.lume.core.media.search

import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

enum class SearchType(val filter: MediaFilter?) {
    PHOTOS(MediaFilter.Photos),
    VIDEOS(MediaFilter.Videos),
    SELFIES(MediaFilter.Selfies),
    LIVE(MediaFilter.Live),
    PANORAMAS(MediaFilter.Panoramas),
    PORTRAITS(null),
    SCREENSHOTS(MediaFilter.Screenshots),
    SCREEN_RECORDINGS(MediaFilter.ScreenRecordings),
    ANIMATED(MediaFilter.Animated),
    FAVORITES(MediaFilter.Favorites),
    ;

    companion object {
        const val PORTRAIT_LABEL = "retrato"
    }
}

/**
 * A date condition on `localDay`. Every set field must hold; [fromDay]..[toDay] is an inclusive `yyyyMMdd` range.
 * [weekday] follows SQLite's `%w`: 0 = Sunday.
 */
data class DateSpec(
    val fromDay: Int? = null,
    val toDay: Int? = null,
    val year: Int? = null,
    val month: Int? = null,
    val dayOfMonth: Int? = null,
    val weekday: Int? = null,
)

data class SearchQuery(
    val text: String,
    val terms: List<String> = emptyList(),
    val dates: List<DateSpec> = emptyList(),
    val types: Set<SearchType> = emptySet(),
    val ocrOnly: Boolean = false,
) {
    val isEmpty: Boolean get() = terms.isEmpty() && dates.isEmpty() && types.isEmpty()

    companion object {
        fun parse(text: String, today: LocalDate = LocalDate.now()): SearchQuery = SearchQueryParser.parse(text, today)
    }
}

internal object SearchQueryParser {

    val MONTHS: Map<String, Int> = buildMap {
        listOf("janeiro", "fevereiro", "marco", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro")
            .forEachIndexed { i, m -> put(m, i + 1) }
        listOf("january", "february", "march", "april", "may", "june", "july", "august", "september", "october", "november", "december")
            .forEachIndexed { i, m -> put(m, i + 1) }
    }

    val WEEKDAYS: Map<String, DayOfWeek> = mapOf(
        "domingo" to DayOfWeek.SUNDAY, "segunda" to DayOfWeek.MONDAY, "terca" to DayOfWeek.TUESDAY,
        "quarta" to DayOfWeek.WEDNESDAY, "quinta" to DayOfWeek.THURSDAY, "sexta" to DayOfWeek.FRIDAY,
        "sabado" to DayOfWeek.SATURDAY, "sunday" to DayOfWeek.SUNDAY, "monday" to DayOfWeek.MONDAY,
        "tuesday" to DayOfWeek.TUESDAY, "wednesday" to DayOfWeek.WEDNESDAY, "thursday" to DayOfWeek.THURSDAY,
        "friday" to DayOfWeek.FRIDAY, "saturday" to DayOfWeek.SATURDAY,
    )

    /** Multi-word names first, so "captura de tela" wins over the stop word "de". */
    val TYPE_WORDS: List<Pair<List<String>, SearchType>> = listOf(
        "capturas de tela" to SearchType.SCREENSHOTS,
        "captura de tela" to SearchType.SCREENSHOTS,
        "gravacoes de tela" to SearchType.SCREEN_RECORDINGS,
        "gravacao de tela" to SearchType.SCREEN_RECORDINGS,
        "screen recordings" to SearchType.SCREEN_RECORDINGS,
        "screen recording" to SearchType.SCREEN_RECORDINGS,
        "live photos" to SearchType.LIVE,
        "live photo" to SearchType.LIVE,
        "screenshots" to SearchType.SCREENSHOTS,
        "screenshot" to SearchType.SCREENSHOTS,
        "prints" to SearchType.SCREENSHOTS,
        "print" to SearchType.SCREENSHOTS,
        "videos" to SearchType.VIDEOS,
        "video" to SearchType.VIDEOS,
        "selfies" to SearchType.SELFIES,
        "selfie" to SearchType.SELFIES,
        "live" to SearchType.LIVE,
        "panoramas" to SearchType.PANORAMAS,
        "panorama" to SearchType.PANORAMAS,
        "panoramicas" to SearchType.PANORAMAS,
        "panoramica" to SearchType.PANORAMAS,
        "retratos" to SearchType.PORTRAITS,
        "retrato" to SearchType.PORTRAITS,
        "portraits" to SearchType.PORTRAITS,
        "portrait" to SearchType.PORTRAITS,
        "favoritos" to SearchType.FAVORITES,
        "favorito" to SearchType.FAVORITES,
        "favoritas" to SearchType.FAVORITES,
        "favorita" to SearchType.FAVORITES,
        "favorites" to SearchType.FAVORITES,
        "favorite" to SearchType.FAVORITES,
        "gifs" to SearchType.ANIMATED,
        "gif" to SearchType.ANIMATED,
        "animados" to SearchType.ANIMATED,
        "animado" to SearchType.ANIMATED,
        "animated" to SearchType.ANIMATED,
        "fotos" to SearchType.PHOTOS,
        "foto" to SearchType.PHOTOS,
        "photos" to SearchType.PHOTOS,
        "photo" to SearchType.PHOTOS,
    ).map { (words, type) -> words.split(' ') to type }.sortedByDescending { it.first.size }

    private val STOP = setOf(
        "de", "do", "da", "dos", "das", "em", "no", "na", "nos", "nas", "e", "com", "o", "a", "os", "as", "um", "uma",
        "para", "por", "meu", "minha", "meus", "minhas", "feira", "in", "of", "the", "at", "on", "and", "with", "from",
        "my", "during",
    )

    private val RELATIVE = listOf("semana passada", "last week", "esta semana", "this week", "mes passado", "last month",
        "este mes", "this month", "ano passado", "last year", "este ano", "this year", "hoje", "today", "ontem",
        "yesterday", "anteontem", "natal", "christmas", "reveillon")
        .map { it.split(' ') }.sortedByDescending { it.size }

    /** Words for the user; prefix matching would also hit "Europa" or "mesa", so they become one exact index term. */
    val ME_WORDS = setOf("eu", "mim", "me", "myself")

    /** Indexed for the person marked as the user; no real word starts with it. */
    const val ME_TERM = "qxeu"

    private val ME_FILLER = setOf("mesmo", "mesma")

    fun parse(text: String, today: LocalDate): SearchQuery {
        val words = SearchText.tokens(text)
        val terms = ArrayList<String>()
        val types = LinkedHashSet<SearchType>()
        val dates = ArrayList<DateSpec>()
        var month: Int? = null
        var year: Int? = null
        var dayOfMonth: Int? = null
        var weekday: Int? = null
        val monthAt = words.indices.filter { words[it] in MONTHS }.toSet()
        var i = 0
        fun startsWith(phrase: List<String>) = i + phrase.size <= words.size && phrase.indices.all { words[i + it] == phrase[it] }
        while (i < words.size) {
            val type = TYPE_WORDS.firstOrNull { startsWith(it.first) }
            if (type != null) {
                types += type.second
                i += type.first.size
                continue
            }
            val relative = RELATIVE.firstOrNull { startsWith(it) }
            if (relative != null) {
                relativeSpec(relative.joinToString(" "), today)?.let(dates::add)
                i += relative.size
                continue
            }
            val w = words[i]
            val number = w.toIntOrNull()
            when {
                w in MONTHS -> month = MONTHS.getValue(w)
                w in WEEKDAYS -> weekday = WEEKDAYS.getValue(w).value % 7
                number != null && w.length == 4 && number in 1900..2100 -> year = number
                number != null && number in 1..31 && w.length <= 2 && nearMonth(words, i, monthAt) -> dayOfMonth = number
                w in ME_WORDS -> terms += ME_TERM
                w in ME_FILLER && i > 0 && words[i - 1] in ME_WORDS -> Unit
                w in STOP -> Unit
                else -> terms += stem(w)
            }
            i++
        }
        if (month != null || year != null || dayOfMonth != null || weekday != null) {
            dates += DateSpec(year = year, month = month, dayOfMonth = dayOfMonth, weekday = weekday)
        }
        return SearchQuery(text = text.trim(), terms = terms.distinct(), dates = dates, types = types)
    }

    private fun nearMonth(words: List<String>, at: Int, monthAt: Set<Int>): Boolean {
        fun next(from: Int, step: Int): Int? {
            var j = from + step
            while (j in words.indices && words[j] in STOP) j += step
            return j.takeIf { it in words.indices }
        }
        return next(at, 1) in monthAt || next(at, -1) in monthAt
    }

    /** Plurals reach the singular by prefix: "praias" searches "praia*", "flores" searches "flor*". */
    fun stem(word: String): String = when {
        word.any { it.isDigit() } || word.length <= 3 -> word
        word.length > 4 && (word.endsWith("res") || word.endsWith("zes") || word.endsWith("les") || word.endsWith("ses")) ->
            word.dropLast(2)
        word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
        else -> word
    }

    private fun relativeSpec(phrase: String, today: LocalDate): DateSpec? {
        fun range(from: LocalDate, to: LocalDate) = DateSpec(fromDay = from.toDay(), toDay = to.toDay())
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        return when (phrase) {
            "hoje", "today" -> range(today, today)
            "ontem", "yesterday" -> today.minusDays(1).let { range(it, it) }
            "anteontem" -> today.minusDays(2).let { range(it, it) }
            "esta semana", "this week" -> range(monday, today)
            "semana passada", "last week" -> range(monday.minusWeeks(1), monday.minusDays(1))
            "este mes", "this month" -> range(today.withDayOfMonth(1), today)
            "mes passado", "last month" -> today.minusMonths(1).let { range(it.withDayOfMonth(1), it.with(TemporalAdjusters.lastDayOfMonth())) }
            "este ano", "this year" -> DateSpec(year = today.year)
            "ano passado", "last year" -> DateSpec(year = today.year - 1)
            "natal", "christmas" -> DateSpec(month = 12, dayOfMonth = 25)
            "reveillon" -> DateSpec(month = 12, dayOfMonth = 31)
            else -> null
        }
    }

    private fun LocalDate.toDay() = year * 10000 + monthValue * 100 + dayOfMonth
}
