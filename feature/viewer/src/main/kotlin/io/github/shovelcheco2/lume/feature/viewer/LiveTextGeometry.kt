package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import io.github.shovelcheco2.lume.core.media.livetext.LiveText
import io.github.shovelcheco2.lume.core.media.livetext.NormPoint
import io.github.shovelcheco2.lume.core.media.livetext.Quad
import kotlin.math.hypot
import kotlin.math.min

/**
 * Text geometry is normalized to the upright image; [bounds] is where the viewer currently shows that image (the
 * zoomable's transformed content bounds), so zoom and pan reduce to one scale and one offset per axis.
 */
internal fun NormPoint.toScreen(bounds: Rect): Offset = Offset(bounds.left + x * bounds.width, bounds.top + y * bounds.height)

internal fun Offset.toNormalized(bounds: Rect): NormPoint? {
    if (bounds.width <= 0f || bounds.height <= 0f) return null
    return NormPoint((x - bounds.left) / bounds.width, (y - bounds.top) / bounds.height)
}

internal fun Quad.toScreen(bounds: Rect): List<Offset> = points.map { it.toScreen(bounds) }

/** A screen distance as pixels of the recognized image, which is what [LiveText.wordAt] measures in. */
internal fun screenSlopToImagePx(slopScreenPx: Float, bounds: Rect, text: LiveText): Float =
    if (bounds.width <= 0f) 0f else slopScreenPx * text.width / bounds.width

internal fun boundingRect(points: List<Offset>): Rect? {
    if (points.isEmpty()) return null
    return Rect(points.minOf { it.x }, points.minOf { it.y }, points.maxOf { it.x }, points.maxOf { it.y })
}

/** Moves each corner of a top left, top right, bottom right, bottom left polygon outward along the text's own axes. */
internal fun inflate(polygon: List<Offset>, by: Float): List<Offset> {
    if (polygon.size != 4 || by == 0f) return polygon
    val (tl, tr, _, bl) = polygon
    val u = unit(tr - tl)
    val v = unit(bl - tl)
    val du = u * by
    val dv = v * by
    return listOf(polygon[0] - du - dv, polygon[1] + du - dv, polygon[2] + du + dv, polygon[3] - du + dv)
}

private fun unit(o: Offset): Offset {
    val d = hypot(o.x, o.y)
    return if (d == 0f) Offset.Zero else Offset(o.x / d, o.y / d)
}

internal fun pathOf(polygon: List<Offset>): Path = Path().apply {
    polygon.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
    close()
}

/**
 * Distance from the viewport's bottom edge to the bottom of the Live Text controls. It depends only on the chrome and
 * the system bars, never on where the photo is drawn, so the controls neither sit mid-screen under a landscape photo
 * nor move when the photo is zoomed or panned.
 */
internal fun controlsBottomOffset(chromeShown: Boolean, chromeHeight: Float, navigationBar: Float, gapAboveChrome: Float, cornerMargin: Float): Float =
    if (chromeShown) chromeHeight + gapAboveChrome else navigationBar + cornerMargin

/**
 * Top left corner for a floating box of [size] next to [anchor] inside [container]: centered on the anchor, above it
 * by [gapAbove] when that leaves at least [minTop] free, else below it by [gapBelow]; always [margin] inside the container.
 */
internal fun floatingOrigin(
    anchor: Rect,
    size: Size,
    container: Size,
    gapAbove: Float,
    gapBelow: Float,
    margin: Float,
    minTop: Float,
): Offset {
    val x = (anchor.center.x - size.width / 2f).coerceIn(margin, (container.width - size.width - margin).coerceAtLeast(margin))
    val above = anchor.top - gapAbove - size.height
    val y = (if (above >= minTop) above else anchor.bottom + gapBelow)
        .coerceIn(margin, (container.height - size.height - margin).coerceAtLeast(margin))
    return Offset(x, y)
}

/** Rounded boxes around the quads, with corners that follow the text's tilt. */
internal fun DrawScope.drawRoundedQuads(
    polygons: List<List<Offset>>,
    color: Color,
    grow: Float,
    radius: Float,
    blendMode: BlendMode = DrawScope.DefaultBlendMode,
) {
    val shapes = polygons.filter { it.size == 4 }.map { polygon ->
        val height = hypot(polygon[3].x - polygon[0].x, polygon[3].y - polygon[0].y)
        // A stroke with round joins on a shrunken polygon draws the rounded corners; the radius cannot exceed what is left.
        val r = min(radius, grow + height * 0.4f)
        pathOf(inflate(polygon, grow - r)) to r
    }
    if (shapes.isEmpty()) return
    // Fill, stroke and neighbouring boxes overlap: draw them opaque in one layer and apply the alpha once.
    val opaque = color.copy(alpha = 1f)
    val bounds = shapes.map { (path, r) -> path.getBounds().inflate(r + 1f) }.reduce { a, b ->
        Rect(minOf(a.left, b.left), minOf(a.top, b.top), maxOf(a.right, b.right), maxOf(a.bottom, b.bottom))
    }
    val paint = Paint().apply { this.blendMode = blendMode; alpha = color.alpha }
    drawContext.canvas.saveLayer(bounds, paint)
    shapes.forEach { (path, r) ->
        drawPath(path, opaque, style = Fill)
        drawPath(path, opaque, style = Stroke(width = 2f * r, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
    drawContext.canvas.restore()
}

/** The caret line of a selection end in screen space, and where its round knob sits (past the line, away from the text). */
internal class HandleGeometry(val top: Offset, val bottom: Offset, val knob: Offset) {
    val middle: Offset get() = Offset((top.x + bottom.x) / 2f, (top.y + bottom.y) / 2f)
}

internal fun handleGeometry(text: LiveText, pos: io.github.shovelcheco2.lume.core.media.livetext.TextPos, bounds: Rect, isStart: Boolean, knobRadius: Float): HandleGeometry {
    val (top, bottom) = text.caret(pos).let { it.first.toScreen(bounds) to it.second.toScreen(bounds) }
    val along = unit(bottom - top)
    val knob = if (isStart) top - along * knobRadius else bottom + along * knobRadius
    return HandleGeometry(top, bottom, knob)
}
