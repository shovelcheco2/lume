package io.github.shovelcheco2.lume.feature.show.engine

import androidx.compose.runtime.Immutable
import androidx.media3.exoplayer.ExoPlayer
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Background music as seen by the show; implemented by `audio.ShowAudio`. Main thread only. */
interface ShowMusic {
    var onInterrupted: (() -> Unit)?
    fun setSource(source: MusicSource)
    fun play()
    fun pause()

    fun duck(ducked: Boolean)
    fun release()
}

@Immutable
data class ShowState(
    val scenes: List<Scene> = emptyList(),
    val sceneIndex: Int = 0,
    val previousSceneIndex: Int? = null,
    val transition: ShowTransition = ShowTransition.Dissolve,
    val transitionProgress: Float = 1f,
    val direction: Int = 1,
    val isPlaying: Boolean = false,
    val sceneElapsedMs: Long = 0L,
    val sceneDurationMs: Long? = null,
    val sceneProgress: Float = 0f,
    val currentVideoPlayer: ExoPlayer? = null,
    val previousVideoPlayer: ExoPlayer? = null,
    val nextVideoPlayer: ExoPlayer? = null,
    val settings: ShowSettings = ShowSettings(),
    val musicDucked: Boolean = false,
    val finished: Boolean = false,
) {
    val scene: Scene? get() = scenes.getOrNull(sceneIndex)
    val previousScene: Scene? get() = previousSceneIndex?.let { scenes.getOrNull(it) }
}

class ShowController(
    private val items: List<MediaItem>,
    settings: ShowSettings,
    private val scope: CoroutineScope,
    private val videos: SceneVideoFactory,
    private val music: ShowMusic? = null,
    private val screenAspect: Float = ShowPlanner.DEFAULT_SCREEN_ASPECT,
    private val seed: Long = System.nanoTime(),
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
    private val frameMs: Long = 16L,
) {
    private val _state = MutableStateFlow(
        ShowState(scenes = ShowPlanner.plan(items, settings, screenAspect, seed), settings = settings),
    )
    val state: StateFlow<ShowState> = _state.asStateFlow()

    private var current: SceneVideo? = null
    private var currentWindow: VideoWindow? = null
    private var previous: SceneVideo? = null
    private var preload: Pair<Int, SceneVideo>? = null
    private var entryTransitionMs = 0L
    private var elapsed = 0L
    private var lastTick = 0L
    private var ticker: Job? = null
    private var released = false
    private var videoKey = 0

    init {
        music?.onInterrupted = { pause() }
        music?.setSource(settings.musicSource)
        enter(0, animate = false, direction = 1)
    }

    fun play() {
        if (released) return
        val s = _state.value
        if (s.scenes.isEmpty()) return
        if (s.finished) {
            _state.value = s.copy(finished = false)
            enter(0, animate = false, direction = 1)
        }
        if (_state.value.isPlaying) return
        lastTick = clock()
        _state.value = _state.value.copy(isPlaying = true)
        current?.play()
        music?.play()
        ticker = scope.launch {
            while (isActive) {
                delay(frameMs)
                tick()
            }
        }
    }

    fun pause() {
        if (!_state.value.isPlaying) return
        tick(advance = false)
        ticker?.cancel()
        ticker = null
        _state.value = _state.value.copy(isPlaying = false)
        current?.pause()
        music?.pause()
    }

    fun togglePlay() = if (_state.value.isPlaying) pause() else play()

    fun next() {
        val s = _state.value
        if (s.scenes.isEmpty()) return
        when {
            s.sceneIndex + 1 < s.scenes.size -> enter(s.sceneIndex + 1, animate = true, direction = 1)
            s.settings.loop -> enter(0, animate = true, direction = 1)
            else -> finish()
        }
    }

    fun previous() {
        val s = _state.value
        if (s.scenes.isEmpty()) return
        val target = when {
            s.sceneIndex > 0 -> s.sceneIndex - 1
            s.settings.loop -> s.scenes.lastIndex
            else -> 0
        }
        enter(target, animate = true, direction = -1)
    }

    fun seekToScene(index: Int) {
        val s = _state.value
        if (s.scenes.isEmpty()) return
        enter(index.coerceIn(0, s.scenes.lastIndex), animate = false, direction = if (index >= s.sceneIndex) 1 else -1)
    }

    fun updateSettings(settings: ShowSettings) {
        val old = _state.value.settings
        if (old == settings) return
        if (old.musicSource != settings.musicSource) music?.setSource(settings.musicSource)
        val replan = old.theme != settings.theme || old.shuffle != settings.shuffle ||
            old.includeVideos != settings.includeVideos
        if (!replan) {
            _state.value = _state.value.copy(settings = settings)
            current?.setMuted(!settings.playVideoSound)
            currentWindow = current?.let { ShowTiming.videoWindow(settings, sceneItemDuration()) }
            dropPreload()
            preloadNext()
            updateDuck()
            return
        }
        val anchor = _state.value.scene?.items?.firstOrNull()
        val scenes = ShowPlanner.plan(items, settings, screenAspect, seed)
        val index = anchor?.let { a -> scenes.indexOfFirst { sc -> sc.items.any { it.id == a.id } } }
            ?.takeIf { it >= 0 } ?: 0
        releaseVideos()
        _state.value = _state.value.copy(scenes = scenes, settings = settings, finished = false)
        enter(index, animate = false, direction = 1)
    }

    fun release() {
        if (released) return
        released = true
        ticker?.cancel()
        releaseVideos()
        music?.release()
        _state.value = _state.value.copy(isPlaying = false, currentVideoPlayer = null, previousVideoPlayer = null, nextVideoPlayer = null)
    }

    internal fun tick(advance: Boolean = true) {
        if (released) return
        val now = clock()
        val s = _state.value
        if (s.isPlaying) elapsed += now - lastTick
        lastTick = now
        val scene = s.scene ?: return

        val transitionProgress = if (entryTransitionMs <= 0L) 1f else (elapsed.toFloat() / entryTransitionMs).coerceAtMost(1f)
        if (transitionProgress >= 1f && previous != null) {
            previous?.release()
            previous = null
        }

        val video = current
        var duration: Long? = null
        var progress: Float
        var done = false
        if (video == null) {
            val total = entryTransitionMs + (ShowTiming.photoHoldMs(scene, s.settings, isTitle = s.sceneIndex == 0) ?: 0L)
            duration = total
            progress = if (total > 0) (elapsed.toFloat() / total).coerceIn(0f, 1f) else 1f
            done = elapsed >= total
        } else {
            val window = currentWindow ?: ShowTiming.videoWindow(s.settings, sceneItemDuration())
            val end = window.endMs?.let { e -> video.durationMs.takeIf { it > 0 }?.let { minOf(e, it) } ?: e }
                ?: video.durationMs.takeIf { it > 0 }
            if (end != null) duration = end - window.startMs
            val pos = video.positionMs - window.startMs
            progress = if (duration != null && duration > 0) (pos.toFloat() / duration).coerceIn(0f, 1f) else 0f
            done = video.ended || video.failed || (window.endMs != null && video.positionMs >= window.endMs)
            if (video.ended) progress = 1f
        }
        _state.value = s.copy(
            transitionProgress = transitionProgress,
            previousSceneIndex = if (transitionProgress >= 1f) null else s.previousSceneIndex,
            previousVideoPlayer = previous?.player,
            sceneElapsedMs = elapsed,
            sceneDurationMs = duration,
            sceneProgress = progress,
        )
        updateDuck()
        if (advance && done && s.isPlaying) next()
    }

    private fun finish() {
        ticker?.cancel()
        ticker = null
        current?.pause()
        music?.pause()
        _state.value = _state.value.copy(isPlaying = false, finished = true, sceneProgress = 1f)
        updateDuck()
    }

    private fun enter(index: Int, animate: Boolean, direction: Int) {
        val s = _state.value
        val scene = s.scenes.getOrNull(index)
        previous?.release()
        previous = null
        val leaving = current
        current = null
        currentWindow = null
        if (animate && leaving != null) {
            leaving.pause()
            previous = leaving
        } else {
            leaving?.release()
        }
        val transitionMs = if (animate) ShowTiming.transitionMs(s.settings) else 0L

        val item = (scene as? Scene.Single)?.item?.takeIf { it.isVideo }
        if (item != null) {
            val window = ShowTiming.videoWindow(s.settings, item.durationMs)
            val pre = preload
            val video = if (pre != null && pre.first == index) {
                preload = null
                pre.second
            } else {
                videos.create(nextKey()).also { it.load(item, window.startMs, !s.settings.playVideoSound) }
            }
            video.setMuted(!s.settings.playVideoSound)
            current = video
            currentWindow = window
            if (s.isPlaying) video.play()
        }
        dropPreload()

        elapsed = 0L
        lastTick = clock()
        entryTransitionMs = transitionMs
        val transitioning = animate && transitionMs > 0L
        if (!transitioning) {
            previous?.release()
            previous = null
        }
        _state.value = s.copy(
            sceneIndex = index,
            previousSceneIndex = if (transitioning) s.sceneIndex else null,
            transition = ShowTiming.transition(s.settings),
            transitionProgress = if (transitioning) 0f else 1f,
            direction = direction,
            sceneElapsedMs = 0L,
            sceneDurationMs = null,
            sceneProgress = 0f,
            currentVideoPlayer = current?.player,
            previousVideoPlayer = previous?.player,
            nextVideoPlayer = null,
            finished = false,
        )
        preloadNext()
        updateDuck()
    }

    private fun preloadNext() {
        val s = _state.value
        if (s.scenes.isEmpty()) return
        val nextIndex = when {
            s.sceneIndex + 1 < s.scenes.size -> s.sceneIndex + 1
            s.settings.loop -> 0
            else -> return
        }
        if (preload?.first == nextIndex) return
        dropPreload()
        val item = (s.scenes[nextIndex] as? Scene.Single)?.item?.takeIf { it.isVideo } ?: return
        val window = ShowTiming.videoWindow(s.settings, item.durationMs)
        val video = videos.create(nextKey())
        video.load(item, window.startMs, !s.settings.playVideoSound)
        preload = nextIndex to video
        _state.value = _state.value.copy(nextVideoPlayer = video.player)
    }

    private fun dropPreload() {
        preload?.second?.release()
        preload = null
        if (_state.value.nextVideoPlayer != null) _state.value = _state.value.copy(nextVideoPlayer = null)
    }

    private fun updateDuck() {
        val s = _state.value
        val video = current
        val ducked = video != null && !s.finished && s.settings.playVideoSound && video.hasAudio
        if (ducked != s.musicDucked) {
            _state.value = s.copy(musicDucked = ducked)
        }
        music?.duck(ducked)
    }

    private fun sceneItemDuration(): Long =
        current?.durationMs?.takeIf { it > 0 } ?: ((_state.value.scene as? Scene.Single)?.item?.durationMs ?: 0L)

    private fun releaseVideos() {
        current?.release()
        current = null
        previous?.release()
        previous = null
        preload?.second?.release()
        preload = null
    }

    private fun nextKey(): Any = "show-video-${videoKey++}"
}
