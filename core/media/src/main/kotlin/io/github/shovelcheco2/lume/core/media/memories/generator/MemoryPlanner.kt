package io.github.shovelcheco2.lume.core.media.memories.generator

import io.github.shovelcheco2.lume.core.media.collections.Trip
import io.github.shovelcheco2.lume.core.media.memories.MemoryFeedback
import io.github.shovelcheco2.lume.core.media.memories.MemoryKind
import io.github.shovelcheco2.lume.core.media.memories.MemoryLook
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

interface MemoryTexts {
    fun onThisDayTitle(): String
    fun dayOfMonth(date: LocalDate): String
    fun dateRange(from: LocalDate, to: LocalDate): String
    fun tripTitleFallback(): String
    fun tripSubtitle(year: Int): String
    fun weekendTitle(city: String?): String
    fun monthTitle(month: YearMonth): String
    fun yearTitle(year: Int): String
    fun yearSpan(from: Int, to: Int): String
    fun holidayTitle(holiday: Holiday, year: Int): String
    fun countryName(code: String): String?
}

data class FeedbackSignal(val key: String, val kind: MemoryKind, val subject: String?, val feedback: MemoryFeedback)

data class PlannedMemory(
    val key: String,
    val kind: MemoryKind,
    val subject: String?,
    val title: String,
    val subtitle: String?,
    val fromDay: Int,
    val toDay: Int,
    val startDate: Long,
    val endDate: Long,
    val itemIds: List<Long>,
    val keyIds: List<Long>,
    val coverId: Long,
    val look: MemoryLook,
    val score: Double,
)

data class MemoryCandidate(
    val key: String,
    val kind: MemoryKind,
    val subject: String?,
    val title: String,
    val subtitle: String?,
    val items: List<MediaItem>,
    val minItems: Int,
    val baseScore: Double,
)

class MemoryPlanner(
    private val texts: MemoryTexts,
    private val curator: MemoryCurator = MemoryCurator(),
    private val holidays: Boolean = true,
    private val maxMemories: Int = MAX_MEMORIES,
) {

    fun plan(
        library: List<MediaItem>,
        trips: List<Trip>,
        today: LocalDate,
        features: Map<Long, MediaFeature> = emptyMap(),
        feedback: List<FeedbackSignal> = emptyList(),
    ): List<PlannedMemory> {
        val candidates = candidates(library, trips, today)
        return finish(candidates, features, feedback)
    }

    fun candidates(
        library: List<MediaItem>,
        trips: List<Trip>,
        today: LocalDate,
        tripExcluded: Set<Long> = emptySet(),
    ): List<MemoryCandidate> {
        val todayKey = dayKey(today)
        val past = library.filter { it.localDay in 1 until todayKey && !it.isTrashed && !it.isHidden && !it.isInVault }
        if (past.isEmpty()) return emptyList()
        val byDay = past.groupBy { it.localDay }
        val out = ArrayList<MemoryCandidate>()
        out += onThisDay(byDay, today)
        val tripCandidates = trips(byDay, trips, today, tripExcluded)
        out += tripCandidates
        val holidayCandidates = if (holidays) holidays(byDay, today) else emptyList()
        out += holidayCandidates
        val taken = (tripCandidates + holidayCandidates).flatMapTo(HashSet()) { c -> c.items.map { it.localDay } }
        out += weekends(byDay, today, taken)
        out += months(past, today)
        out += years(past, today)
        out += places(past, trips)
        return out
    }

    fun finish(
        candidates: List<MemoryCandidate>,
        features: Map<Long, MediaFeature>,
        feedback: List<FeedbackSignal>,
    ): List<PlannedMemory> {
        val blocked = feedback.filter { it.feedback == MemoryFeedback.Never }.mapTo(HashSet()) { it.key }
        val showLess = feedback.filter { it.feedback == MemoryFeedback.ShowLess }
        val lessSubjects = showLess.filter { it.subject != null && it.subject != genericSubject(it.kind) }
            .mapTo(HashSet()) { it.kind to it.subject }
        val lessKinds = showLess.filter { it.subject == null || it.subject == genericSubject(it.kind) }
            .mapTo(HashSet()) { it.kind }
        val lessKeys = showLess.mapTo(HashSet()) { it.key }

        val planned = candidates.asSequence()
            .filter { it.key !in blocked }
            // The memory the user marked stays; others about the same place or holiday go.
            .filter { it.key in lessKeys || (it.kind to it.subject) !in lessSubjects }
            .mapNotNull { c ->
                val curated = curator.curate(c.items, features, stableSeed(c.key)) ?: return@mapNotNull null
                if (curated.items.size < c.minItems) return@mapNotNull null
                val favorites = curated.items.count { it.isFavorite }
                var score = c.baseScore + kotlin.math.ln(curated.items.size.toDouble()) + favorites * 0.3
                if (c.kind in lessKinds || c.key in lessKeys) score *= 0.5
                PlannedMemory(
                    key = c.key,
                    kind = c.kind,
                    subject = c.subject,
                    title = c.title,
                    subtitle = c.subtitle,
                    fromDay = curated.items.minOf { it.localDay },
                    toDay = curated.items.maxOf { it.localDay },
                    startDate = curated.items.first().dateTaken,
                    endDate = curated.items.last().dateTaken,
                    itemIds = curated.items.map { it.id },
                    keyIds = curated.keyIds,
                    coverId = curated.coverId,
                    look = lookFor(c.kind),
                    score = score,
                )
            }
            .toList()

        // "Show less" of a whole kind (months, years) keeps only its best third.
        val trimmed = planned.groupBy { it.kind }.flatMap { (kind, list) ->
            if (kind in lessKinds) list.sortedByDescending { it.score }.take((list.size + 2) / 3) else list
        }
        return trimmed
            .sortedWith(compareByDescending<PlannedMemory> { it.score }.thenBy { it.key })
            .take(maxMemories)
            .sortedWith(compareByDescending<PlannedMemory> { it.endDate }.thenBy { it.key })
    }

    private fun onThisDay(byDay: Map<Int, List<MediaItem>>, today: LocalDate): List<MemoryCandidate> {
        val mmdd = today.monthValue * 100 + today.dayOfMonth
        val items = byDay.filterKeys { it % 10000 == mmdd && it / 10000 < today.year }.values.flatten()
        if (items.isEmpty()) return emptyList()
        return listOf(
            MemoryCandidate(
                key = "onthisday:${dayKey(today)}",
                kind = MemoryKind.OnThisDay,
                subject = genericSubject(MemoryKind.OnThisDay),
                title = texts.onThisDayTitle(),
                subtitle = texts.dayOfMonth(today),
                items = items,
                minItems = 5,
                baseScore = 6.0,
            ),
        )
    }

    private fun trips(
        byDay: Map<Int, List<MediaItem>>,
        trips: List<Trip>,
        today: LocalDate,
        excluded: Set<Long>,
    ): List<MemoryCandidate> =
        trips.filter { it.toDay < dayKey(today) }.mapNotNull { trip ->
            val items = byDay.filterKeys { it in trip.fromDay..trip.toDay }.values.flatten().filter { it.id !in excluded }
            if (items.isEmpty()) return@mapNotNull null
            val place = trip.place
            val title = place?.city ?: place?.countryCode?.takeIf { it.isNotEmpty() }?.let(texts::countryName)
                ?: texts.tripTitleFallback()
            MemoryCandidate(
                key = "trip:${trip.fromDay}-${trip.toDay}",
                kind = MemoryKind.Trip,
                subject = placeSubject(place?.city, place?.countryCode),
                title = title,
                subtitle = texts.tripSubtitle(trip.fromDay / 10000),
                items = items,
                minItems = 8,
                baseScore = 5.0,
            )
        }

    private fun holidays(byDay: Map<Int, List<MediaItem>>, today: LocalDate): List<MemoryCandidate> {
        val years = byDay.keys.map { it / 10000 }.distinct()
        return years.flatMap { BrazilianHolidays.windows(it) }
            .filter { it.to.isBefore(today) }
            .mapNotNull { w ->
                val items = daysBetween(w.from, w.to).flatMap { byDay[dayKey(it)].orEmpty() }
                if (items.isEmpty()) return@mapNotNull null
                MemoryCandidate(
                    key = "holiday:${w.holiday.name}:${w.year}",
                    kind = MemoryKind.Holiday,
                    subject = w.holiday.name,
                    title = texts.holidayTitle(w.holiday, w.year),
                    subtitle = texts.dateRange(w.from, w.to),
                    items = items,
                    minItems = 8,
                    baseScore = 4.5,
                )
            }
    }

    private fun weekends(byDay: Map<Int, List<MediaItem>>, today: LocalDate, taken: Set<Int>): List<MemoryCandidate> {
        val groups = byDay.entries
            .filter { (day, _) -> day !in taken }
            .mapNotNull { (day, items) ->
                val date = dateOf(day)
                val saturday = when (date.dayOfWeek) {
                    DayOfWeek.SATURDAY -> date
                    DayOfWeek.SUNDAY -> date.minusDays(1)
                    else -> return@mapNotNull null
                }
                saturday to items
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { it.value.flatten() }
            .filter { (sat, items) -> sat.plusDays(1).isBefore(today) && items.size >= WEEKEND_MIN_RAW }
        return groups.entries
            .sortedByDescending { it.value.size }
            .take(MAX_WEEKENDS)
            .map { (sat, items) ->
                val city = dominantCity(items)
                MemoryCandidate(
                    key = "weekend:${dayKey(sat)}",
                    kind = MemoryKind.Weekend,
                    subject = city?.let { placeSubject(it, null) } ?: genericSubject(MemoryKind.Weekend),
                    title = texts.weekendTitle(city),
                    subtitle = texts.dateRange(sat, sat.plusDays(1)),
                    items = items,
                    minItems = 12,
                    baseScore = 3.0,
                )
            }
    }

    private fun months(past: List<MediaItem>, today: LocalDate): List<MemoryCandidate> {
        val current = YearMonth.from(today)
        return past.groupBy { YearMonth.of(it.localDay / 10000, it.localDay / 100 % 100) }
            .filter { (month, items) -> month.isBefore(current) && items.size >= MONTH_MIN_RAW }
            .entries.sortedByDescending { it.key }
            .take(MAX_MONTHS)
            .map { (month, items) ->
                MemoryCandidate(
                    key = "month:${month.year}${"%02d".format(month.monthValue)}",
                    kind = MemoryKind.Month,
                    subject = genericSubject(MemoryKind.Month),
                    title = texts.monthTitle(month),
                    subtitle = null,
                    items = items,
                    minItems = 15,
                    baseScore = 2.0,
                )
            }
    }

    private fun years(past: List<MediaItem>, today: LocalDate): List<MemoryCandidate> =
        past.groupBy { it.localDay / 10000 }
            .filter { (year, items) -> year < today.year && items.size >= YEAR_MIN_RAW }
            .map { (year, items) ->
                MemoryCandidate(
                    key = "year:$year",
                    kind = MemoryKind.Year,
                    subject = genericSubject(MemoryKind.Year),
                    title = texts.yearTitle(year),
                    subtitle = null,
                    items = items,
                    minItems = 30,
                    baseScore = 3.5,
                )
            }

    private fun places(past: List<MediaItem>, trips: List<Trip>): List<MemoryCandidate> {
        val located = past.filter { !it.place?.city.isNullOrEmpty() }
        if (located.isEmpty()) return emptyList()
        val byCity = located.groupBy { placeSubject(it.place?.city, it.place?.countryCode)!! }
        val home = byCity.maxWithOrNull(
            compareBy<Map.Entry<String, List<MediaItem>>>({ e -> e.value.mapTo(HashSet()) { it.localDay }.size }, { e -> e.key }),
        )?.key
        val tripDays = trips.map { it.fromDay..it.toDay }
        return byCity.filter { it.key != home }.mapNotNull { (subject, items) ->
            val days = items.map { it.localDay }.distinct().sorted()
            if (days.size < PLACE_MIN_DAYS) return@mapNotNull null
            if (visits(days) < PLACE_MIN_VISITS) return@mapNotNull null
            // A single long trip is already a trip memory.
            if (tripDays.any { r -> days.all { it in r } }) return@mapNotNull null
            val city = items.first().place!!.city!!
            MemoryCandidate(
                key = "place:$subject",
                kind = MemoryKind.Place,
                subject = subject,
                title = city,
                subtitle = texts.yearSpan(days.first() / 10000, days.last() / 10000),
                items = items,
                minItems = 12,
                baseScore = 3.0,
            )
        }
    }

    private fun visits(sortedDays: List<Int>): Int {
        var count = 0
        var last: LocalDate? = null
        for (day in sortedDays) {
            val date = dateOf(day)
            if (last == null || ChronoUnit.DAYS.between(last, date) > VISIT_GAP_DAYS) count++
            last = date
        }
        return count
    }

    private fun dominantCity(items: List<MediaItem>): String? {
        val cities = items.mapNotNull { it.place?.city }
        if (cities.size * 2 < items.size) return null
        val top = cities.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).first()
        return top.key.takeIf { top.value * 3 >= cities.size * 2 }
    }

    companion object {
        const val MAX_MEMORIES = 120
        const val MAX_WEEKENDS = 24
        const val MAX_MONTHS = 36
        const val WEEKEND_MIN_RAW = 25
        const val MONTH_MIN_RAW = 40
        const val YEAR_MIN_RAW = 100
        const val PLACE_MIN_DAYS = 5
        const val PLACE_MIN_VISITS = 3
        const val VISIT_GAP_DAYS = 3

        fun genericSubject(kind: MemoryKind): String = "kind:${kind.name}"

        fun placeSubject(city: String?, country: String?): String? =
            if (city.isNullOrEmpty() && country.isNullOrEmpty()) null else "${city.orEmpty()}|${country.orEmpty()}"

        fun lookFor(kind: MemoryKind): MemoryLook = when (kind) {
            MemoryKind.Trip, MemoryKind.Weekend -> MemoryLook.Vivid
            MemoryKind.Holiday, MemoryKind.OnThisDay -> MemoryLook.Warm
            MemoryKind.Place -> MemoryLook.Cool
            else -> MemoryLook.Natural
        }

        fun stableSeed(key: String): Long {
            var h = -0x340d631b7bdddcdbL
            for (c in key) {
                h = h xor c.code.toLong()
                h *= 0x100000001b3L
            }
            return h
        }

        fun dayKey(date: LocalDate): Int = date.year * 10000 + date.monthValue * 100 + date.dayOfMonth

        fun dateOf(day: Int): LocalDate = LocalDate.of(day / 10000, day / 100 % 100, day % 100)

        private fun daysBetween(from: LocalDate, to: LocalDate): List<LocalDate> =
            generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(to) }.toList()
    }
}
