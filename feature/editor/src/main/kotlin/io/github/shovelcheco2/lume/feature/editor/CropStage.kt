package io.github.shovelcheco2.lume.feature.editor

import androidx.annotation.StringRes
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.edit.CropState
import io.github.shovelcheco2.lume.feature.editor.CropMath.withRect
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.roundToInt

internal class CropDialDrag(@StringRes val label: Int?)

@Composable
internal fun CropStage(
    session: EditSession,
    aspect: Float,
    cropMode: Boolean,
    dialDrag: CropDialDrag?,
    topPx: Int,
    bottomPx: Int,
    markupLayer: @Composable (frame: Rect) -> Unit = { frame -> MarkupLayer(session.recipe.markup, frame) },
    content: @Composable (Modifier) -> Unit,
) {
    val density = LocalDensity.current
    val colors = LumeTheme.colors
    var size by remember { mutableStateOf(IntSize.Zero) }
    val crop = session.recipe.crop
    val a = CropMath.canvasAspect(aspect, crop)
    val inset = if (cropMode) with(density) { CropInset.toPx() } else 0f
    val fitted = CropMath.fit(crop, a, size.width.toFloat(), size.height.toFloat(), inset, topPx.toFloat(), bottomPx.toFloat())
    var view by remember { mutableStateOf<CropView?>(null) }
    var holding by remember { mutableStateOf(false) }
    var gesture by remember { mutableStateOf(false) }
    var settleLater by remember { mutableStateOf(false) }

    LaunchedEffect(fitted, holding, size) {
        if (holding || size == IntSize.Zero) return@LaunchedEffect
        val start = view
        if (start == null || start.quarterTurns != fitted.quarterTurns) {
            view = fitted
            return@LaunchedEffect
        }
        if (start == fitted) return@LaunchedEffect
        if (settleLater) {
            delay(SettleDelayMs)
            settleLater = false
        }
        animate(0f, 1f, animationSpec = LumeMotion.smooth()) { t, _ -> view = start.lerp(fitted, t) }
    }
    val shown = view?.takeIf { it.quarterTurns == crop.quarterTurns } ?: fitted

    // The photo keeps one layout size for the whole session, twice what fits the screen: the image loader decodes once
    // for the first size it sees, and zoomed-in crops stay sharp.
    val fitScale = minOf(size.width / aspect, size.height.toFloat())
    val sourceWi = (fitScale * aspect * Detail).roundToInt().coerceAtLeast(1)
    val sourceHi = (fitScale * Detail).roundToInt().coerceAtLeast(1)

    val currentCrop by rememberUpdatedState(crop)
    val currentA by rememberUpdatedState(a)
    val currentShown by rememberUpdatedState(shown)
    val currentFit by rememberUpdatedState({ c: CropState ->
        CropMath.fit(c, CropMath.canvasAspect(aspect, c), size.width.toFloat(), size.height.toFloat(), inset, topPx.toFloat(), bottomPx.toFloat())
    })
    val screenAspect = LocalConfiguration.current.let { it.screenWidthDp.toFloat() / it.screenHeightDp.coerceAtLeast(1) }
    val currentScreenAspect by rememberUpdatedState(screenAspect)

    val dim by animateFloatAsState(
        if (gesture || dialDrag != null) DimInteracting else DimIdle,
        LumeMotion.smooth(),
        label = "cropDim",
    )
    val stageColor = colors.secondaryBackground
    val frameColor = colors.label

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { size = it }
            .then(
                if (!cropMode) {
                    Modifier
                } else {
                    Modifier.pointerInput(Unit) {
                        val reach = HandleReach.toPx()
                        val minFrame = MinFrame.toPx()
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val v = currentShown
                            val startCrop = currentCrop
                            val ca = currentA
                            val handle = CropMath.handleAt(v.frame(startCrop), down.position, reach)
                            val start = CropMath.rectOf(startCrop, ca)
                            val perUnit = v.sy
                            if (handle != null) {
                                view = v
                                holding = true
                                val ratio = CropMath.ratio(startCrop, ca, currentScreenAspect)
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) break
                                    if (change.positionChanged()) {
                                        gesture = true
                                        val d = change.position - down.position
                                        val rect = CropMath.resize(start, handle, d.x / perUnit, d.y / perUnit, ca, ratio, minFrame / perUnit)
                                        session.preview(session.recipe.copy(crop = session.recipe.crop.withRect(rect, ca)))
                                        change.consume()
                                    }
                                }
                                session.commit()
                                settleLater = true
                                holding = false
                            } else {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.changes.none { it.pressed }) break
                                    val pan = event.calculatePan()
                                    val zoom = event.calculateZoom()
                                    if (pan == Offset.Zero && zoom == 1f) continue
                                    gesture = true
                                    val now = view ?: currentShown
                                    val c = session.recipe.crop
                                    var rect = CropMath.rectOf(c, ca)
                                    rect = CropMath.pan(rect, -pan.x / now.sy, -pan.y / now.sy, ca)
                                    if (zoom != 1f) {
                                        val centroid = event.calculateCentroid()
                                        val focus = Offset((centroid.x - now.ox) / now.sy, (centroid.y - now.oy) / now.sy)
                                        rect = CropMath.zoom(rect, focus, zoom, ca, MinZoomedFrame * minOf(ca, 1f))
                                    }
                                    val next = c.withRect(rect, ca)
                                    view = currentFit(next)
                                    session.preview(session.recipe.copy(crop = next))
                                    event.changes.forEach { it.consume() }
                                }
                                session.commit()
                            }
                            gesture = false
                        }
                    }
                },
            ),
    ) {
        Box(
            Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(Constraints.fixed(sourceWi, sourceHi))
                    layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
                }
                .drawWithContent {
                    val m = CropMath.previewTransform(sourceWi.toFloat(), sourceHi.toFloat(), crop, shown)
                    val matrix = android.graphics.Matrix().apply { setValues(m.values()) }
                    val draw = {
                        drawContext.canvas.nativeCanvas.let { canvas ->
                            val saved = canvas.save()
                            canvas.concat(matrix)
                            drawContent()
                            canvas.restoreToCount(saved)
                        }
                    }
                    if (cropMode) {
                        draw()
                    } else {
                        val f = shown.frame(crop)
                        clipRect(f.left, f.top, f.right, f.bottom) { draw() }
                    }
                },
        ) { if (size != IntSize.Zero) content(Modifier.fillMaxSize()) }
        if (!cropMode && size != IntSize.Zero) markupLayer(shown.frame(crop))
        if (cropMode && size != IntSize.Zero) {
            val frame = shown.frame(crop)
            Box(
                Modifier.fillMaxSize().drawBehind {
                    dimOutside(frame, stageColor.copy(alpha = dim))
                    val lines = when {
                        dialDrag != null -> 9
                        gesture -> 3
                        else -> 0
                    }
                    if (lines > 0) grid(frame, lines, frameColor.copy(alpha = 0.55f))
                    cropFrame(frame, frameColor)
                },
            )
            // The side handles sit where the system back swipe starts; claim those spots for the frame.
            for (x in listOf(frame.left, frame.right)) for (y in listOf(frame.top, frame.center.y, frame.bottom)) {
                Box(
                    Modifier
                        .layout { measurable, _ ->
                            val side = (HandleReach * 2).roundToPx()
                            val p = measurable.measure(Constraints.fixed(side, side))
                            layout(0, 0) { p.place((x - side / 2f).roundToInt(), (y - side / 2f).roundToInt()) }
                        }
                        .systemGestureExclusion(),
                )
            }
            val label = dialDrag?.label
            if (label != null) {
                DialLabel(
                    stringResource(label),
                    Modifier
                        .align(Alignment.TopStart)
                        .layout { measurable, constraints ->
                            val p = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                            layout(p.width, p.height) {
                                val x = (frame.center.x - p.width / 2f).roundToInt()
                                val y = (frame.bottom - LabelLift.toPx() - p.height).roundToInt()
                                p.place(IntOffset(x, y))
                            }
                        },
                )
            }
        }
    }
}

@Composable
private fun DialLabel(text: String, modifier: Modifier) {
    val colors = LumeTheme.colors
    BasicText(
        text,
        style = LumeTheme.typography.body.copy(
            color = colors.label.copy(alpha = 0.8f),
            letterSpacing = LumeTheme.typography.caption2.letterSpacing,
        ),
        maxLines = 1,
        modifier = modifier
            .background(colors.gray.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

private fun DrawScope.dimOutside(frame: Rect, color: Color) {
    val path = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(Offset.Zero, size))
        addRect(frame)
    }
    drawPath(path, color)
}

private fun DrawScope.grid(frame: Rect, cells: Int, color: Color) {
    val stroke = max(1f, 0.5.dp.toPx())
    for (i in 1 until cells) {
        val x = frame.left + frame.width * i / cells
        val y = frame.top + frame.height * i / cells
        drawLine(color, Offset(x, frame.top), Offset(x, frame.bottom), stroke)
        drawLine(color, Offset(frame.left, y), Offset(frame.right, y), stroke)
    }
}

private fun DrawScope.cropFrame(frame: Rect, color: Color) {
    val thin = 1.dp.toPx()
    val thick = 3.dp.toPx()
    val arm = 20.dp.toPx()
    val mid = 24.dp.toPx()
    drawRect(color, frame.topLeft, Size(frame.width, frame.height), style = Stroke(thin))
    val o = thick / 2
    val l = frame.left - o
    val t = frame.top - o
    val r = frame.right + o
    val b = frame.bottom + o
    val cx = frame.center.x
    val cy = frame.center.y
    val corners = Path().apply {
        moveTo(l, t + arm); lineTo(l, t); lineTo(l + arm, t)
        moveTo(r - arm, t); lineTo(r, t); lineTo(r, t + arm)
        moveTo(r, b - arm); lineTo(r, b); lineTo(r - arm, b)
        moveTo(l + arm, b); lineTo(l, b); lineTo(l, b - arm)
        moveTo(cx - mid / 2, t); lineTo(cx + mid / 2, t)
        moveTo(cx - mid / 2, b); lineTo(cx + mid / 2, b)
        moveTo(l, cy - mid / 2); lineTo(l, cy + mid / 2)
        moveTo(r, cy - mid / 2); lineTo(r, cy + mid / 2)
    }
    drawPath(corners, color, style = Stroke(thick))
}

private val CropInset = 10.dp
private val HandleReach = 28.dp
private val MinFrame = 56.dp
private val LabelLift = 8.dp
private const val MinZoomedFrame = 0.08f
private const val Detail = 2f
private const val SettleDelayMs = 450L
private const val DimIdle = 0.86f
private const val DimInteracting = 0.55f
