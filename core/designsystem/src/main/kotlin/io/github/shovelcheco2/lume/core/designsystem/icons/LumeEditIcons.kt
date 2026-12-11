package io.github.shovelcheco2.lume.core.designsystem.icons

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object LumeEditIcons {
    private const val R = 9.5f

    private fun PathBuilder.halfStripes(right: Boolean) {
        var y = 6.6f
        while (y < 18f) {
            val dx = sqrt(R * R - (y - 12f) * (y - 12f)) - 0.9f
            if (right) line(12f, y, 12f + dx, y) else line(12f - dx, y, 12f, y)
            y += 2.9f
        }
    }

    private fun PathBuilder.arrowHead(x: Float, y: Float, dx: Float, dy: Float) {
        moveTo(x - dx - dy, y - dy + dx)
        lineTo(x, y)
        lineTo(x - dx + dy, y - dy - dx)
    }

    val Undo: ImageVector by lazy {
        icon("Undo") {
            stroke { moveTo(9f, 6f); lineTo(4.5f, 10.5f); lineTo(9f, 15f) }
            stroke {
                moveTo(5f, 10.5f)
                horizontalLineTo(14.5f)
                arcTo(4.5f, 4.5f, 0f, false, true, 14.5f, 19.5f)
                horizontalLineTo(10f)
            }
        }
    }

    val Redo: ImageVector by lazy {
        icon("Redo") {
            stroke { moveTo(15f, 6f); lineTo(19.5f, 10.5f); lineTo(15f, 15f) }
            stroke {
                moveTo(19f, 10.5f)
                horizontalLineTo(9.5f)
                arcTo(4.5f, 4.5f, 0f, false, false, 9.5f, 19.5f)
                horizontalLineTo(14f)
            }
        }
    }

    val Markup: ImageVector by lazy {
        icon("Markup") {
            stroke { circle(12f, 12f, R) }
            stroke {
                moveTo(9.4f, 7.6f)
                lineTo(14.6f, 7.6f)
                lineTo(14.6f, 11.8f)
                lineTo(12f, 16.6f)
                lineTo(9.4f, 11.8f)
                close()
            }
            stroke(1.4f) { line(12f, 12.6f, 12f, 16.4f) }
            fill(round = 0f) { circle(12f, 11f, 0.9f) }
        }
    }

    val MarkupText: ImageVector by lazy {
        icon("MarkupText") {
            stroke { roundRect(3.5f, 4.5f, 20.5f, 19.5f, 3.5f) }
            stroke { moveTo(8f, 16f); lineTo(12f, 7.5f); lineTo(16f, 16f) }
            stroke { line(9.4f, 13f, 14.6f, 13f) }
        }
    }

    val ShapeRectangle: ImageVector by lazy {
        icon("ShapeRectangle") { stroke { roundRect(3.5f, 6f, 20.5f, 18f, 1.2f) } }
    }

    val ShapeEllipse: ImageVector by lazy {
        icon("ShapeEllipse") { stroke { circle(12f, 12f, 8.5f) } }
    }

    val ShapeLine: ImageVector by lazy {
        icon("ShapeLine") { stroke { line(5f, 19f, 19f, 5f) } }
    }

    val ShapeArrow: ImageVector by lazy {
        icon("ShapeArrow") {
            stroke { line(5f, 19f, 18.4f, 5.6f) }
            fill { moveTo(19.5f, 4.5f); lineTo(18.4f, 11.2f); lineTo(12.8f, 5.6f); close() }
        }
    }

    val FlipHorizontal: ImageVector by lazy {
        icon("FlipHorizontal") {
            stroke { line(5f, 5f, 19f, 5f) }
            stroke { arrowHead(4f, 5f, -2.6f, 0f) }
            stroke { arrowHead(20f, 5f, 2.6f, 0f) }
            fill { moveTo(10.2f, 10f); lineTo(10.2f, 20.5f); lineTo(3.8f, 20.5f); close() }
            stroke { moveTo(13.8f, 10f); lineTo(13.8f, 20.5f); lineTo(20.2f, 20.5f); close() }
        }
    }

    val RotateLeft: ImageVector by lazy {
        icon("RotateLeft") {
            stroke { roundRect(3.5f, 10f, 14.5f, 21f, 2.2f) }
            stroke {
                moveTo(9.5f, 5.5f)
                horizontalLineTo(15f)
                arcTo(5f, 5f, 0f, false, true, 20f, 10.5f)
                verticalLineTo(13f)
            }
            stroke { moveTo(12f, 3f); lineTo(9.5f, 5.5f); lineTo(12f, 8f) }
        }
    }

    val AspectRatioPicker: ImageVector by lazy {
        icon("AspectRatioPicker") {
            stroke { roundRect(3f, 5f, 21f, 19f, 2.6f) }
            fill(round = 0.8f) {
                roundRect(6.5f, 8.5f, 11f, 15.5f, 0.6f)
                roundRect(13.5f, 8.5f, 17.5f, 11.6f, 0.6f)
                roundRect(13.5f, 12.4f, 17.5f, 15.5f, 0.6f)
            }
        }
    }

    val AdjustTab: ImageVector by lazy {
        icon("AdjustTab") {
            stroke { circle(12f, 12f, 6f) }
            stroke { line(12f, 12f, 15.3f, 8.4f) }
            fill(round = 0f) {
                circle(12f, 12f, 1.3f)
                val n = 24
                for (i in 0 until n) {
                    val a = 2 * PI * i / n
                    circle(12f + (9.9f * cos(a)).toFloat(), 12f + (9.9f * sin(a)).toFloat(), 0.7f)
                }
            }
        }
    }

    val FiltersTab: ImageVector by lazy {
        icon("FiltersTab") {
            stroke { circle(12f, 8.3f, 5.3f) }
            stroke { circle(8f, 15f, 5.3f) }
            stroke { circle(16f, 15f, 5.3f) }
        }
    }

    val CropTab: ImageVector by lazy {
        icon("CropTab") {
            stroke { moveTo(7f, 4.5f); verticalLineTo(17f); horizontalLineTo(19.5f) }
            stroke { moveTo(4.5f, 7f); horizontalLineTo(17f); verticalLineTo(19.5f) }
            stroke {
                moveTo(10.5f, 2.6f)
                horizontalLineTo(14f)
                arcTo(3.4f, 3.4f, 0f, false, true, 17.4f, 6f)
            }
            stroke { moveTo(12.4f, 0.8f); lineTo(10.5f, 2.6f); lineTo(12.4f, 4.4f) }
            stroke {
                moveTo(13.5f, 21.4f)
                horizontalLineTo(10f)
                arcTo(3.4f, 3.4f, 0f, false, true, 6.6f, 18f)
            }
            stroke { moveTo(11.6f, 23.2f); lineTo(13.5f, 21.4f); lineTo(11.6f, 19.6f) }
        }
    }

    val Exposure: ImageVector by lazy {
        icon("Exposure") {
            stroke { circle(12f, 12f, R) }
            stroke { line(6.8f, 8.6f, 10.8f, 8.6f); line(8.8f, 6.6f, 8.8f, 10.6f) }
            stroke { line(13.2f, 15.4f, 17.2f, 15.4f) }
            stroke { line(16.2f, 7.4f, 7.8f, 16.6f) }
        }
    }

    val Brilliance: ImageVector by lazy {
        icon("Brilliance") {
            stroke { circle(12f, 12f, R) }
            fill(round = 0.6f) {
                moveTo(12f, 2.5f)
                arcTo(R, R, 0f, false, true, 12f, 21.5f)
                arcTo(4.75f, 4.75f, 0f, false, true, 12f, 12f)
                arcTo(4.75f, 4.75f, 0f, false, false, 12f, 2.5f)
                close()
            }
        }
    }

    val Highlights: ImageVector by lazy {
        icon("Highlights") {
            stroke { circle(12f, 12f, R) }
            stroke { line(12f, 2.5f, 12f, 21.5f) }
            stroke(1.5f) { halfStripes(true) }
        }
    }

    val Shadows: ImageVector by lazy {
        icon("Shadows") {
            stroke { circle(12f, 12f, R) }
            stroke { line(12f, 2.5f, 12f, 21.5f) }
            stroke(1.5f) { halfStripes(false) }
        }
    }

    val Contrast: ImageVector by lazy {
        icon("Contrast") {
            stroke { circle(12f, 12f, R) }
            fill(round = 0.6f) {
                moveTo(12f, 2.5f)
                arcTo(R, R, 0f, false, true, 12f, 21.5f)
                close()
            }
        }
    }

    val BrightnessAdjust: ImageVector by lazy {
        icon("BrightnessAdjust") {
            fill { circle(12f, 12f, 3.7f) }
            stroke {
                for (i in 0 until 8) {
                    val a = PI * i / 4
                    val c = cos(a).toFloat()
                    val s = sin(a).toFloat()
                    line(12f + 7.2f * c, 12f + 7.2f * s, 12f + 9.8f * c, 12f + 9.8f * s)
                }
            }
        }
    }

    val BlackPoint: ImageVector by lazy {
        icon("BlackPoint") {
            stroke { circle(12f, 12f, R) }
            fill { circle(12f, 12f, 5.2f) }
        }
    }

    val Warmth: ImageVector by lazy {
        icon("Warmth") {
            stroke {
                moveTo(9.8f, 14f)
                verticalLineTo(5.6f)
                arcTo(2.2f, 2.2f, 0f, false, true, 14.2f, 5.6f)
                verticalLineTo(14f)
                arcToRelative(4.5f, 4.5f, 0f, true, true, -4.4f, 0f)
                close()
            }
            stroke { line(12f, 8f, 12f, 16f) }
            fill(round = 0f) { circle(12f, 17.6f, 2.1f) }
        }
    }

    val Tint: ImageVector by lazy {
        icon("Tint") {
            stroke {
                moveTo(12f, 2.8f)
                curveTo(12f, 2.8f, 5.5f, 9.4f, 5.5f, 14.2f)
                arcTo(6.5f, 6.5f, 0f, false, false, 18.5f, 14.2f)
                curveTo(18.5f, 9.4f, 12f, 2.8f, 12f, 2.8f)
                close()
            }
            fill(round = 0.6f) {
                moveTo(5.5f, 14.2f)
                arcTo(6.5f, 6.5f, 0f, false, false, 18.5f, 14.2f)
                close()
            }
        }
    }

    val Sharpness: ImageVector by lazy {
        icon("Sharpness") {
            fill(round = 1.4f) {
                moveTo(5.5f, 18.5f)
                lineTo(18.5f, 18.5f)
                lineTo(18.5f, 5.5f)
                close()
            }
        }
    }

    val Definition: ImageVector by lazy {
        icon("Definition") {
            stroke { moveTo(5.5f, 18.5f); lineTo(18.5f, 18.5f); lineTo(18.5f, 5.5f); close() }
            fill(round = 0.8f) { moveTo(5.5f, 18.5f); lineTo(12f, 18.5f); lineTo(12f, 12f); close() }
        }
    }

    val NoiseReduction: ImageVector by lazy {
        icon("NoiseReduction") {
            stroke { circle(12f, 12f, R) }
            fill(round = 0f) {
                for (i in -2..2) for (j in -2..2) {
                    val x = i * 3.2f
                    val y = j * 3.2f
                    if (x * x + y * y <= 6.9f * 6.9f) circle(12f + x, 12f + y, 0.95f)
                }
            }
        }
    }

    val Vignette: ImageVector by lazy {
        icon("Vignette") {
            stroke(2.6f) { circle(12f, 12f, 8.6f) }
            stroke(1.3f) { circle(12f, 12f, 5.4f) }
            fill(round = 0f) { circle(12f, 12f, 1.8f) }
        }
    }

    val Straighten: ImageVector by lazy {
        icon("Straighten") {
            stroke { circle(12f, 12f, R) }
            stroke { line(5.8f, 14f, 18.2f, 10f) }
            fill(round = 0f) { circle(12f, 12f, 1.2f) }
        }
    }

    val PerspectiveVertical: ImageVector by lazy {
        icon("PerspectiveVertical") {
            stroke { moveTo(9f, 5f); lineTo(15f, 5f); lineTo(20f, 19f); lineTo(4f, 19f); close() }
        }
    }

    val PerspectiveHorizontal: ImageVector by lazy {
        icon("PerspectiveHorizontal") {
            stroke { moveTo(4.5f, 4f); lineTo(19f, 9f); lineTo(19f, 15f); lineTo(4.5f, 20f); close() }
        }
    }

    val all: List<Pair<String, ImageVector>>
        get() = listOf(
            "Undo" to Undo, "Redo" to Redo, "Markup" to Markup, "MarkupText" to MarkupText,
            "ShapeRectangle" to ShapeRectangle, "ShapeEllipse" to ShapeEllipse, "ShapeLine" to ShapeLine,
            "ShapeArrow" to ShapeArrow, "FlipHorizontal" to FlipHorizontal,
            "RotateLeft" to RotateLeft, "AspectRatioPicker" to AspectRatioPicker,
            "AdjustTab" to AdjustTab, "FiltersTab" to FiltersTab, "CropTab" to CropTab,
            "Exposure" to Exposure, "Brilliance" to Brilliance, "Highlights" to Highlights,
            "Shadows" to Shadows, "Contrast" to Contrast, "BrightnessAdjust" to BrightnessAdjust,
            "BlackPoint" to BlackPoint, "Warmth" to Warmth, "Tint" to Tint, "Sharpness" to Sharpness,
            "Definition" to Definition, "NoiseReduction" to NoiseReduction, "Vignette" to Vignette,
            "Straighten" to Straighten, "PerspectiveVertical" to PerspectiveVertical,
            "PerspectiveHorizontal" to PerspectiveHorizontal,
        )
}
