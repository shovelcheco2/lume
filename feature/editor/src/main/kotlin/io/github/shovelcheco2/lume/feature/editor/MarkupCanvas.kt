package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.unit.dp
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.edit.Markup
import io.github.shovelcheco2.lume.core.media.edit.MarkupItem
import io.github.shovelcheco2.lume.core.media.edit.MarkupPath
import io.github.shovelcheco2.lume.core.media.edit.MarkupRenderer
import io.github.shovelcheco2.lume.core.media.edit.MarkupStroke
import io.github.shovelcheco2.lume.core.media.edit.MarkupText
import kotlin.math.max

@Composable
internal fun MarkupLayer(markup: Markup, frame: Rect) {
    if (markup.isEmpty) return
    Box(Modifier.fillMaxSize().drawBehind { drawMarkup(markup, frame) })
}

internal fun DrawScope.drawMarkup(markup: Markup, frame: Rect, skip: Int = -1, live: MarkupStroke? = null) {
    drawIntoCanvas { c ->
        val canvas = c.nativeCanvas
        val saved = canvas.save()
        canvas.translate(frame.left, frame.top)
        MarkupRenderer.draw(canvas, markup, frame.width, frame.height, skip)
        if (live != null) {
            canvas.clipRect(0f, 0f, frame.width, frame.height)
            MarkupRenderer.stroke(canvas, live, frame.width, frame.height)
        }
        canvas.restoreToCount(saved)
    }
}

@Composable
internal fun MarkupCanvas(session: EditSession, state: MarkupUiState, frame: Rect, onEditText: (Int) -> Unit, onEndEdit: () -> Unit, onTouch: () -> Unit) {
    state.frame = frame
    val handleColor = LumeTheme.colors.tint
    var live by remember { mutableStateOf<MarkupStroke?>(null) }
    val currentFrame by rememberUpdatedState(frame)
    val currentEdit by rememberUpdatedState(onEditText)
    val currentEndEdit by rememberUpdatedState(onEndEdit)
    val currentTouch by rememberUpdatedState(onTouch)
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(session) {
                val slop = 10.dp.toPx()
                val reach = 26.dp.toPx()
                val eraserReach = 8.dp.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    currentTouch()
                    val f = currentFrame
                    val w = f.width
                    val h = f.height
                    if (w <= 0f || h <= 0f) return@awaitEachGesture
                    fun local(o: Offset) = o - f.topLeft
                    if (state.editing != null) {
                        currentEndEdit()
                        do {
                            val e = awaitPointerEvent()
                        } while (e.changes.any { it.pressed })
                        return@awaitEachGesture
                    }
                    val markup = session.recipe.markup
                    val selected = state.selected?.takeIf { it in markup.items.indices }
                    val handle = selected?.let { MarkupEditMath.handleAt(markup.items[it], local(down.position), w, h, reach) }
                    if (selected != null && handle != null) {
                        val start = markup.items[selected]
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            if (c.positionChanged()) {
                                val next = MarkupEditMath.dragHandle(start, handle, local(c.position), w, h)
                                session.preview(session.recipe.copy(markup = session.recipe.markup.replace(selected, next)))
                                c.consume()
                            }
                        }
                        session.commit()
                        return@awaitEachGesture
                    }
                    val hit = MarkupEditMath.objectAt(markup, local(down.position), w, h, slop)
                    if (hit != null) {
                        val wasSelected = hit == selected
                        state.selected = hit
                        var moved = false
                        var travel = Offset.Zero
                        while (true) {
                            val e = awaitPointerEvent()
                            if (e.changes.none { it.pressed }) break
                            val pan = e.calculatePan()
                            val zoom = e.calculateZoom()
                            travel += pan
                            if (!moved && travel.getDistance() < slop && zoom == 1f) continue
                            moved = true
                            val m = session.recipe.markup
                            var item = m.items[hit].moved(pan.x / w, pan.y / h)
                            if (zoom != 1f) item = MarkupEditMath.scaled(item, zoom)
                            session.preview(session.recipe.copy(markup = m.replace(hit, item)))
                            e.changes.forEach { it.consume() }
                        }
                        session.commit()
                        if (!moved && wasSelected && markup.items[hit] is MarkupText) currentEdit(hit)
                        return@awaitEachGesture
                    }
                    val hadSelection = selected != null
                    state.selected = null
                    val brush = state.brush
                    if (brush == MarkupBrush.ERASER) {
                        fun erase(p: Offset) {
                            val m = session.recipe.markup
                            val keep = m.items.filterNot { it is MarkupStroke && MarkupPath.touches(it, p.x, p.y, eraserReach, w, h) }
                            if (keep.size != m.items.size) session.preview(session.recipe.copy(markup = Markup(keep)))
                        }
                        erase(local(down.position))
                        while (true) {
                            val e = awaitPointerEvent()
                            val c = e.changes.firstOrNull { it.id == down.id } ?: break
                            if (!c.pressed) break
                            erase(local(c.position))
                            c.consume()
                        }
                        session.commit()
                        return@awaitEachGesture
                    }
                    val tool = brush.tool ?: return@awaitEachGesture
                    val ink = state.inks.getValue(brush)
                    val width = brush.widths[ink.widthIndex]
                    val points = ArrayList<Float>()
                    fun add(o: Offset) {
                        val p = local(o)
                        points += p.x / w
                        points += p.y / h
                        live = MarkupStroke(tool, ink.color, width, points.toFloatArray())
                    }
                    add(down.position)
                    var cancelled = false
                    while (true) {
                        val e = awaitPointerEvent()
                        if (e.changes.count { it.pressed } > 1) {
                            cancelled = true
                            break
                        }
                        val c = e.changes.firstOrNull { it.id == down.id } ?: break
                        if (!c.pressed) break
                        if (c.positionChanged()) {
                            add(c.position)
                            c.consume()
                        }
                    }
                    live = null
                    val raw = points.toFloatArray()
                    val dot = MarkupPath.isDot(raw, w, h, slop / 2f)
                    if (cancelled || (dot && hadSelection)) return@awaitEachGesture
                    val simplified = if (dot) MarkupPath.simplify(raw.copyOf(2), 0f) else MarkupPath.simplify(raw, SimplifyTolerance)
                    session.apply(session.recipe.copy(markup = session.recipe.markup.plus(MarkupStroke(tool, ink.color, width, simplified))))
                }
            }
            .drawBehind {
                drawMarkup(session.recipe.markup, frame, skip = state.editing ?: -1, live = live)
                val sel = state.selected?.takeIf { it in session.recipe.markup.items.indices && it != state.editing }
                if (sel != null) selection(session.recipe.markup.items[sel], frame, handleColor)
            },
    )
}

private fun DrawScope.selection(item: MarkupItem, frame: Rect, color: Color) {
    val w = frame.width
    val h = frame.height
    val box = MarkupEditMath.bounds(item, w, h).translate(frame.topLeft)
    val line = max(1f, 1.dp.toPx())
    if (item is MarkupText) drawRect(color, box.topLeft, box.size, style = Stroke(line))
    val r = 6.dp.toPx()
    for (p in MarkupEditMath.handles(item, w, h)) {
        val c = p + frame.topLeft
        drawCircle(Color.White, r + line * 1.5f, c)
        drawCircle(color, r, c)
    }
}

private const val SimplifyTolerance = 0.0004f
