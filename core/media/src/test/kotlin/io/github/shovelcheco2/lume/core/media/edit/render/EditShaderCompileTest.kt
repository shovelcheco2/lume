package io.github.shovelcheco2.lume.core.media.edit.render

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RuntimeShader
import io.github.shovelcheco2.lume.core.media.edit.Adjustment
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import io.github.shovelcheco2.lume.core.media.edit.FilterId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** Robolectric's native graphics run the real AGSL through Skia, so the GPU program is checked here too. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class EditShaderCompileTest {
    private val colors = intArrayOf(
        Color.rgb(20, 20, 20), Color.rgb(205, 144, 114), Color.rgb(85, 113, 98),
        Color.rgb(175, 181, 195), Color.rgb(240, 235, 230), Color.rgb(60, 90, 200),
    )

    @Test
    fun programCompiles() {
        RuntimeShader(EDIT_SHADER_SOURCE)
    }

    @Test(expected = IllegalArgumentException::class)
    fun brokenProgramIsRejected() {
        RuntimeShader(EDIT_SHADER_SOURCE.replace("float luma(", "flot luma("))
    }

    @Test
    fun identityCopiesTheSource() {
        val src = Bitmap.createBitmap(colors, 6, 1, Bitmap.Config.ARGB_8888)
        val out = EditRenderer.render(src, EditRecipe.Empty)
        for (x in 0 until 6) assertEquals(colors[x], out.getPixel(x, 0))
    }

    @Test
    fun shaderMatchesReference() {
        val src = Bitmap.createBitmap(colors, 6, 1, Bitmap.Config.ARGB_8888)
        val image = EditImage.from(src)
        val recipes = FilterId.entries.map { EditRecipe.of(filter = it, filterIntensity = 0.8f) } +
            listOf(
                Adjustment.EXPOSURE, Adjustment.HIGHLIGHTS, Adjustment.SHADOWS, Adjustment.CONTRAST, Adjustment.BRIGHTNESS,
                Adjustment.BLACK_POINT, Adjustment.SATURATION, Adjustment.VIBRANCE, Adjustment.WARMTH, Adjustment.TINT,
            ).flatMap { a -> listOf(0.7f, -0.6f).map { EditRecipe.Empty.with(a, it) } } +
            EditRecipe.Empty.with(Adjustment.AUTO, 1f) +
            EditRecipe.of(
                mapOf(Adjustment.EXPOSURE to 0.3f, Adjustment.CONTRAST to 0.4f, Adjustment.WARMTH to -0.3f, Adjustment.VIBRANCE to 0.5f),
                filter = FilterId.DRAMATIC_WARM,
            )
        for (recipe in recipes) {
            val out = EditRenderer.render(src, recipe, image)
            val u = EditUniforms.from(recipe, image.auto, 6f, 1f)
            for (x in 0 until 6) {
                val c = colors[x]
                val want = EditPixel.apply(floatArrayOf(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f), u)
                val got = out.getPixel(x, 0)
                val diff = maxOf(
                    abs(Color.red(got) - want[0] * 255f),
                    abs(Color.green(got) - want[1] * 255f),
                    abs(Color.blue(got) - want[2] * 255f),
                )
                assertTrue("$recipe at $x: got ${Integer.toHexString(got)} want ${want.toList()}", diff <= 4f)
            }
        }
    }

    @Test
    fun sharpnessRaisesEdgeContrast() {
        val w = 16
        val src = Bitmap.createBitmap(IntArray(w * w) { if (it % w < w / 2) Color.rgb(90, 90, 90) else Color.rgb(160, 160, 160) }, w, w, Bitmap.Config.ARGB_8888)
        val out = EditRenderer.render(src, EditRecipe.Empty.with(Adjustment.SHARPNESS, 1f))
        assertTrue(Color.red(out.getPixel(w / 2 - 1, 8)) < 90)
        assertTrue(Color.red(out.getPixel(w / 2, 8)) > 160)
        assertEquals(90, Color.red(out.getPixel(2, 8)))
        val smooth = EditRenderer.render(src, EditRecipe.Empty.with(Adjustment.NOISE_REDUCTION, 1f))
        assertEquals("edges survive noise reduction", 90f, Color.red(smooth.getPixel(w / 2 - 1, 8)).toFloat(), 6f)
    }

    @Test
    fun brillianceLiftsADarkArea() {
        val src = Bitmap.createBitmap(IntArray(64) { Color.rgb(40, 40, 40) }, 8, 8, Bitmap.Config.ARGB_8888)
        val out = EditRenderer.render(src, EditRecipe.Empty.with(Adjustment.BRILLIANCE, 1f))
        assertTrue(Color.red(out.getPixel(4, 4)) > 55)
    }

    @Test
    fun tilesJoinWithoutSeams() {
        val w = 37
        val h = 23
        val src = Bitmap.createBitmap(
            IntArray(w * h) { i -> Color.rgb((i % w) * 6, (i / w) * 10, if ((i % w + i / w) % 3 == 0) 200 else 40) },
            w,
            h,
            Bitmap.Config.ARGB_8888,
        )
        val recipe = EditRecipe.of(
            mapOf(Adjustment.SHARPNESS to 1f, Adjustment.NOISE_REDUCTION to 0.5f, Adjustment.VIGNETTE to 0.8f, Adjustment.BRILLIANCE to 0.5f),
            filter = FilterId.VIVID,
        )
        val image = EditImage.from(src)
        val whole = EditRenderer.render(src, recipe, image, tile = 4096)
        val tiled = EditRenderer.render(src, recipe, image, tile = 8)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val a = whole.getPixel(x, y)
                val b = tiled.getPixel(x, y)
                val diff = maxOf(abs(Color.red(a) - Color.red(b)), abs(Color.green(a) - Color.green(b)), abs(Color.blue(a) - Color.blue(b)))
                assertTrue("($x, $y) ${Integer.toHexString(a)} vs ${Integer.toHexString(b)}", diff <= 1)
            }
        }
    }

    @Test
    fun exportKeepsThePreviewAuto() {
        val src = Bitmap.createBitmap(IntArray(64) { if (it < 32) Color.rgb(10, 10, 10) else Color.rgb(90, 90, 90) }, 8, 8, Bitmap.Config.ARGB_8888)
        val whole = EditImage.from(src)
        val crop = Bitmap.createBitmap(src, 0, 4, 8, 4)
        assertEquals(whole.auto, EditImage.from(crop).withAutoOf(whole).auto)
    }
}
