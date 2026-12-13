package io.github.shovelcheco2.lume.feature.viewer

import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.semantics
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassAction
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassViewerToolbar
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import androidx.activity.BackEventCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.exoplayer.ExoPlayer
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlert
import io.github.shovelcheco2.lume.core.designsystem.components.LumeAlertAction
import io.github.shovelcheco2.lume.core.designsystem.components.LumeMenuSection
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSheet
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.media.edit.MotionPlayback
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.player.pipParams
import io.github.shovelcheco2.lume.core.player.playbackStateOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import android.os.SystemClock

@Composable
fun MediaViewerRoute(
    items: LazyPagingItems<MediaItem>,
    request: ViewerRequest,
    sourceBounds: (itemId: Long) -> Rect?,
    onCurrentChanged: (index: Int, itemId: Long) -> Unit,
    onClosed: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenPlace: (latitude: Double, longitude: Double, city: String?) -> Unit = { _, _, _ -> },
    onOpenPerson: (personId: Long) -> Unit = {},
    standalone: Boolean = false,
    highlightQuery: String? = null,
    viewModel: ViewerViewModel = hiltViewModel(),
) {
    var pending by remember { mutableStateOf<ViewerConfirm?>(null) }
    val confirm = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        pending?.onResult?.invoke(result.resultCode == Activity.RESULT_OK)
        pending = null
    }
    LaunchedEffect(viewModel) {
        viewModel.confirms.collect { request ->
            pending = request
            confirm.launch(IntentSenderRequest.Builder(request.sender).build())
        }
    }
    DisposableEffect(viewModel) {
        onDispose { viewModel.playerPool.releaseAll() }
    }
    MediaViewer(
        items = items,
        request = request,
        sourceBounds = sourceBounds,
        onCurrentChanged = onCurrentChanged,
        onClosed = onClosed,
        callbacks = viewModel,
        modifier = modifier,
        onOpenPlace = onOpenPlace,
        onOpenPerson = onOpenPerson,
        standalone = standalone,
        highlightQuery = highlightQuery,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MediaViewer(
    items: LazyPagingItems<MediaItem>,
    request: ViewerRequest,
    sourceBounds: (itemId: Long) -> Rect?,
    onCurrentChanged: (index: Int, itemId: Long) -> Unit,
    onClosed: () -> Unit,
    callbacks: ViewerCallbacks,
    modifier: Modifier = Modifier,
    animateOpen: Boolean = true,
    initialChromeVisible: Boolean = true,
    initialInfoOpen: Boolean = false,
    onOpenPlace: (latitude: Double, longitude: Double, city: String?) -> Unit = { _, _, _ -> },
    onOpenPerson: (personId: Long) -> Unit = {},
    standalone: Boolean = false,
    highlightQuery: String? = null,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val transition = remember { ViewerTransition(scope) }
    val session = remember { ViewerSession() }
    SideEffect { session.highlightQuery = highlightQuery }
    val live = session.live
    val formats = rememberViewerFormats()
    val colors = LumeTheme.colors
    val pager = rememberPagerState(initialPage = request.index.coerceAtLeast(0)) { items.itemCount }
    var chromeVisible by rememberSaveable { mutableStateOf(initialChromeVisible) }
    var infoOpen by rememberSaveable { mutableStateOf(initialInfoOpen) }
    var menuOpen by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(Size.Zero) }
    val inPip = rememberIsInPictureInPicture()
    val muted by callbacks.muted.collectAsStateWithLifecycle()
    val fullHdr by callbacks.fullHdr.collectAsStateWithLifecycle()
    if (activity != null) {
        val settled = items.peekOrNull(pager.settledPage)
        val gainMap by produceState(false, fullHdr, settled?.id, settled?.dateModified) {
            value = false
            value = fullHdr && settled != null && HdrPhotos.hasGainMap(context, settled)
        }
        // HDR mode dims the rest of the screen while the backlight rises; asking for it mid-flight is what flashes.
        val hdr = gainMap && transition.phase == ViewerPhase.Open
        DisposableEffect(activity, hdr) {
            activity.window.colorMode = if (hdr) ActivityInfo.COLOR_MODE_HDR else ActivityInfo.COLOR_MODE_DEFAULT
            onDispose { activity.window.colorMode = ActivityInfo.COLOR_MODE_DEFAULT }
        }
    }
    val favorites by callbacks.favoriteOverrides.collectAsStateWithLifecycle()
    val currentOnClosed by rememberUpdatedState(onClosed)
    val currentSourceBounds by rememberUpdatedState(sourceBounds)

    fun windowToLocal(rect: Rect?): Rect? = rect?.translate(-origin)

    fun close() {
        val item = items.peekOrNull(pager.currentPage)
        menuOpen = false
        transition.close(windowToLocal(item?.let { currentSourceBounds(it.id) })) { currentOnClosed() }
    }

    // The list may have shifted since the tap (a sync landed); find the tapped item again before the flight starts.
    var located by remember { mutableStateOf(false) }
    LaunchedEffect(items.itemCount) {
        if (located || items.itemCount == 0) return@LaunchedEffect
        if (items.peekOrNull(pager.currentPage)?.id != request.itemId) {
            val index = items.itemSnapshotList.indexOfFirst { it?.id == request.itemId }
            if (index >= 0) pager.scrollToPage(index)
        }
        located = true
    }

    LaunchedEffect(size, located) {
        if (size == Size.Zero || !located || transition.phase != ViewerPhase.Opening) return@LaunchedEffect
        val item = items.peekOrNull(pager.currentPage)
        val fit = fitRect(size, item?.aspect() ?: 0f)
        if (!animateOpen) {
            transition.open(null, fit, androidx.compose.animation.core.snap())
        } else {
            transition.open(windowToLocal(item?.let { currentSourceBounds(it.id) }), fit)
        }
    }

    LaunchedEffect(pager, items) {
        snapshotFlow { pager.settledPage }.distinctUntilChanged().collect { index ->
            items.peekOrNull(index)?.let { onCurrentChanged(index, it.id) }
        }
    }

    LaunchedEffect(pager, items) {
        ViewerJump.target.collectLatest { jump ->
            if (jump == null) return@collectLatest
            val left = ViewerJump.WINDOW_MS - (SystemClock.uptimeMillis() - jump.at)
            val index = withTimeoutOrNull(left.coerceAtLeast(0)) {
                snapshotFlow { items.itemSnapshotList.indexOfFirst { it?.id == jump.itemId } }.first { it >= 0 }
            }
            if (index != null) pager.scrollToPage(index)
            ViewerJump.target.compareAndSet(jump, null)
        }
    }

    LaunchedEffect(items.itemCount) {
        if (located && items.itemCount == 0 && transition.phase == ViewerPhase.Open) transition.close(null) { currentOnClosed() }
    }

    PredictiveBackHandler(enabled = transition.phase != ViewerPhase.Closing && !infoOpen && !menuOpen) { events ->
        transition.startDrag(size.height)
        val shift = with(density) { 24.dp.toPx() }
        try {
            events.collect { e ->
                transition.backProgress(e.progress, if (e.swipeEdge == BackEventCompat.EDGE_LEFT) shift else -shift)
            }
            close()
        } catch (e: CancellationException) {
            transition.cancelDrag()
            throw e
        }
    }

    // After the viewer's own back handling is registered, so a selection or Live Text mode folds away before the viewer closes.
    BackHandler(enabled = live?.busy == true && !infoOpen && !menuOpen) {
        if (live?.caretA != null) live.clearSelection() else live?.mode = false
    }

    val current = items.peekOrNull(pager.currentPage)
    var chromeBottom by remember { mutableIntStateOf(0) }
    val chromeShown = chromeVisible && !inPip && transition.phase == ViewerPhase.Open
    val lightBackground = !colors.isDark && chromeVisible && !inPip
    val background by animateColorAsState(if (lightBackground) colors.background else Color.Black, LumeMotion.smooth(), label = "viewerBackground")

    SystemBars(activity, hide = (!chromeVisible && transition.interactive) || inPip, lightIcons = !lightBackground)

    val slop = LocalViewConfiguration.current.touchSlop
    val closeDistance = with(density) { 110.dp.toPx() }
    var draggingDown by remember { mutableStateOf(false) }

    GlassBackdropHost(
        modifier = modifier,
        content = { layer ->
            Box(
                layer
                    .fillMaxSize()
                    .onGloballyPositioned {
                        origin = it.positionInWindow()
                        size = it.size.toSize()
                    }
                    .drawBehind { drawRect(background, alpha = transition.backdrop) }
                    .verticalDismiss(
                        enabled = { transition.isOpen && !inPip && !session.zoomed() && !session.livePlaying && !pager.isScrollInProgress && session.live?.caretA == null },
                        touchSlop = slop,
                        onStart = { down ->
                            draggingDown = down
                            if (down) transition.startDrag(size.height) else infoOpen = true
                            true
                        },
                        onDrag = { delta -> if (draggingDown) transition.dragBy(delta) },
                        onEnd = { vy ->
                            if (draggingDown) {
                                if (transition.shouldClose(vy, closeDistance)) close() else transition.cancelDrag()
                            }
                        },
                    ),
            ) {
                ViewerPager(items, pager, transition, callbacks, session, inPip, scrollLocked = live?.busy == true) {
                    if (transition.isOpen) chromeVisible = !chromeVisible
                }
            }
        },
        chrome = {
            AnimatedVisibility(
                visible = chromeShown,
                enter = fadeIn(LumeMotion.smooth()),
                exit = fadeOut(LumeMotion.snappy()),
                modifier = Modifier.fillMaxSize(),
            ) {
                if (current != null) {
                    ViewerChromeLayer(
                        item = current,
                        items = items,
                        pager = pager,
                        session = session,
                        formats = formats,
                        isFavorite = favorites[current.id] ?: current.isFavorite,
                        muted = muted,
                        menuOpen = menuOpen,
                        onMenu = { menuOpen = it },
                        onBack = ::close,
                        onInfo = { infoOpen = true },
                        callbacks = callbacks,
                        context = context,
                        activity = activity,
                        standalone = standalone,
                        onBottomHeight = { chromeBottom = it },
                    )
                }
            }
            if (live != null && transition.phase == ViewerPhase.Open && !inPip) {
                LiveTextControls(live, chromeShown, chromeBottom)
                LiveTextSelectionMenu(live)
            }
            if (current != null) {
                InfoSheetHost(infoOpen, current, callbacks, formats, onOpenPlace, onOpenPerson) { infoOpen = false }
            }
            session.videoPlayer?.let { player -> if (activity != null) PipParamsBinder(player, activity) }
        },
    )
}

@Composable
private fun ViewerPager(
    items: LazyPagingItems<MediaItem>,
    pager: PagerState,
    transition: ViewerTransition,
    callbacks: ViewerCallbacks,
    session: ViewerSession,
    inPip: Boolean,
    scrollLocked: Boolean,
    onTap: () -> Unit,
) {
    val position = stringResource(R.string.viewer_filmstrip_item, pager.currentPage + 1, items.itemCount)
    HorizontalPager(
        state = pager,
        key = items.itemKey { it.id },
        pageSpacing = 12.dp,
        beyondViewportPageCount = 1,
        userScrollEnabled = transition.isOpen && !inPip && !scrollLocked,
        modifier = Modifier.fillMaxSize().semantics { stateDescription = position },
    ) { page ->
        val item = items[page]
        if (item != null) {
            ViewerPage(
                item = item,
                current = page == pager.currentPage,
                transition = transition,
                callbacks = callbacks,
                session = session,
                onTap = onTap,
            )
        } else {
            Box(Modifier.fillMaxSize())
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ViewerChromeLayer(
    item: MediaItem,
    items: LazyPagingItems<MediaItem>,
    pager: PagerState,
    session: ViewerSession,
    formats: ViewerFormats,
    isFavorite: Boolean,
    muted: Boolean,
    menuOpen: Boolean,
    onMenu: (Boolean) -> Unit,
    onBack: () -> Unit,
    onInfo: () -> Unit,
    callbacks: ViewerCallbacks,
    context: Context,
    activity: Activity?,
    standalone: Boolean,
    onBottomHeight: (Int) -> Unit,
) {
    val shareTitle = stringResource(R.string.viewer_share_chooser)
    var wallpaperOpen by remember { mutableStateOf(false) }
    val menu = if (standalone) emptyList() else viewerMenu(item, session.videoPlayer, callbacks, context, activity) {
        onMenu(false)
        wallpaperOpen = true
    }
    WallpaperAlert(wallpaperOpen, item, context) { wallpaperOpen = false }
    val playback by remember(item.id, item.dateModified) { callbacks.motionPlayback(item) }
        .collectAsStateWithLifecycle(MotionPlayback.Original)
    val isLive = (item.motionPhoto != null || item.livePhotoVideo != null) && playback.enabled
    BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
            ViewerTopBar(
                title = if (standalone) item.displayName else formats.title(item.dateTaken),
                subtitle = if (standalone) "" else formats.time(item.dateTaken),
                onBack = onBack,
                menuOpen = menuOpen,
                onMenu = { onMenu(true) },
                onMenuDismiss = { onMenu(false) },
                menu = menu,
            )
            if (isLive && !item.isVideo) {
                LiveBadge(session.livePlaying, Modifier.padding(start = 16.dp, top = 6.dp))
            }
        }
        Column(Modifier.fillMaxWidth().align(Alignment.BottomCenter).onSizeChanged { onBottomHeight(it.height) }) {
            val player = session.videoPlayer
            val preview = LocalViewerPlaybackPreview.current
            val barModifier = Modifier.padding(horizontal = 28.dp).padding(bottom = 18.dp)
            if (item.isVideo && player != null) {
                PlayerControls(
                    player = player,
                    muted = muted,
                    onMutedChange = callbacks::setMuted,
                    formats = formats,
                    modifier = barModifier,
                )
            } else if (item.isVideo && preview != null) {
                VideoControlsBar(preview, muted, formats, {}, {}, {}, {}, {}, barModifier)
            }
            if (standalone) {
                GlassViewerToolbar(
                    leading = GlassAction(LumeIcons.Share, stringResource(R.string.viewer_share), {
                        context.startActivity(Intent.createChooser(shareIntent(item), shareTitle))
                    }),
                    actions = listOf(GlassAction(LumeIcons.Info, stringResource(R.string.viewer_info), onInfo)),
                    trailing = null,
                )
                return@Column
            }
            Filmstrip(items, pager)
            Spacer(Modifier.height(10.dp))
            val openEditor = LocalOpenEditor.current
            ViewerBottomBar(
                isFavorite = isFavorite,
                onShare = { context.startActivity(Intent.createChooser(shareIntent(item), shareTitle)) },
                onFavorite = { callbacks.setFavorite(item, !isFavorite) },
                onInfo = onInfo,
                onEdit = if (openEditor != null) ({ openEditor(item) }) else null,
                onDelete = { callbacks.trash(item) {} },
                modifier = Modifier,
            )
        }
    }
}

@Composable
private fun viewerMenu(
    item: MediaItem,
    player: ExoPlayer?,
    callbacks: ViewerCallbacks,
    context: Context,
    activity: Activity?,
    onWallpaper: () -> Unit,
): List<LumeMenuSection> {
    val openChooser = stringResource(R.string.viewer_open_chooser)
    val addToAlbum = LocalAddToAlbum.current
    val removal = LocalViewerRemoval.current
    val actions = ViewerMenuActions(
        copy = {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(ClipData.newUri(context.contentResolver, item.displayName, item.uri))
        },
        // A duplicate of a vault item would land in MediaStore, public again.
        duplicate = if (item.isInVault) null else ({ callbacks.duplicate(item) }),
        hide = { if (item.isHidden) callbacks.unhide(item) else callbacks.hide(item) },
        hidden = item.isHidden,
        addToAlbum = addToAlbum?.let { open -> { open(listOf(item.id)) } },
        delete = { callbacks.trash(item) {} },
        setSpeed = { player?.setPlaybackSpeed(it) },
        pip = if (activity != null && player != null) {
            {
                val params = pipParams(player) ?: PictureInPictureParams.Builder().build()
                runCatching { activity.enterPictureInPictureMode(params) }
            }
        } else {
            null
        },
        removeLabel = removal?.label,
        remove = removal?.let { r -> { r.onRemove(item) } },
        wallpaper = onWallpaper,
        openWith = {
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(item.uri, item.mimeType)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            runCatching { context.startActivity(Intent.createChooser(intent, openChooser)) }
        },
    )
    return viewerMenuSections(item.isVideo, player?.playbackParameters?.speed, actions)
}

private fun shareIntent(item: MediaItem): Intent =
    Intent(Intent.ACTION_SEND)
        .putExtra(Intent.EXTRA_STREAM, item.uri)
        .setType(item.mimeType)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)

@Composable
private fun InfoSheetHost(
    visible: Boolean,
    item: MediaItem,
    callbacks: ViewerCallbacks,
    formats: ViewerFormats,
    onOpenPlace: (latitude: Double, longitude: Double, city: String?) -> Unit,
    onOpenPerson: (personId: Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            callbacks.onLocationAccessChanged()
            version++
        }
    }
    var asked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible && !asked &&
            context.checkSelfPermission(Manifest.permission.ACCESS_MEDIA_LOCATION) != PackageManager.PERMISSION_GRANTED
        ) {
            asked = true
            runCatching { permission.launch(Manifest.permission.ACCESS_MEDIA_LOCATION) }
        }
    }
    LumeSheet(visible = visible, onDismissRequest = onDismiss) {
        val details by produceState(MediaDetails.Empty, item.id, item.dateModified, version) {
            value = callbacks.details(item)
        }
        val faces by remember(item.id) { callbacks.facesIn(item.id) }.collectAsStateWithLifecycle(emptyList())
        InfoSheetContent(item, details, faces, formats, onOpenPlace, onOpenPerson, callbacks::setCaption)
    }
}

@Composable
private fun PipParamsBinder(player: ExoPlayer, activity: Activity) {
    val playing = playbackStateOf(player).value.isPlaying
    LaunchedEffect(player, playing) {
        pipParams(player)?.let { runCatching { activity.setPictureInPictureParams(it) } }
    }
    DisposableEffect(player) {
        onDispose {
            runCatching { activity.setPictureInPictureParams(PictureInPictureParams.Builder().setAutoEnterEnabled(false).build()) }
        }
    }
}

@Composable
private fun rememberIsInPictureInPicture(): Boolean {
    val activity = LocalActivity.current as? ComponentActivity ?: return false
    var inPip by remember(activity) { mutableStateOf(activity.isInPictureInPictureMode) }
    DisposableEffect(activity) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { inPip = it.isInPictureInPictureMode }
        activity.addOnPictureInPictureModeChangedListener(listener)
        onDispose { activity.removeOnPictureInPictureModeChangedListener(listener) }
    }
    return inPip
}

@Composable
private fun SystemBars(activity: Activity?, hide: Boolean, lightIcons: Boolean) {
    val window = activity?.window ?: return
    val controller = remember(window) { WindowCompat.getInsetsController(window, window.decorView) }
    SideEffect {
        controller.isAppearanceLightStatusBars = !lightIcons
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (hide) controller.hide(WindowInsetsCompat.Type.statusBars()) else controller.show(WindowInsetsCompat.Type.statusBars())
    }
    DisposableEffect(controller) {
        onDispose { controller.show(WindowInsetsCompat.Type.statusBars()) }
    }
}

private fun LazyPagingItems<MediaItem>.peekOrNull(index: Int): MediaItem? = if (index in 0 until itemCount) peek(index) else null

@Composable
private fun WallpaperAlert(visible: Boolean, item: MediaItem, context: Context, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val failed = stringResource(R.string.viewer_wallpaper_failed)
    val done = stringResource(R.string.viewer_wallpaper_done)
    fun apply(target: WallpaperSetter.Target) {
        onDone()
        scope.launch {
            val ok = WallpaperSetter.set(context, item.uri, target)
            android.widget.Toast.makeText(context, if (ok) done else failed, android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    LumeAlert(
        visible = visible,
        title = stringResource(R.string.viewer_wallpaper),
        actions = listOf(
            LumeAlertAction(stringResource(R.string.viewer_wallpaper_home)) { apply(WallpaperSetter.Target.HOME) },
            LumeAlertAction(stringResource(R.string.viewer_wallpaper_lock)) { apply(WallpaperSetter.Target.LOCK) },
            LumeAlertAction(stringResource(R.string.viewer_wallpaper_both)) { apply(WallpaperSetter.Target.BOTH) },
            LumeAlertAction(stringResource(R.string.viewer_wallpaper_cancel), primary = true, onClick = onDone),
        ),
        onDismissRequest = onDone,
    )
}
