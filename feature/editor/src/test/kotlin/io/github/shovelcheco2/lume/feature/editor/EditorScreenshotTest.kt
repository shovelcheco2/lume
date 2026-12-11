package io.github.shovelcheco2.lume.feature.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.edit.Adjustment
import io.github.shovelcheco2.lume.core.media.edit.CropState
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import io.github.shovelcheco2.lume.core.media.edit.FilterId
import io.github.shovelcheco2.lume.core.media.edit.MotionEdit
import io.github.shovelcheco2.lume.core.media.edit.MotionTimeline
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "b+pt+BR-w402dp-h874dp-xxhdpi")
class EditorScreenshotTest {
    @get:Rule
    val compose = createComposeRule()

    private fun snap(name: String, dark: Boolean, tool: EditorTool, saved: EditRecipe = EditRecipe.Empty, edit: EditRecipe? = null, live: Boolean = false, clip: LiveClip? = null) {
        compose.setContent {
            LumeTheme(darkTheme = dark) {
                val session = remember { EditSession(saved).also { s -> edit?.let(s::apply) } }
                EditorScreen(
                    session = session,
                    aspect = 4f / 3f,
                    isLive = live,
                    photo = FakePhoto,
                    menu = EditorMenuActions(copy = {}, paste = null),
                    onCancel = {},
                    onDone = {},
                    initialTool = tool,
                    live = clip,
                )
            }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNode(isRoot()).captureRoboImage("build/outputs/roborazzi/editor_$name${if (dark) "_dark" else ""}.png")
    }

    @Test fun adjust() = snap("adjust", false, EditorTool.ADJUST)
    @Test fun adjustDark() = snap("adjust", true, EditorTool.ADJUST)

    @Test fun adjusted() = snap("adjusted", true, EditorTool.ADJUST, edit = Edited)
    @Test fun adjustedLight() = snap("adjusted", false, EditorTool.ADJUST, edit = Edited)

    @Test fun filters() = snap("filters", true, EditorTool.FILTERS, edit = EditRecipe.of(filter = FilterId.DRAMATIC))
    @Test fun crop() = snap("crop", true, EditorTool.CROP, edit = EditRecipe.of(crop = CropState(straighten = 8f)))
    @Test fun live() = snap("live", true, EditorTool.LIVE, live = true)
    @Test fun liveLight() = snap("live", false, EditorTool.ADJUST, live = true)

    @Test fun liveFrames() = snap("live_frames", true, EditorTool.LIVE, live = true, clip = LiveClip(FakeFrames, 1_500_000))

    @Test fun liveTrimmedScrubbed() = snap(
        "live_trimmed",
        true,
        EditorTool.LIVE,
        edit = EditRecipe.of(motion = MotionEdit(trimStartUs = 450_000, trimEndUs = 2_400_000, muted = true)),
        live = true,
        clip = LiveClip(FakeFrames, 1_500_000).apply { playheadUs = 2_100_000 },
    )
}

private val Edited = EditRecipe.Empty
    .with(Adjustment.EXPOSURE, 0.38f)
    .with(Adjustment.AUTO, 0.4f)
    .with(Adjustment.BRILLIANCE, -0.3f)
    .with(Adjustment.VIGNETTE, 0.4f)

private object FakeFrames : LiveFrames {
    override val durationUs = 3_000_000L
    override val aspect = 4f / 3f

    private fun at(timeUs: Long, h: Int): ImageBitmap {
        val w = (h * aspect).toInt()
        val bitmap = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val hue = 360f * timeUs / durationUs
        bitmap.eraseColor(android.graphics.Color.HSVToColor(floatArrayOf(hue, 0.6f, 0.8f)))
        return bitmap.asImageBitmap()
    }

    override suspend fun strip(count: Int, heightPx: Int) = MotionTimeline.stripTimesUs(durationUs, count).map { at(it, heightPx) }
    override suspend fun frame(timeUs: Long, maxPx: Int) = at(timeUs, maxPx * 3 / 4)
}

private val FakePhoto: EditorPhoto = { recipe, _, modifier ->
    Box(
        modifier.editPreview(recipe, null).drawBehind {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF6FA8DC), Color(0xFF38761D))))
            drawCircle(Color(0xFFFFD966), size.minDimension * 0.15f, Offset(size.width * 0.7f, size.height * 0.3f))
            drawRect(Color(0xFF85200C), topLeft = Offset(size.width * 0.1f, size.height * 0.6f), size = size.copy(width = size.width * 0.3f, height = size.height * 0.3f))
        },
    )
}
