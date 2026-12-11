package io.github.shovelcheco2.lume.core.media.edit.render

import io.github.shovelcheco2.lume.core.media.edit.Adjustment
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

data class EditUniforms(
    val width: Float,
    val height: Float,
    val sharpen: Float,
    val definition: Float,
    val noise: Float,
    val smallRadius: Float,
    val whiteBalance: FloatArray,
    val exposureGain: Float,
    val tone: ToneParams,
    val saturation: Float,
    val vibrance: Float,
    val vignette: Float,
    val look: FilterLook,
    val lookAmount: Float,
) {
    val usesNeighborhood: Boolean get() = sharpen > 0f || noise > 0f

    val isIdentity: Boolean
        get() = sharpen == 0f && definition == 0f && noise == 0f && whiteBalance.contentEquals(WhiteBalance.Identity) &&
            exposureGain == 1f && tone.isIdentity && saturation == 1f && vibrance == 0f && vignette == 0f &&
            lookAmount == 0f

    override fun equals(other: Any?): Boolean =
        other is EditUniforms && width == other.width && height == other.height && sharpen == other.sharpen &&
            definition == other.definition && noise == other.noise && smallRadius == other.smallRadius &&
            whiteBalance.contentEquals(other.whiteBalance) && exposureGain == other.exposureGain &&
            tone == other.tone && saturation == other.saturation && vibrance == other.vibrance &&
            vignette == other.vignette && look == other.look && lookAmount == other.lookAmount

    override fun hashCode(): Int = 31 * tone.hashCode() + whiteBalance.contentHashCode() + look.hashCode()

    /**
     * Every float uniform of the edit program with its value, in declaration order. The AGSL program ([EditShader])
     * and its GLSL translation for video ([EditGlsl]) are both fed from this one table. [detailScale] and
     * [toneScale] map pixel positions into the local-mean maps; [hasBase] says whether those maps are bound.
     */
    fun table(
        detailScale: Pair<Float, Float> = 1f to 1f,
        toneScale: Pair<Float, Float> = 1f to 1f,
        hasBase: Boolean = false,
    ): List<Uniform> {
        val w = width.coerceAtLeast(1f)
        val h = height.coerceAtLeast(1f)
        val wb = whiteBalance
        val t = tone
        val lt = look.tone
        return listOf(
            Uniform("iSize", w, h),
            Uniform("detailScale", detailScale.first, detailScale.second),
            Uniform("toneScale", toneScale.first, toneScale.second),
            Uniform("spatial", sharpen, definition, noise, if (hasBase) 1f else 0f),
            Uniform("smallRadius", smallRadius),
            Uniform("wbR", wb[0], wb[1], wb[2]),
            Uniform("wbG", wb[3], wb[4], wb[5]),
            Uniform("wbB", wb[6], wb[7], wb[8]),
            Uniform("exposure", exposureGain),
            Uniform("toneA", t.brilliance, t.highlights, t.shadows, t.contrast),
            Uniform("toneB", t.brightness, t.blackPoint),
            Uniform("colorAdj", saturation, vibrance),
            Uniform("vignette", vignette),
            Uniform("lookToneA", lt.brilliance, lt.highlights, lt.shadows, lt.contrast),
            Uniform("lookToneB", lt.brightness, lt.blackPoint),
            Uniform("lookGain", look.gain.first, look.gain.second, look.gain.third),
            Uniform("lookColor", look.saturation, if (look.mono) 1f else 0f, lookAmount),
            Uniform("lookMonoMix", look.monoMix.first, look.monoMix.second, look.monoMix.third),
            Uniform("lookTint", look.tint.first, look.tint.second, look.tint.third),
            Uniform("lookShadowTint", look.shadowTint.first, look.shadowTint.second, look.shadowTint.third),
        )
    }

    class Uniform(val name: String, vararg val values: Float)

    companion object {
        const val EXPOSURE_STOPS = 1.5f

        fun from(recipe: EditRecipe, auto: AutoTone, width: Float, height: Float): EditUniforms {
            val a = recipe.value(Adjustment.AUTO)
            fun v(adj: Adjustment, autoPart: Float = 0f) = (recipe.value(adj) + a * autoPart).coerceIn(-1f, 1f)
            val short = max(1f, min(width, height))
            return EditUniforms(
                width = width,
                height = height,
                sharpen = 1.6f * recipe.value(Adjustment.SHARPNESS),
                definition = 0.8f * recipe.value(Adjustment.DEFINITION),
                noise = recipe.value(Adjustment.NOISE_REDUCTION),
                smallRadius = max(1, (short / 1500f).roundToInt()).toFloat(),
                whiteBalance = WhiteBalance.matrix(recipe.value(Adjustment.WARMTH), recipe.value(Adjustment.TINT)),
                exposureGain = 2f.pow(EXPOSURE_STOPS * v(Adjustment.EXPOSURE, auto.exposure)),
                tone = ToneParams(
                    brilliance = v(Adjustment.BRILLIANCE),
                    highlights = v(Adjustment.HIGHLIGHTS, auto.highlights),
                    shadows = v(Adjustment.SHADOWS, auto.shadows),
                    contrast = v(Adjustment.CONTRAST, auto.contrast),
                    brightness = v(Adjustment.BRIGHTNESS, auto.brightness),
                    blackPoint = v(Adjustment.BLACK_POINT, auto.blackPoint),
                ),
                saturation = 1f + recipe.value(Adjustment.SATURATION),
                vibrance = v(Adjustment.VIBRANCE, auto.vibrance),
                vignette = recipe.value(Adjustment.VIGNETTE),
                look = FilterLook.of(recipe.filter),
                lookAmount = if (recipe.hasFilter) recipe.filterIntensity else 0f,
            )
        }
    }
}
