package io.github.shovelcheco2.lume.core.designsystem.icons

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object LumeIcons {
    private fun PathBuilder.backFrame() {
        moveTo(5.5f, 6.5f)
        verticalLineTo(5.5f)
        arcTo(2.5f, 2.5f, 0f, false, true, 8f, 3f)
        horizontalLineTo(19f)
        arcTo(2.5f, 2.5f, 0f, false, true, 21.5f, 5.5f)
        verticalLineTo(15f)
        arcTo(2.5f, 2.5f, 0f, false, true, 19f, 17.5f)
        horizontalLineTo(18.5f)
    }

    val Library: ImageVector by lazy {
        icon("Library") {
            stroke { backFrame() }
            stroke { roundRect(2.5f, 6.5f, 18.5f, 21f, 2.5f) }
            stroke {
                moveTo(2.8f, 18.2f)
                lineTo(7.3f, 14f)
                lineTo(10.6f, 17f)
                lineTo(13f, 14.8f)
                lineTo(18.2f, 19.4f)
            }
            fill(round = 0f) { circle(13.2f, 10.6f, 1.5f) }
        }
    }

    val LibraryFill: ImageVector by lazy {
        icon("LibraryFill") {
            stroke { backFrame() }
            fill(evenOdd = true, round = 0f) {
                roundRect(1.65f, 5.65f, 19.35f, 21.85f, 3.2f)
                moveTo(4.3f, 19.4f)
                lineTo(7.6f, 16.1f)
                lineTo(10.3f, 18.6f)
                lineTo(13f, 16.3f)
                lineTo(16.4f, 19.4f)
                close()
                circle(13.3f, 10.9f, 1.6f)
            }
        }
    }

    val Photo: ImageVector by lazy {
        icon("Photo") {
            stroke { roundRect(2.5f, 4.5f, 21.5f, 19.5f, 2.8f) }
            stroke {
                moveTo(2.8f, 16.6f)
                lineTo(8f, 11.8f)
                lineTo(11.8f, 15.2f)
                lineTo(14.6f, 12.8f)
                lineTo(21.2f, 18.4f)
            }
            fill(round = 0f) { circle(15.6f, 8.8f, 1.6f) }
        }
    }

    val Collections: ImageVector by lazy {
        icon("Collections") {
            stroke { line(7.5f, 3.5f, 16.5f, 3.5f) }
            stroke { line(5f, 6.5f, 19f, 6.5f) }
            stroke { roundRect(3f, 9.5f, 21f, 21f, 2.8f) }
        }
    }

    val CollectionsFill: ImageVector by lazy {
        icon("CollectionsFill") {
            stroke(2f) { line(7.5f, 3.4f, 16.5f, 3.4f) }
            stroke(2f) { line(5f, 6.4f, 19f, 6.4f) }
            fill { roundRect(3f, 9.5f, 21f, 21f, 2.8f) }
        }
    }

    val Search: ImageVector by lazy {
        icon("Search") {
            stroke(1.9f) { circle(10.5f, 10.5f, 6.8f) }
            stroke(2.1f) { line(15.6f, 15.6f, 20.5f, 20.5f) }
        }
    }

    val Filter: ImageVector by lazy {
        icon("Filter") {
            stroke(1.9f) { line(3.5f, 7f, 20.5f, 7f) }
            stroke(1.9f) { line(6.5f, 12f, 17.5f, 12f) }
            stroke(1.9f) { line(9.5f, 17f, 14.5f, 17f) }
        }
    }

    val Ellipsis: ImageVector by lazy {
        icon("Ellipsis") {
            fill(round = 0f) {
                circle(5f, 12f, 1.75f)
                circle(12f, 12f, 1.75f)
                circle(19f, 12f, 1.75f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        icon("ChevronRight") { stroke(2.1f) { moveTo(9f, 4.5f); lineTo(16.5f, 12f); lineTo(9f, 19.5f) } }
    }
    val ChevronRightHeavy: ImageVector by lazy {
        icon("ChevronRightHeavy") { stroke(3.2f) { moveTo(8.5f, 4.5f); lineTo(16f, 12f); lineTo(8.5f, 19.5f) } }
    }
    val ChevronLeft: ImageVector by lazy {
        icon("ChevronLeft") { stroke(2.1f) { moveTo(15f, 4.5f); lineTo(7.5f, 12f); lineTo(15f, 19.5f) } }
    }
    val ChevronDown: ImageVector by lazy {
        icon("ChevronDown") { stroke(2.1f) { moveTo(4.5f, 8.5f); lineTo(12f, 16f); lineTo(19.5f, 8.5f) } }
    }
    val ChevronUp: ImageVector by lazy {
        icon("ChevronUp") { stroke(2.1f) { moveTo(4.5f, 15.5f); lineTo(12f, 8f); lineTo(19.5f, 15.5f) } }
    }

    val Share: ImageVector by lazy {
        icon("Share") {
            stroke { line(12f, 2.8f, 12f, 14.5f) }
            stroke { moveTo(8.2f, 6.6f); lineTo(12f, 2.8f); lineTo(15.8f, 6.6f) }
            stroke {
                moveTo(8.5f, 9.5f)
                horizontalLineTo(7.5f)
                arcTo(2.5f, 2.5f, 0f, false, false, 5f, 12f)
                verticalLineTo(19f)
                arcTo(2.5f, 2.5f, 0f, false, false, 7.5f, 21.5f)
                horizontalLineTo(16.5f)
                arcTo(2.5f, 2.5f, 0f, false, false, 19f, 19f)
                verticalLineTo(12f)
                arcTo(2.5f, 2.5f, 0f, false, false, 16.5f, 9.5f)
                horizontalLineTo(15.5f)
            }
        }
    }

    private fun PathBuilder.heart() {
        moveTo(12f, 20.2f)
        curveTo(12f, 20.2f, 2.8f, 14.8f, 2.8f, 8.9f)
        curveTo(2.8f, 6.1f, 4.9f, 4f, 7.6f, 4f)
        curveTo(9.5f, 4f, 11.1f, 5.1f, 12f, 6.7f)
        curveTo(12.9f, 5.1f, 14.5f, 4f, 16.4f, 4f)
        curveTo(19.1f, 4f, 21.2f, 6.1f, 21.2f, 8.9f)
        curveTo(21.2f, 14.8f, 12f, 20.2f, 12f, 20.2f)
        close()
    }

    val Heart: ImageVector by lazy { icon("Heart") { stroke { heart() } } }
    val HeartFill: ImageVector by lazy { icon("HeartFill") { fill { heart() } } }

    val Info: ImageVector by lazy {
        icon("Info") {
            stroke { circle(12f, 12f, 9.2f) }
            fill(round = 0f) { circle(12f, 7.7f, 1.2f) }
            stroke { moveTo(10.4f, 10.9f); lineTo(12f, 10.9f); lineTo(12f, 16.6f) }
            stroke { line(10.2f, 16.6f, 13.8f, 16.6f) }
        }
    }

    val Adjust: ImageVector by lazy {
        icon("Adjust") {
            stroke { line(3.5f, 6f, 12.6f, 6f); line(17.4f, 6f, 20.5f, 6f) }
            stroke { circle(15f, 6f, 2.4f) }
            stroke { line(3.5f, 12f, 6.6f, 12f); line(11.4f, 12f, 20.5f, 12f) }
            stroke { circle(9f, 12f, 2.4f) }
            stroke { line(3.5f, 18f, 11.6f, 18f); line(16.4f, 18f, 20.5f, 18f) }
            stroke { circle(14f, 18f, 2.4f) }
        }
    }

    val Trash: ImageVector by lazy {
        icon("Trash") {
            stroke { line(3.5f, 6f, 20.5f, 6f) }
            stroke {
                moveTo(9f, 6f)
                verticalLineTo(4.6f)
                arcTo(1.6f, 1.6f, 0f, false, true, 10.6f, 3f)
                horizontalLineTo(13.4f)
                arcTo(1.6f, 1.6f, 0f, false, true, 15f, 4.6f)
                verticalLineTo(6f)
            }
            stroke {
                moveTo(5.5f, 6f)
                lineTo(6.4f, 19.1f)
                arcTo(2.3f, 2.3f, 0f, false, false, 8.7f, 21.2f)
                horizontalLineTo(15.3f)
                arcTo(2.3f, 2.3f, 0f, false, false, 17.6f, 19.1f)
                lineTo(18.5f, 6f)
            }
            stroke { line(10f, 10f, 10f, 17f) }
            stroke { line(14f, 10f, 14f, 17f) }
        }
    }

    private fun PathBuilder.play() {
        moveTo(7f, 4.6f)
        lineTo(19.2f, 12f)
        lineTo(7f, 19.4f)
        close()
    }

    val Play: ImageVector by lazy { icon("Play") { stroke { play() } } }
    val PlayFill: ImageVector by lazy { icon("PlayFill") { fill(round = 2.4f) { play() } } }

    val Pause: ImageVector by lazy {
        icon("Pause") {
            stroke { roundRect(6f, 4.5f, 9.5f, 19.5f, 1.2f) }
            stroke { roundRect(14.5f, 4.5f, 18f, 19.5f, 1.2f) }
        }
    }
    val PauseFill: ImageVector by lazy {
        icon("PauseFill") {
            fill(round = 0f) {
                roundRect(5.5f, 4f, 10f, 20f, 1.6f)
                roundRect(14f, 4f, 18.5f, 20f, 1.6f)
            }
        }
    }

    val BackwardFill: ImageVector by lazy {
        icon("BackwardFill") {
            fill(round = 2f) {
                moveTo(11.5f, 6.5f); lineTo(3.2f, 12f); lineTo(11.5f, 17.5f); close()
                moveTo(20.8f, 6.5f); lineTo(12.5f, 12f); lineTo(20.8f, 17.5f); close()
            }
        }
    }

    val ForwardFill: ImageVector by lazy {
        icon("ForwardFill") {
            fill(round = 2f) {
                moveTo(3.2f, 6.5f); lineTo(11.5f, 12f); lineTo(3.2f, 17.5f); close()
                moveTo(12.5f, 6.5f); lineTo(20.8f, 12f); lineTo(12.5f, 17.5f); close()
            }
        }
    }

    val Close: ImageVector by lazy {
        icon("Close") {
            stroke(2.1f) { line(6f, 6f, 18f, 18f) }
            stroke(2.1f) { line(18f, 6f, 6f, 18f) }
        }
    }

    val Checkmark: ImageVector by lazy {
        icon("Checkmark") { stroke(2.2f) { moveTo(4.5f, 12.8f); lineTo(9.6f, 17.8f); lineTo(19.5f, 6.2f) } }
    }

    val Plus: ImageVector by lazy {
        icon("Plus") {
            stroke(2f) { line(12f, 4.5f, 12f, 19.5f) }
            stroke(2f) { line(4.5f, 12f, 19.5f, 12f) }
        }
    }

    private fun PathBuilder.personBody() {
        moveTo(4.8f, 20.6f)
        horizontalLineTo(19.2f)
        curveTo(19.2f, 16.7f, 16.1f, 14.1f, 12f, 14.1f)
        curveTo(7.9f, 14.1f, 4.8f, 16.7f, 4.8f, 20.6f)
        close()
    }

    val Person: ImageVector by lazy {
        icon("Person") {
            stroke { circle(12f, 7.6f, 3.9f) }
            stroke { personBody() }
        }
    }
    val PersonFill: ImageVector by lazy {
        icon("PersonFill") {
            fill { circle(12f, 7.6f, 3.9f) }
            fill { personBody() }
        }
    }

    val People: ImageVector by lazy {
        icon("People") {
            fill { circle(9f, 8f, 3.4f) }
            fill {
                moveTo(2.8f, 20f)
                horizontalLineTo(15.2f)
                curveTo(15.2f, 16.6f, 12.6f, 14.3f, 9f, 14.3f)
                curveTo(5.4f, 14.3f, 2.8f, 16.6f, 2.8f, 20f)
                close()
            }
            fill { circle(16.8f, 8.4f, 2.8f) }
            fill {
                moveTo(16.4f, 13.7f)
                curveTo(19.4f, 13.7f, 21.4f, 15.7f, 21.4f, 18.6f)
                horizontalLineTo(17.4f)
                curveTo(17.3f, 16.6f, 16.9f, 15f, 16.4f, 13.7f)
                close()
            }
        }
    }

    val Map: ImageVector by lazy {
        icon("Map") {
            stroke {
                moveTo(3f, 6.2f)
                lineTo(9f, 3.8f)
                lineTo(15f, 6.2f)
                lineTo(21f, 3.8f)
                verticalLineTo(17.8f)
                lineTo(15f, 20.2f)
                lineTo(9f, 17.8f)
                lineTo(3f, 20.2f)
                close()
            }
            stroke { line(9f, 3.8f, 9f, 17.8f) }
            stroke { line(15f, 6.2f, 15f, 20.2f) }
        }
    }

    private fun PathBuilder.eyeOutline() {
        moveTo(2.4f, 12f)
        curveTo(4.4f, 7.9f, 7.9f, 5.4f, 12f, 5.4f)
        curveTo(16.1f, 5.4f, 19.6f, 7.9f, 21.6f, 12f)
        curveTo(19.6f, 16.1f, 16.1f, 18.6f, 12f, 18.6f)
        curveTo(7.9f, 18.6f, 4.4f, 16.1f, 2.4f, 12f)
        close()
    }

    val Eye: ImageVector by lazy {
        icon("Eye") {
            stroke { eyeOutline() }
            stroke { circle(12f, 12f, 3.2f) }
        }
    }

    val EyeSlash: ImageVector by lazy {
        icon("EyeSlash") {
            stroke { eyeOutline() }
            stroke { circle(12f, 12f, 3.2f) }
            stroke(2f) { line(4.2f, 3.6f, 19.8f, 20.4f) }
        }
    }

    private fun PathBuilder.shackle() {
        moveTo(8f, 10.5f)
        verticalLineTo(7.6f)
        arcTo(4f, 4f, 0f, false, true, 16f, 7.6f)
        verticalLineTo(10.5f)
    }

    val Lock: ImageVector by lazy {
        icon("Lock") {
            stroke { shackle() }
            stroke { roundRect(5f, 10.5f, 19f, 21f, 2.4f) }
        }
    }
    val LockFill: ImageVector by lazy {
        icon("LockFill") {
            stroke(2f) { shackle() }
            fill { roundRect(5f, 10.5f, 19f, 21f, 2.4f) }
        }
    }

    val Grid2x2: ImageVector by lazy {
        icon("Grid2x2") {
            stroke {
                roundRect(3.5f, 3.5f, 10.5f, 10.5f, 2f)
                roundRect(13.5f, 3.5f, 20.5f, 10.5f, 2f)
                roundRect(3.5f, 13.5f, 10.5f, 20.5f, 2f)
                roundRect(13.5f, 13.5f, 20.5f, 20.5f, 2f)
            }
        }
    }
    val Grid2x2Fill: ImageVector by lazy {
        icon("Grid2x2Fill") {
            fill(round = 0f) {
                roundRect(3f, 3f, 11f, 11f, 2.2f)
                roundRect(13f, 3f, 21f, 11f, 2.2f)
                roundRect(3f, 13f, 11f, 21f, 2.2f)
                roundRect(13f, 13f, 21f, 21f, 2.2f)
            }
        }
    }
    val Grid3x3Fill: ImageVector by lazy {
        icon("Grid3x3Fill") {
            fill(round = 0f) {
                for (row in 0 until 3) for (col in 0 until 3) {
                    val l = 3f + col * 6.4f
                    val t = 3f + row * 6.4f
                    roundRect(l, t, l + 5.2f, t + 5.2f, 1.3f)
                }
            }
        }
    }
    val Grid1x2Fill: ImageVector by lazy {
        icon("Grid1x2Fill") {
            fill(round = 0f) {
                roundRect(3f, 3.5f, 21f, 14.5f, 2.4f)
                roundRect(3f, 16f, 11.3f, 20.5f, 1.4f)
                roundRect(12.7f, 16f, 21f, 20.5f, 1.4f)
            }
        }
    }

    val Live: ImageVector by lazy {
        icon("Live") {
            stroke(1.6f) { circle(12f, 12f, 2.3f) }
            stroke(1.6f) { circle(12f, 12f, 5.6f) }
            fill(round = 0f) {
                val n = 22
                for (i in 0 until n) {
                    val a = 2 * PI * i / n
                    circle(12f + (9f * cos(a)).toFloat(), 12f + (9f * sin(a)).toFloat(), 0.72f)
                }
            }
        }
    }

    val Video: ImageVector by lazy {
        icon("Video") {
            stroke { roundRect(2.5f, 6f, 15.5f, 18f, 2.6f) }
            stroke { moveTo(15.5f, 10.4f); lineTo(21f, 7.4f); verticalLineTo(16.6f); lineTo(15.5f, 13.6f) }
        }
    }
    val VideoFill: ImageVector by lazy {
        icon("VideoFill") {
            fill { roundRect(2.5f, 6f, 15.5f, 18f, 2.6f) }
            fill { moveTo(16.8f, 10.2f); lineTo(21f, 7.6f); verticalLineTo(16.4f); lineTo(16.8f, 13.8f); close() }
        }
    }

    private fun PathBuilder.cameraBody() {
        moveTo(5f, 7f)
        horizontalLineTo(7.6f)
        lineTo(9.1f, 4.8f)
        horizontalLineTo(14.9f)
        lineTo(16.4f, 7f)
        horizontalLineTo(19f)
        arcTo(2.5f, 2.5f, 0f, false, true, 21.5f, 9.5f)
        verticalLineTo(17.5f)
        arcTo(2.5f, 2.5f, 0f, false, true, 19f, 20f)
        horizontalLineTo(5f)
        arcTo(2.5f, 2.5f, 0f, false, true, 2.5f, 17.5f)
        verticalLineTo(9.5f)
        arcTo(2.5f, 2.5f, 0f, false, true, 5f, 7f)
        close()
    }

    val Camera: ImageVector by lazy {
        icon("Camera") {
            stroke { cameraBody() }
            stroke { circle(12f, 13.2f, 3.7f) }
        }
    }
    val CameraFill: ImageVector by lazy {
        icon("CameraFill") {
            fill(evenOdd = true) {
                cameraBody()
                circle(12f, 13.2f, 3.4f)
            }
        }
    }

    val Brightness: ImageVector by lazy {
        icon("Brightness") {
            stroke { circle(12f, 12f, 4f) }
            stroke {
                for (i in 0 until 8) {
                    val a = PI * i / 4
                    val c = cos(a).toFloat()
                    val s = sin(a).toFloat()
                    line(12f + 7f * c, 12f + 7f * s, 12f + 9.4f * c, 12f + 9.4f * s)
                }
            }
        }
    }

    val Pencil: ImageVector by lazy {
        icon("Pencil") {
            stroke {
                moveTo(15.6f, 4.4f)
                arcTo(1.6f, 1.6f, 0f, false, true, 17.9f, 4.4f)
                lineTo(19.6f, 6.1f)
                arcTo(1.6f, 1.6f, 0f, false, true, 19.6f, 8.4f)
                lineTo(8.4f, 19.6f)
                lineTo(3.8f, 20.2f)
                lineTo(4.4f, 15.6f)
                close()
            }
            stroke { line(13.6f, 6.4f, 17.6f, 10.4f) }
        }
    }

    val Folder: ImageVector by lazy {
        icon("Folder") {
            stroke {
                moveTo(3f, 7.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 5.5f, 5f)
                horizontalLineTo(9.3f)
                lineTo(11.3f, 7f)
                horizontalLineTo(18.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 21f, 9.5f)
                verticalLineTo(17.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 18.5f, 20f)
                horizontalLineTo(5.5f)
                arcTo(2.5f, 2.5f, 0f, false, true, 3f, 17.5f)
                close()
            }
            stroke { line(3f, 10.2f, 21f, 10.2f) }
        }
    }

    val Clock: ImageVector by lazy {
        icon("Clock") {
            stroke { circle(12f, 12f, 9.2f) }
            stroke { moveTo(12f, 6.8f); lineTo(12f, 12f); lineTo(15.4f, 14.2f) }
        }
    }

    val Location: ImageVector by lazy {
        icon("Location") {
            stroke {
                moveTo(12f, 21.4f)
                curveTo(12f, 21.4f, 5f, 15.2f, 5f, 9.8f)
                arcTo(7f, 7f, 0f, false, true, 19f, 9.8f)
                curveTo(19f, 15.2f, 12f, 21.4f, 12f, 21.4f)
                close()
            }
            stroke { circle(12f, 9.8f, 2.6f) }
        }
    }

    val Star: ImageVector by lazy { icon("Star") { stroke { star(12f, 12.6f, 9.6f, 4.3f) } } }
    val StarFill: ImageVector by lazy { icon("StarFill") { fill { star(12f, 12.6f, 9.6f, 4.3f) } } }

    val Rotate: ImageVector by lazy {
        icon("Rotate") {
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

    val Crop: ImageVector by lazy {
        icon("Crop") {
            stroke {
                moveTo(6.5f, 2.5f)
                verticalLineTo(15.5f)
                arcTo(2f, 2f, 0f, false, false, 8.5f, 17.5f)
                horizontalLineTo(21.5f)
            }
            stroke {
                moveTo(2.5f, 6.5f)
                horizontalLineTo(15.5f)
                arcTo(2f, 2f, 0f, false, true, 17.5f, 8.5f)
                verticalLineTo(21.5f)
            }
        }
    }

    val MagicWand: ImageVector by lazy {
        icon("MagicWand") {
            stroke(2f) { line(4f, 20f, 14.5f, 9.5f) }
            fill(round = 0.6f) {
                sparkle(17.5f, 5.5f, 3.4f)
                sparkle(9.5f, 4.2f, 2.1f)
                sparkle(19.5f, 14.2f, 2.1f)
            }
        }
    }

    private fun PathBuilder.speakerBody() {
        moveTo(4.2f, 9f)
        horizontalLineTo(7f)
        lineTo(11.5f, 5f)
        verticalLineTo(19f)
        lineTo(7f, 15f)
        horizontalLineTo(4.2f)
        arcTo(1.2f, 1.2f, 0f, false, true, 3f, 13.8f)
        verticalLineTo(10.2f)
        arcTo(1.2f, 1.2f, 0f, false, true, 4.2f, 9f)
        close()
    }

    val Speaker: ImageVector by lazy {
        icon("Speaker") {
            fill { speakerBody() }
            stroke { moveTo(14.6f, 9f); arcTo(4.4f, 4.4f, 0f, false, true, 14.6f, 15f) }
            stroke { moveTo(17.4f, 6.2f); arcTo(8.2f, 8.2f, 0f, false, true, 17.4f, 17.8f) }
        }
    }

    val SpeakerSlash: ImageVector by lazy {
        icon("SpeakerSlash") {
            fill { speakerBody() }
            stroke { line(15f, 9.5f, 20f, 14.5f) }
            stroke { line(20f, 9.5f, 15f, 14.5f) }
        }
    }

    val MusicNote: ImageVector by lazy {
        icon("MusicNote") {
            stroke { moveTo(9.2f, 18f); verticalLineTo(5.6f); lineTo(19.2f, 3.6f); verticalLineTo(16f) }
            stroke { line(9.2f, 9.2f, 19.2f, 7.2f) }
            fill(round = 0f) {
                circle(6.8f, 18f, 2.5f)
                circle(16.8f, 16f, 2.5f)
            }
        }
    }

    val Sort: ImageVector by lazy {
        icon("Sort") {
            stroke { line(8f, 20f, 8f, 4f) }
            stroke { moveTo(4.5f, 7.5f); lineTo(8f, 4f); lineTo(11.5f, 7.5f) }
            stroke { line(16f, 4f, 16f, 20f) }
            stroke { moveTo(12.5f, 16.5f); lineTo(16f, 20f); lineTo(19.5f, 16.5f) }
        }
    }

    val ZoomIn: ImageVector by lazy {
        icon("ZoomIn") {
            stroke(1.9f) { circle(10.5f, 10.5f, 6.8f) }
            stroke(2.1f) { line(15.6f, 15.6f, 20.5f, 20.5f) }
            stroke(1.8f) { line(10.5f, 7.6f, 10.5f, 13.4f) }
            stroke(1.8f) { line(7.6f, 10.5f, 13.4f, 10.5f) }
        }
    }

    val ZoomOut: ImageVector by lazy {
        icon("ZoomOut") {
            stroke(1.9f) { circle(10.5f, 10.5f, 6.8f) }
            stroke(2.1f) { line(15.6f, 15.6f, 20.5f, 20.5f) }
            stroke(1.8f) { line(7.6f, 10.5f, 13.4f, 10.5f) }
        }
    }

    val AspectRatio: ImageVector by lazy {
        icon("AspectRatio") {
            stroke { roundRect(3f, 5f, 21f, 19f, 2.8f) }
            stroke { moveTo(7f, 11.5f); lineTo(7f, 9f); lineTo(9.5f, 9f) }
            stroke { moveTo(17f, 12.5f); lineTo(17f, 15f); lineTo(14.5f, 15f) }
        }
    }

    val Screenshot: ImageVector by lazy {
        icon("Screenshot") {
            stroke { moveTo(3f, 8f); verticalLineTo(5.5f); arcTo(2.5f, 2.5f, 0f, false, true, 5.5f, 3f); horizontalLineTo(8f) }
            stroke { moveTo(16f, 3f); horizontalLineTo(18.5f); arcTo(2.5f, 2.5f, 0f, false, true, 21f, 5.5f); verticalLineTo(8f) }
            stroke { moveTo(21f, 16f); verticalLineTo(18.5f); arcTo(2.5f, 2.5f, 0f, false, true, 18.5f, 21f); horizontalLineTo(16f) }
            stroke { moveTo(8f, 21f); horizontalLineTo(5.5f); arcTo(2.5f, 2.5f, 0f, false, true, 3f, 18.5f); verticalLineTo(16f) }
            fill(evenOdd = true, round = 1f) {
                roundRect(7f, 9f, 17f, 16.5f, 1.8f)
                circle(12f, 12.8f, 2.1f)
            }
            fill(round = 1f) { roundRect(10f, 7.6f, 14f, 9.4f, 0.6f) }
        }
    }

    val TextScan: ImageVector by lazy {
        icon("TextScan") {
            stroke { moveTo(3f, 8f); verticalLineTo(5.5f); arcTo(2.5f, 2.5f, 0f, false, true, 5.5f, 3f); horizontalLineTo(8f) }
            stroke { moveTo(16f, 3f); horizontalLineTo(18.5f); arcTo(2.5f, 2.5f, 0f, false, true, 21f, 5.5f); verticalLineTo(8f) }
            stroke { moveTo(21f, 16f); verticalLineTo(18.5f); arcTo(2.5f, 2.5f, 0f, false, true, 18.5f, 21f); horizontalLineTo(16f) }
            stroke { moveTo(8f, 21f); horizontalLineTo(5.5f); arcTo(2.5f, 2.5f, 0f, false, true, 3f, 18.5f); verticalLineTo(16f) }
            stroke { line(7.5f, 8.5f, 16.5f, 8.5f) }
            stroke { line(7.5f, 12f, 16.5f, 12f) }
            stroke { line(7.5f, 15.5f, 13f, 15.5f) }
        }
    }

    val CollectionsSlash: ImageVector by lazy {
        icon("CollectionsSlash") {
            stroke { line(7.5f, 3.5f, 16.5f, 3.5f) }
            stroke { line(5f, 6.5f, 19f, 6.5f) }
            stroke { roundRect(3f, 9.5f, 21f, 21f, 2.8f) }
            stroke(2f) { line(3.5f, 4f, 20.5f, 22f) }
        }
    }

    val Minus: ImageVector by lazy {
        icon("Minus") { stroke(2f) { line(4.5f, 12f, 19.5f, 12f) } }
    }

    val Copy: ImageVector by lazy {
        icon("Copy") {
            stroke { roundRect(8.5f, 8.5f, 20.5f, 21f, 2.6f) }
            stroke { moveTo(15.5f, 5.5f); verticalLineTo(5.2f); arcTo(2.2f, 2.2f, 0f, false, false, 13.3f, 3f); horizontalLineTo(5.7f); arcTo(2.2f, 2.2f, 0f, false, false, 3.5f, 5.2f); verticalLineTo(13.8f); arcTo(2.2f, 2.2f, 0f, false, false, 5.7f, 16f); horizontalLineTo(5.5f) }
        }
    }

    val Duplicate: ImageVector by lazy {
        icon("Duplicate") {
            stroke { roundRect(8.5f, 8.5f, 20.5f, 20.5f, 2.6f) }
            stroke { moveTo(15.5f, 5.5f); verticalLineTo(5.2f); arcTo(2.2f, 2.2f, 0f, false, false, 13.3f, 3f); horizontalLineTo(5.7f); arcTo(2.2f, 2.2f, 0f, false, false, 3.5f, 5.2f); verticalLineTo(13.3f); arcTo(2.2f, 2.2f, 0f, false, false, 5.7f, 15.5f); horizontalLineTo(5.5f) }
            stroke { moveTo(14.5f, 11.5f); verticalLineTo(17.5f); moveTo(11.5f, 14.5f); horizontalLineTo(17.5f) }
        }
    }

    val Sync: ImageVector by lazy {
        icon("Sync") {
            stroke { moveTo(19.5f, 9.5f); arcTo(8f, 8f, 0f, false, false, 5f, 8.5f) }
            stroke { moveTo(19.8f, 4.8f); verticalLineTo(9.6f); horizontalLineTo(15f) }
            stroke { moveTo(4.5f, 14.5f); arcTo(8f, 8f, 0f, false, false, 19f, 15.5f) }
            stroke { moveTo(4.2f, 19.2f); verticalLineTo(14.4f); horizontalLineTo(9f) }
        }
    }

    val PictureInPicture: ImageVector by lazy {
        icon("PictureInPicture") {
            stroke { roundRect(2.5f, 4.5f, 21.5f, 19.5f, 2.8f) }
            fill { roundRect(12.5f, 12f, 18.5f, 16.5f, 1.2f) }
        }
    }

    val OpenExternal: ImageVector by lazy {
        icon("OpenExternal") {
            stroke { moveTo(11f, 4.5f); horizontalLineTo(6.5f); arcTo(2.5f, 2.5f, 0f, false, false, 4f, 7f); verticalLineTo(17.5f); arcTo(2.5f, 2.5f, 0f, false, false, 6.5f, 20f); horizontalLineTo(17f); arcTo(2.5f, 2.5f, 0f, false, false, 19.5f, 17.5f); verticalLineTo(13f) }
            stroke { line(11f, 13f, 20f, 4f) }
            stroke { moveTo(14.5f, 4f); horizontalLineTo(20f); verticalLineTo(9.5f) }
        }
    }

    val AddToAlbum: ImageVector by lazy {
        icon("AddToAlbum") {
            stroke { moveTo(8f, 3.5f); horizontalLineTo(17f) }
            stroke { moveTo(5.5f, 6.5f); horizontalLineTo(19.5f) }
            stroke { moveTo(9.5f, 20.5f); horizontalLineTo(18.5f); arcTo(2.5f, 2.5f, 0f, false, false, 21f, 18f); verticalLineTo(12f); arcTo(2.5f, 2.5f, 0f, false, false, 18.5f, 9.5f); horizontalLineTo(6f); arcTo(2.5f, 2.5f, 0f, false, false, 3.5f, 12f); verticalLineTo(13.5f) }
            stroke { circle(5.5f, 18f, 3.6f) }
            stroke(1.5f) { moveTo(5.5f, 16.2f); verticalLineTo(19.8f); moveTo(3.7f, 18f); horizontalLineTo(7.3f) }
        }
    }

    val Selfie: ImageVector by lazy {
        icon("Selfie") {
            stroke { roundRect(3.5f, 3.5f, 20.5f, 20.5f, 3f) }
            fill(round = 0.8f) { circle(12f, 10f, 2.8f) }
            fill(round = 0.8f) { moveTo(6.8f, 18.2f); quadTo(7.6f, 14.2f, 12f, 14.2f); quadTo(16.4f, 14.2f, 17.2f, 18.2f); close() }
        }
    }

    val Panorama: ImageVector by lazy {
        icon("Panorama") {
            stroke {
                moveTo(2.5f, 6f)
                quadTo(12f, 8.6f, 21.5f, 6f)
                verticalLineTo(18f)
                quadTo(12f, 15.4f, 2.5f, 18f)
                close()
            }
        }
    }

    val ScreenRecording: ImageVector by lazy {
        icon("ScreenRecording") {
            stroke { circle(12f, 12f, 8.5f) }
            fill(round = 0f) { circle(12f, 12f, 4.6f) }
        }
    }

    val Animated: ImageVector by lazy {
        icon("Animated") {
            stroke { roundRect(10.5f, 5f, 21f, 19f, 2.4f) }
            stroke { moveTo(8f, 6.5f); lineTo(5.5f, 12f); lineTo(8f, 17.5f) }
            stroke { moveTo(4.5f, 8f); lineTo(2.5f, 12f); lineTo(4.5f, 16f) }
        }
    }

    val Import: ImageVector by lazy {
        icon("Import") {
            stroke { moveTo(8f, 4f); horizontalLineTo(6.5f); arcTo(2.5f, 2.5f, 0f, false, false, 4f, 6.5f); verticalLineTo(17.5f); arcTo(2.5f, 2.5f, 0f, false, false, 6.5f, 20f); horizontalLineTo(17.5f); arcTo(2.5f, 2.5f, 0f, false, false, 20f, 17.5f); verticalLineTo(6.5f); arcTo(2.5f, 2.5f, 0f, false, false, 17.5f, 4f); horizontalLineTo(16f) }
            stroke { line(12f, 3f, 12f, 13.5f) }
            stroke { moveTo(8.5f, 10.2f); lineTo(12f, 13.7f); lineTo(15.5f, 10.2f) }
        }
    }

    val SelectAll: ImageVector by lazy {
        icon("SelectAll") {
            stroke { moveTo(8f, 3.5f); horizontalLineTo(6f); arcTo(2.5f, 2.5f, 0f, false, false, 3.5f, 6f); verticalLineTo(8f) }
            stroke { moveTo(16f, 3.5f); horizontalLineTo(18f); arcTo(2.5f, 2.5f, 0f, false, true, 20.5f, 6f); verticalLineTo(8f) }
            stroke { moveTo(20.5f, 16f); verticalLineTo(18f); arcTo(2.5f, 2.5f, 0f, false, true, 18f, 20.5f); horizontalLineTo(16f) }
            stroke { moveTo(8f, 20.5f); horizontalLineTo(6f); arcTo(2.5f, 2.5f, 0f, false, true, 3.5f, 18f); verticalLineTo(16f) }
            stroke(1.8f) { moveTo(8.8f, 16f); lineTo(12f, 7.5f); lineTo(15.2f, 16f) }
            stroke(1.8f) { line(9.9f, 13.2f, 14.1f, 13.2f) }
        }
    }

    val Translate: ImageVector by lazy {
        icon("Translate") {
            stroke { roundRect(3f, 4f, 14.5f, 15f, 2.6f) }
            stroke { moveTo(8.2f, 15f); lineTo(8.2f, 17.5f); lineTo(5.6f, 15f) }
            stroke(1.6f) { line(5.4f, 8f, 11.8f, 8f) }
            stroke(1.6f) { line(8.6f, 6.4f, 8.6f, 8f) }
            stroke(1.6f) { moveTo(6.4f, 8f); quadTo(7.6f, 11f, 11f, 12f) }
            stroke(1.6f) { moveTo(10.8f, 8f); quadTo(10f, 10.8f, 6.6f, 12.2f) }
            stroke { roundRect(11.5f, 10f, 21f, 20f, 2.6f) }
            stroke(1.6f) { moveTo(13.8f, 18f); lineTo(16.25f, 12.2f); lineTo(18.7f, 18f) }
            stroke(1.6f) { line(14.7f, 16f, 17.8f, 16f) }
        }
    }

    val WebSearch: ImageVector by lazy {
        icon("WebSearch") {
            stroke { circle(12f, 12f, 9f) }
            stroke(1.6f) { circle(11.2f, 11.2f, 3.6f) }
            stroke(1.8f) { line(13.9f, 13.9f, 16.8f, 16.8f) }
        }
    }

    val Grabber: ImageVector by lazy {
        icon("Grabber") {
            stroke(1.5f) { line(4f, 8f, 20f, 8f) }
            stroke(1.5f) { line(4f, 12f, 20f, 12f) }
            stroke(1.5f) { line(4f, 16f, 20f, 16f) }
        }
    }

    val all: List<Pair<String, ImageVector>>
        get() = listOf(
            "Library" to Library, "LibraryFill" to LibraryFill, "Photo" to Photo,
            "Collections" to Collections, "CollectionsFill" to CollectionsFill, "Search" to Search,
            "Filter" to Filter, "Ellipsis" to Ellipsis, "ChevronRight" to ChevronRight, "ChevronRightHeavy" to ChevronRightHeavy,
            "ChevronLeft" to ChevronLeft, "ChevronDown" to ChevronDown, "ChevronUp" to ChevronUp,
            "Share" to Share, "Heart" to Heart, "HeartFill" to HeartFill, "Info" to Info,
            "Adjust" to Adjust, "Trash" to Trash, "Play" to Play, "PlayFill" to PlayFill,
            "Pause" to Pause, "PauseFill" to PauseFill, "BackwardFill" to BackwardFill, "ForwardFill" to ForwardFill, "Close" to Close, "Checkmark" to Checkmark,
            "Plus" to Plus, "Person" to Person, "PersonFill" to PersonFill, "People" to People,
            "Map" to Map, "Eye" to Eye, "EyeSlash" to EyeSlash, "Lock" to Lock, "LockFill" to LockFill,
            "Grid2x2" to Grid2x2, "Grid2x2Fill" to Grid2x2Fill, "Grid3x3Fill" to Grid3x3Fill,
            "Grid1x2Fill" to Grid1x2Fill, "Live" to Live, "Video" to Video, "VideoFill" to VideoFill,
            "Camera" to Camera, "CameraFill" to CameraFill, "Brightness" to Brightness,
            "Pencil" to Pencil, "Folder" to Folder, "Clock" to Clock, "Location" to Location,
            "Star" to Star, "StarFill" to StarFill, "Rotate" to Rotate, "Crop" to Crop,
            "MagicWand" to MagicWand, "Speaker" to Speaker, "SpeakerSlash" to SpeakerSlash,
            "MusicNote" to MusicNote, "Sort" to Sort, "ZoomIn" to ZoomIn, "ZoomOut" to ZoomOut,
            "AspectRatio" to AspectRatio, "Minus" to Minus, "Copy" to Copy,
            "PictureInPicture" to PictureInPicture, "OpenExternal" to OpenExternal,
            "AddToAlbum" to AddToAlbum, "Selfie" to Selfie, "Panorama" to Panorama, "ScreenRecording" to ScreenRecording,
            "Animated" to Animated, "Import" to Import, "Grabber" to Grabber,
            "TextScan" to TextScan, "SelectAll" to SelectAll, "Translate" to Translate, "WebSearch" to WebSearch,
        )
}
