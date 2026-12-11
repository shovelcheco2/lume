package io.github.shovelcheco2.lume.core.media.memories

import io.github.shovelcheco2.lume.core.media.model.MediaFilter

enum class MemoryKind {
    OnThisDay,
    Trip,
    Weekend,
    Month,
    Year,
    Place,
    Holiday,
    Custom,
}

/**
 * Color look of a memory movie. [matrix] is a 4x5 row-major color matrix in the layout of
 * `android.graphics.ColorMatrix` (offsets in 0..255), applied to stills and video frames alike.
 */
enum class MemoryLook(val matrix: FloatArray) {
    Natural(LookMatrices.IDENTITY),
    Warm(LookMatrices.warm()),
    Cool(LookMatrices.cool()),
    Vivid(LookMatrices.saturation(1.35f, contrast = 1.05f)),
    Dramatic(LookMatrices.dramatic()),
    BlackAndWhite(LookMatrices.mono()),
    ;

    val isIdentity: Boolean get() = this == Natural
}

enum class MemoryDuration(val targetMs: kotlin.Long?) {
    Short(30_000L),
    Medium(60_000L),
    Long(120_000L),
    Full(null),
    ;

    val defaultFullVideos: Boolean get() = this == Full
}

enum class MemoryFeedback { None, ShowLess, Never }

sealed interface MemoryMusic {
    data object Auto : MemoryMusic
    data object None : MemoryMusic
    data class BuiltIn(val name: String) : MemoryMusic
    data class Device(val uri: String, val title: String?) : MemoryMusic
}

enum class MemoryEdit(val bit: Int) {
    Title(1), Subtitle(2), Cover(4), Items(8), Music(16), Look(32), Duration(64), FullVideos(128);

    companion object {
        fun fromBits(bits: Int): Set<MemoryEdit> = entries.filterTo(LinkedHashSet()) { bits and it.bit != 0 }
        fun toBits(edits: Set<MemoryEdit>): Int = edits.fold(0) { acc, e -> acc or e.bit }
    }
}

data class Memory(
    val id: Long,
    val key: String,
    val kind: MemoryKind,
    val title: String,
    val subtitle: String?,
    val fromDay: Int,
    val toDay: Int,
    val startDate: Long,
    val endDate: Long,
    val coverId: Long?,
    val keyPhotoIds: List<Long>,
    val music: MemoryMusic,
    val look: MemoryLook,
    val duration: MemoryDuration,
    val fullVideos: Boolean,
    val edits: Set<MemoryEdit>,
    val isFavorite: Boolean,
    val feedback: MemoryFeedback,
    val itemCount: Int,
    val score: Double,
    val createdAt: Long,
    val lastShownAt: Long?,
) {
    val dayRange: MediaFilter.DayRange get() = MediaFilter.DayRange(fromDay, toDay)
}

sealed interface MemoryGenerationState {
    data object Idle : MemoryGenerationState
    data object Running : MemoryGenerationState
    data class Done(val count: Int, val at: Long) : MemoryGenerationState
}

internal object LookMatrices {
    val IDENTITY = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f,
    )

    // Rec. 709 luma weights, as used by ColorMatrix.setSaturation.
    private const val LR = 0.2126f
    private const val LG = 0.7152f
    private const val LB = 0.0722f

    fun saturation(s: Float, contrast: Float = 1f, offset: Float = 0f): FloatArray {
        val inv = 1f - s
        val c = contrast
        val t = 128f * (1f - c) + offset
        return floatArrayOf(
            c * (LR * inv + s), c * LG * inv, c * LB * inv, 0f, t,
            c * LR * inv, c * (LG * inv + s), c * LB * inv, 0f, t,
            c * LR * inv, c * LG * inv, c * (LB * inv + s), 0f, t,
            0f, 0f, 0f, 1f, 0f,
        )
    }

    fun warm(): FloatArray = saturation(1.08f).also {
        it[0] *= 1.08f; it[4] += 8f
        it[6] *= 1.02f
        it[12] *= 0.88f; it[14] -= 6f
    }

    fun cool(): FloatArray = saturation(0.95f).also {
        it[0] *= 0.92f; it[4] -= 4f
        it[12] *= 1.08f; it[14] += 8f
    }

    fun dramatic(): FloatArray = saturation(0.8f, contrast = 1.3f, offset = -12f)

    fun mono(): FloatArray = saturation(0f, contrast = 1.1f)
}
