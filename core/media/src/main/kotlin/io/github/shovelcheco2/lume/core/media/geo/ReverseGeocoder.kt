package io.github.shovelcheco2.lume.core.media.geo

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.model.Place
import java.io.BufferedInputStream
import java.io.DataInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sqrt

interface ReverseGeocoder {
    fun lookup(latitude: Double, longitude: Double, maxKm: Double = DEFAULT_MAX_KM): Place?

    companion object {
        const val DEFAULT_MAX_KM = 150.0
    }
}

@Singleton
class AssetReverseGeocoder @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : ReverseGeocoder {
    // The build unpacks .gz assets and drops the suffix, so the packaged file is the plain table.
    private val table by lazy {
        runCatching { context.assets.open(PLAIN_ASSET).use { CityTable.readPlain(it) } }
            .getOrElse { context.assets.open(ASSET).use { CityTable.read(it) } }
    }

    override fun lookup(latitude: Double, longitude: Double, maxKm: Double): Place? =
        table.nearest(latitude, longitude, maxKm)

    private companion object {
        const val ASSET = "geo/cities15000.bin.gz"
        const val PLAIN_ASSET = "geo/cities15000.bin"
    }
}

/** Cities with a 1° grid index. Format documented in `tools/geo/build_geonames.py`. */
class CityTable(
    private val lat: IntArray,
    private val lon: IntArray,
    private val name: IntArray,
    private val region: IntArray,
    private val country: ShortArray,
    private val strings: Array<String>,
    private val countries: Array<String>,
) : ReverseGeocoder {
    val size: Int get() = lat.size

    private val cellStart = IntArray(CELLS + 1)
    private val cellItems = IntArray(lat.size)

    init {
        for (i in lat.indices) cellStart[cellOf(lat[i], lon[i]) + 1]++
        for (c in 0 until CELLS) cellStart[c + 1] += cellStart[c]
        val fill = cellStart.copyOf()
        for (i in lat.indices) cellItems[fill[cellOf(lat[i], lon[i])]++] = i
    }

    override fun lookup(latitude: Double, longitude: Double, maxKm: Double): Place? =
        nearest(latitude, longitude, maxKm)

    fun nearest(latitude: Double, longitude: Double, maxKm: Double = ReverseGeocoder.DEFAULT_MAX_KM): Place? {
        if (latitude.isNaN() || longitude.isNaN() || latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        val row0 = rowOf(latitude)
        val col0 = colOf(longitude)
        var best = -1
        var bestKm = Double.MAX_VALUE
        var ring = 0
        while (ring <= MAX_RING) {
            for (dr in -ring..ring) {
                val row = row0 + dr
                if (row !in 0 until ROWS) continue
                val edgeRow = dr == -ring || dr == ring
                var dc = -ring
                while (dc <= ring) {
                    val col = Math.floorMod(col0 + dc, COLS)
                    val cell = row * COLS + col
                    for (k in cellStart[cell] until cellStart[cell + 1]) {
                        val i = cellItems[k]
                        val km = distanceKm(latitude, longitude, lat[i] / SCALE, lon[i] / SCALE)
                        if (km < bestKm) {
                            bestKm = km
                            best = i
                        }
                    }
                    // Inner rows only need the two edge columns; the middle was covered by smaller rings.
                    dc += if (edgeRow || ring == 0) 1 else 2 * ring
                }
            }
            // Anything outside this ring is at least `ring` cells away; longitude cells shrink toward the poles.
            val shrink = cos(Math.toRadians(min(89.0, kotlin.math.abs(latitude) + ring + 1)))
            val boundKm = ring * KM_PER_DEGREE * shrink
            if (best >= 0 && bestKm <= boundKm) break
            if (boundKm > maxKm) break
            ring++
        }
        if (best < 0 || bestKm > maxKm) return null
        return Place(
            city = strings[name[best]],
            region = region[best].takeIf { it >= 0 }?.let { strings[it] },
            countryCode = countries[country[best].toInt()],
        )
    }

    companion object {
        private const val SCALE = 1e5
        private const val ROWS = 180
        private const val COLS = 360
        private const val CELLS = ROWS * COLS
        private const val MAX_RING = 30
        private const val KM_PER_DEGREE = 111.19

        private fun rowOf(latitude: Double) = (floor(latitude) + 90).toInt().coerceIn(0, ROWS - 1)
        private fun colOf(longitude: Double) = Math.floorMod((floor(longitude) + 180).toInt(), COLS)
        private fun cellOf(latE5: Int, lonE5: Int) = rowOf(latE5 / SCALE) * COLS + colOf(lonE5 / SCALE)

        fun read(input: InputStream): CityTable = readPlain(GZIPInputStream(input))

        fun readPlain(input: InputStream): CityTable {
            val data = DataInputStream(BufferedInputStream(input, 64 * 1024))
            val magic = ByteArray(4).also { data.readFully(it) }
            require(String(magic, Charsets.US_ASCII) == "LGEO") { "not a city table" }
            require(data.readInt() == 1) { "unsupported city table version" }
            val strings = Array(data.readInt()) {
                val bytes = ByteArray(data.readUnsignedShort())
                data.readFully(bytes)
                String(bytes, Charsets.UTF_8)
            }
            val countries = Array(data.readInt()) {
                val bytes = ByteArray(2)
                data.readFully(bytes)
                String(bytes, Charsets.US_ASCII)
            }
            val n = data.readInt()
            val lat = IntArray(n)
            val lon = IntArray(n)
            val name = IntArray(n)
            val region = IntArray(n)
            val country = ShortArray(n)
            for (i in 0 until n) {
                lat[i] = data.readInt()
                lon[i] = data.readInt()
                name[i] = data.readInt()
                region[i] = data.readInt()
                country[i] = data.readUnsignedShort().toShort()
            }
            return CityTable(lat, lon, name, region, country, strings, countries)
        }

        fun of(vararg cities: City): CityTable {
            val strings = ArrayList<String>()
            val countries = ArrayList<String>()
            fun idx(list: MutableList<String>, v: String) = list.indexOf(v).takeIf { it >= 0 } ?: list.size.also { list += v }
            return CityTable(
                lat = IntArray(cities.size) { Math.round(cities[it].latitude * SCALE).toInt() },
                lon = IntArray(cities.size) { Math.round(cities[it].longitude * SCALE).toInt() },
                name = IntArray(cities.size) { idx(strings, cities[it].name) },
                region = IntArray(cities.size) { i -> cities[i].region?.let { idx(strings, it) } ?: -1 },
                country = ShortArray(cities.size) { idx(countries, cities[it].countryCode).toShort() },
                strings = strings.toTypedArray(),
                countries = countries.toTypedArray(),
            )
        }
    }

    data class City(val name: String, val region: String?, val countryCode: String, val latitude: Double, val longitude: Double)
}

fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = kotlin.math.sin(dLat / 2).let { it * it } +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * kotlin.math.sin(dLon / 2).let { it * it }
    return 2 * EARTH_RADIUS_KM * asin(sqrt(min(1.0, a)))
}

private const val EARTH_RADIUS_KM = 6371.0
