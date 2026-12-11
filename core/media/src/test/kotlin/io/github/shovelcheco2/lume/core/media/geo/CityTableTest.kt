package io.github.shovelcheco2.lume.core.media.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CityTableTest {
    private val tiny = CityTable.of(
        CityTable.City("São Paulo", "São Paulo", "BR", -23.5475, -46.63611),
        CityTable.City("Campinas", "São Paulo", "BR", -22.90556, -47.06083),
        CityTable.City("Lisboa", "Lisbon", "PT", 38.71667, -9.13333),
        CityTable.City("Suva", "Central", "FJ", -18.14161, 178.44149),
        CityTable.City("Taveuni", "Northern", "FJ", -16.85, -179.95),
    )

    @Test
    fun nearestCity() {
        assertEquals("São Paulo", tiny.lookup(-23.56, -46.65)?.city)
        assertEquals("Campinas", tiny.lookup(-22.95, -47.0)?.city)
        assertEquals("PT", tiny.lookup(38.7, -9.2)?.countryCode)
    }

    @Test
    fun crossesCellBordersAndTheAntimeridian() {
        // Closest city is one degree cell away and on the other side of 180°.
        assertEquals("Taveuni", tiny.lookup(-16.8, 179.95)?.city)
    }

    @Test
    fun farFromEverythingIsNull() {
        assertNull(tiny.lookup(0.0, -30.0))
        assertNull(tiny.lookup(Double.NaN, 0.0))
    }

    @Test
    fun bundledTable() {
        val table = File("src/main/assets/geo/cities15000.bin.gz").inputStream().use { CityTable.read(it) }
        assertTrue(table.size > 20_000)
        val sp = table.lookup(-23.5614, -46.6559)!!
        assertEquals("BR", sp.countryCode)
        assertEquals("São Paulo", sp.region)
        assertEquals("PT", table.lookup(38.7223, -9.1393)?.countryCode)
        assertEquals("JP", table.lookup(35.6762, 139.6503)?.countryCode)
        assertNull("mid Atlantic", table.lookup(0.0, -30.0))
    }

    @Test
    fun haversine() {
        val km = distanceKm(-23.5505, -46.6333, -22.9068, -43.1729)
        assertTrue(km in 350.0..365.0)
    }
}
