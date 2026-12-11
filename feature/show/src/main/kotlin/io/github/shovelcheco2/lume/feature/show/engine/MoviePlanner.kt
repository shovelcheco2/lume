package io.github.shovelcheco2.lume.feature.show.engine

import android.net.Uri
import io.github.shovelcheco2.lume.core.media.memories.Memory
import io.github.shovelcheco2.lume.core.media.memories.MemoryDuration
import io.github.shovelcheco2.lume.core.media.memories.MemoryEdit
import io.github.shovelcheco2.lume.core.media.memories.MemoryLook
import io.github.shovelcheco2.lume.core.media.memories.MemoryMusic
import io.github.shovelcheco2.lume.core.media.memories.generator.MemoryPlanner
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlin.math.roundToInt

data class MovieSpec(
    val key: String,
    val title: String,
    val subtitle: String?,
    val items: List<MediaItem>,
    val keyIds: List<Long> = emptyList(),
    val coverId: Long? = null,
    val look: MemoryLook = MemoryLook.Natural,
    val music: MemoryMusic = MemoryMusic.Auto,
    val duration: MemoryDuration = MemoryDuration.Medium,
    val fullVideos: Boolean = duration.defaultFullVideos,
)

data class MoviePlan(val items: List<MediaItem>, val settings: ShowSettings, val track: BuiltInTrack?)

/**
 * Turns a [MovieSpec] into show items and settings. Photos hold a whole number of beats (about 2.5 s); clipped
 * videos a whole number of bars. Short, Medium and Long pick as many items as fit their target, highlights first and
 * spread over the memory; Complete plays everything. Videos play whole when [MovieSpec.fullVideos].
 */
object MoviePlanner {
    const val PHOTO_TARGET_MS = 2_500L
    const val CLIP_TARGET_MS = 5_000L

    fun plan(spec: MovieSpec): MoviePlan {
        val track = trackFor(spec)
        val beatMs = 60_000L / (track?.bpm ?: DEFAULT_BPM)
        val photoMs = beatMs * (PHOTO_TARGET_MS.toFloat() / beatMs).roundToInt().coerceAtLeast(1)
        val clipMs = beatMs * 4 * (CLIP_TARGET_MS.toFloat() / (beatMs * 4)).roundToInt().coerceAtLeast(1)
        val base = ShowSettings()
        val settings = base.copy(
            theme = ShowTheme.KenBurns,
            photoSeconds = photoMs / 1000f,
            transition = ShowTransition.Dissolve,
            videoMode = if (spec.fullVideos) VideoMode.Full else VideoMode.Clip,
            videoLimitSeconds = (clipMs / 1000f).roundToInt().coerceAtLeast(1),
            musicSource = musicSource(spec.music, track),
            loop = false,
            shuffle = false,
            playVideoSound = true,
            includeVideos = true,
            movie = MovieSettings(spec.title, spec.subtitle, spec.look, beatMs),
        )
        val transitionMs = ShowTiming.transitionMs(settings)
        val picked = select(spec, photoMs + transitionMs, clipMs + transitionMs)
        val cover = spec.items.firstOrNull { it.id == spec.coverId && !it.isVideo }
            ?: picked.firstOrNull { !it.isVideo }
            ?: spec.items.firstOrNull { !it.isVideo }
        val items = if (cover == null) picked else listOf(cover) + picked.filter { it.id != cover.id }
        return MoviePlan(items, settings, track)
    }

    fun select(spec: MovieSpec, photoSlotMs: Long, clipSlotMs: Long): List<MediaItem> {
        val target = spec.duration.targetMs ?: return spec.items
        fun cost(item: MediaItem): Long = when {
            !item.isVideo -> photoSlotMs
            spec.fullVideos -> item.durationMs.takeIf { it > 0 } ?: clipSlotMs
            else -> minOf(clipSlotMs, item.durationMs.takeIf { it > 0 } ?: clipSlotMs)
        }
        val budget = target - MovieSettings.TITLE_CARD_MS
        if (spec.items.sumOf(::cost) <= budget) return spec.items

        val byId = spec.items.associateBy { it.id }
        val order = LinkedHashSet<MediaItem>()
        spec.keyIds.mapNotNullTo(order) { byId[it] }
        order += evenOrder(spec.items.filter { it !in order })

        val chosen = HashSet<Long>()
        var used = 0L
        for (item in order) {
            val c = cost(item)
            if (used + c > budget && chosen.isNotEmpty()) continue
            chosen += item.id
            used += c
            if (used >= budget) break
        }
        return spec.items.filter { it.id in chosen }
    }

    /** Visits a chronological list as 0, n/2, n/4, 3n/4… so any prefix is spread over the whole span. */
    internal fun <T> evenOrder(list: List<T>): List<T> {
        if (list.size <= 2) return list
        val out = ArrayList<T>(list.size)
        val seen = BooleanArray(list.size)
        var step = list.size
        while (out.size < list.size) {
            var i = 0
            while (i < list.size) {
                if (!seen[i]) {
                    seen[i] = true
                    out += list[i]
                }
                i += step
            }
            if (step == 1) break
            step = (step + 1) / 2
        }
        return out
    }

    private fun trackFor(spec: MovieSpec): BuiltInTrack? = when (val m = spec.music) {
        MemoryMusic.None, is MemoryMusic.Device -> null
        is MemoryMusic.BuiltIn -> BuiltInTrack.entries.firstOrNull { it.name == m.name } ?: autoTrack(spec)
        MemoryMusic.Auto -> autoTrack(spec)
    }

    private fun autoTrack(spec: MovieSpec): BuiltInTrack {
        val calm = spec.look == MemoryLook.BlackAndWhite || spec.look == MemoryLook.Cool
        if (calm) return BuiltInTrack.Softly
        val tracks = BuiltInTrack.entries
        return tracks[Math.floorMod(MemoryPlanner.stableSeed(spec.key), tracks.size.toLong()).toInt()]
    }

    private fun musicSource(music: MemoryMusic, track: BuiltInTrack?): MusicSource = when (music) {
        MemoryMusic.None -> MusicSource.None
        is MemoryMusic.Device -> MusicSource.Device(Uri.parse(music.uri), music.title)
        else -> track?.let { MusicSource.BuiltIn(it) } ?: MusicSource.None
    }

    private const val DEFAULT_BPM = 90
}

fun Memory.toMovieSpec(items: List<MediaItem>, duration: MemoryDuration? = null, fullVideos: Boolean? = null): MovieSpec {
    val d = duration ?: this.duration
    return MovieSpec(
        key = key,
        title = title,
        subtitle = subtitle,
        items = items,
        keyIds = keyPhotoIds,
        coverId = coverId,
        look = look,
        music = music,
        duration = d,
        fullVideos = fullVideos ?: if (duration != null && MemoryEdit.FullVideos !in edits) d.defaultFullVideos else this.fullVideos,
    )
}
