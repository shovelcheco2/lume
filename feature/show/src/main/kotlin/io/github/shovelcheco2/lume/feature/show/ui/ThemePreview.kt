package io.github.shovelcheco2.lume.feature.show.ui

import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import io.github.shovelcheco2.lume.core.designsystem.LumeColors
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.feature.show.engine.MosaicLayouts
import io.github.shovelcheco2.lume.feature.show.engine.Scene
import io.github.shovelcheco2.lume.feature.show.engine.ShowTheme
import io.github.shovelcheco2.lume.feature.show.engine.ShowTransition

@Composable
internal fun ThemePreview(theme: ShowTheme, modifier: Modifier = Modifier, animate: Boolean = true) {
    val colors = LumeTheme.colors
    val scenes = remember(theme) { previewScenes(theme) }
    var index by remember(theme) { mutableIntStateOf(1) }
    val time = remember(theme) { Animatable(if (animate) 0f else stillFrame(theme)) }
    if (animate) {
        LaunchedEffect(theme) {
            while (true) {
                time.snapTo(0f)
                time.animateTo(1f, tween(PREVIEW_CYCLE_MS, easing = LinearEasing))
                index = (index + 1) % scenes.size
            }
        }
    }
    val clock = remember(time) {
        StageClock(
            entry = { (time.value / 0.45f).coerceAtMost(1f) },
            progress = { time.value },
        )
    }
    val still: ShowStillRenderer = remember(colors) {
        { item, _, m -> Box(m.background(previewBrush(colors, item.id))) }
    }
    CompositionLocalProvider(LocalShowStill provides still) {
        ShowStage(
            current = scenes[index],
            previous = scenes[(index + scenes.size - 1) % scenes.size],
            theme = theme,
            motion = stageMotion(theme, ShowTransition.Theme),
            clock = clock,
            videoPlayer = null,
            modifier = modifier,
        )
    }
}

private const val PREVIEW_CYCLE_MS = 2400

private fun stillFrame(theme: ShowTheme): Float = when (theme) {
    ShowTheme.Classic -> 0.9f
    ShowTheme.KenBurns -> 1f
    ShowTheme.Dissolve -> 0.2f
    ShowTheme.Push -> 0.2f
    ShowTheme.Reflections -> 0.8f
    ShowTheme.Origami -> 0.33f
    ShowTheme.Magazine -> 0.3f
}

private fun previewScenes(theme: ShowTheme): List<Scene> = when (theme) {
    ShowTheme.Origami -> listOf(
        Scene.Mosaic(MosaicLayouts.TwoRows, listOf(previewItem(1, 4, 3), previewItem(2, 4, 3))),
        Scene.Mosaic(MosaicLayouts.ThreeTopLarge, listOf(previewItem(3, 4, 3), previewItem(4, 3, 4), previewItem(5, 3, 4))),
    )
    ShowTheme.Magazine -> listOf(
        Scene.Mosaic(MosaicLayouts.ThreeLeftLarge, listOf(previewItem(6, 3, 4), previewItem(7, 1, 1), previewItem(8, 1, 1))),
        Scene.Mosaic(MosaicLayouts.FourTopLarge, listOf(previewItem(9, 4, 3), previewItem(10, 1, 2), previewItem(11, 1, 2), previewItem(12, 1, 2))),
    )
    ShowTheme.Reflections -> listOf(Scene.Single(previewItem(13, 4, 3)), Scene.Single(previewItem(14, 1, 1)))
    else -> (20L + theme.ordinal * 2).let { listOf(Scene.Single(previewItem(it, 3, 4)), Scene.Single(previewItem(it + 1, 3, 4))) }
}

internal fun previewBrush(colors: LumeColors, seed: Long): Brush {
    val palette = listOf(
        listOf(colors.teal, colors.indigo),
        listOf(colors.orange, colors.pink),
        listOf(colors.green, colors.teal),
        listOf(colors.yellow, colors.orange),
        listOf(colors.purple, colors.tint),
        listOf(colors.pink, colors.purple),
        listOf(colors.tint, colors.green),
    )
    return Brush.linearGradient(palette[(seed % palette.size).toInt()])
}

internal fun previewItem(id: Long, width: Int, height: Int, video: Boolean = false): MediaItem = MediaItem(
    id = id,
    volume = "preview",
    uri = Uri.EMPTY,
    displayName = "",
    mimeType = if (video) "video/mp4" else "image/jpeg",
    type = if (video) MediaType.VIDEO else MediaType.IMAGE,
    dateTaken = 0L,
    localDay = 0,
    dateModified = 0L,
    width = width * 1000,
    height = height * 1000,
    orientation = 0,
    durationMs = 0L,
    sizeBytes = 0L,
    bucketId = 0L,
    bucketName = null,
    relativePath = null,
    isFavorite = false,
    isTrashed = false,
    isHidden = false,
    motionPhoto = null,
    livePhotoVideo = null,
)
