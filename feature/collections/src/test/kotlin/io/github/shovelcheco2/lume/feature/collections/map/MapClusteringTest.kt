package io.github.shovelcheco2.lume.feature.collections.map

import io.github.shovelcheco2.lume.core.media.collections.GeoPoint
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.feature.collections.DetailKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MapClusteringTest {

    private fun point(id: Long, lat: Double, lon: Double, city: String? = null) =
        ProjectedPoint(GeoPoint(id, lat, lon, dateTaken = id, city = city))

    private fun viewport(lat: Double, lon: Double, zoom: Double) = MapViewport(lat, lon, zoom, 1080, 2400, 3f)

    @Test
    fun mercatorRoundTrips() {
        for (lat in listOf(-60.0, -23.55, 0.0, 38.72, 70.0)) assertEquals(lat, Mercator.lat(Mercator.y(lat)), 1e-9)
        for (lon in listOf(-179.0, -46.63, 0.0, 120.5)) assertEquals(lon, Mercator.lon(Mercator.x(lon)), 1e-9)
        assertEquals("center of the viewport is the middle of the screen", 540.0, viewport(10.0, 20.0, 5.0).screenX(Mercator.x(20.0)), 1e-6)
    }

    @Test
    fun nearbyPointsMergeAndFarOnesStayApart() {
        val points = listOf(
            point(1, -23.550, -46.630, "São Paulo"),
            point(2, -23.551, -46.631, "São Paulo"),
            point(3, -23.552, -46.629, "Guarulhos"),
            point(4, -22.900, -43.170, "Rio de Janeiro"),
        )
        val clusters = MapClustering.cluster(points, viewport(-23.2, -45.0, 6.0), markerPx = 200.0)
        assertEquals(2, clusters.size)
        val sp = clusters.first { it.count == 3 }
        assertEquals("newest member is the cover", 3L, sp.coverId)
        assertEquals("São Paulo", sp.city)
        assertEquals(-23.552, sp.minLat, 0.0)
        assertEquals(-23.550, sp.maxLat, 0.0)
        assertEquals(-46.631, sp.minLon, 0.0)
        assertEquals(-46.629, sp.maxLon, 0.0)

        val zoomedIn = MapClustering.cluster(points, viewport(-23.551, -46.630, 17.0), markerPx = 200.0)
        assertEquals("at street level the three photos separate", 3, zoomedIn.size)
    }

    @Test
    fun thumbnailsNeverOverlap() {
        val points = (0 until 2000).map { i -> point(i.toLong(), -23.0 + (i % 50) * 0.02, -46.0 + (i / 50) * 0.02) }
        val v = viewport(-22.5, -45.6, 8.0)
        val marker = 186.0
        val clusters = MapClustering.cluster(points, v, marker)
        assertEquals(2000, clusters.sumOf { it.count })
        val anchors = clusters.map { v.screenX(Mercator.x(it.longitude)) to v.screenY(Mercator.y(it.latitude)) }
        for (i in anchors.indices) for (j in i + 1 until anchors.size) {
            val (ax, ay) = anchors[i]
            val (bx, by) = anchors[j]
            assertTrue("clusters $i and $j overlap", abs(ax - bx) >= marker / 2 || abs(ay - by) >= marker / 2)
        }
    }

    @Test
    fun offscreenPointsAreSkipped() {
        val points = listOf(point(1, 0.0, 0.0), point(2, 50.0, 100.0))
        val clusters = MapClustering.cluster(points, viewport(0.0, 0.0, 10.0), 186.0)
        assertEquals(listOf(1L), clusters.map { it.coverId })
    }

    @Test
    fun areaKeyRoundTrips() {
        val area = MediaFilter.Area(-23.552, -23.55, -46.631, -46.629)
        val key = DetailKeys.area(area, "São Paulo")
        assertEquals(area, DetailKeys.parseArea(key))
        assertEquals("São Paulo", DetailKeys.staticTitle(key))
        assertEquals(DetailKeys.Source.Filter(area, null), DetailKeys.parse(key))
        assertEquals(null, DetailKeys.staticTitle(DetailKeys.area(area, null)))
    }
}
