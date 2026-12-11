package io.github.shovelcheco2.lume.core.media.collections

import io.github.shovelcheco2.lume.core.media.model.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TripPlannerTest {
    private var nextId = 1L
    private val sp = Place("São Paulo", "São Paulo", "BR")
    private val rio = Place("Rio de Janeiro", "Rio de Janeiro", "BR")
    private val lisbon = Place("Lisboa", "Lisboa", "PT")

    private fun at(day: Int, lat: Double, lon: Double, place: Place?, n: Int = 1) =
        List(n) { LocatedPoint(nextId++, day, lat, lon, place) }

    private fun home(day: Int, n: Int = 2) = at(day, -23.55, -46.63, sp, n)
    private fun rio(day: Int, n: Int = 2) = at(day, -22.90, -43.17, rio, n)
    private fun lisbon(day: Int, n: Int = 2) = at(day, 38.72, -9.14, lisbon, n)

    @Test
    fun homeIsTheCellWithMostDays() {
        val points = (1..10).flatMap { home(20240100 + it, 1) } + rio(20240115, 30)
        val h = TripPlanner().home(points)!!
        assertEquals(-23.55, h.latitude, 0.01)
    }

    @Test
    fun consecutiveAwayDaysFormOneTripAndHomeDaysSplit() {
        val points = (1..9).flatMap { home(20240100 + it) } +
            rio(20240110) + rio(20240111) + rio(20240113) +
            home(20240114) +
            lisbon(20240120) + lisbon(20240121) + home(20240122) + home(20240123) + home(20240124)
        val trips = TripPlanner().plan(points)
        assertEquals(2, trips.size)
        assertEquals(20240120, trips[0].fromDay)
        assertEquals(20240121, trips[0].toDay)
        assertEquals(lisbon, trips[0].place)
        assertEquals(20240110, trips[1].fromDay)
        assertEquals(20240113, trips[1].toDay)
        assertEquals(listOf("Rio de Janeiro"), trips[1].cities)
    }

    @Test
    fun longGapsEndATrip() {
        val points = (1..9).flatMap { home(20240100 + it) } + rio(20240210) + rio(20240215)
        val trips = TripPlanner(minPoints = 2).plan(points)
        assertEquals(listOf(20240215, 20240210), trips.map { it.fromDay })
    }

    @Test
    fun tooFewPointsIsNotATrip() {
        val points = (1..9).flatMap { home(20240100 + it) } + rio(20240115, n = 2)
        assertTrue(TripPlanner(minPoints = 3).plan(points).isEmpty())
    }

    @Test
    fun crossesMonthBoundaries() {
        val points = (1..9).flatMap { home(20240100 + it) } + lisbon(20240131) + lisbon(20240201)
        val trips = TripPlanner().plan(points)
        assertEquals(1, trips.size)
        assertEquals(20240131 to 20240201, trips[0].fromDay to trips[0].toDay)
    }
}
