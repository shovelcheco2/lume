package io.github.shovelcheco2.lume.core.media.edit

/**
 * Text form of an [EditRecipe] for the database: `key=value` pairs joined by `;`, only for values that differ from
 * the default. Unknown keys are skipped and missing keys take their defaults, so recipes written by an older or newer
 * build still open; [VERSION] only changes when a key's meaning does.
 */
object EditRecipeCodec {
    const val VERSION = 1

    private const val ADJUST = "a."

    fun encode(recipe: EditRecipe): String = buildList {
        add("v=$VERSION")
        Adjustment.entries.forEach { a -> recipe.adjustments[a]?.let { add("$ADJUST${a.key}=${num(it)}") } }
        if (recipe.filter != FilterId.ORIGINAL) add("f=${recipe.filter.key}")
        if (recipe.filterIntensity != 1f) add("fi=${num(recipe.filterIntensity)}")
        val c = recipe.crop
        if (c.left != 0f || c.top != 0f || c.right != 1f || c.bottom != 1f) {
            add("c=${num(c.left)},${num(c.top)},${num(c.right)},${num(c.bottom)}")
        }
        if (c.straighten != 0f) add("cs=${num(c.straighten)}")
        if (c.vertical != 0f) add("cv=${num(c.vertical)}")
        if (c.horizontal != 0f) add("ch=${num(c.horizontal)}")
        if (c.quarterTurns != 0) add("cq=${c.quarterTurns}")
        if (c.flipHorizontal) add("cf=1")
        if (c.aspect != AspectRatio.FREEFORM) add("ca=${c.aspect.key}")
        if (c.aspectLandscape) add("cl=1")
        val m = recipe.motion
        m.keyFrameUs?.let { add("mk=$it") }
        m.trimStartUs?.let { add("ms=$it") }
        m.trimEndUs?.let { add("me=$it") }
        if (m.muted) add("mm=1")
        if (m.liveOff) add("mo=1")
        if (recipe.hasMarkup) add("mu=${MarkupCodec.encode(recipe.markup)}")
    }.joinToString(";")

    fun decode(text: String): EditRecipe {
        val fields = text.split(';').mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq <= 0) null else part.substring(0, eq).trim() to part.substring(eq + 1).trim()
        }.toMap()

        val adjustments = fields.mapNotNull { (k, v) ->
            if (!k.startsWith(ADJUST)) return@mapNotNull null
            val a = Adjustment.ofKey(k.removePrefix(ADJUST)) ?: return@mapNotNull null
            v.toFloatOrNull()?.let { a to it }
        }.toMap()

        val rect = fields["c"]?.split(',')?.mapNotNull { it.toFloatOrNull() }?.takeIf { it.size == 4 }
        val crop = CropState(
            left = rect?.get(0) ?: 0f,
            top = rect?.get(1) ?: 0f,
            right = rect?.get(2) ?: 1f,
            bottom = rect?.get(3) ?: 1f,
            straighten = fields.float("cs", 0f),
            vertical = fields.float("cv", 0f),
            horizontal = fields.float("ch", 0f),
            quarterTurns = fields["cq"]?.toIntOrNull() ?: 0,
            flipHorizontal = fields["cf"] == "1",
            aspect = fields["ca"]?.let(AspectRatio::ofKey) ?: AspectRatio.FREEFORM,
            aspectLandscape = fields["cl"] == "1",
        )
        val motion = MotionEdit(
            keyFrameUs = fields["mk"]?.toLongOrNull(),
            trimStartUs = fields["ms"]?.toLongOrNull(),
            trimEndUs = fields["me"]?.toLongOrNull(),
            muted = fields["mm"] == "1",
            liveOff = fields["mo"] == "1",
        )
        return EditRecipe.of(
            adjustments = adjustments,
            filter = fields["f"]?.let(FilterId::ofKey) ?: FilterId.ORIGINAL,
            filterIntensity = fields.float("fi", 1f),
            crop = crop,
            motion = motion,
            markup = fields["mu"]?.let(MarkupCodec::decode) ?: Markup.Empty,
        )
    }

    private fun Map<String, String>.float(key: String, default: Float): Float =
        this[key]?.toFloatOrNull()?.takeIf { it.isFinite() } ?: default

    // Float.toString is locale independent and round-trips exactly.
    private fun num(v: Float): String = v.toString()
}
