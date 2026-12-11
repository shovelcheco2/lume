package io.github.shovelcheco2.lume.core.media.edit

/**
 * The editor's adjustments in carousel order. Values live in -1..1 (0 = untouched); the [positiveOnly] ones in 0..1.
 * [key] is the stable name written to the database: never rename it.
 */
enum class Adjustment(val key: String, val positiveOnly: Boolean = false) {
    AUTO("auto"),
    EXPOSURE("exposure"),
    BRILLIANCE("brilliance"),
    HIGHLIGHTS("highlights"),
    SHADOWS("shadows"),
    CONTRAST("contrast"),
    BRIGHTNESS("brightness"),
    BLACK_POINT("blackPoint"),
    SATURATION("saturation"),
    VIBRANCE("vibrance"),
    WARMTH("warmth"),
    TINT("tint"),
    SHARPNESS("sharpness", positiveOnly = true),
    DEFINITION("definition", positiveOnly = true),
    NOISE_REDUCTION("noiseReduction", positiveOnly = true),
    VIGNETTE("vignette"),
    ;

    val min: Float get() = if (positiveOnly) 0f else -1f

    companion object {
        private val byKey = entries.associateBy { it.key }
        fun ofKey(key: String): Adjustment? = byKey[key]
    }
}

enum class FilterId(val key: String) {
    ORIGINAL("original"),
    VIVID("vivid"),
    VIVID_WARM("vividWarm"),
    VIVID_COOL("vividCool"),
    DRAMATIC("dramatic"),
    DRAMATIC_WARM("dramaticWarm"),
    DRAMATIC_COOL("dramaticCool"),
    MONO("mono"),
    SILVERTONE("silvertone"),
    NOIR("noir"),
    ;

    companion object {
        private val byKey = entries.associateBy { it.key }
        fun ofKey(key: String): FilterId? = byKey[key]
    }
}

enum class AspectRatio(val key: String, val long: Int, val short: Int) {
    ORIGINAL("original", 0, 0),
    FREEFORM("freeform", 0, 0),
    SQUARE("square", 1, 1),
    WALLPAPER("wallpaper", 0, 0),
    R16_9("16:9", 16, 9),
    R5_4("5:4", 5, 4),
    R7_5("7:5", 7, 5),
    R4_3("4:3", 4, 3),
    R5_3("5:3", 5, 3),
    R3_2("3:2", 3, 2),
    ;

    companion object {
        private val byKey = entries.associateBy { it.key }
        fun ofKey(key: String): AspectRatio? = byKey[key]
    }
}

data class CropState(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f,
    val straighten: Float = 0f,
    val vertical: Float = 0f,
    val horizontal: Float = 0f,
    val quarterTurns: Int = 0,
    val flipHorizontal: Boolean = false,
    val aspect: AspectRatio = AspectRatio.FREEFORM,
    val aspectLandscape: Boolean = false,
) {
    val isIdentity: Boolean
        get() = left == 0f && top == 0f && right == 1f && bottom == 1f && straighten == 0f && vertical == 0f &&
            horizontal == 0f && quarterTurns == 0 && !flipHorizontal && aspect == AspectRatio.FREEFORM

    companion object {
        val None = CropState()
    }
}

data class MotionEdit(
    val keyFrameUs: Long? = null,
    val trimStartUs: Long? = null,
    val trimEndUs: Long? = null,
    val muted: Boolean = false,
    val liveOff: Boolean = false,
) {
    val isIdentity: Boolean
        get() = keyFrameUs == null && trimStartUs == null && trimEndUs == null && !muted && !liveOff

    companion object {
        val None = MotionEdit()
    }
}

class EditRecipe private constructor(
    val adjustments: Map<Adjustment, Float>,
    val filter: FilterId,
    val filterIntensity: Float,
    val crop: CropState,
    val motion: MotionEdit,
    val markup: Markup,
) {
    fun value(adjustment: Adjustment): Float = adjustments[adjustment] ?: 0f

    val isIdentity: Boolean
        get() = adjustments.isEmpty() && filter == FilterId.ORIGINAL && crop.isIdentity && motion.isIdentity &&
            markup.isEmpty

    val hasAdjustments: Boolean get() = adjustments.isNotEmpty()
    val hasFilter: Boolean get() = filter != FilterId.ORIGINAL
    val hasMarkup: Boolean get() = !markup.isEmpty

    fun with(adjustment: Adjustment, value: Float): EditRecipe =
        copy(adjustments = adjustments + (adjustment to value))

    fun copy(
        adjustments: Map<Adjustment, Float> = this.adjustments,
        filter: FilterId = this.filter,
        filterIntensity: Float = this.filterIntensity,
        crop: CropState = this.crop,
        motion: MotionEdit = this.motion,
        markup: Markup = this.markup,
    ): EditRecipe = of(adjustments, filter, filterIntensity, crop, motion, markup)

    override fun equals(other: Any?): Boolean =
        other is EditRecipe && adjustments == other.adjustments && filter == other.filter &&
            filterIntensity == other.filterIntensity && crop == other.crop && motion == other.motion &&
            markup == other.markup

    override fun hashCode(): Int {
        var h = adjustments.hashCode()
        h = 31 * h + filter.hashCode()
        h = 31 * h + filterIntensity.hashCode()
        h = 31 * h + crop.hashCode()
        h = 31 * h + motion.hashCode()
        h = 31 * h + markup.hashCode()
        return h
    }

    override fun toString(): String = "EditRecipe(${EditRecipeCodec.encode(this)})"

    companion object {
        val Empty = EditRecipe(emptyMap(), FilterId.ORIGINAL, 1f, CropState.None, MotionEdit.None, Markup.Empty)

        fun of(
            adjustments: Map<Adjustment, Float> = emptyMap(),
            filter: FilterId = FilterId.ORIGINAL,
            filterIntensity: Float = 1f,
            crop: CropState = CropState.None,
            motion: MotionEdit = MotionEdit.None,
            markup: Markup = Markup.Empty,
        ): EditRecipe = EditRecipe(
            adjustments = adjustments
                .mapValues { (a, v) -> v.coerceIn(a.min, 1f) }
                .filterValues { it != 0f && !it.isNaN() },
            filter = filter,
            filterIntensity = filterIntensity.coerceIn(0f, 1f),
            crop = crop.copy(quarterTurns = Math.floorMod(crop.quarterTurns, 4), straighten = crop.straighten.coerceIn(-45f, 45f)),
            motion = motion,
            markup = markup,
        )
    }
}
