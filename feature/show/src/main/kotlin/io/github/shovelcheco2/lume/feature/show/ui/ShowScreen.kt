package io.github.shovelcheco2.lume.feature.show.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.feature.show.engine.ShowController
import io.github.shovelcheco2.lume.feature.show.engine.ShowLifecycle
import io.github.shovelcheco2.lume.feature.show.engine.ShowSettings
import io.github.shovelcheco2.lume.feature.show.engine.ShowState
import io.github.shovelcheco2.lume.feature.show.engine.ShowTiming
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withTimeoutOrNull

@Composable
fun ShowRoute(
    onClose: () -> Unit,
    viewModel: ShowViewModel = hiltViewModel(),
    controls: (@Composable ShowChromeScope.() -> Unit)? = null,
) {
    val controller by viewModel.controller.collectAsStateWithLifecycle()
    val empty by viewModel.empty.collectAsStateWithLifecycle()
    val close by rememberUpdatedState(onClose)
    if (empty) LaunchedEffect(Unit) { close() }
    BackHandler { close() }
    ImmersiveMode()

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { if (it.height > 0) viewModel.onStageAspect(it.width.toFloat() / it.height) },
    ) {
        val c = controller ?: return@Box
        val state by c.state.collectAsStateWithLifecycle()
        ShowLifecycle(c, state.isPlaying)
        val clock = rememberSmoothClock(c.state)
        ShowContent(
            state = state,
            clock = clock,
            title = viewModel.title,
            actions = remember(c, viewModel) { ControllerActions(c, viewModel, onClose) },
            controls = controls,
        )
    }
}

interface ShowActions {
    fun close() {}
    fun togglePlay() {}
    fun pause() {}
    fun play() {}
    fun next() {}
    fun previous() {}
    fun updateSettings(settings: ShowSettings) {}
}

private class ControllerActions(
    private val controller: ShowController,
    private val viewModel: ShowViewModel,
    private val onClose: () -> Unit,
) : ShowActions {
    override fun close() = onClose()
    override fun togglePlay() = controller.togglePlay()
    override fun pause() = controller.pause()
    override fun play() = controller.play()
    override fun next() = controller.next()
    override fun previous() = controller.previous()
    override fun updateSettings(settings: ShowSettings) = viewModel.updateSettings(settings)
}

@Stable
class ShowChromeScope internal constructor(
    val state: ShowState,
    val actions: ShowActions,
    private val isVisible: () -> Boolean,
    private val onInteract: () -> Unit,
    private val onHold: (Boolean) -> Unit,
) {
    val visible: Boolean get() = isVisible()

    fun interact() = onInteract()

    fun hold(held: Boolean) = onHold(held)
}

private const val CHROME_TIMEOUT_MS = 3000L

@Composable
fun ShowContent(
    state: ShowState,
    clock: StageClock,
    title: String?,
    actions: ShowActions,
    modifier: Modifier = Modifier,
    initialChrome: Boolean = false,
    initialOptions: Boolean = false,
    animatePreviews: Boolean = true,
    controls: (@Composable ShowChromeScope.() -> Unit)? = null,
) {
    var chrome by remember { mutableStateOf(initialChrome) }
    var options by remember { mutableStateOf(initialOptions) }
    var touchTick by remember { mutableIntStateOf(0) }
    val currentActions by rememberUpdatedState(actions)
    val playing by rememberUpdatedState(state.isPlaying)

    LaunchedEffect(chrome, options, state.isPlaying, touchTick) {
        if (chrome && !options && state.isPlaying) {
            delay(CHROME_TIMEOUT_MS)
            chrome = false
        }
    }
    LaunchedEffect(state.finished) { if (state.finished) chrome = true }
    val settings = state.settings
    val backdrop = rememberLayerBackdrop()
    Box(modifier.fillMaxSize().background(Color.Black)) {
        GlassBackdropHost(
            backdrop = backdrop,
            content = { m ->
                ShowStage(
                    current = state.scene,
                    previous = state.previousScene,
                    theme = settings.theme,
                    motion = stageMotion(settings.theme, settings.transition),
                    clock = clock,
                    videoPlayer = state.currentVideoPlayer,
                    previousVideoPlayer = state.previousVideoPlayer,
                    next = state.scenes.getOrNull(state.sceneIndex + 1)
                        ?: state.scenes.firstOrNull().takeIf { settings.loop && state.scenes.size > 1 },
                    look = settings.movie?.look,
                    overlay = {
                        val movie = settings.movie
                        if (movie != null && state.sceneIndex == 0 && state.scene?.items?.firstOrNull()?.isVideo == false) {
                            MovieTitleCard(movie, progress = clock.progress)
                        }
                    },
                    modifier = m.pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            val up = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) { waitForUpOrCancellation() }
                            if (up != null) {
                                up.consume()
                                chrome = !chrome
                            } else {
                                val resume = playing
                                currentActions.pause()
                                waitForUpOrCancellation()
                                if (resume) currentActions.play()
                            }
                        }
                    },
                )
            },
            chrome = {
                if (controls != null) {
                    val scope = ShowChromeScope(
                        state = state,
                        actions = actions,
                        isVisible = { chrome || options },
                        onInteract = { touchTick++ },
                        onHold = { options = it },
                    )
                    scope.controls()
                    return@GlassBackdropHost
                }
                ShowChrome(
                    visible = chrome || options,
                    title = title,
                    isPlaying = state.isPlaying,
                    position = state.sceneIndex,
                    count = state.scenes.size,
                    actions = actions,
                    onInteract = { touchTick++ },
                    onOptions = { options = true },
                )
                ShowOptionsSheet(
                    visible = options,
                    settings = settings,
                    onSettingsChange = { actions.updateSettings(it) },
                    onDismiss = { options = false },
                    animatePreviews = animatePreviews,
                )
            },
        )
    }
}

/**
 * Per-frame values of the show's clock. The controller ticks at its own pace; between ticks the transition and
 * photo progress are advanced by real time, so motion stays smooth at the display's refresh rate.
 */
@Stable
private class SmoothClock {
    var entry by mutableFloatStateOf(1f)
    var progress by mutableFloatStateOf(0f)
    var direction by mutableIntStateOf(1)
    val stage = StageClock({ entry }, { progress }, { direction })
}

@Composable
private fun rememberSmoothClock(state: StateFlow<ShowState>): StageClock {
    val clock = remember(state) { SmoothClock() }
    LaunchedEffect(state) {
        var last: ShowState? = null
        var at = 0L
        while (true) {
            withFrameNanos {
                val now = System.nanoTime()
                val s = state.value
                if (s !== last) {
                    last = s
                    at = now
                }
                // Never run more than a few frames ahead of the controller, in case it stalls.
                val ahead = if (s.isPlaying) ((now - at) / 1_000_000L).coerceAtMost(120L) else 0L
                val transitionMs = ShowTiming.transitionMs(s.settings)
                clock.entry = if (s.transitionProgress >= 1f || transitionMs <= 0L) {
                    1f
                } else {
                    (s.transitionProgress + ahead.toFloat() / transitionMs).coerceAtMost(1f)
                }
                val duration = s.sceneDurationMs
                clock.progress = if (s.currentVideoPlayer == null && duration != null && duration > 0L) {
                    (s.sceneProgress + ahead.toFloat() / duration).coerceAtMost(1f)
                } else {
                    s.sceneProgress
                }
                clock.direction = s.direction
            }
        }
    }
    return clock.stage
}

@Composable
private fun ImmersiveMode() {
    val activity = LocalActivity.current ?: (LocalContext.current as? Activity) ?: return
    DisposableEffect(activity) {
        val controller = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        val lightStatus = controller.isAppearanceLightStatusBars
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.isAppearanceLightStatusBars = false
        onDispose {
            controller.show(WindowInsetsCompat.Type.systemBars())
            controller.isAppearanceLightStatusBars = lightStatus
        }
    }
}
