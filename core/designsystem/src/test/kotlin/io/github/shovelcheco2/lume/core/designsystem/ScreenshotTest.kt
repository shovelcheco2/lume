package io.github.shovelcheco2.lume.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "b+pt+BR-w402dp-h874dp-xxhdpi")
abstract class ScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    fun snap(name: String, dark: Boolean = false, content: @Composable () -> Unit) {
        compose.setContent {
            LumeTheme(darkTheme = dark) {
                Box(Modifier.background(LumeTheme.colors.background)) { content() }
            }
        }
        compose.onNode(isRoot()).captureRoboImage("build/outputs/roborazzi/$name${if (dark) "_dark" else ""}.png")
    }
}
