package io.github.shovelcheco2.lume.feature.show.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
class ShowPlannerTest {
    private val mixed = listOf(
        photo(), photo(), photo(4000, 3000), video(5_000), photo(), photo(4000, 3000), photo(4000, 3000),
        photo(), video(120_000), photo(), photo(3000, 3000), photo(), photo(4000, 3000), photo(),
    )

    @Test fun singleThemesKeepOneItemPerSceneInOrder() {
        for (theme in listOf(ShowTheme.Classic, ShowTheme.KenBurns, ShowTheme.Dissolve, ShowTheme.Push, ShowTheme.Reflections)) {
            val scenes = ShowPlanner.plan(mixed, ShowSettings(theme = theme))
            assertTrue(scenes.all { it is Scene.Single })
            assertEquals(mixed, scenes.flatMap { it.items })
        }
    }

    @Test fun mosaicThemesUseEveryItemOnceAndNeverPutVideosInATile() {
        for (theme in listOf(ShowTheme.Origami, ShowTheme.Magazine)) {
            val scenes = ShowPlanner.plan(mixed, ShowSettings(theme = theme))
            assertEquals(mixed.map { it.id }.sorted(), scenes.flatMap { it.items }.map { it.id }.sorted())
            scenes.filterIsInstance<Scene.Mosaic>().forEach { m -> assertTrue(m.items.none { it.isVideo }) }
            mixed.filter { it.isVideo }.forEach { v ->
                assertTrue(scenes.any { it is Scene.Single && it.item == v })
            }
            assertTrue("$theme made no mosaic", scenes.any { it is Scene.Mosaic })
        }
    }

    @Test fun videosSplitMosaicRunsAndKeepTheirPlace() {
        val a = photo(); val b = photo(); val v = video(3_000); val c = photo(); val d = photo()
        val scenes = ShowPlanner.plan(listOf(a, b, v, c, d), ShowSettings(theme = ShowTheme.Origami))
        assertEquals(3, scenes.size)
        assertEquals(setOf(a, b), scenes[0].items.toSet())
        assertEquals(Scene.Single(v), scenes[1])
        assertEquals(setOf(c, d), scenes[2].items.toSet())
    }

    @Test fun origamiTilesAreTwoOrThreeAndMagazineTwoToFour() {
        val many = List(40) { if (it % 3 == 0) photo(4000, 3000) else photo() }
        ShowPlanner.plan(many, ShowSettings(theme = ShowTheme.Origami)).filterIsInstance<Scene.Mosaic>()
            .forEach { assertTrue(it.items.size in 2..3) }
        val magazine = ShowPlanner.plan(many, ShowSettings(theme = ShowTheme.Magazine)).filterIsInstance<Scene.Mosaic>()
        magazine.forEach { assertTrue(it.items.size in 2..4) }
        assertTrue(magazine.any { it.items.size == 4 })
    }

    @Test fun twoPortraitsOnAPortraitScreenStack() {
        val scenes = ShowPlanner.plan(listOf(photo(3000, 4000), photo(3000, 4000)), ShowSettings(theme = ShowTheme.Origami))
        val mosaic = scenes.single() as Scene.Mosaic
        assertEquals(MosaicLayouts.TwoRows, mosaic.layout)
    }

    @Test fun twoPortraitsOnALandscapeScreenSitSideBySide() {
        val scenes = ShowPlanner.plan(
            listOf(photo(3000, 4000), photo(3000, 4000)),
            ShowSettings(theme = ShowTheme.Origami),
            screenAspect = 19.5f / 9f,
        )
        assertEquals(MosaicLayouts.TwoColumns, (scenes.single() as Scene.Mosaic).layout)
    }

    @Test fun panoramasStayAlone() {
        val panos = List(4) { photo(8000, 1000) }
        val scenes = ShowPlanner.plan(panos, ShowSettings(theme = ShowTheme.Origami))
        assertTrue(scenes.all { it is Scene.Single })
    }

    @Test fun mosaicTilesCoverTheScreenWithoutOverlap() {
        MosaicLayouts.all.forEach { layout ->
            val area = layout.cells.sumOf { (it.width * it.height).toDouble() }
            assertTrue("${layout.name} area $area", abs(area - 1.0) < 1e-4)
            layout.cells.forEach { c -> assertTrue(c.left >= 0f && c.top >= 0f && c.right <= 1f && c.bottom <= 1f) }
            for (i in layout.cells.indices) for (j in i + 1 until layout.cells.size) {
                val a = layout.cells[i]; val b = layout.cells[j]
                val overlap = maxOf(0f, minOf(a.right, b.right) - maxOf(a.left, b.left)) *
                    maxOf(0f, minOf(a.bottom, b.bottom) - maxOf(a.top, b.top))
                assertTrue("${layout.name} $i/$j overlap", overlap < 1e-4f)
            }
        }
    }

    @Test fun shuffleIsStableForASeedAndKeepsEveryItem() {
        val s = ShowSettings(theme = ShowTheme.Classic, shuffle = true)
        val one = ShowPlanner.plan(mixed, s, seed = 7).flatMap { it.items }
        assertEquals(one, ShowPlanner.plan(mixed, s, seed = 7).flatMap { it.items })
        assertNotEquals(mixed, one)
        assertEquals(mixed.toSet(), one.toSet())
    }

    @Test fun excludingVideosDropsThem() {
        val scenes = ShowPlanner.plan(mixed, ShowSettings(theme = ShowTheme.Magazine, includeVideos = false))
        assertTrue(scenes.flatMap { it.items }.none { it.isVideo })
        assertEquals(mixed.count { !it.isVideo }, scenes.sumOf { it.items.size })
    }
}
