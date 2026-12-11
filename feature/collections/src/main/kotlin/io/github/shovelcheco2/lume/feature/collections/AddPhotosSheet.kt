package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSheet
import io.github.shovelcheco2.lume.core.designsystem.components.MediaCell
import io.github.shovelcheco2.lume.core.designsystem.components.SheetDetent
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import kotlinx.coroutines.flow.Flow

@Composable
internal fun AddPhotosSheet(
    visible: Boolean,
    library: Flow<PagingData<MediaItem>>,
    onDismiss: () -> Unit,
    onAdd: (Set<Long>) -> Unit,
) {
    var picked by rememberSaveable { mutableStateOf(emptySet<Long>()) }
    val close = {
        picked = emptySet()
        onDismiss()
    }
    LumeSheet(visible = visible, onDismissRequest = close, detents = listOf(SheetDetent.Large)) {
        // Collected only while the sheet is up, so the album screen does not page the whole Fototeca.
        val items = library.collectAsLazyPagingItems()
        AddPhotosContent(
            items = items,
            picked = picked,
            onToggle = { id -> picked = if (id in picked) picked - id else picked + id },
            onCancel = close,
            onAdd = {
                onAdd(picked)
                close()
            },
        )
    }
}

@Composable
internal fun ColumnScope.AddPhotosContent(
    items: LazyPagingItems<MediaItem>,
    picked: Set<Long>,
    onToggle: (Long) -> Unit,
    onCancel: () -> Unit,
    onAdd: () -> Unit,
    state: LazyGridState = rememberLazyGridState(),
) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    val n = picked.size
    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(52.dp)) {
        BasicText(
            stringResource(R.string.album_cancel),
            style = type.body.copy(color = colors.tint),
            modifier = Modifier.align(Alignment.CenterStart).pressable(onCancel),
        )
        Column(Modifier.align(Alignment.Center).semantics(mergeDescendants = true) { heading() }, horizontalAlignment = Alignment.CenterHorizontally) {
            BasicText(stringResource(R.string.album_add_photos), style = type.headline.copy(color = colors.label, textAlign = TextAlign.Center))
            BasicText(
                if (n == 0) stringResource(R.string.detail_select_items) else pluralStringResource(R.plurals.detail_selected_items, n, LocalFormats.number(n)),
                style = type.footnote.copy(color = colors.secondaryLabel, textAlign = TextAlign.Center),
            )
        }
        BasicText(
            stringResource(R.string.album_add),
            style = type.body.copy(color = colors.tint, fontWeight = FontWeight.SemiBold),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .alpha(if (n > 0) 1f else 0.35f)
                .pressable(if (n > 0) onAdd else null),
        )
    }
    var positioned by remember { mutableStateOf(false) }
    LaunchedEffect(items.itemCount) {
        if (!positioned && items.itemCount > 0) {
            state.scrollToItem(items.itemCount - 1)
            positioned = true
        }
    }
    PickGrid(
        items = items,
        picked = picked,
        selectionMode = true,
        onTap = { onToggle(it.id) },
        state = state,
        modifier = Modifier.fillMaxWidth().weight(1f),
    )
}

@Composable
internal fun PickGrid(
    items: LazyPagingItems<MediaItem>,
    picked: Set<Long>,
    selectionMode: Boolean,
    onTap: (MediaItem) -> Unit,
    state: LazyGridState,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val colors = LumeTheme.colors
    val image = LocalMediaImage.current
    val placeholder = colors.secondaryFill
    val photo = stringResource(R.string.add_photos_photo)
    val video = stringResource(R.string.add_photos_video)
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        state = state,
        horizontalArrangement = Arrangement.spacedBy(1.5.dp),
        verticalArrangement = Arrangement.spacedBy(1.5.dp),
        contentPadding = contentPadding,
        modifier = modifier,
    ) {
        items(items.itemCount, key = items.itemKey { it.id }) { index ->
            val item = items[index]
            if (item == null) {
                Box(Modifier.aspectRatio(1f).background(placeholder))
            } else {
                MediaCell(
                    contentDescription = if (item.isVideo) video else photo,
                    isFavorite = item.isFavorite,
                    selectionMode = selectionMode,
                    selected = item.id in picked,
                    onClick = { onTap(item) },
                ) {
                    image(item, ContentScale.Crop, Modifier.fillMaxSize().background(placeholder))
                }
            }
        }
    }
}
