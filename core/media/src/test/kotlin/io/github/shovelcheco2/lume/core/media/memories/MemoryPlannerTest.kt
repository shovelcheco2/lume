package io.github.shovelcheco2.lume.core.media.memories

import io.github.shovelcheco2.lume.core.media.collections.Trip
import io.github.shovelcheco2.lume.core.media.memories.generator.FeedbackSignal
import io.github.shovelcheco2.lume.core.media.memories.generator.MemoryPlanner
import io.github.shovelcheco2.lume.core.media.model.Place
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
class MemoryPlannerTest {
    private val f = ItemFactory()
    private val planner = MemoryPlanner(FakeTexts, holidays = false)
    private val today = LocalDate.of(2026, 12, 9)
    private val lisbon = Place("Lisboa", "Lisboa", "PT")

    @Test
    fun onThisDayGathersTheSameDateOfPastYears() {
        val library = f.day(20241209, 4) + f.day(20231209, 4) + f.day(20261209, 10) + f.day(20241210, 3)
        val memories = planner.plan(library, emptyList(), today)
        val onThisDay = memories.single { it.kind == MemoryKind.OnThisDay }
        assertEquals("Neste Dia", onThisDay.title)
        assertEquals(8, onThisDay.itemIds.size)
        assertTrue("never today's photos", onThisDay.itemIds.none { id -> library.first { it.id == id }.localDay == 20261209 })
    }

    @Test
    fun tripsBecomeMemoriesNamedAfterTheirCity() {
        val items = (20240710..20240714).flatMap { f.day(it, 6, lisbon) }
        val trip = Trip(20240710, 20240714, items.size, items.first().id, lisbon, listOf("Lisboa"))
        val memory = planner.plan(items, listOf(trip), today).single { it.kind == MemoryKind.Trip }
        assertEquals("Lisboa", memory.title)
        assertEquals("Viagem em 2024", memory.subtitle)
        assertEquals("trip:20240710-20240714", memory.key)
    }

    @Test
    fun itemsRemovedFromTripsAreNotInTheTripMemory() {
        val items = (20240710..20240714).flatMap { f.day(it, 6, lisbon) }
        val trip = Trip(20240710, 20240714, items.size, items.first().id, lisbon, listOf("Lisboa"))
        val removed = items.take(5).map { it.id }.toSet()
        val candidate = planner.candidates(items, listOf(trip), today, removed).single { it.kind == MemoryKind.Trip }
        assertEquals(items.size - 5, candidate.items.size)
        assertTrue(candidate.items.none { it.id in removed })
    }

    @Test
    fun smallGroupsAreLeftOut() {
        val items = (20240710..20240711).flatMap { f.day(it, 2, lisbon) }
        val trip = Trip(20240710, 20240711, items.size, items.first().id, lisbon, listOf("Lisboa"))
        assertTrue(planner.plan(items, listOf(trip), today).none { it.kind == MemoryKind.Trip })
    }

    @Test
    fun monthsAndYearsNeedEnoughPhotos() {
        val busyMonth = (20240301..20240320).flatMap { f.day(it, 3) }
        val quietMonth = f.day(20240405, 5)
        val kinds = planner.plan(busyMonth + quietMonth, emptyList(), today).filter { it.kind == MemoryKind.Month }
        assertEquals(listOf("month:202403"), kinds.map { it.key })
    }

    @Test
    fun blockedMemoriesAreNotPlannedAndShowLessLowersTheScore() {
        val items = (20240301..20240320).flatMap { f.day(it, 3) }
        val base = planner.plan(items, emptyList(), today).single { it.key == "month:202403" }
        val blocked = FeedbackSignal("month:202403", MemoryKind.Month, MemoryPlanner.genericSubject(MemoryKind.Month), MemoryFeedback.Never)
        assertFalse(planner.plan(items, emptyList(), today, feedback = listOf(blocked)).any { it.key == base.key })
        val less = blocked.copy(feedback = MemoryFeedback.ShowLess)
        val lowered = planner.plan(items, emptyList(), today, feedback = listOf(less)).single { it.key == base.key }
        assertEquals(base.score * 0.5, lowered.score, 1e-9)
    }

    @Test
    fun planningIsDeterministic() {
        val items = (20240301..20240320).flatMap { f.day(it, 3) } + f.day(20231209, 6)
        assertEquals(planner.plan(items, emptyList(), today), planner.plan(items.reversed(), emptyList(), today))
    }

    @Test
    fun stableSeedDependsOnlyOnTheKey() {
        assertEquals(MemoryPlanner.stableSeed("trip:1-2"), MemoryPlanner.stableSeed("trip:1-2"))
        assertTrue(MemoryPlanner.stableSeed("trip:1-2") != MemoryPlanner.stableSeed("trip:1-3"))
    }
}
