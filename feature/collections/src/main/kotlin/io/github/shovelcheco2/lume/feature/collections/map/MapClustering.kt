package io.github.shovelcheco2.lume.feature.collections.map

import io.github.shovelcheco2.lume.core.media.collections.GeoPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

/** Web Mercator in the unit square: x grows east from the antimeridian, y grows south from the top edge. */
internal object Mercator {
    private const val MAX_LAT = 85.05112878

    /** MapLibre renders 512-px tiles scaled by the screen density, so this is the world's width at [zoom]. */
    fun worldPx(zoom: Double, density: Float): Double = 512.0 * 2.0.pow(zoom) * density

    fun x(lon: Double): Double = (lon + 180.0) / 360.0

    fun y(lat: Double): Double {
        val r = Math.toRadians(lat.coerceIn(-MAX_LAT, MAX_LAT))
        return (1.0 - ln(tan(r) + 1.0 / cos(r)) / PI) / 2.0
    }

    fun lon(x: Double): Double = x * 360.0 - 180.0

    fun lat(y: Double): Double = Math.toDegrees(atan(sinh(PI * (1.0 - 2.0 * y))))

    /** Shortest east-west distance from [fromX] to [x], so points across the antimeridian stay close. */
    fun dx(x: Double, fromX: Double): Double {
        val d = x - fromX
        return d - floor(d + 0.5)
    }
}

internal data class MapViewport(
    val latitude: Double,
    val longitude: Double,
    val zoom: Double,
    val widthPx: Int,
    val heightPx: Int,
    val density: Float,
) {
    private val worldPx = Mercator.worldPx(zoom, density)
    private val centerX = Mercator.x(longitude)
    private val centerY = Mercator.y(latitude)

    fun screenX(x: Double): Double = Mercator.dx(x, centerX) * worldPx + widthPx / 2.0
    fun screenY(y: Double): Double = (y - centerY) * worldPx + heightPx / 2.0
}

internal class ProjectedPoint(val point: GeoPoint) {
    val x = Mercator.x(point.longitude)
    val y = Mercator.y(point.latitude)
}

internal data class MapCluster(
    val latitude: Double,
    val longitude: Double,
    val count: Int,
    val coverId: Long,
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double,
    val city: String?,
)

internal object MapClustering {
    /**
     * Groups the points on or near the screen so no two thumbnails of [markerPx] overlap. Points are first binned
     * into a grid fixed to the world (so panning does not reshuffle them), then cells closer than a thumbnail are
     * merged, biggest first.
     */
    fun cluster(points: List<ProjectedPoint>, viewport: MapViewport, markerPx: Double): List<MapCluster> {
        if (points.isEmpty() || viewport.widthPx <= 0 || viewport.heightPx <= 0) return emptyList()
        val margin = markerPx
        val cellPx = markerPx / 2.0
        val cells = HashMap<Long, Bin>()
        for (p in points) {
            val sx = viewport.screenX(p.x)
            val sy = viewport.screenY(p.y)
            if (sx < -margin || sy < -margin || sx > viewport.widthPx + margin || sy > viewport.heightPx + margin) continue
            val cx = floor(sx / cellPx).toLong()
            val cy = floor(sy / cellPx).toLong()
            cells.getOrPut((cx shl 32) xor (cy and 0xffffffffL)) { Bin() }.add(p, sx, sy)
        }
        val accepted = ArrayList<Bin>()
        for (bin in cells.values.sortedWith(compareByDescending<Bin> { it.count }.thenBy { it.newest.point.id })) {
            val ax = bin.sumX / bin.count
            val ay = bin.sumY / bin.count
            val into = accepted.firstOrNull { abs(it.anchorX - ax) < markerPx && abs(it.anchorY - ay) < markerPx }
            if (into != null) {
                into.merge(bin)
            } else {
                bin.anchorX = ax
                bin.anchorY = ay
                accepted += bin
            }
        }
        return accepted.map { it.toCluster() }.sortedBy { it.count }
    }

    private class Bin {
        val members = ArrayList<ProjectedPoint>()
        var count = 0
        var sumX = 0.0
        var sumY = 0.0
        var anchorX = 0.0
        var anchorY = 0.0
        lateinit var newest: ProjectedPoint

        fun add(p: ProjectedPoint, sx: Double, sy: Double) {
            if (count == 0 || p.point.dateTaken > newest.point.dateTaken) newest = p
            members += p
            count++
            sumX += sx
            sumY += sy
        }

        fun merge(other: Bin) {
            if (other.newest.point.dateTaken > newest.point.dateTaken) newest = other.newest
            members += other.members
            count += other.count
            sumX += other.sumX
            sumY += other.sumY
        }

        fun toCluster(): MapCluster {
            var minLat = Double.MAX_VALUE
            var maxLat = -Double.MAX_VALUE
            var minLon = Double.MAX_VALUE
            var maxLon = -Double.MAX_VALUE
            var sx = 0.0
            var sy = 0.0
            val ref = members.first().x
            for (m in members) {
                minLat = minOf(minLat, m.point.latitude)
                maxLat = maxOf(maxLat, m.point.latitude)
                minLon = minOf(minLon, m.point.longitude)
                maxLon = maxOf(maxLon, m.point.longitude)
                sx += ref + Mercator.dx(m.x, ref)
                sy += m.y
            }
            // Members on both sides of the antimeridian: the box is the short way round, west edge east of the other.
            if (maxLon - minLon > 180.0) {
                val west = members.map { it.point.longitude }.filter { it > 0 }.minOrNull() ?: minLon
                val east = members.map { it.point.longitude }.filter { it <= 0 }.maxOrNull() ?: maxLon
                minLon = west
                maxLon = east
            }
            val city = members.mapNotNull { it.point.city }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key
            val cx = (sx / members.size).let { it - floor(it) }
            return MapCluster(
                latitude = Mercator.lat(sy / members.size),
                longitude = Mercator.lon(cx),
                count = count,
                coverId = newest.point.id,
                minLat = minLat,
                maxLat = maxLat,
                minLon = minLon,
                maxLon = maxLon,
                city = city,
            )
        }
    }
}
