package io.github.shovelcheco2.lume.feature.editor

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.vector.ImageVector
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeEditIcons
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.edit.Adjustment
import io.github.shovelcheco2.lume.core.media.edit.EditRecipe
import kotlin.math.roundToInt

internal sealed interface DialGlyph {
    data class Vector(val icon: ImageVector) : DialGlyph
    data object HueWheel : DialGlyph
    data object HueStripes : DialGlyph
}

internal class Dial(
    val key: String,
    @StringRes val label: Int,
    val glyph: DialGlyph,
    val min: Float,
    val max: Float,
    val unitsPerTick: Float,
    val majorEvery: Float,
    val read: (EditRecipe) -> Float,
    val write: (EditRecipe, Float) -> EditRecipe,
    val filledWhenIdle: Boolean = false,
) {
    fun display(recipe: EditRecipe): Int = read(recipe).roundToInt()
}

internal val AdjustDials: List<Dial> = Adjustment.entries.map { a ->
    Dial(
        key = a.key,
        label = a.label,
        glyph = a.glyph,
        min = a.min * 100f,
        max = 100f,
        unitsPerTick = 5f,
        majorEvery = 50f,
        read = { it.value(a) * 100f },
        write = { r, v -> r.with(a, v / 100f) },
        filledWhenIdle = a == Adjustment.AUTO,
    )
}

internal val CropDials: List<Dial> = listOf(
    Dial(
        key = "straighten", label = R.string.crop_straighten, glyph = DialGlyph.Vector(LumeEditIcons.Straighten),
        min = -45f, max = 45f, unitsPerTick = 1.5f, majorEvery = 15f,
        read = { it.crop.straighten },
        write = { r, v -> r.copy(crop = r.crop.copy(straighten = v)) },
    ),
    Dial(
        key = "vertical", label = R.string.crop_vertical, glyph = DialGlyph.Vector(LumeEditIcons.PerspectiveVertical),
        min = -100f, max = 100f, unitsPerTick = 5f, majorEvery = 50f,
        read = { it.crop.vertical * 100f },
        write = { r, v -> r.copy(crop = r.crop.copy(vertical = v / 100f)) },
    ),
    Dial(
        key = "horizontal", label = R.string.crop_horizontal, glyph = DialGlyph.Vector(LumeEditIcons.PerspectiveHorizontal),
        min = -100f, max = 100f, unitsPerTick = 5f, majorEvery = 50f,
        read = { it.crop.horizontal * 100f },
        write = { r, v -> r.copy(crop = r.crop.copy(horizontal = v / 100f)) },
    ),
)

private val Adjustment.label: Int
    get() = when (this) {
        Adjustment.AUTO -> R.string.adjust_auto
        Adjustment.EXPOSURE -> R.string.adjust_exposure
        Adjustment.BRILLIANCE -> R.string.adjust_brilliance
        Adjustment.HIGHLIGHTS -> R.string.adjust_highlights
        Adjustment.SHADOWS -> R.string.adjust_shadows
        Adjustment.CONTRAST -> R.string.adjust_contrast
        Adjustment.BRIGHTNESS -> R.string.adjust_brightness
        Adjustment.BLACK_POINT -> R.string.adjust_black_point
        Adjustment.SATURATION -> R.string.adjust_saturation
        Adjustment.VIBRANCE -> R.string.adjust_vibrance
        Adjustment.WARMTH -> R.string.adjust_warmth
        Adjustment.TINT -> R.string.adjust_tint
        Adjustment.SHARPNESS -> R.string.adjust_sharpness
        Adjustment.DEFINITION -> R.string.adjust_definition
        Adjustment.NOISE_REDUCTION -> R.string.adjust_noise_reduction
        Adjustment.VIGNETTE -> R.string.adjust_vignette
    }

private val Adjustment.glyph: DialGlyph
    get() = when (this) {
        Adjustment.AUTO -> DialGlyph.Vector(LumeIcons.MagicWand)
        Adjustment.EXPOSURE -> DialGlyph.Vector(LumeEditIcons.Exposure)
        Adjustment.BRILLIANCE -> DialGlyph.Vector(LumeEditIcons.Brilliance)
        Adjustment.HIGHLIGHTS -> DialGlyph.Vector(LumeEditIcons.Highlights)
        Adjustment.SHADOWS -> DialGlyph.Vector(LumeEditIcons.Shadows)
        Adjustment.CONTRAST -> DialGlyph.Vector(LumeEditIcons.Contrast)
        Adjustment.BRIGHTNESS -> DialGlyph.Vector(LumeEditIcons.BrightnessAdjust)
        Adjustment.BLACK_POINT -> DialGlyph.Vector(LumeEditIcons.BlackPoint)
        Adjustment.SATURATION -> DialGlyph.HueWheel
        Adjustment.VIBRANCE -> DialGlyph.HueStripes
        Adjustment.WARMTH -> DialGlyph.Vector(LumeEditIcons.Warmth)
        Adjustment.TINT -> DialGlyph.Vector(LumeEditIcons.Tint)
        Adjustment.SHARPNESS -> DialGlyph.Vector(LumeEditIcons.Sharpness)
        Adjustment.DEFINITION -> DialGlyph.Vector(LumeEditIcons.Definition)
        Adjustment.NOISE_REDUCTION -> DialGlyph.Vector(LumeEditIcons.NoiseReduction)
        Adjustment.VIGNETTE -> DialGlyph.Vector(LumeEditIcons.Vignette)
    }
