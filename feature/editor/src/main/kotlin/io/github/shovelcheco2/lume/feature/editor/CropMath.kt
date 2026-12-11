package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import io.github.shovelcheco2.lume.core.media.edit.AspectRatio
import io.github.shovelcheco2.lume.core.media.edit.CropState
import io.github.shovelcheco2.lume.core.media.edit.EditGeometry
import io.github.shovelcheco2.lume.core.media.edit.Projective
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal enum class CropHandle(val dx: Int, val dy: Int) {
    TOP_LEFT(-1, -1), TOP(0, -1), TOP_RIGHT(1, -1), RIGHT(1, 0),
    BOTTOM_RIGHT(1, 1), BOTTOM(0, 1), BOTTOM_LEFT(-1, 1), LEFT(-1, 0),
}

/**
 * Where the canvas lands on screen: canvas fractions (0…1 on each axis) map to [ox] + u·[sx], [oy] + v·[sy].
 * [quarterTurns] tells maps of differently turned canvases apart, which must not be blended.
 */
internal data class CropView(val ox: Float, val oy: Float, val sx: Float, val sy: Float, val quarterTurns: Int) {
    fun frame(crop: CropState): Rect = Rect(ox + crop.left * sx, oy + crop.top * sy, ox + crop.right * sx, oy + crop.bottom * sy)

    fun lerp(to: CropView, t: Float): CropView =
        CropView(ox + (to.ox - ox) * t, oy + (to.oy - oy) * t, sx + (to.sx - sx) * t, sy + (to.sy - sy) * t, to.quarterTurns)
}

/**
 * The crop tool's arithmetic, kept pure so it can be tested. Rectangles are in canvas units: the canvas spans
 * 0…[canvasAspect] across and 0…1 down, so widths over heights are true proportions.
 */
internal object CropMath {
    fun canvasAspect(photoAspect: Float, crop: CropState): Float =
        if (Math.floorMod(crop.quarterTurns, 2) == 1) 1f / photoAspect else photoAspect

    fun rectOf(crop: CropState, a: Float) = Rect(crop.left * a, crop.top, crop.right * a, crop.bottom)

    fun CropState.withRect(r: Rect, a: Float): CropState =
        copy(left = r.left / a, top = r.top, right = r.right / a, bottom = r.bottom)

    fun ratio(crop: CropState, canvasAspect: Float, screenAspect: Float): Float? {
        val (long, short) = when (crop.aspect) {
            AspectRatio.FREEFORM -> return null
            AspectRatio.SQUARE -> return 1f
            AspectRatio.ORIGINAL -> max(canvasAspect, 1f / canvasAspect) to 1f
            AspectRatio.WALLPAPER -> max(screenAspect, 1f / screenAspect) to 1f
            else -> crop.aspect.long.toFloat() to crop.aspect.short.toFloat()
        }
        return if (crop.aspectLandscape) long / short else short / long
    }

    fun startsLandscape(aspect: AspectRatio, crop: CropState, canvasAspect: Float): Boolean = when (aspect) {
        AspectRatio.ORIGINAL -> canvasAspect >= 1f
        AspectRatio.WALLPAPER -> false
        else -> (crop.right - crop.left) * canvasAspect >= crop.bottom - crop.top
    }

    fun withRatio(rect: Rect, ratio: Float, a: Float): Rect {
        val w = min(a, ratio)
        val h = w / ratio
        return place(rect.center, w, h, a)
    }

    fun resize(start: Rect, handle: CropHandle, dx: Float, dy: Float, a: Float, ratio: Float?, minSize: Float): Rect {
        if (ratio == null) {
            var l = start.left
            var t = start.top
            var r = start.right
            var b = start.bottom
            if (handle.dx < 0) l = (l + dx).coerceIn(0f, r - minSize)
            if (handle.dx > 0) r = (r + dx).coerceIn(l + minSize, a)
            if (handle.dy < 0) t = (t + dy).coerceIn(0f, b - minSize)
            if (handle.dy > 0) b = (b + dy).coerceIn(t + minSize, 1f)
            return Rect(l, t, r, b)
        }
        val minW = max(minSize, minSize * ratio)
        if (handle.dx != 0 && handle.dy != 0) {
            val ax = if (handle.dx < 0) start.right else start.left
            val ay = if (handle.dy < 0) start.bottom else start.top
            var w = start.width + dx * handle.dx
            val h = start.height + dy * handle.dy
            if (h * ratio > w) w = h * ratio
            val maxW = min(if (handle.dx < 0) ax else a - ax, (if (handle.dy < 0) ay else 1f - ay) * ratio)
            w = w.coerceAtLeast(minW).coerceAtMost(maxW)
            val hh = w / ratio
            val l = if (handle.dx < 0) ax - w else ax
            val t = if (handle.dy < 0) ay - hh else ay
            return Rect(l, t, l + w, t + hh)
        }
        if (handle.dx != 0) {
            val ax = if (handle.dx < 0) start.right else start.left
            val maxW = min(if (handle.dx < 0) ax else a - ax, ratio)
            val w = (start.width + dx * handle.dx).coerceAtLeast(minW).coerceAtMost(maxW)
            val h = w / ratio
            val t = (start.center.y - h / 2).coerceIn(0f, 1f - h)
            val l = if (handle.dx < 0) ax - w else ax
            return Rect(l, t, l + w, t + h)
        }
        val ay = if (handle.dy < 0) start.bottom else start.top
        val maxH = min(if (handle.dy < 0) ay else 1f - ay, a / ratio)
        val h = (start.height + dy * handle.dy).coerceAtLeast(minW / ratio).coerceAtMost(maxH)
        val w = h * ratio
        val l = (start.center.x - w / 2).coerceIn(0f, a - w)
        val t = if (handle.dy < 0) ay - h else ay
        return Rect(l, t, l + w, t + h)
    }

    fun pan(rect: Rect, dx: Float, dy: Float, a: Float): Rect = place(rect.center + Offset(dx, dy), rect.width, rect.height, a)

    fun zoom(rect: Rect, focus: Offset, factor: Float, a: Float, minSize: Float): Rect {
        var w = rect.width / factor
        var h = rect.height / factor
        val fit = min(1f, min(a / w, 1f / h))
        val small = max(1f, max(minSize / w, minSize / h))
        val s = if (fit < 1f) fit else small
        val center = focus + (rect.center - focus) / factor
        w *= s
        h *= s
        return place(center, w, h, a)
    }

    private fun place(center: Offset, w: Float, h: Float, a: Float): Rect {
        val l = (center.x - w / 2).coerceIn(0f, max(0f, a - w))
        val t = (center.y - h / 2).coerceIn(0f, max(0f, 1f - h))
        return Rect(l, t, l + w, t + h)
    }

    fun fit(crop: CropState, a: Float, screenWidth: Float, screenHeight: Float, inset: Float, top: Float, bottom: Float): CropView {
        val cw = (crop.right - crop.left).coerceAtLeast(1e-4f) * a
        val ch = (crop.bottom - crop.top).coerceAtLeast(1e-4f)
        val areaW = (screenWidth - 2 * inset).coerceAtLeast(1f)
        val areaH = (screenHeight - top - bottom).coerceAtLeast(1f)
        val k = min(areaW / cw, areaH / ch)
        val fh = ch * k
        val lo = top + fh / 2
        val hi = screenHeight - bottom - fh / 2
        val cy = if (lo <= hi) (screenHeight / 2).coerceIn(lo, hi) else (lo + hi) / 2
        val sx = k * a
        val sy = k
        val cu = (crop.left + crop.right) / 2
        val cv = (crop.top + crop.bottom) / 2
        return CropView(screenWidth / 2 - cu * sx, cy - cv * sy, sx, sy, crop.quarterTurns)
    }

    fun handleAt(frame: Rect, p: Offset, reach: Float): CropHandle? {
        val nearL = abs(p.x - frame.left) <= reach
        val nearR = abs(p.x - frame.right) <= reach
        val nearT = abs(p.y - frame.top) <= reach
        val nearB = abs(p.y - frame.bottom) <= reach
        val inX = p.x in frame.left - reach..frame.right + reach
        val inY = p.y in frame.top - reach..frame.bottom + reach
        if (!inX || !inY) return null
        val left = nearL && (!nearR || abs(p.x - frame.left) <= abs(p.x - frame.right))
        val right = nearR && !left
        val topSide = nearT && (!nearB || abs(p.y - frame.top) <= abs(p.y - frame.bottom))
        val bottomSide = nearB && !topSide
        return when {
            left && topSide -> CropHandle.TOP_LEFT
            right && topSide -> CropHandle.TOP_RIGHT
            right && bottomSide -> CropHandle.BOTTOM_RIGHT
            left && bottomSide -> CropHandle.BOTTOM_LEFT
            left -> CropHandle.LEFT
            right -> CropHandle.RIGHT
            topSide -> CropHandle.TOP
            bottomSide -> CropHandle.BOTTOM
            else -> null
        }
    }

    fun previewTransform(sourceWidth: Float, sourceHeight: Float, crop: CropState, view: CropView): Projective {
        val turned = Math.floorMod(crop.quarterTurns, 2) == 1
        val tw = if (turned) sourceHeight else sourceWidth
        val th = if (turned) sourceWidth else sourceHeight
        return EditGeometry.canvas(sourceWidth, sourceHeight, crop)
            .then(Projective.scale(view.sx / tw, view.sy / th))
            .then(Projective.translate(view.ox, view.oy))
    }
}
