package io.github.shovelcheco2.lume.feature.show.engine

import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

object ShowPlanner {
    /** Below this average fill a mosaic crops too much and the photos are shown alone instead. */
    internal const val MIN_FIT = 0.55f

    fun plan(
        items: List<MediaItem>,
        settings: ShowSettings,
        screenAspect: Float = DEFAULT_SCREEN_ASPECT,
        seed: Long = 0L,
    ): List<Scene> {
        var list = if (settings.includeVideos) items else items.filterNot { it.isVideo }
        if (settings.shuffle) list = list.shuffled(Random(seed))
        return when (settings.theme) {
            ShowTheme.Origami, ShowTheme.Magazine -> planMosaics(list, settings.theme, screenAspect)
            else -> list.map { Scene.Single(it) }
        }
    }

    private fun planMosaics(items: List<MediaItem>, theme: ShowTheme, screenAspect: Float): List<Scene> {
        val scenes = ArrayList<Scene>()
        var i = 0
        while (i < items.size) {
            val item = items[i]
            if (item.isVideo) {
                scenes += Scene.Single(item)
                i++
                continue
            }
            var run = 0
            while (i + run < items.size && run < 4 && !items[i + run].isVideo) run++
            val scene = bestGroup(items.subList(i, i + run), theme, scenes.size, screenAspect)
            scenes += scene
            i += scene.items.size
        }
        return scenes
    }

    private fun countsFor(theme: ShowTheme, sceneIndex: Int): List<Int> = when (theme) {
        ShowTheme.Origami -> if (sceneIndex % 3 == 2) listOf(3, 2) else listOf(2, 3)
        else -> when (sceneIndex % 3) {
            0 -> listOf(3, 4, 2)
            1 -> listOf(2, 3, 4)
            else -> listOf(4, 3, 2)
        }
    }

    /** Origami folds along a centre line, so it only uses even splits. */
    private fun layoutsFor(theme: ShowTheme): List<MosaicLayout> =
        if (theme == ShowTheme.Origami) MosaicLayouts.origami else MosaicLayouts.all

    private fun bestGroup(run: List<MediaItem>, theme: ShowTheme, sceneIndex: Int, screenAspect: Float): Scene {
        for (n in countsFor(theme, sceneIndex)) {
            if (n > run.size) continue
            val group = run.subList(0, n)
            val fit = MosaicLayouts.bestFit(group, screenAspect, layoutsFor(theme)) ?: continue
            if (fit.score >= MIN_FIT) return Scene.Mosaic(fit.layout, fit.items)
        }
        return Scene.Single(run.first())
    }

    const val DEFAULT_SCREEN_ASPECT = 9f / 19.5f
}

internal fun MediaItem.aspect(): Float {
    val w = displayWidth
    val h = displayHeight
    return if (w > 0 && h > 0) w.toFloat() / h else 1f
}

internal fun fitScore(itemAspect: Float, cellAspect: Float): Float =
    min(itemAspect, cellAspect) / max(itemAspect, cellAspect)

object MosaicLayouts {
    private const val THIRD = 1f / 3f
    private fun r(l: Float, t: Float, rr: Float, b: Float) = Rect01(l, t, rr, b)

    val TwoColumns = MosaicLayout("2c", listOf(r(0f, 0f, .5f, 1f), r(.5f, 0f, 1f, 1f)))
    val TwoRows = MosaicLayout("2r", listOf(r(0f, 0f, 1f, .5f), r(0f, .5f, 1f, 1f)))
    val TwoRowsTopLarge = MosaicLayout("2rt", listOf(r(0f, 0f, 1f, .6f), r(0f, .6f, 1f, 1f)))
    val TwoColumnsLeftLarge = MosaicLayout("2cl", listOf(r(0f, 0f, .6f, 1f), r(.6f, 0f, 1f, 1f)))
    val ThreeLeftLarge = MosaicLayout("3l", listOf(r(0f, 0f, .5f, 1f), r(.5f, 0f, 1f, .5f), r(.5f, .5f, 1f, 1f)))
    val ThreeTopLarge = MosaicLayout("3t", listOf(r(0f, 0f, 1f, .5f), r(0f, .5f, .5f, 1f), r(.5f, .5f, 1f, 1f)))
    val ThreeRows = MosaicLayout("3r", listOf(r(0f, 0f, 1f, THIRD), r(0f, THIRD, 1f, 2 * THIRD), r(0f, 2 * THIRD, 1f, 1f)))
    val ThreeColumns = MosaicLayout("3c", listOf(r(0f, 0f, THIRD, 1f), r(THIRD, 0f, 2 * THIRD, 1f), r(2 * THIRD, 0f, 1f, 1f)))
    val Grid = MosaicLayout(
        "4g",
        listOf(r(0f, 0f, .5f, .5f), r(.5f, 0f, 1f, .5f), r(0f, .5f, .5f, 1f), r(.5f, .5f, 1f, 1f)),
    )
    val FourTopLarge = MosaicLayout(
        "4t",
        listOf(r(0f, 0f, 1f, .55f), r(0f, .55f, THIRD, 1f), r(THIRD, .55f, 2 * THIRD, 1f), r(2 * THIRD, .55f, 1f, 1f)),
    )
    val FourLeftLarge = MosaicLayout(
        "4l",
        listOf(r(0f, 0f, .6f, 1f), r(.6f, 0f, 1f, THIRD), r(.6f, THIRD, 1f, 2 * THIRD), r(.6f, 2 * THIRD, 1f, 1f)),
    )
    val FourRows = MosaicLayout(
        "4r",
        listOf(r(0f, 0f, 1f, .25f), r(0f, .25f, 1f, .5f), r(0f, .5f, 1f, .75f), r(0f, .75f, 1f, 1f)),
    )

    val all: List<MosaicLayout> = listOf(
        TwoColumns, TwoRows, TwoRowsTopLarge, TwoColumnsLeftLarge,
        ThreeLeftLarge, ThreeTopLarge, ThreeRows, ThreeColumns,
        Grid, FourTopLarge, FourLeftLarge, FourRows,
    )

    val origami: List<MosaicLayout> = listOf(TwoColumns, TwoRows, ThreeLeftLarge, ThreeTopLarge)

    data class Fit(val layout: MosaicLayout, val items: List<MediaItem>, val score: Float)

    fun bestFit(items: List<MediaItem>, screenAspect: Float, layouts: List<MosaicLayout> = all): Fit? {
        var best: Fit? = null
        for (layout in layouts) {
            if (layout.size != items.size) continue
            for (perm in permutations(items.indices.toList())) {
                val score = layout.cells.indices.sumOf { c ->
                    val cell = layout.cells[c]
                    fitScore(items[perm[c]].aspect(), cell.width / cell.height * screenAspect).toDouble()
                }.toFloat() / items.size
                if (best == null || score > best.score + 1e-4f) best = Fit(layout, perm.map { items[it] }, score)
            }
        }
        return best
    }

    private fun permutations(list: List<Int>): List<List<Int>> =
        if (list.size <= 1) {
            listOf(list)
        } else {
            list.flatMap { head -> permutations(list - head).map { listOf(head) + it } }
        }
}
