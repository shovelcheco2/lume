package io.github.shovelcheco2.lume.core.media.collections

import io.github.shovelcheco2.lume.core.media.geo.distanceKm
import io.github.shovelcheco2.lume.core.media.model.Place
import java.time.LocalDate
import kotlin.math.floor

data class LocatedPoint(
    val id: Long,
    val localDay: Int,
    val latitude: Double,
    val longitude: Double,
    val place: Place? = null,
)

data class Home(val latitude: Double, val longitude: Double)

data class PlannedTrip(
    val fromDay: Int,
    val toDay: Int,
    val pointIds: List<Long>,
    val place: Place?,
    val cities: List<String>,
)

/**
 * Finds trips: consecutive days whose geotagged items are mostly more than [awayKm] from home.
 * Home is the ~25 km cell where photos were taken on the most distinct days. Days without geotagged items
 * bridge a trip only for gaps up to [maxGapDays]; a day spent at home always ends it.
 */
class TripPlanner(
    private val awayKm: Double = 100.0,
    private val maxGapDays: Int = 2,
    private val minPoints: Int = 3,
) {
    fun home(points: List<LocatedPoint>): Home? {
        if (points.isEmpty()) return null
        val byCell = points.groupBy { cellKey(it.latitude, it.longitude) }
        val best = byCell.entries.maxWithOrNull(
            compareBy<Map.Entry<Long, List<LocatedPoint>>>(
                { e -> e.value.mapTo(HashSet()) { it.localDay }.size },
                { e -> e.value.size },
                { e -> -e.key },
            ),
        ) ?: return null
        return Home(best.value.map { it.latitude }.average(), best.value.map { it.longitude }.average())
    }

    fun plan(points: List<LocatedPoint>, home: Home? = home(points)): List<PlannedTrip> {
        if (home == null) return emptyList()
        val days = points.groupBy { it.localDay }.toSortedMap()
        val trips = ArrayList<PlannedTrip>()
        var current: MutableList<Pair<Int, List<LocatedPoint>>>? = null
        var lastDayEpoch = Long.MIN_VALUE

        fun close() {
            current?.let { run -> build(run)?.let(trips::add) }
            current = null
        }

        for ((day, dayPoints) in days) {
            val away = dayPoints.filter { distanceKm(home.latitude, home.longitude, it.latitude, it.longitude) > awayKm }
            val epoch = epochDay(day)
            if (away.size * 2 <= dayPoints.size) {
                close()
                continue
            }
            if (current != null && epoch - lastDayEpoch > maxGapDays) close()
            if (current == null) current = ArrayList()
            current!!.add(day to away)
            lastDayEpoch = epoch
        }
        close()
        return trips.sortedByDescending { it.fromDay }
    }

    private fun build(run: List<Pair<Int, List<LocatedPoint>>>): PlannedTrip? {
        val pts = run.flatMap { it.second }
        if (pts.size < minPoints) return null
        val places = pts.mapNotNull { it.place?.takeIf { p -> p.city != null || p.countryCode != null } }
        val place = places.groupingBy { it }.eachCount().maxWithOrNull(
            compareBy<Map.Entry<Place, Int>>({ it.value }, { -places.indexOf(it.key) }),
        )?.key
        val cities = places.mapNotNull { it.city }.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { it.key }
        return PlannedTrip(run.first().first, run.last().first, pts.map { it.id }, place, cities)
    }

    private fun cellKey(lat: Double, lon: Double): Long {
        val row = floor((lat + 90) / CELL_DEG).toLong()
        val col = floor((lon + 180) / CELL_DEG).toLong()
        return row * 10_000 + col
    }

    private companion object {
        const val CELL_DEG = 0.25

        fun epochDay(day: Int): Long = LocalDate.of(day / 10000, day / 100 % 100, day % 100).toEpochDay()
    }
}
