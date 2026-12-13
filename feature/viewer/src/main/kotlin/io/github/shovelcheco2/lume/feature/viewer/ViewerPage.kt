package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil3.Image as CoilImage
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import coil3.compose.asPainter
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import io.github.shovelcheco2.lume.core.media.edit.MotionPlayback
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.thumbnail.MediaThumbnail
import io.github.shovelcheco2.lume.core.player.PlayerSurface
import io.github.shovelcheco2.lume.core.player.defaultClipKind
import io.github.shovelcheco2.lume.core.player.playbackStateOf
import io.github.shovelcheco2.lume.core.player.rememberLumePlayer
import io.github.shovelcheco2.lume.core.player.setLumeMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntSize
import me.saket.telephoto.zoomable.DoubleClickToZoomListener
import me.saket.telephoto.zoomable.ZoomSpec
import androidx.media3.common.VideoSize
import androidx.compose.ui.geometry.Offset
import me.saket.telephoto.zoomable.ZoomableState
import me.saket.telephoto.zoomable.zoomable
import me.saket.telephoto.zoomable.ZoomableContentLocation
import me.saket.telephoto.zoomable.coil3.ZoomableAsyncImage
import me.saket.telephoto.zoomable.rememberZoomableImageState
import me.saket.telephoto.zoomable.rememberZoomableState

typealias ViewerStillRenderer = @Composable (item: MediaItem, contentScale: ContentScale, modifier: Modifier) -> Unit

val LocalViewerStill = staticCompositionLocalOf<ViewerStillRenderer> {
    { item, scale, modifier ->
        if (scale == ContentScale.Fit) {
            CachedThumbnail(item, modifier)
        } else {
            AsyncImage(
                model = remember(item.id, item.dateModified) { MediaThumbnail.of(item) },
                contentDescription = null,
                contentScale = scale,
                modifier = modifier,
            )
        }
    }
}

val LocalViewerLoadsOriginals = staticCompositionLocalOf { true }

@Stable
internal class ViewerSession {
    var videoPlayer by mutableStateOf<ExoPlayer?>(null)
    var zoomed: () -> Boolean = { false }
    var livePlaying by mutableStateOf(false)

    /** Live Text of the photo on screen, null on videos and while nothing is current. */
    var live by mutableStateOf<LiveTextState?>(null)

    /** Plain words of the search that opened the viewer; matches get highlighted in each photo. */
    var highlightQuery by mutableStateOf<String?>(null)
}

/**
 * Display aspect of [item], width over height. MediaStore sizes are missing for some files; those fall back to the
 * screen's own shape, which keeps the flight sensible until the image arrives.
 */
internal fun MediaItem.aspect(): Float =
    if (displayWidth > 0 && displayHeight > 0) displayWidth.toFloat() / displayHeight else 0f

@Composable
internal fun ViewerPage(
    item: MediaItem,
    current: Boolean,
    transition: ViewerTransition,
    callbacks: ViewerCallbacks,
    session: ViewerSession,
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var size by remember { mutableStateOf(Size.Zero) }
    val aspect = item.aspect()
    val layered = modifier
        .fillMaxSize()
        .onSizeChanged { size = it.toSize() }
        .graphicsLayer {
            if (current) {
                val fit = fitRect(size, aspect)
                transition.fit = fit
                applyFlight(fit, transition.target)
                alpha = transition.contentAlpha
            } else {
                applyFlight(Rect0, null)
                alpha = 1f
            }
        }
    if (item.isVideo) {
        VideoPage(item, current, transition, callbacks, session, onTap, layered)
    } else {
        PhotoPage(item, current, callbacks, session, onTap, layered)
    }
}

private val Rect0 = androidx.compose.ui.geometry.Rect.Zero

private const val MotionAutoPlayDelayMs = 350L

@Composable
private fun PhotoPage(
    item: MediaItem,
    current: Boolean,
    callbacks: ViewerCallbacks,
    session: ViewerSession,
    onTap: () -> Unit,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val still = LocalViewerStill.current
    val loadOriginal = LocalViewerLoadsOriginals.current
    val pool = callbacks.playerPool
    val playback by remember(item.id, item.dateModified) { callbacks.motionPlayback(item) }
        .collectAsStateWithLifecycle(MotionPlayback.Original)
    val clip = remember(item.id, playback.enabled) { item.defaultClipKind()?.takeIf { playback.enabled } }
    var livePlaying by remember(item.id) { mutableStateOf(false) }
    val zoomState = rememberZoomableImageState(rememberZoomableState(ZoomSpec(maxZoomFactor = 6f)))
    val live = remember(item.id, item.dateModified) { LiveTextState() }
    live.bounds = { zoomState.zoomableState.transformedContentBounds }
    val slop = with(LocalDensity.current) { LiveTextHitSlop.toPx() }
    LiveTextLoader(item, current, live, session, callbacks)

    if (current) {
        DisposableEffect(zoomState) {
            session.zoomed = { (zoomState.zoomableState.zoomFraction ?: 0f) > 0.01f }
            onDispose { session.zoomed = { false } }
        }
        LaunchedEffect(livePlaying) { session.livePlaying = livePlaying }
        val autoPlay by callbacks.autoPlayMotion.collectAsStateWithLifecycle()
        if (autoPlay && clip != null && pool != null) {
            LaunchedEffect(item.id) {
                // After the swipe's fingers have lifted, or the hold-to-play gesture would stop it at once.
                delay(MotionAutoPlayDelayMs)
                livePlaying = true
            }
        }
    } else {
        LaunchedEffect(Unit) { livePlaying = false }
    }

    var viewport by remember { mutableStateOf(IntSize.Zero) }
    Box(
        modifier.onSizeChanged { viewport = it }.then(
            if (clip != null && pool != null) {
                // A Live Photo plays only while held: lifting every finger returns to the still.
                Modifier.pointerInput(item.id) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        do {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                        } while (event.changes.any { it.pressed })
                        livePlaying = false
                    }
                }
            } else {
                Modifier
            },
        ),
    ) {
        val loader = remember(context) { SingletonImageLoader.get(context) }
        val cachedKey = remember(item.id, item.dateModified) { cachedThumbnail(loader, item)?.first }
        val doubleTapZoom = remember { FillScreenOnDoubleTap { viewport } }
        if (!zoomState.isImageDisplayed) still(item, ContentScale.Fit, Modifier.fillMaxSize())
        if (loadOriginal) {
            val request = remember(item.uri, item.dateModified, cachedKey) {
                ImageRequest.Builder(context)
                    .data(item.uri)
                    .memoryCacheKeyExtra("modified", item.dateModified.toString())
                    .placeholderMemoryCacheKey(cachedKey)
                    .build()
            }
            ZoomableAsyncImage(
                model = request,
                contentDescription = item.displayName,
                state = zoomState,
                imageLoader = loader,
                contentScale = ContentScale.Fit,
                onClick = { point -> if (!live.tapSelection(point, slop)) onTap() },
                onDoubleClick = doubleTapZoom,
                onLongClick = { point ->
                    if (live.startSelectionAt(point, slop)) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    } else if (clip != null && pool != null) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        livePlaying = true
                    }
                },
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onTap() } })
        }
        if (livePlaying && pool != null && clip != null) {
            val player = rememberLumePlayer(pool, "live:${item.id}")
            val muted by callbacks.muted.collectAsStateWithLifecycle()
            LaunchedEffect(player) {
                player.setLumeMedia(item, clip, playback)
                player.playWhenReady = true
            }
            LaunchedEffect(player, muted) { player.volume = if (muted || playback.muted) 0f else 1f }
            val state by playbackStateOf(player)
            if (state.ended) LaunchedEffect(Unit) { livePlaying = false }
            PlayerSurface(player, Modifier.fillMaxSize(), ContentScale.Fit)
        }
        if (current) LiveTextOverlay(live)
    }
}

private val LiveTextHitSlop = 10.dp
private const val LiveTextLoadDelayMs = 350L

/**
 * Reads the photo's text a moment after it becomes the current page, so flicking through photos does not run the
 * recognizer on each one, and publishes the state for the chrome's button and menu.
 */
@Composable
private fun LiveTextLoader(item: MediaItem, current: Boolean, live: LiveTextState, session: ViewerSession, callbacks: ViewerCallbacks) {
    if (!current) {
        LaunchedEffect(live) { live.reset() }
        return
    }
    DisposableEffect(live) {
        session.live = live
        onDispose {
            if (session.live === live) session.live = null
        }
    }
    LaunchedEffect(live) {
        delay(LiveTextLoadDelayMs)
        live.text = callbacks.liveText(item)
    }
    val text = live.text
    val query = session.highlightQuery
    LaunchedEffect(text, query) {
        live.highlights = if (text == null) emptyList() else withContext(Dispatchers.Default) { findHighlights(text, query) }
    }
}

@Composable
private fun VideoPage(
    item: MediaItem,
    current: Boolean,
    transition: ViewerTransition,
    callbacks: ViewerCallbacks,
    session: ViewerSession,
    onTap: () -> Unit,
    modifier: Modifier,
) {
    val still = LocalViewerStill.current
    val pool = callbacks.playerPool
    val tap by rememberUpdatedState(onTap)
    // Autoplay waits for the opening flight to land; after that the player survives drags so cancelling one resumes
    // seamlessly.
    var started by remember(item.id) { mutableStateOf(false) }
    val phase = transition.phase
    LaunchedEffect(current, phase) {
        if (!current) started = false else if (phase == ViewerPhase.Open) started = true
    }

    val zoomState = rememberZoomableState(ZoomSpec(maxZoomFactor = 6f))
    val aspect = item.aspect()
    LaunchedEffect(zoomState, aspect) {
        if (aspect > 0f) {
            zoomState.setContentLocation(ZoomableContentLocation.scaledToFitAndCenterAligned(Size(aspect * 1000f, 1000f)))
        }
    }
    if (current) {
        DisposableEffect(zoomState) {
            session.zoomed = { (zoomState.zoomFraction ?: 0f) > 0.01f }
            onDispose { session.zoomed = { false } }
        }
    }
    var viewport by remember { mutableStateOf(IntSize.Zero) }
    val doubleTapZoom = remember { FillScreenOnDoubleTap { viewport } }
    Box(
        modifier
            .onSizeChanged { viewport = it }
            .zoomable(zoomState, onClick = { tap() }, onDoubleClick = doubleTapZoom),
    ) {
        if (started && pool != null) {
            val player = rememberLumePlayer(pool, item.id)
            // The library's size can disagree with the decoded stream (rotation tags), so zoom follows the real frame.
            DisposableEffect(player, zoomState) {
                val listener = object : Player.Listener {
                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (videoSize.width <= 0 || videoSize.height <= 0) return
                        val w = videoSize.width * videoSize.pixelWidthHeightRatio
                        zoomState.setContentLocation(ZoomableContentLocation.scaledToFitAndCenterAligned(Size(w, videoSize.height.toFloat())))
                    }
                }
                player.addListener(listener)
                listener.onVideoSizeChanged(player.videoSize)
                onDispose { player.removeListener(listener) }
            }
            val muted by callbacks.muted.collectAsStateWithLifecycle()
            LaunchedEffect(player, item.id) {
                player.setLumeMedia(item)
                player.playWhenReady = true
            }
            LaunchedEffect(player, muted) { player.volume = if (muted) 0f else 1f }
            val loop by callbacks.loop.collectAsStateWithLifecycle()
            LaunchedEffect(player, loop) {
                player.repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            }
            DisposableEffect(player) {
                session.videoPlayer = player
                onDispose { if (session.videoPlayer === player) session.videoPlayer = null }
            }
            PlayerSurface(
                player,
                Modifier.fillMaxSize(),
                ContentScale.Fit,
                placeholder = { still(item, ContentScale.Fit, Modifier.fillMaxSize()) },
                aspectRatio = item.aspect(),
            )
            // A SurfaceView does not follow layer transforms, so the poster stands in for it during flights.
            if (transition.phase != ViewerPhase.Open) still(item, ContentScale.Fit, Modifier.fillMaxSize())
        } else {
            still(item, ContentScale.Fit, Modifier.fillMaxSize())
        }
    }
}

/**
 * The largest thumbnail of [item] already in Coil's memory cache (the grid's, normally), with its key. Looking it up
 * by prefix keeps this independent of which size bucket the grid asked for.
 */
internal fun cachedThumbnail(loader: ImageLoader, item: MediaItem): Pair<MemoryCache.Key, CoilImage>? {
    val cache = loader.memoryCache ?: return null
    val prefix = "thumb:${item.id}:${item.dateModified}:"
    var best: Pair<MemoryCache.Key, CoilImage>? = null
    for (key in cache.keys) {
        if (!key.key.startsWith(prefix)) continue
        val image = cache[key]?.image ?: continue
        if (best == null || image.width > best.second.width) best = key to image
    }
    return best
}

@Composable
internal fun CachedThumbnail(item: MediaItem, modifier: Modifier, contentScale: ContentScale = ContentScale.Fit) {
    val context = LocalContext.current
    val cached = remember(item.id, item.dateModified) { cachedThumbnail(SingletonImageLoader.get(context), item)?.second }
    if (cached != null) {
        val painter = remember(cached) { cached.asPainter(context) }
        Image(painter, contentDescription = null, contentScale = contentScale, modifier = modifier)
    } else {
        AsyncImage(
            model = remember(item.id, item.dateModified) { MediaThumbnail.of(item) },
            contentDescription = null,
            contentScale = contentScale,
            modifier = modifier,
        )
    }
}

/**
 * Double tap zooms just enough for the photo or video to fill the screen on the side it leaves empty, as on iOS:
 * held upright, a landscape photo grows until its height matches the screen; turned sideways, a portrait one grows
 * until its width does. Works from the content's fitted bounds, so wrong size tags in the library don't matter.
 * Content already shaped like the screen gets a plain 2x; a second double tap goes back.
 */
internal class FillScreenOnDoubleTap(private val viewport: () -> IntSize) : DoubleClickToZoomListener {
    override suspend fun onDoubleClick(state: ZoomableState, centroid: Offset) {
        if ((state.zoomFraction ?: 0f) > 0.01f) {
            state.resetZoom()
            return
        }
        val bounds = state.transformedContentBounds
        state.zoomBy(fillZoomFactor(bounds.width, bounds.height, viewport()), centroid)
    }
}

internal fun fillZoomFactor(width: Float, height: Float, viewport: IntSize): Float {
    if (width <= 0f || height <= 0f || viewport.width <= 0 || viewport.height <= 0) return 2f
    val sx = viewport.width / width
    val sy = viewport.height / height
    val fill = maxOf(sx, sy) / minOf(sx, sy)
    return if (fill < 1.05f) 2f else fill
}
