package io.github.shovelcheco2.lume.core.media.edit.render

import io.github.shovelcheco2.lume.core.media.edit.FilterId

/**
 * One filter's look, applied in this order: channel [gain], [mono] mix to grey with [monoMix] weights, the [tone]
 * curve, [saturation] about the pixel's luminance, then [tint] over all but the blacks and [shadowTint] in the deep
 * shadows. Values were matched against iOS 26 renders of one photo (ui/iphone-usuario/editor, IMG_0259 to 0268).
 */
data class FilterLook(
    val tone: ToneParams = ToneParams.None,
    val saturation: Float = 1f,
    val gain: Triple<Float, Float, Float> = Triple(1f, 1f, 1f),
    val mono: Boolean = false,
    val monoMix: Triple<Float, Float, Float> = Triple(0.30f, 0.59f, 0.11f),
    val tint: Triple<Float, Float, Float> = Triple(0f, 0f, 0f),
    val shadowTint: Triple<Float, Float, Float> = Triple(0f, 0f, 0f),
) {
    companion object {
        private val Mix = Triple(0.3f, 0.6f, 0.1f)

        // iOS lifts the blacks of the warm and cool looks into a deep red or navy, which a plain gain cannot do.
        val Table: Map<FilterId, FilterLook> = mapOf(
            FilterId.ORIGINAL to FilterLook(),
            FilterId.VIVID to FilterLook(
                ToneParams(highlights = -0.45f, contrast = 0.55f, brightness = 0.85f, blackPoint = 0.35f),
                saturation = 1.05f,
            ),
            FilterId.VIVID_WARM to FilterLook(
                ToneParams(highlights = -0.12f, contrast = 0.4f, brightness = 0.55f, blackPoint = 0.3f),
                saturation = 0.85f,
                gain = Triple(1.1f, 1f, 0.91f),
                shadowTint = Triple(0.08f, -0.02f, -0.02f),
            ),
            FilterId.VIVID_COOL to FilterLook(
                ToneParams(shadows = -0.08f, contrast = 0.48f, brightness = 0.62f, blackPoint = 0.3f),
                gain = Triple(0.945f, 1f, 1.055f),
                shadowTint = Triple(-0.03f, 0.01f, 0.11f),
            ),
            FilterId.DRAMATIC to FilterLook(
                ToneParams(contrast = 0.5f, brightness = 0.1f, blackPoint = 0.1f),
                saturation = 0.95f,
                shadowTint = Triple(0.01f, 0.01f, 0.03f),
            ),
            FilterId.DRAMATIC_WARM to FilterLook(
                ToneParams(shadows = -0.2f, contrast = 0.62f, brightness = -0.1f, blackPoint = 0.2f),
                saturation = 0.94f,
                gain = Triple(1f, 1f, 0.88f),
                shadowTint = Triple(0.07f, -0.01f, -0.01f),
            ),
            FilterId.DRAMATIC_COOL to FilterLook(
                ToneParams(shadows = -0.08f, contrast = 0.46f, brightness = 0.03f, blackPoint = 0.05f),
                saturation = 0.95f,
                gain = Triple(0.975f, 1f, 1.03f),
                shadowTint = Triple(0f, 0.01f, 0.07f),
            ),
            FilterId.MONO to FilterLook(
                ToneParams(highlights = 0.55f, shadows = 0.1f, contrast = 0.3f, brightness = 0.1f, blackPoint = 0.1f),
                mono = true,
                monoMix = Mix,
            ),
            FilterId.SILVERTONE to FilterLook(
                ToneParams(highlights = 0.68f, contrast = 0.7f, brightness = 0.85f, blackPoint = 0.6f),
                mono = true,
                monoMix = Mix,
                tint = Triple(0.025f, 0.01f, -0.025f),
            ),
            FilterId.NOIR to FilterLook(
                ToneParams(highlights = 0.2f, contrast = 1f, brightness = 0.22f),
                mono = true,
                monoMix = Triple(0.4f, 0.5f, 0.1f),
            ),
        )

        fun of(id: FilterId): FilterLook = Table.getValue(id)
    }
}
