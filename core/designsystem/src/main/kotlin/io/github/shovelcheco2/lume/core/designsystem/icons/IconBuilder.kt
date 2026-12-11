package io.github.shovelcheco2.lume.core.designsystem.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal const val STROKE = 1.7f

internal class IconScope(private val builder: ImageVector.Builder) {
    fun stroke(width: Float = STROKE, block: PathBuilder.() -> Unit) {
        builder.path(
            stroke = SolidColor(Color.Black),
            strokeLineWidth = width,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block,
        )
    }

    fun fill(evenOdd: Boolean = false, round: Float = STROKE, block: PathBuilder.() -> Unit) {
        builder.path(
            fill = SolidColor(Color.Black),
            stroke = if (round > 0f) SolidColor(Color.Black) else null,
            strokeLineWidth = round,
            strokeLineJoin = StrokeJoin.Round,
            strokeLineCap = StrokeCap.Round,
            pathFillType = if (evenOdd) PathFillType.EvenOdd else PathFillType.NonZero,
            pathBuilder = block,
        )
    }
}

internal fun icon(name: String, block: IconScope.() -> Unit): ImageVector {
    val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
    IconScope(b).block()
    return b.build()
}

internal fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
    moveTo(cx - r, cy)
    arcToRelative(r, r, 0f, true, true, 2 * r, 0f)
    arcToRelative(r, r, 0f, true, true, -2 * r, 0f)
    close()
}

internal fun PathBuilder.roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float) {
    moveTo(l + rad, t)
    lineTo(r - rad, t)
    arcTo(rad, rad, 0f, false, true, r, t + rad)
    lineTo(r, b - rad)
    arcTo(rad, rad, 0f, false, true, r - rad, b)
    lineTo(l + rad, b)
    arcTo(rad, rad, 0f, false, true, l, b - rad)
    lineTo(l, t + rad)
    arcTo(rad, rad, 0f, false, true, l + rad, t)
    close()
}

internal fun PathBuilder.line(x1: Float, y1: Float, x2: Float, y2: Float) {
    moveTo(x1, y1)
    lineTo(x2, y2)
}

internal fun PathBuilder.star(cx: Float, cy: Float, outer: Float, inner: Float) {
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outer else inner
        val a = -PI / 2 + i * PI / 5
        val x = cx + (r * cos(a)).toFloat()
        val y = cy + (r * sin(a)).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

internal fun PathBuilder.sparkle(cx: Float, cy: Float, r: Float) {
    moveTo(cx, cy - r)
    quadTo(cx, cy, cx + r, cy)
    quadTo(cx, cy, cx, cy + r)
    quadTo(cx, cy, cx - r, cy)
    quadTo(cx, cy, cx, cy - r)
    close()
}
