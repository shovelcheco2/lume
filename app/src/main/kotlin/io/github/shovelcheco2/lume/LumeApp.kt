package io.github.shovelcheco2.lume

import io.github.shovelcheco2.lume.feature.show.ui.LocalStartShow
import io.github.shovelcheco2.lume.feature.show.ui.SHOW_ROUTE
import io.github.shovelcheco2.lume.feature.show.ui.ShowLauncher
import io.github.shovelcheco2.lume.feature.show.ui.ShowRequest
import io.github.shovelcheco2.lume.feature.show.ui.ShowRoute
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navDeepLink
import io.github.shovelcheco2.lume.core.designsystem.LumeMotion
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.catalog.CatalogScreen
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassTabItem
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissionState
import io.github.shovelcheco2.lume.debug.MediaDebugScreen
import io.github.shovelcheco2.lume.feature.library.LibraryBarModel
import io.github.shovelcheco2.lume.feature.library.LibraryBottomBar
import io.github.shovelcheco2.lume.feature.library.LibraryContentRoute
import io.github.shovelcheco2.lume.feature.library.LibraryHandle
import io.github.shovelcheco2.lume.feature.library.LibrarySelectionBar
import io.github.shovelcheco2.lume.feature.library.LibraryTopChromeRoute
import io.github.shovelcheco2.lume.feature.library.LibraryView
import io.github.shovelcheco2.lume.feature.library.LocalShowInLibrary
import io.github.shovelcheco2.lume.feature.library.rememberAllSelectedFavorite
import io.github.shovelcheco2.lume.feature.library.rememberLibraryHandle
import kotlinx.coroutines.launch
import io.github.shovelcheco2.lume.feature.collections.AlbumPickerSheet
import io.github.shovelcheco2.lume.feature.collections.CollectionsRoute
import io.github.shovelcheco2.lume.feature.collections.CollectionsRoutes
import io.github.shovelcheco2.lume.feature.collections.collectionsGraph
import io.github.shovelcheco2.lume.feature.memories.ui.memoriesGraph
import io.github.shovelcheco2.lume.feature.memories.ui.playMemory
import io.github.shovelcheco2.lume.feature.search.SearchRoute
import io.github.shovelcheco2.lume.feature.viewer.LocalAddToAlbum
import io.github.shovelcheco2.lume.feature.viewer.LocalOpenEditor
import io.github.shovelcheco2.lume.feature.viewer.ViewerJump
import io.github.shovelcheco2.lume.feature.editor.EditorRoute
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import androidx.compose.animation.AnimatedVisibility
import io.github.shovelcheco2.lume.feature.viewer.MediaViewerRoute
import io.github.shovelcheco2.lume.feature.viewer.ViewerRequest
import io.github.shovelcheco2.lume.launch.AppShortcut
import io.github.shovelcheco2.lume.launch.ExternalViewer
import io.github.shovelcheco2.lume.launch.LaunchTarget
import io.github.shovelcheco2.lume.launch.LaunchTargetSaver
import io.github.shovelcheco2.lume.core.media.collections.CollectionRef
import io.github.shovelcheco2.lume.core.media.collections.SmartCollection
import io.github.shovelcheco2.lume.feature.memories.ui.MemoriesRoutes
import androidx.compose.runtime.LaunchedEffect

private object Routes {
    const val LIBRARY = "library"
    const val COLLECTIONS = "collections"
    const val SEARCH = "search"
    const val CATALOG = "debug/catalog"
    const val MEDIA_DEBUG = "debug/media"
}

private val TopLevel = listOf(Routes.LIBRARY, Routes.COLLECTIONS)

@Composable
fun LumeApp(
    launch: LaunchTarget? = null,
    onLaunchHandled: () -> Unit = {},
    onExternalClosed: (LaunchTarget) -> Unit = {},
) {
    val nav = rememberNavController()
    val library = rememberLibraryHandle()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: Routes.COLLECTIONS
    val colors = LumeTheme.colors
    val scope = rememberCoroutineScope()
    var viewer by rememberSaveable(stateSaver = ViewerRequest.Saver) { mutableStateOf<ViewerRequest?>(null) }
    var albumPicker by rememberSaveable { mutableStateOf<List<Long>?>(null) }
    val addToAlbum = remember { { ids: List<Long> -> albumPicker = ids } }
    var editing by rememberSaveable { mutableStateOf<Long?>(null) }
    val openEditor = remember { { item: MediaItem -> editing = item.id } }

    var external by rememberSaveable(stateSaver = LaunchTargetSaver) { mutableStateOf<LaunchTarget?>(null) }

    StatusBarAppearance(route, library, viewerOpen = viewer != null || external != null)

    LaunchedEffect(launch) {
        when (launch) {
            null -> return@LaunchedEffect
            is LaunchTarget.Shortcut -> when (launch.shortcut) {
                AppShortcut.SEARCH -> nav.navigate(Routes.SEARCH) { launchSingleTop = true }
                AppShortcut.FAVORITES -> nav.navigate(CollectionsRoutes.detail(CollectionRef.Smart(SmartCollection.FAVORITES).key))
                AppShortcut.MEMORIES -> nav.navigate(MemoriesRoutes.LIST) { launchSingleTop = true }
                AppShortcut.RECENTS -> {
                    nav.navigate(Routes.LIBRARY) {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                    scope.launch { library.screen.showNewest() }
                }
            }
            is LaunchTarget.Memory -> nav.playMemory(launch.id)
            is LaunchTarget.Media, is LaunchTarget.External -> {
                viewer = null
                external = launch
            }
        }
        onLaunchHandled()
    }

    val inPip = rememberIsInPictureInPicture()

    val startShow = remember(nav) {
        { request: ShowRequest ->
            ShowLauncher.prepare(request)
            nav.navigate(SHOW_ROUTE) { launchSingleTop = true }
        }
    }

    val showInLibrary = remember(nav, library) {
        { id: Long ->
            nav.navigate(Routes.LIBRARY) {
                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
            scope.launch { library.showItem(id) }
            Unit
        }
    }

    CompositionLocalProvider(
        LocalStartShow provides startShow,
        LocalAddToAlbum provides addToAlbum,
        LocalOpenEditor provides openEditor,
        LocalShowInLibrary provides showInLibrary,
    ) {
    Box(Modifier.fillMaxSize().testTagsAsResourceIds()) {
        GlassBackdropHost(
            // Hidden under the viewer in picture-in-picture: no point laying the grid out into that tiny window.
            modifier = Modifier.keepSizeWhile(inPip && viewer != null),
            content = { modifier ->
                NavHost(
                    navController = nav,
                    // A cold start opens on Coleções; recreation restores the saved back stack, so the last tab stays.
                    startDestination = Routes.COLLECTIONS,
                    modifier = modifier.fillMaxSize().background(colors.background),
                    enterTransition = { fadeIn(LumeMotion.smooth()) },
                    exitTransition = { fadeOut(LumeMotion.smooth()) },
                ) {
                    composable(Routes.LIBRARY) {
                        LibraryContentRoute(library, onOpen = { item ->
                            val index = library.visibleIndexOf(item.id) ?: return@LibraryContentRoute
                            library.screen.viewerItemId = item.id
                            viewer = ViewerRequest(item.id, index)
                        })
                    }
                    composable(SHOW_ROUTE) {
                        ShowRoute(onClose = { nav.popBackStack() })
                    }
                    composable(Routes.COLLECTIONS) {
                        CollectionsRoute(onNavigate = { target -> nav.navigate(target) })
                    }
                    collectionsGraph(nav, onSearch = { nav.navigate(Routes.SEARCH) { launchSingleTop = true } })
                    memoriesGraph(nav)
                    composable(Routes.SEARCH) {
                        SearchRoute(
                            onClose = { nav.popBackStack() },
                            onNavigate = { target -> nav.navigate(target) },
                            onPlayMemory = { id -> nav.playMemory(id) },
                        )
                    }
                    if (BuildConfig.DEBUG) {
                        composable(Routes.CATALOG, deepLinks = listOf(navDeepLink { uriPattern = "lume://debug/catalog" })) {
                            CatalogScreen()
                        }
                        composable(Routes.MEDIA_DEBUG, deepLinks = listOf(navDeepLink { uriPattern = "lume://debug/media" })) {
                            MediaDebugScreen()
                        }
                    }
                }
            },
            chrome = { AppChrome(route, nav, library) },
        )
        // An overlay rather than a destination: the grid stays composed underneath, so the photo can fly back into
        // its cell and the viewer pages through the very list the grid shows.
        viewer?.let { request ->
            MediaViewerRoute(
                items = library.items,
                request = request,
                sourceBounds = library::cellBounds,
                onCurrentChanged = { index, id ->
                    library.screen.viewerItemId = id
                    scope.launch { library.reveal(index) }
                },
                onClosed = {
                    viewer = null
                    library.screen.viewerItemId = null
                },
                onOpenPlace = { lat, lon, city ->
                    viewer = null
                    library.screen.viewerItemId = null
                    nav.navigate(CollectionsRoutes.place(lat, lon, city))
                },
                onOpenPerson = { id ->
                    viewer = null
                    library.screen.viewerItemId = null
                    nav.navigate(CollectionsRoutes.person(id))
                },
            )
        }
        external?.let { target ->
            ExternalViewer(
                target = target,
                onClosed = {
                    external = null
                    onExternalClosed(target)
                },
                onOpenPlace = { lat, lon, city ->
                    external = null
                    nav.navigate(CollectionsRoutes.place(lat, lon, city))
                },
                onOpenPerson = { id ->
                    external = null
                    nav.navigate(CollectionsRoutes.person(id))
                },
            )
        }
        AnimatedVisibility(
            visible = editing != null,
            enter = fadeIn(LumeMotion.smooth()),
            exit = fadeOut(LumeMotion.snappy()),
        ) {
            // Kept through the exit fade so the editor does not blank out before it is gone.
            val id = remember { mutableStateOf(editing) }
            editing?.let { id.value = it }
            id.value?.let { EditorRoute(mediaId = it, onClose = { editing = null }, onDuplicated = ViewerJump::show) }
        }
        AlbumPickerSheet(mediaIds = albumPicker, onDismiss = { albumPicker = null })
        VaultHost()
    }
    }
}

@Composable
private fun AppChrome(route: String, nav: NavHostController, library: LibraryHandle) {
    val onLibrary = route == Routes.LIBRARY
    // Buscar draws its own field where the tab bar would be.
    if (route !in TopLevel) return
    val screen = library.screen
    val selection = library.selection
    val scope = rememberCoroutineScope()

    BackHandler(enabled = onLibrary && selection.active) { library.viewModel.endSelection() }
    BackHandler(enabled = onLibrary && !selection.active && screen.view != LibraryView.ALL) {
        screen.view = if (screen.view == LibraryView.MONTHS) LibraryView.YEARS else LibraryView.ALL
    }

    val tabs = rememberTabs()
    val selectedTab = if (route == Routes.COLLECTIONS) 1 else 0
    Box(Modifier.fillMaxSize()) {
        if (onLibrary) {
            val startShow = LocalStartShow.current
            LibraryTopChromeRoute(
                library,
                onSlideshow = { ids ->
                    startShow(ShowRequest.Items(ids.toList(), chronological = true))
                    library.viewModel.endSelection()
                },
                onAddToAlbum = LocalAddToAlbum.current,
            )
        }
        val selecting = onLibrary && selection.active
        val allFavorite = rememberAllSelectedFavorite(library)
        AnimatedContent(
            targetState = selecting,
            transitionSpec = {
                (fadeIn(LumeMotion.smooth()) + scaleIn(LumeMotion.bouncy(), initialScale = 0.94f)) togetherWith
                    fadeOut(LumeMotion.snappy())
            },
            contentAlignment = Alignment.BottomCenter,
            label = "bottomChrome",
            modifier = Modifier.align(Alignment.BottomCenter),
        ) { isSelecting ->
            if (isSelecting) {
                LibrarySelectionBar(selection, library.viewModel, allFavorite)
            } else {
                val showLibraryBar = onLibrary && library.ui.permission != MediaPermissionState.Denied
                LibraryBottomBar(
                    tabs = tabs,
                    selectedTab = selectedTab,
                    onSelectTab = { index ->
                        val target = TopLevel[index]
                        // Search sits on top of a tab; leaving it first keeps it out of that tab's saved back stack,
                        // otherwise restoring the tab would bring Search back instead of the tab.
                        if (route == Routes.SEARCH) nav.popBackStack()
                        if (target == route) {
                            if (target == Routes.LIBRARY) scope.launch { screen.showNewest() }
                        } else if (target != nav.currentDestination?.route) {
                            nav.navigate(target) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    },
                    onSearch = {
                        if (route != Routes.SEARCH) nav.navigate(Routes.SEARCH) { launchSingleTop = true }
                    },
                    library = if (showLibraryBar) {
                        LibraryBarModel(
                            compact = screen.barCompact,
                            view = screen.view,
                            onView = { screen.view = it },
                            onShowNewest = { scope.launch { screen.showNewest() } },
                        )
                    } else {
                        null
                    },
                )
            }
        }
    }
}

@Composable
private fun rememberTabs(): List<GlassTabItem> {
    val libraryLabel = stringResource(R.string.tab_library)
    val collectionsLabel = stringResource(R.string.tab_collections)
    return remember(libraryLabel, collectionsLabel) {
        listOf(
            GlassTabItem(libraryLabel, LumeIcons.Library, LumeIcons.LibraryFill, testTag = LumeTestTags.TAB_LIBRARY),
            GlassTabItem(collectionsLabel, LumeIcons.Collections, LumeIcons.CollectionsFill, testTag = LumeTestTags.TAB_COLLECTIONS),
        )
    }
}

/** Light status bar icons over photos and the viewer, dark ones over light screens. */
@Composable
private fun StatusBarAppearance(route: String, library: LibraryHandle, viewerOpen: Boolean) {
    val activity = LocalActivity.current ?: return
    // The viewer drives the bars itself while it is open, and album screens choose theirs from what they show.
    if (viewerOpen || route == CollectionsRoutes.DETAIL) return
    val dark = LumeTheme.colors.isDark
    val ui = library.ui
    val overMedia = when (route) {
        Routes.LIBRARY -> library.screen.view == LibraryView.ALL && ui.permission != MediaPermissionState.Denied && ui.count != 0
        else -> false
    }
    SideEffect {
        WindowCompat.getInsetsController(activity.window, activity.window.decorView).isAppearanceLightStatusBars = !dark && !overMedia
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

private fun Modifier.keepSizeWhile(frozen: Boolean): Modifier = composed {
    val last = remember { arrayOfNulls<Constraints>(1) }
    layout { measurable, constraints ->
        val used = if (frozen) last[0] ?: constraints else constraints.also { last[0] = it }
        val placeable = measurable.measure(used)
        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
    }.clipToBounds()
}
