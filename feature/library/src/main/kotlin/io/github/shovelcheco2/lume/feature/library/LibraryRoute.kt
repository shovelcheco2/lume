package io.github.shovelcheco2.lume.feature.library

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.permission.RequestMediaPermission
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

@Stable
class LibraryHandle internal constructor(
    val viewModel: LibraryViewModel,
    val screen: LibraryScreenState,
    val items: LazyPagingItems<MediaItem>,
    private val uiState: State<LibraryUiState>,
    private val selectionState: State<SelectionState>,
    internal val requestPermission: () -> Unit,
    internal val openSettings: () -> Unit,
) {
    val ui: LibraryUiState get() = uiState.value
    val selection: SelectionState get() = selectionState.value

    fun cellBounds(id: Long): Rect? = if (screen.view == LibraryView.ALL) cellBounds(screen, id) else null

    fun visibleIndexOf(id: Long): Int? =
        screen.gridState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id }?.index

    suspend fun reveal(index: Int) {
        if (index < 0 || index >= items.itemCount) return
        // A cell already on screen stays put, even if partly under the bars: moving the grid behind the viewer would
        // make the closing flight land somewhere the user did not leave it.
        if (screen.gridState.layoutInfo.visibleItemsInfo.any { it.index == index }) return
        screen.gridState.centerOn(index)
    }

    suspend fun showItem(id: Long) {
        screen.view = LibraryView.ALL
        val index = viewModel.positionOf(id)
        if (index < 0) return
        val ready = withTimeoutOrNull(3_000) {
            snapshotFlow { screen.positionedFor != null && screen.gridState.layoutInfo.totalItemsCount > index }.first { it }
        }
        if (ready != null) screen.gridState.centerOn(index)
    }
}

@Composable
fun rememberLibraryHandle(viewModel: LibraryViewModel = hiltViewModel()): LibraryHandle {
    val context = LocalContext.current
    val screen = rememberLibraryScreenState(levelKey = LibraryLevelKey)
    val items = viewModel.items.collectAsLazyPagingItems()
    val ui = viewModel.uiState.collectAsStateWithLifecycle()
    val selection = viewModel.selection.collectAsStateWithLifecycle()
    val permission = rememberLauncherForActivityResult(RequestMediaPermission()) { viewModel.onPermissionResult() }
    val confirm = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        viewModel.onConfirmResult(it.resultCode == Activity.RESULT_OK)
    }
    val chooserTitle = stringResource(R.string.library_share_chooser)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is LibraryEvent.Confirm -> confirm.launch(IntentSenderRequest.Builder(event.sender).build())
                is LibraryEvent.Share -> context.startActivity(Intent.createChooser(shareIntent(event), chooserTitle))
            }
        }
    }
    return remember(viewModel, screen, items) {
        LibraryHandle(
            viewModel = viewModel,
            screen = screen,
            items = items,
            uiState = ui,
            selectionState = selection,
            requestPermission = { permission.launch(Unit) },
            openSettings = {
                context.startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
                )
            },
        )
    }
}

private fun shareIntent(event: LibraryEvent.Share): Intent {
    val intent = if (event.uris.size == 1) {
        Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, event.uris.first())
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(event.uris))
    }
    return intent.setType(event.mimeType).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
}

@Composable
fun LibraryContentRoute(handle: LibraryHandle, onOpen: (MediaItem) -> Unit, modifier: Modifier = Modifier) {
    LibraryContent(
        ui = handle.ui,
        selection = handle.selection,
        items = handle.items,
        screen = handle.screen,
        callbacks = handle.viewModel,
        onOpen = onOpen,
        onRequestPermission = handle.requestPermission,
        onOpenSettings = handle.openSettings,
        modifier = modifier,
    )
}

@Composable
fun LibraryTopChromeRoute(
    handle: LibraryHandle,
    modifier: Modifier = Modifier,
    onSlideshow: ((Collection<Long>) -> Unit)? = null,
    onAddToAlbum: ((List<Long>) -> Unit)? = null,
) {
    LibraryTopBar(
        ui = handle.ui,
        selection = handle.selection,
        items = handle.items,
        screen = handle.screen,
        callbacks = handle.viewModel,
        onManageAccess = handle.requestPermission,
        modifier = modifier,
        onSlideshow = onSlideshow,
    )
    LibraryContextMenu(handle.screen, handle.viewModel, ContextMenuExtras(onAddToAlbum = onAddToAlbum))
}

@Composable
fun rememberAllSelectedFavorite(handle: LibraryHandle): Boolean {
    val ids = handle.selection.ids
    val snapshot = handle.items.itemSnapshotList
    return remember(ids, snapshot) {
        if (ids.isEmpty()) return@remember false
        var found = 0
        for (item in snapshot) {
            if (item != null && item.id in ids) {
                if (!item.isFavorite) return@remember false
                found++
            }
        }
        found > 0
    }
}
