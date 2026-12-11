package io.github.shovelcheco2.lume.debug

import android.os.SystemClock
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import coil3.compose.AsyncImage
import io.github.shovelcheco2.lume.R
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.permission.RequestMediaPermission
import io.github.shovelcheco2.lume.core.media.thumbnail.MediaThumbnail
import java.text.DateFormat
import java.util.Date

private const val COLUMNS = 4

@Composable
fun MediaDebugScreen(viewModel: MediaDebugViewModel = hiltViewModel()) {
    val permission by viewModel.permissions.state.collectAsStateWithLifecycle()
    val status by viewModel.sync.status.collectAsStateWithLifecycle()
    val counts by viewModel.counts.collectAsStateWithLifecycle()
    val months by viewModel.months.collectAsStateWithLifecycle()
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val items = viewModel.items.collectAsLazyPagingItems()
    val gridState = rememberLazyGridState()

    val openedAt = remember { SystemClock.elapsedRealtime() }
    var firstPageMs by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(items.itemCount > 0) {
        if (items.itemCount > 0 && firstPageMs == null) {
            firstPageMs = SystemClock.elapsedRealtime() - openedAt
            Log.i("LumeDebug", "first page shown in ${firstPageMs} ms, items=${items.itemCount}")
        }
    }

    val launcher = rememberLauncherForActivityResult(RequestMediaPermission()) {
        viewModel.permissions.refresh()
        viewModel.sync.requestSync(full = true)
    }

    val cellPx = LocalWindowInfo.current.containerSize.width / COLUMNS
    LaunchedEffect(gridState, items) {
        snapshotFlow { gridState.layoutInfo.visibleItemsInfo.let { (it.firstOrNull()?.index ?: 0) to (it.lastOrNull()?.index ?: -1) } }
            .collect { (first, last) ->
                viewModel.preloader.onVisibleRange(first, last, items.itemCount, cellPx) { i -> items.peek(i) }
            }
    }

    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val text = type.footnote.copy(color = colors.label)
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM) }

    Column(
        Modifier
            .fillMaxSize()
            .background(colors.background)
            .safeDrawingPadding(),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(stringResource(R.string.debug_media_title), style = type.title2.copy(color = colors.label))
            BasicText(stringResource(R.string.debug_media_permission, permission.name), style = text)
            BasicText(
                stringResource(
                    R.string.debug_media_counts,
                    counts.total, counts.photos, counts.videos, counts.favorites,
                    counts.hidden, counts.trashed, counts.motionPhotos, counts.livePhotos, months, albums,
                ),
                style = text,
            )
            val last = status.lastResult
            BasicText(
                stringResource(
                    R.string.debug_media_sync,
                    if (status.lastSyncAt > 0) dateFormat.format(Date(status.lastSyncAt)) else "-",
                    last?.durationMs ?: -1, last?.full ?: false,
                    last?.inserted ?: 0, last?.updated ?: 0, last?.deleted ?: 0,
                ),
                style = text,
            )
            BasicText(
                stringResource(
                    R.string.debug_media_timing,
                    status.firstLoadMs ?: -1, firstPageMs ?: -1,
                    if (status.isSyncing) "sync" else if (status.isAnalyzing) "analysis" else "idle",
                ),
                style = text,
            )
            status.lastError?.let { BasicText(it, style = text.copy(color = colors.red)) }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                DebugButton(stringResource(R.string.debug_media_request)) { launcher.launch(Unit) }
                DebugButton(stringResource(R.string.debug_media_full_sync)) { viewModel.sync.requestSync(full = true) }
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(COLUMNS),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(1.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            items(count = items.itemCount, key = items.itemKey { it.id }) { index ->
                val item = items[index]
                if (item == null) {
                    Box(
                        Modifier.aspectRatio(1f).background(colors.secondaryFill),
                    )
                } else {
                    AsyncImage(
                        model = MediaThumbnail.of(item),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.aspectRatio(1f).background(colors.secondaryFill),
                    )
                }
            }
        }
    }
}

@Composable
private fun DebugButton(label: String, onClick: () -> Unit) {
    BasicText(
        label,
        style = LumeTheme.typography.subheadline.copy(color = LumeTheme.colors.tint),
        modifier = Modifier
            .background(LumeTheme.colors.tertiaryFill, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
