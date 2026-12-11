package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import io.github.shovelcheco2.lume.core.media.edit.Markup
import io.github.shovelcheco2.lume.core.media.edit.MarkupShape
import io.github.shovelcheco2.lume.core.media.edit.MarkupStroke
import io.github.shovelcheco2.lume.core.media.edit.MarkupText
import io.github.shovelcheco2.lume.core.media.edit.MarkupTool
import io.github.shovelcheco2.lume.core.media.edit.ShapeKind
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "b+pt+BR-w402dp-h874dp-xxhdpi")
class MarkupScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun snap(name: String, dark: Boolean, markup: Markup) {
        compose.setContent {
            LumeTheme(darkTheme = dark) {
                val session = remember { EditSession(EditRecipe.of(markup = markup)) }
                MarkupScreen(session, 4f / 3f, Photo, onClose = {})
            }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNode(isRoot()).captureRoboImage("build/outputs/roborazzi/markup_$name${if (dark) "_dark" else ""}.png")
    }

    @Test fun empty() = snap("empty", true, Markup.Empty)
    @Test fun drawn() = snap("drawn", true, Drawn)
    @Test fun drawnLight() = snap("drawn", false, Drawn)
}

private val Drawn = Markup(
    listOf(
        MarkupStroke(MarkupTool.HIGHLIGHTER, 0xCCFFD60A.toInt(), 0.03f, floatArrayOf(0.1f, 0.2f, 0.5f, 0.22f, 0.8f, 0.2f)),
        MarkupStroke(MarkupTool.PEN, 0xFFFF3B30.toInt(), 0.008f, floatArrayOf(0.15f, 0.7f, 0.3f, 0.5f, 0.45f, 0.75f, 0.6f, 0.55f)),
        MarkupShape(ShapeKind.ARROW, 0xFF0A84FF.toInt(), 0.006f, 0.6f, 0.9f, 0.85f, 0.6f),
        MarkupShape(ShapeKind.ELLIPSE, 0xFFFFFFFF.toInt(), 0.005f, 0.6f, 0.1f, 0.9f, 0.45f),
        MarkupText("Lume", 0xFFFFFFFF.toInt(), 0.3f, 0.4f, 0.06f),
    ),
)

private val Photo: EditorPhoto = { recipe, _, modifier ->
    Box(
        modifier.editPreview(recipe, null).drawBehind {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF6FA8DC), Color(0xFF38761D))))
            drawCircle(Color(0xFFFFD966), size.minDimension * 0.15f, Offset(size.width * 0.7f, size.height * 0.3f))
        },
    )
}
