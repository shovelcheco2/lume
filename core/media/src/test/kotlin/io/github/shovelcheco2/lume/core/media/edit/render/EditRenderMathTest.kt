package io.github.shovelcheco2.lume.core.media.edit.render

import io.github.shovelcheco2.lume.core.media.edit.Adjustment
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import io.github.shovelcheco2.lume.core.media.edit.FilterId
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

class EditRenderMathTest {
    private fun uniforms(recipe: EditRecipe, auto: AutoTone = AutoTone()) = EditUniforms.from(recipe, auto, 400f, 300f)

    private fun px(recipe: EditRecipe, r: Float, g: Float, b: Float, x: Float = 0.5f, y: Float = 0.5f) =
        EditPixel.apply(floatArrayOf(r, g, b), uniforms(recipe), x, y)

    private fun chroma(c: FloatArray) = max(c[0], max(c[1], c[2])) - min(c[0], min(c[1], c[2]))

    @Test
    fun emptyRecipeIsIdentity() {
        val u = uniforms(EditRecipe.Empty)
        assertTrue(u.isIdentity)
        assertArrayEquals(floatArrayOf(0.3f, 0.5f, 0.7f), EditPixel.apply(floatArrayOf(0.3f, 0.5f, 0.7f), u), 1e-6f)
    }

    @Test
    fun everyDialLeavesIdentity() {
        for (a in Adjustment.entries) {
            assertTrue("$a", !uniforms(EditRecipe.Empty.with(a, 0.5f), AutoTone.Default).isIdentity)
        }
        for (f in FilterId.entries - FilterId.ORIGINAL) assertTrue("$f", !uniforms(EditRecipe.of(filter = f)).isIdentity)
    }

    @Test
    fun exposureIsInStops() {
        assertEquals(2f.pow(EditUniforms.EXPOSURE_STOPS), uniforms(EditRecipe.Empty.with(Adjustment.EXPOSURE, 1f)).exposureGain, 1e-5f)
        assertEquals(2f.pow(-0.75f), uniforms(EditRecipe.Empty.with(Adjustment.EXPOSURE, -0.5f)).exposureGain, 1e-5f)
        var last = 0f
        for (v in listOf(-1f, -0.5f, 0f, 0.5f, 1f)) {
            val out = px(EditRecipe.Empty.with(Adjustment.EXPOSURE, v), 0.4f, 0.4f, 0.4f)[1]
            assertTrue("exposure $v", out > last)
            last = out
        }
        assertTrue("highlights roll off instead of clipping", px(EditRecipe.Empty.with(Adjustment.EXPOSURE, 1f), 0.6f, 0.6f, 0.6f)[0] < 1f)
    }

    @Test
    fun toneCurvesMoveTheirRange() {
        assertEquals(0.37f, ToneParams.None.apply(0.37f), 0f)
        val hl = ToneParams(highlights = -1f)
        assertTrue(hl.apply(0.95f) < 0.8f)
        assertEquals(0.1f, hl.apply(0.1f), 0.001f)
        val sh = ToneParams(shadows = 1f)
        assertTrue(sh.apply(0.15f) - 0.15f > 0.08f)
        assertEquals(0.9f, sh.apply(0.9f), 0.001f)
        assertTrue("black stays black", sh.apply(0f) < 0.01f)
        val contrast = ToneParams(contrast = 1f)
        assertEquals(0.5f, contrast.apply(0.5f), 1e-5f)
        assertTrue(contrast.apply(0.2f) < 0.2f && contrast.apply(0.8f) > 0.8f)
        val flat = ToneParams(contrast = -1f)
        assertTrue(flat.apply(0.2f) > 0.2f && flat.apply(0.8f) < 0.8f)
        val bright = ToneParams(brightness = 1f)
        assertTrue(bright.apply(0.4f) > 0.5f)
        assertEquals(0f, bright.apply(0f), 1e-6f)
        assertEquals(1f, bright.apply(1f), 1e-6f)
        assertEquals(0f, ToneParams(blackPoint = 1f).apply(0.1f), 1e-6f)
        assertTrue(ToneParams(blackPoint = -1f).apply(0f) > 0.09f)
        val brilliance = ToneParams(brilliance = 1f)
        assertTrue("lifts a dark area", brilliance.apply(0.15f) > 0.2f)
        assertTrue("holds a bright area", brilliance.apply(0.9f) < 0.9f)
    }

    @Test
    fun toneKeepsHue() {
        val out = px(EditRecipe.Empty.with(Adjustment.SHADOWS, 1f), 0.2f, 0.1f, 0.05f)
        assertEquals(2f, out[0] / out[1], 0.05f)
    }

    @Test
    fun saturationAndVibrance() {
        assertTrue(chroma(px(EditRecipe.Empty.with(Adjustment.SATURATION, -1f), 0.8f, 0.3f, 0.2f)) < 1e-4f)
        assertTrue(chroma(px(EditRecipe.Empty.with(Adjustment.SATURATION, 0.5f), 0.6f, 0.4f, 0.3f)) > 0.3f)
        val vib = EditRecipe.Empty.with(Adjustment.VIBRANCE, 1f)
        val skin = floatArrayOf(0.8f, 0.6f, 0.45f)
        val sky = floatArrayOf(0.45f, 0.6f, 0.8f)
        val skinGain = chroma(px(vib, skin[0], skin[1], skin[2])) / chroma(skin)
        val skyGain = chroma(px(vib, sky[0], sky[1], sky[2])) / chroma(sky)
        assertTrue("skin $skinGain sky $skyGain", skinGain < skyGain && skinGain > 1f)
        val vivid = floatArrayOf(0.9f, 0.1f, 0.1f)
        val dull = floatArrayOf(0.55f, 0.45f, 0.45f)
        val vividGain = chroma(px(vib, vivid[0], vivid[1], vivid[2])) / chroma(vivid)
        val dullGain = chroma(px(vib, dull[0], dull[1], dull[2])) / chroma(dull)
        assertTrue("already saturated colors move less", vividGain < dullGain)
    }

    @Test
    fun whiteBalance() {
        assertArrayEquals(WhiteBalance.Identity, WhiteBalance.matrix(0f, 0f), 0f)
        val (x, y) = WhiteBalance.planckian(6500f)
        assertEquals(0.313f, x, 0.003f)
        assertEquals(0.324f, y, 0.003f)
        val warm = px(EditRecipe.Empty.with(Adjustment.WARMTH, 1f), 0.5f, 0.5f, 0.5f)
        assertTrue(warm[0] > warm[1] && warm[1] > warm[2])
        assertEquals("grey keeps its luminance", 0.5f, EditPixel.luma(warm), 0.02f)
        val cool = px(EditRecipe.Empty.with(Adjustment.WARMTH, -1f), 0.5f, 0.5f, 0.5f)
        assertTrue(cool[2] > cool[0])
        val magenta = px(EditRecipe.Empty.with(Adjustment.TINT, 1f), 0.5f, 0.5f, 0.5f)
        assertTrue(magenta[1] < magenta[0] && magenta[1] < magenta[2])
        val green = px(EditRecipe.Empty.with(Adjustment.TINT, -1f), 0.5f, 0.5f, 0.5f)
        assertTrue(green[1] > green[0] && green[1] > green[2])
    }

    @Test
    fun vignetteDarkensOrLightensCorners() {
        val dark = EditRecipe.Empty.with(Adjustment.VIGNETTE, 1f)
        assertEquals(0.5f, px(dark, 0.5f, 0.5f, 0.5f)[0], 1e-5f)
        assertTrue(px(dark, 0.5f, 0.5f, 0.5f, 0f, 0f)[0] < 0.2f)
        assertTrue(px(EditRecipe.Empty.with(Adjustment.VIGNETTE, -1f), 0.5f, 0.5f, 0.5f, 1f, 1f)[0] > 0.7f)
    }

    @Test
    fun spatialDialsMapToAmounts() {
        val u = uniforms(EditRecipe.of(mapOf(Adjustment.SHARPNESS to 1f, Adjustment.DEFINITION to 0.5f, Adjustment.NOISE_REDUCTION to 0.25f)))
        assertEquals(1.6f, u.sharpen, 1e-6f)
        assertEquals(0.4f, u.definition, 1e-6f)
        assertEquals(0.25f, u.noise, 1e-6f)
        assertEquals(1f, u.smallRadius, 0f)
        assertEquals(3f, EditUniforms.from(EditRecipe.Empty, AutoTone(), 6000f, 4500f).smallRadius, 0f)
    }

    @Test
    fun autoScalesItsTone() {
        val auto = AutoTone(exposure = 0.4f, shadows = 0.5f, contrast = 0.2f, vibrance = 0.15f)
        val half = uniforms(EditRecipe.Empty.with(Adjustment.AUTO, 0.5f), auto)
        assertEquals(2f.pow(EditUniforms.EXPOSURE_STOPS * 0.2f), half.exposureGain, 1e-5f)
        assertEquals(0.25f, half.tone.shadows, 1e-6f)
        val withUser = uniforms(EditRecipe.Empty.with(Adjustment.AUTO, 1f).with(Adjustment.SHADOWS, 0.8f), auto)
        assertEquals("clamped to the dial range", 1f, withUser.tone.shadows, 0f)
        assertTrue(uniforms(EditRecipe.Empty.with(Adjustment.AUTO, 1f), AutoTone()).isIdentity)
    }

    @Test
    fun histogramPercentiles() {
        val bins = IntArray(256).also { it[10] = 50; it[200] = 50 }
        val h = LuminanceHistogram(bins)
        assertEquals(100L, h.total)
        assertEquals(10.5f / 256f, h.percentile(0.25f), 1e-6f)
        assertEquals(200.5f / 256f, h.percentile(0.75f), 1e-6f)
        assertEquals(0.5f, h.fractionAbove(0.5f), 1e-6f)
        val fromPixels = LuminanceHistogram.ofArgb(intArrayOf(0xFFFFFFFF.toInt(), 0xFF000000.toInt(), 0xFF808080.toInt()))
        assertEquals(1, fromPixels.bins[255])
        assertEquals(1, fromPixels.bins[0])
        assertEquals(1, fromPixels.bins[128])
    }

    private fun histogramAround(center: Int, spread: Int) = LuminanceHistogram(
        IntArray(256) { if (abs(it - center) <= spread) 100 else 0 },
    )

    @Test
    fun autoReadsTheHistogram() {
        val dark = AutoTone.from(histogramAround(40, 30))
        assertTrue(dark.exposure > 0.3f && dark.shadows > 0.3f && dark.brightness > 0f)
        val flat = AutoTone.from(histogramAround(128, 40))
        assertTrue(flat.contrast > 0.2f && flat.blackPoint > 0.2f)
        val clipped = AutoTone.from(LuminanceHistogram(IntArray(256) { if (it >= 250) 400 else 30 }))
        assertTrue(clipped.highlights < 0f && clipped.exposure == 0f)
        val balanced = AutoTone.from(LuminanceHistogram(IntArray(256) { 100 }))
        assertEquals(0f, balanced.exposure, 0f)
        assertEquals(0f, balanced.contrast, 0f)
        assertEquals(0f, balanced.blackPoint, 0f)
        assertEquals(AutoTone.Default, AutoTone.from(LuminanceHistogram(IntArray(256))))
    }

    @Test
    fun filterTableCoversEveryFilter() {
        assertEquals(FilterId.entries.toSet(), FilterLook.Table.keys)
        assertEquals(FilterLook(), FilterLook.of(FilterId.ORIGINAL))
    }

    @Test
    fun monochromeFiltersAreGrey() {
        for (f in listOf(FilterId.MONO, FilterId.NOIR)) {
            assertTrue("$f", chroma(px(EditRecipe.of(filter = f), 0.8f, 0.3f, 0.2f)) < 1e-4f)
        }
        val silver = px(EditRecipe.of(filter = FilterId.SILVERTONE), 0.6f, 0.5f, 0.4f)
        assertTrue("silvertone is a warm grey", silver[0] > silver[2] && chroma(silver) < 0.07f)
        val mono = px(EditRecipe.of(filter = FilterId.MONO), 0.8f, 0.6f, 0.2f)
        val noir = px(EditRecipe.of(filter = FilterId.NOIR), 0.8f, 0.6f, 0.2f)
        val monoDark = px(EditRecipe.of(filter = FilterId.MONO), 0.15f, 0.15f, 0.15f)
        val noirDark = px(EditRecipe.of(filter = FilterId.NOIR), 0.15f, 0.15f, 0.15f)
        assertTrue("noir has more contrast", noir[0] - noirDark[0] > mono[0] - monoDark[0])
    }

    @Test
    fun warmAndCoolLooksTintTheBlacks() {
        val warm = px(EditRecipe.of(filter = FilterId.VIVID_WARM), 0f, 0f, 0f)
        val cool = px(EditRecipe.of(filter = FilterId.VIVID_COOL), 0f, 0f, 0f)
        assertTrue(warm[0] > 0.05f && warm[2] < 0.01f)
        assertTrue(cool[2] > 0.08f && cool[0] < 0.01f)
    }

    @Test
    fun filterIntensityBlends() {
        val c = floatArrayOf(0.7f, 0.4f, 0.3f)
        assertArrayEquals(c, px(EditRecipe.of(filter = FilterId.NOIR, filterIntensity = 0f), c[0], c[1], c[2]), 1e-6f)
        val full = px(EditRecipe.of(filter = FilterId.NOIR), c[0], c[1], c[2])
        val half = px(EditRecipe.of(filter = FilterId.NOIR, filterIntensity = 0.5f), c[0], c[1], c[2])
        for (i in 0..2) assertEquals((c[i] + full[i]) / 2f, half[i], 1e-5f)
    }

    @Test
    fun vividLooksResembleIos() {
        val tunic = floatArrayOf(85f, 113f, 98f).map { it / 255f }
        val vivid = px(EditRecipe.of(filter = FilterId.VIVID), tunic[0], tunic[1], tunic[2])
        assertTrue("brighter", EditPixel.luma(vivid) > EditPixel.luma(tunic.toFloatArray()) + 0.05f)
        assertTrue("more colorful", chroma(vivid) > chroma(tunic.toFloatArray()))
    }

    @Test
    fun baseMapsKeepFlatAreas() {
        val flat = FloatArray(12 * 8) { 0.4f }
        assertTrue(EditImage.boxBlur(flat, 12, 8, 2).all { abs(it - 0.4f) < 1e-6f })
        val down = EditImage.areaDownscale(FloatArray(8 * 4) { if (it % 8 < 4) 0f else 1f }, 8, 4, 2, 1)
        assertArrayEquals(floatArrayOf(0f, 1f), down, 1e-6f)
    }
}
