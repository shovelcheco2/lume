package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

internal object ViewerIcons {
    val CalendarClock: ImageVector by lazy {
        icon("CalendarClock") {
            stroke { moveTo(12.5f, 20.5f); horizontalLineTo(6f); arcTo(2.5f, 2.5f, 0f, false, true, 3.5f, 18f); verticalLineTo(7f); arcTo(2.5f, 2.5f, 0f, false, true, 6f, 4.5f); horizontalLineTo(18f); arcTo(2.5f, 2.5f, 0f, false, true, 20.5f, 7f); verticalLineTo(11.5f) }
            stroke { moveTo(3.5f, 8.8f); horizontalLineTo(20.5f) }
            stroke(2.2f) { dot(7.5f, 12.5f); dot(11f, 12.5f); dot(7.5f, 16f); dot(11f, 16f) }
            stroke { circle(17.5f, 17.5f, 4f) }
            stroke(1.4f) { moveTo(17.5f, 15.5f); verticalLineTo(17.7f); lineTo(19f, 18.6f) }
        }
    }

    val Speed: ImageVector by lazy {
        icon("Speed") {
            stroke { moveTo(5.2f, 18.5f); arcTo(9f, 9f, 0f, true, true, 18.8f, 18.5f) }
            stroke { moveTo(12f, 14.5f); lineTo(16f, 9.5f) }
            stroke(2.4f) { dot(12f, 14.5f) }
        }
    }

    private class Scope(val builder: ImageVector.Builder) {
        fun stroke(width: Float = 1.7f, block: PathBuilder.() -> Unit) {
            builder.path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block,
            )
        }
    }

    private fun icon(name: String, block: Scope.() -> Unit): ImageVector {
        val b = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
        Scope(b).block()
        return b.build()
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcToRelative(r, r, 0f, true, true, 2 * r, 0f)
        arcToRelative(r, r, 0f, true, true, -2 * r, 0f)
        close()
    }

    // A zero-length round-capped stroke draws a dot as wide as the stroke.
    private fun PathBuilder.dot(x: Float, y: Float) {
        moveTo(x, y)
        lineTo(x + 0.01f, y)
    }

    private fun PathBuilder.roundRect(l: Float, t: Float, r: Float, b: Float, rad: Float) {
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
}
