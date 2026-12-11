package io.github.shovelcheco2.lume.feature.show.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.media3.exoplayer.ExoPlayer
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.player.PlayerSurface
import io.github.shovelcheco2.lume.core.media.memories.MemoryLook
import io.github.shovelcheco2.lume.feature.show.engine.Rect01
import io.github.shovelcheco2.lume.feature.show.engine.Scene
import io.github.shovelcheco2.lume.feature.show.engine.ShowTheme
import io.github.shovelcheco2.lume.feature.show.engine.ShowTransition
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * What the stage draws at a given moment. [entry] is how far the current scene's entry transition has run (0..1, 1 once
 * it is in place), [progress] how far the scene has run overall and [direction] 1 going forward, -1 going back. They
 * are read only while drawing, so a running show redraws layers without recomposing.
 */
@Immutable
class StageClock(val entry: () -> Float, val progress: () -> Float, val direction: () -> Int = { 1 })

enum class StageMotion { Cut, Crossfade, BlurDissolve, Push, Rise, Fold, Slide }

fun stageMotion(theme: ShowTheme, transition: ShowTransition): StageMotion = when (transition) {
    ShowTransition.None -> StageMotion.Cut
    ShowTransition.Dissolve -> StageMotion.Crossfade
    ShowTransition.Push -> StageMotion.Push
    ShowTransition.Zoom -> StageMotion.Rise
    ShowTransition.Theme -> when (theme) {
        ShowTheme.Classic, ShowTheme.KenBurns -> StageMotion.Crossfade
        ShowTheme.Dissolve -> StageMotion.BlurDissolve
        ShowTheme.Push -> StageMotion.Push
        ShowTheme.Reflections -> StageMotion.Rise
        ShowTheme.Origami -> StageMotion.Fold
        ShowTheme.Magazine -> StageMotion.Slide
    }
}

@Composable
fun ShowStage(
    current: Scene?,
    previous: Scene?,
    theme: ShowTheme,
    motion: StageMotion,
    clock: StageClock,
    videoPlayer: ExoPlayer?,
    modifier: Modifier = Modifier,
    previousVideoPlayer: ExoPlayer? = null,
    next: Scene? = null,
    look: MemoryLook? = null,
    overlay: @Composable () -> Unit = {},
) {
    BoxWithConstraints(modifier.fillMaxSize().background(Color.Black).clipToBounds()) {
        val decode = remember(constraints.maxWidth, constraints.maxHeight) {
            IntSize(constraints.maxWidth, constraints.maxHeight)
        }
        if (next != null) {
            val context = LocalContext.current
            // Decoded during the current scene, so the next one is in memory when its transition starts.
            LaunchedEffect(next.key, decode) { preloadStills(context, next.items, decode) }
        }
        val screenAspect = decode.width.toFloat() / decode.height.coerceAtLeast(1)
        CompositionLocalProvider(LocalShowDecodeSize provides decode) {
          Box(Modifier.fillMaxSize().movieLook(look)) {
            val layers = buildList {
                if (previous != null && previous.key != current?.key) add(previous to false)
                if (current != null) add(current to true)
            }
            // Keyed so the scene that just finished keeps its loaded image as it moves to the outgoing slot.
            for ((scene, isCurrent) in layers) {
                key(scene.key) {
                    SceneLayer(
                        scene = scene,
                        incoming = isCurrent,
                        theme = theme,
                        motion = motion,
                        clock = clock,
                        videoPlayer = if (isCurrent) videoPlayer else previousVideoPlayer,
                        screenAspect = screenAspect,
                    )
                }
            }
          }
        }
        overlay()
    }
}

private val Ease = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
private val EaseOut = CubicBezierEasing(0.2f, 0.8f, 0.3f, 1f)

private fun phase(t: Float, start: Float, end: Float): Float = ((t - start) / (end - start)).coerceIn(0f, 1f)

/** Outgoing layers stay opaque until the incoming one is mostly in, so the crossfade never dips toward black. */
private fun outgoingAlpha(t: Float) = 1f - phase(t, 0.55f, 1f)

@Composable
private fun SceneLayer(
    scene: Scene,
    incoming: Boolean,
    theme: ShowTheme,
    motion: StageMotion,
    clock: StageClock,
    videoPlayer: ExoPlayer?,
    screenAspect: Float,
) {
    val density = LocalDensity.current
    val blur = remember(density) { BlurSteps(density) }
    val tiled = motion == StageMotion.Fold || motion == StageMotion.Slide
    when {
        scene is Scene.Mosaic && tiled -> MosaicScene(scene.layout.cells, scene.items, motion, incoming, clock, null)
        scene is Scene.Single && tiled -> MosaicScene(FullTile, scene.items, motion, incoming, clock, videoPlayer)
        else -> {
            val layerModifier = Modifier.fillMaxSize().graphicsLayer { wholeTransform(motion, incoming, clock, blur) }
            when (scene) {
                is Scene.Mosaic -> Box(layerModifier) {
                    MosaicScene(scene.layout.cells, scene.items, StageMotion.Cut, incoming, clock, null)
                }
                is Scene.Single -> {
                    val item = scene.item
                    val kenBurns = theme == ShowTheme.KenBurns && !item.isVideo
                    val path = remember(item.id) { KenBurnsPath.of(item) }
                    when {
                        theme == ShowTheme.Reflections -> ReflectionScene(item, layerModifier, videoPlayer)
                        kenBurns -> Box(
                            layerModifier.graphicsLayer { kenBurns(path, clock.progress(), incoming, clock.entry()) },
                            contentAlignment = Alignment.Center,
                        ) {
                            SceneMedia(item, if (path.fills(item, screenAspect)) ContentScale.Crop else ContentScale.Fit, null)
                        }
                        else -> Box(layerModifier, contentAlignment = Alignment.Center) {
                            SceneMedia(item, ContentScale.Fit, videoPlayer)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SceneMedia(item: MediaItem, contentScale: ContentScale, videoPlayer: ExoPlayer?, modifier: Modifier = Modifier.fillMaxSize()) {
    val still = LocalShowStill.current
    if (item.isVideo && videoPlayer != null) {
        PlayerSurface(
            player = videoPlayer,
            modifier = modifier,
            contentScale = ContentScale.Fit,
            placeholder = { still(item, ContentScale.Fit, Modifier.fillMaxSize()) },
            aspectRatio = item.aspectOrZero(),
        )
    } else {
        still(item, if (item.isVideo) ContentScale.Fit else contentScale, modifier)
    }
}

internal fun MediaItem.aspectOrZero(): Float =
    if (displayWidth > 0 && displayHeight > 0) displayWidth.toFloat() / displayHeight else 0f

private fun GraphicsLayerScope.wholeTransform(motion: StageMotion, incoming: Boolean, clock: StageClock, blur: BlurSteps) {
    val t = clock.entry()
    when (motion) {
        StageMotion.Cut -> alpha = if (incoming || t >= 1f) 1f else 0f
        StageMotion.Push -> {
            val e = Ease.transform(t)
            val dir = clock.direction().toFloat()
            translationX = if (incoming) (1f - e) * size.width * dir else -e * size.width * dir
        }
        StageMotion.BlurDissolve -> {
            alpha = if (incoming) Ease.transform(t) else outgoingAlpha(t)
            renderEffect = blur.at(if (incoming) 1f - t else t)
            if (incoming) {
                val s = lerp(1.06f, 1f, EaseOut.transform(t))
                scaleX = s
                scaleY = s
            }
        }
        StageMotion.Rise -> {
            val e = EaseOut.transform(t)
            if (incoming) {
                alpha = phase(t, 0f, 0.7f)
                translationY = (1f - e) * size.height * 0.22f
                val s = lerp(0.9f, 1f, e) * (1f + 0.035f * clock.progress())
                scaleX = s
                scaleY = s
            } else {
                alpha = 1f - phase(t, 0f, 0.6f)
                translationY = -Ease.transform(t) * size.height * 0.18f
                scaleX = 1.035f
                scaleY = 1.035f
            }
        }
        else -> alpha = if (incoming) Ease.transform(t) else outgoingAlpha(t)
    }
}

/**
 * Slow pan and zoom for one photo. The direction is random but seeded by the item, so a photo always moves the same
 * way. Ignores faces on purpose: centred framing reads well for most photos.
 */
@Immutable
internal class KenBurnsPath(
    val fromScale: Float,
    val toScale: Float,
    val fromX: Float,
    val fromY: Float,
    val toX: Float,
    val toY: Float,
) {
    fun fills(item: MediaItem, screenAspect: Float): Boolean {
        val a = item.aspectOrZero()
        if (a <= 0f || screenAspect <= 0f) return true
        return a / screenAspect in 0.55f..1.75f
    }

    companion object {
        fun of(item: MediaItem): KenBurnsPath {
            val r = Random(item.id * 31 + item.dateModified)
            val zoomIn = r.nextFloat() < 0.65f
            val low = 1.04f + r.nextFloat() * 0.03f
            val high = 1.16f + r.nextFloat() * 0.08f
            val angle = r.nextFloat() * 2f * Math.PI.toFloat()
            val dx = kotlin.math.cos(angle)
            val dy = kotlin.math.sin(angle)
            return KenBurnsPath(
                fromScale = if (zoomIn) low else high,
                toScale = if (zoomIn) high else low,
                fromX = -dx * 0.8f,
                fromY = -dy * 0.8f,
                toX = dx * 0.8f,
                toY = dy * 0.8f,
            )
        }
    }
}

private const val KB_SPAN = 1.15f

private fun GraphicsLayerScope.kenBurns(path: KenBurnsPath, progress: Float, incoming: Boolean, entry: Float) {
    val p = if (incoming) progress / KB_SPAN else (1f + 0.15f * entry) / KB_SPAN
    val s = lerp(path.fromScale, path.toScale, p)
    // Translation stays inside the margin the zoom leaves, so no edge ever shows.
    val roomX = (s - 1f) * size.width / 2f
    val roomY = (s - 1f) * size.height / 2f
    scaleX *= s
    scaleY *= s
    translationX += lerp(path.fromX, path.toX, p) * roomX
    translationY += lerp(path.fromY, path.toY, p) * roomY
}

/** Pre-built blur effects in steps: allocating a RenderEffect per frame would churn the heap at 120 Hz. */
private class BlurSteps(density: Density) {
    private val steps: Array<RenderEffect?> = Array(STEPS + 1) { i ->
        val r = with(density) { (MAX_BLUR * i / STEPS).dp.toPx() }
        if (i == 0) null else BlurEffect(r, r, TileMode.Decal)
    }

    fun at(amount: Float): RenderEffect? = steps[(amount.coerceIn(0f, 1f) * STEPS).roundToInt()]

    companion object {
        const val STEPS = 16
        const val MAX_BLUR = 28f
    }
}

@Composable
private fun ReflectionScene(item: MediaItem, modifier: Modifier, videoPlayer: ExoPlayer?) {
    val aspect = item.aspectOrZero().takeIf { it > 0f } ?: 1f
    Box(Modifier.fillMaxSize().background(FloorBrush)) {
        Layout(
            modifier = modifier,
            content = {
                SceneMedia(item, ContentScale.Fit, videoPlayer)
                Box(
                    Modifier
                        .graphicsLayer {
                            scaleY = -1f
                            alpha = 0.42f
                            compositingStrategy = CompositingStrategy.Offscreen
                        }
                        .drawWithContent {
                            drawContent()
                            // Mirrored, so the top of this box is the floor line.
                            drawRect(
                                Brush.verticalGradient(
                                    0f to Color.Transparent,
                                    0.55f to Color.Transparent,
                                    1f to Color.Black,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                ) { LocalShowStill.current(item, ContentScale.Fit, Modifier.fillMaxSize()) }
            },
        ) { measurables, constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val maxW = w * 0.84f
            val maxH = h * 0.56f
            var pw = maxW
            var ph = pw / aspect
            if (ph > maxH) {
                ph = maxH
                pw = ph * aspect
            }
            val photo = Constraints.fixed(pw.roundToInt(), ph.roundToInt())
            val p = measurables[0].measure(photo)
            val r = measurables[1].measure(photo)
            val floor = (h * 0.64f).roundToInt()
            val x = ((w - pw) / 2f).roundToInt()
            layout(w, h) {
                p.place(x, floor - p.height)
                r.place(x, floor + 2)
            }
        }
    }
}

private val FloorBrush = Brush.verticalGradient(
    0f to Color.Black,
    0.62f to Color(0xFF0B0B0D),
    1f to Color(0xFF1A1A1E),
)

private val FullTile = listOf(Rect01(0f, 0f, 1f, 1f))

private val Gutter = 3.dp

@Composable
private fun MosaicScene(
    cells: List<Rect01>,
    items: List<MediaItem>,
    motion: StageMotion,
    incoming: Boolean,
    clock: StageClock,
    videoPlayer: ExoPlayer?,
) {
    val single = cells.size == 1
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            for (i in cells.indices) {
                val item = items[i]
                val order = remember(cells) { tileOrder(cells, i) }
                Box(
                    Modifier.graphicsLayer {
                        clip = true
                        val t = clock.entry()
                        when (motion) {
                            StageMotion.Fold -> origami(i, order, cells.size, incoming, t)
                            StageMotion.Slide -> magazine(cells[i], order, cells.size, incoming, t, clock.direction())
                            else -> Unit
                        }
                    },
                ) {
                    SceneMedia(item, if (single) ContentScale.Fit else ContentScale.Crop, if (item.isVideo) videoPlayer else null)
                    if (motion == StageMotion.Fold && !single) FoldShade(clock, order, cells.size, incoming)
                }
            }
        },
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val g = if (single) 0f else Gutter.toPx() / 2f
        val placeables = measurables.mapIndexed { i, m ->
            val c = cells[i]
            val l = if (c.left <= 0f) 0f else c.left * w + g
            val t = if (c.top <= 0f) 0f else c.top * h + g
            val r = if (c.right >= 1f) w.toFloat() else c.right * w - g
            val b = if (c.bottom >= 1f) h.toFloat() else c.bottom * h - g
            Triple(m.measure(Constraints.fixed((r - l).roundToInt().coerceAtLeast(1), (b - t).roundToInt().coerceAtLeast(1))), l, t)
        }
        layout(w, h) { placeables.forEach { (p, x, y) -> p.place(x.roundToInt(), y.roundToInt()) } }
    }
}

private fun tileOrder(cells: List<Rect01>, i: Int): Int {
    val c = cells[i]
    return cells.count { o -> o.top < c.top - 0.01f || (abs(o.top - c.top) <= 0.01f && o.left < c.left - 0.01f) }
}

private fun stagger(t: Float, order: Int, count: Int, window: Float): Float {
    if (count <= 1) return phase(t, 0f, 1f)
    val start = (1f - window) * order / (count - 1)
    return phase(t, start, start + window)
}

private fun GraphicsLayerScope.origami(index: Int, order: Int, count: Int, incoming: Boolean, t: Float) {
    cameraDistance = 14f * density
    val horizontal = index % 2 == 0
    if (incoming) {
        // Unfolds over the second half, after the old page has folded away.
        val local = Ease.transform(stagger(phase(t, 0.35f, 1f), order, count, 0.7f))
        val angle = 90f * (1f - local)
        if (horizontal) {
            transformOrigin = TransformOrigin(0f, 0.5f)
            rotationY = angle
        } else {
            transformOrigin = TransformOrigin(0.5f, 0f)
            rotationX = -angle
        }
        alpha = if (angle >= 89.5f) 0f else 1f
    } else {
        val local = Ease.transform(stagger(phase(t, 0f, 0.6f), order, count, 0.7f))
        val angle = 90f * local
        if (horizontal) {
            transformOrigin = TransformOrigin(1f, 0.5f)
            rotationY = angle
        } else {
            transformOrigin = TransformOrigin(0.5f, 1f)
            rotationX = -angle
        }
        alpha = if (angle >= 89.5f) 0f else 1f
    }
}

@Composable
private fun FoldShade(clock: StageClock, order: Int, count: Int, incoming: Boolean) {
    Box(
        Modifier.fillMaxSize().drawWithContent {
            val t = clock.entry()
            val fold = if (incoming) {
                1f - Ease.transform(stagger(phase(t, 0.35f, 1f), order, count, 0.7f))
            } else {
                Ease.transform(stagger(phase(t, 0f, 0.6f), order, count, 0.7f))
            }
            if (fold > 0.001f) drawRect(Color.Black, alpha = 0.55f * fold)
        },
    )
}

private fun GraphicsLayerScope.magazine(cell: Rect01, order: Int, count: Int, incoming: Boolean, t: Float, direction: Int) {
    // Tiles only know their own size; the stage width follows from the share of it the tile covers.
    val stageW = size.width / cell.width.coerceAtLeast(0.01f)
    val forward = direction > 0
    if (incoming) {
        val local = EaseOut.transform(stagger(phase(t, 0.15f, 1f), order, count, 0.55f))
        val travel = if (forward) (1f - cell.left) * stageW + 24f else -(cell.right * stageW + 24f)
        translationX = (1f - local) * travel
    } else {
        val local = Ease.transform(phase(t, 0f, 0.7f))
        val travel = if (forward) -(cell.right * stageW) else (1f - cell.left) * stageW
        translationX = local * travel
        alpha = 1f - 0.4f * local
    }
}
