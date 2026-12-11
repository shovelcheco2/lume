package io.github.shovelcheco2.lume.feature.collections

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.compose.collectAsLazyPagingItems
import com.kyant.shapes.Capsule
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCapsuleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassCircleButton
import io.github.shovelcheco2.lume.core.designsystem.chrome.GlassSegmentedCapsule
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassBackdropHost
import io.github.shovelcheco2.lume.core.designsystem.glass.GlassStyle
import io.github.shovelcheco2.lume.core.designsystem.glass.lumeGlass
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.collections.CollectionRef
import io.github.shovelcheco2.lume.core.media.collections.CollectionsRepository
import io.github.shovelcheco2.lume.core.media.collections.SmartCollection
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissionState
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissions
import io.github.shovelcheco2.lume.core.media.permission.RequestMediaPermission
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.core.media.sync.MediaSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class PickerRequest(val kind: PickerKind, val multiple: Boolean)

enum class PickerKind(val filter: MediaFilter) {
    ALL(MediaFilter.All),
    IMAGES(MediaFilter.Photos),
    VIDEOS(MediaFilter.Videos),
}

@Immutable
internal data class PickerAlbum(val tile: CollectionTile, val filter: MediaFilter)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MediaPickerViewModel @Inject constructor(
    private val media: MediaRepository,
    collections: CollectionsRepository,
    private val permissions: MediaPermissions,
    private val sync: MediaSync,
) : ViewModel() {
    val permission: StateFlow<MediaPermissionState> = permissions.state

    private val pages = HashMap<MediaFilter, Flow<PagingData<MediaItem>>>()

    internal fun items(filter: MediaFilter): Flow<PagingData<MediaItem>> = pages.getOrPut(filter) {
        flow {
            val total = media.count(filter)
            emitAll(media.paged(filter, SortOrder.OLDEST_FIRST, initialPosition = total))
        }.cachedIn(viewModelScope)
    }

    internal val albums: StateFlow<List<PickerAlbum>> =
        combine(collections.smartCounts(), collections.allUserAlbums(), collections.deviceAlbums()) { smart, user, device ->
            Triple(smart, user, device)
        }.mapLatest { (smart, user, device) ->
            val coverIds = user.mapNotNull { it.coverId } + device.map { it.coverId }
            val covers = media.getAll(coverIds).associateBy { it.id }
            val favorites = media.ids(MediaFilter.Favorites).firstOrNull()?.let { media.get(it) }
            buildList {
                val fav = SmartCollection.FAVORITES
                if (smart[fav] > 0) add(
                    PickerAlbum(
                        CollectionTile(CollectionRef.Smart(fav).key, TileKind.SMART, cover = favorites, count = smart[fav], smart = fav),
                        fav.filter,
                    ),
                )
                user.filter { !it.isFolder && it.count > 0 }.forEach { u ->
                    add(
                        PickerAlbum(
                            CollectionTile(CollectionRef.Album(u.id).key, TileKind.USER_ALBUM, u.title, u.coverId?.let(covers::get), u.count, albumId = u.id),
                            u.filter,
                        ),
                    )
                }
                device.forEach { d ->
                    add(
                        PickerAlbum(
                            CollectionTile(CollectionRef.Device(d.bucketId).key, TileKind.DEVICE_ALBUM, d.name, covers[d.coverId], d.count),
                            MediaFilter.Album(d.bucketId),
                        ),
                    )
                }
            }
        }
            .flowOn(Dispatchers.IO)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onPermissionResult() {
        permissions.refresh()
        sync.requestSync()
    }

    suspend fun resolve(ids: List<Long>): List<MediaItem> =
        media.getAll(ids).filter { !it.isHidden && !it.isInVault && !it.isTrashed }
}

@Composable
fun MediaPickerRoute(
    request: PickerRequest,
    onCancel: () -> Unit,
    onPicked: (List<MediaItem>) -> Unit,
    viewModel: MediaPickerViewModel = hiltViewModel(),
) {
    val permission by viewModel.permission.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(0) }
    var albumKey by rememberSaveable { mutableStateOf<String?>(null) }
    var picked by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val album = albumKey?.let { key -> albums.firstOrNull { it.tile.key == key } }

    val finish: (List<Long>) -> Unit = { ids ->
        scope.launch {
            val items = viewModel.resolve(ids)
            if (items.isNotEmpty()) onPicked(items)
        }
    }
    val onTap: (MediaItem) -> Unit = { item ->
        if (!request.multiple) {
            finish(listOf(item.id))
        } else {
            picked = if (item.id in picked) picked - item.id else picked + item.id
        }
    }
    BackHandler(enabled = albumKey != null) { albumKey = null }

    val colors = LumeTheme.colors
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 60.dp
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 76.dp
    val padding = PaddingValues(top = top, bottom = bottom)

    GlassBackdropHost(
        modifier = Modifier.fillMaxSize(),
        content = { layer ->
            Box(layer.fillMaxSize().background(colors.background)) {
                if (permission == MediaPermissionState.Denied) {
                    PermissionPrompt(onGranted = viewModel::onPermissionResult)
                } else {
                    AnimatedContent(
                        targetState = if (tab == 0) LIBRARY_KEY else albumKey,
                        transitionSpec = { fadeIn() togetherWith fadeOut() },
                        label = "pickerContent",
                    ) { key ->
                        when {
                            key == LIBRARY_KEY -> PickerGrid(viewModel.items(request.kind.filter), picked, request.multiple, onTap, padding)
                            key == null -> PickerAlbumList(albums, padding) { albumKey = it.tile.key }
                            else -> {
                                val shown = albums.firstOrNull { it.tile.key == key }
                                if (shown != null) {
                                    PickerGrid(
                                        viewModel.items(MediaFilter.Both(shown.filter, request.kind.filter)),
                                        picked,
                                        request.multiple,
                                        onTap,
                                        padding,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        chrome = {
            Box(Modifier.fillMaxSize()) {
                PickerTopBar(
                    title = when {
                        tab == 0 -> stringResource(R.string.picker_tab_library)
                        album != null -> tileTitle(album.tile)
                        else -> stringResource(R.string.collections_title)
                    },
                    count = picked.size,
                    multiple = request.multiple,
                    inAlbum = tab == 1 && album != null,
                    onCancel = onCancel,
                    onBack = { albumKey = null },
                    onAdd = { finish(picked) },
                    modifier = Modifier.align(Alignment.TopCenter),
                )
                if (permission != MediaPermissionState.Denied) {
                    GlassSegmentedCapsule(
                        segments = listOf(stringResource(R.string.picker_tab_library), stringResource(R.string.collections_title)),
                        selectedIndex = tab,
                        onSelect = { tab = it },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .windowInsetsPadding(WindowInsets.navigationBars)
                            .padding(bottom = 16.dp),
                    )
                }
            }
        },
    )
}

private const val LIBRARY_KEY = "\u0000library"

@Composable
private fun PickerGrid(
    source: Flow<PagingData<MediaItem>>,
    picked: List<Long>,
    multiple: Boolean,
    onTap: (MediaItem) -> Unit,
    padding: PaddingValues,
) {
    val items = source.collectAsLazyPagingItems()
    val state = rememberLazyGridState()
    var positioned by remember { mutableStateOf(false) }
    LaunchedEffect(items.itemCount) {
        if (!positioned && items.itemCount > 0) {
            state.scrollToItem(items.itemCount - 1)
            positioned = true
        }
    }
    val pickedSet = remember(picked) { picked.toSet() }
    PickGrid(
        items = items,
        picked = pickedSet,
        selectionMode = multiple,
        onTap = onTap,
        state = state,
        contentPadding = padding,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun PickerAlbumList(albums: List<PickerAlbum>, padding: PaddingValues, onOpen: (PickerAlbum) -> Unit) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
        items(albums, key = { it.tile.key }) { album ->
            PickerRow(tileTitle(album.tile), LocalFormats.number(album.tile.count), onClick = { onOpen(album) }) {
                TileImage(album.tile)
            }
        }
    }
}

@Composable
private fun PickerTopBar(
    title: String,
    count: Int,
    multiple: Boolean,
    inAlbum: Boolean,
    onCancel: () -> Unit,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Box(
        modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        if (inAlbum) {
            GlassCircleButton(LumeIcons.ChevronLeft, stringResource(R.string.picker_back), onBack, Modifier.align(Alignment.CenterStart))
        } else {
            GlassCircleButton(LumeIcons.Close, stringResource(R.string.album_cancel), onCancel, Modifier.align(Alignment.CenterStart))
        }
        Column(
            Modifier
                .align(Alignment.Center)
                .widthIn(max = 220.dp)
                .heightIn(min = 44.dp)
                .lumeGlass(shape = { Capsule() }, style = GlassStyle.Control)
                .padding(horizontal = 18.dp, vertical = 5.dp)
                .semantics(mergeDescendants = true) { heading() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            BasicText(
                title,
                style = type.subheadline.copy(color = colors.label, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            BasicText(
                when {
                    !multiple -> stringResource(R.string.picker_select_one)
                    count == 0 -> stringResource(R.string.detail_select_items)
                    else -> pluralStringResource(R.plurals.detail_selected_items, count, LocalFormats.number(count))
                },
                style = type.caption1.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
                maxLines = 1,
            )
        }
        if (multiple) {
            GlassCapsuleButton(
                text = stringResource(R.string.picker_add),
                onClick = onAdd,
                tinted = true,
                enabled = count > 0,
                modifier = Modifier.align(Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun PermissionPrompt(onGranted: () -> Unit) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val launcher = rememberLauncherForActivityResult(RequestMediaPermission()) { onGranted() }
    Column(
        Modifier.fillMaxSize().padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BasicText(
            stringResource(R.string.picker_permission_title),
            style = type.title3.copy(color = colors.label, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center),
        )
        BasicText(
            stringResource(R.string.picker_permission_body),
            style = type.subheadline.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
            modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
        )
        GlassCapsuleButton(stringResource(R.string.picker_permission_allow), onClick = { launcher.launch(Unit) }, tinted = true)
    }
}
