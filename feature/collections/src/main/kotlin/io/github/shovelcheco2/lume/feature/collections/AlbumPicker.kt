package io.github.shovelcheco2.lume.feature.collections

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.kyant.shapes.RoundedRectangle
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSheet
import io.github.shovelcheco2.lume.core.designsystem.components.internal.pressable
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.collections.CollectionRef
import io.github.shovelcheco2.lume.core.media.collections.CollectionsRepository
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AlbumPickerViewModel @Inject constructor(
    private val collections: CollectionsRepository,
    private val media: MediaRepository,
) : ViewModel(), CollectionsCallbacks {
    val albums: StateFlow<List<CollectionTile>> = collections.allUserAlbums()
        .mapLatest { list ->
            val covers = media.getAll(list.mapNotNull { it.coverId }).associateBy { it.id }
            list.map { u ->
                CollectionTile(
                    key = CollectionRef.Album(u.id).key,
                    kind = TileKind.USER_ALBUM,
                    title = u.title,
                    cover = u.coverId?.let(covers::get),
                    count = u.count,
                    albumId = u.id,
                )
            }
        }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun add(albumId: Long, mediaIds: List<Long>) {
        viewModelScope.launch { collections.addToAlbum(albumId, mediaIds) }
    }

    fun createWith(title: String, mediaIds: List<Long>) {
        viewModelScope.launch { collections.createAlbum(title.trim(), mediaIds = mediaIds) }
    }
}

@Composable
fun AlbumPickerSheet(mediaIds: List<Long>?, onDismiss: () -> Unit, viewModel: AlbumPickerViewModel = hiltViewModel()) {
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    var alert by rememberSaveable(stateSaver = AlbumAlertSaver) { mutableStateOf<AlbumAlert?>(null) }
    val ids = mediaIds.orEmpty()
    LumeSheet(visible = mediaIds != null, onDismissRequest = onDismiss) {
        SheetTitle(stringResource(R.string.album_add_to), onDismiss)
        AlbumPickerList(
            albums = albums,
            onNew = { alert = AlbumAlert.NewAlbum() },
            onPick = { tile ->
                tile.albumId?.let { viewModel.add(it, ids) }
                onDismiss()
            },
            modifier = Modifier.weight(1f),
        )
    }
    AlbumAlertHost(
        alert,
        onDismiss = { alert = null },
        callbacks = viewModel,
        onCreated = { title ->
            viewModel.createWith(title, ids)
            onDismiss()
        },
    )
}

@Composable
internal fun AlbumPickerList(
    albums: List<CollectionTile>,
    onNew: () -> Unit,
    onPick: (CollectionTile) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LumeTheme.colors
    Column(modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)) {
        PickerRow(stringResource(R.string.album_new_ellipsis), subtitle = null, onClick = onNew) {
            Box(Modifier.fillMaxSize().background(colors.tertiaryFill), contentAlignment = Alignment.Center) {
                LumeIcon(LumeIcons.Plus, null, tint = colors.tint, size = 26.dp)
            }
        }
        if (albums.isEmpty()) {
            BasicText(
                stringResource(R.string.album_picker_empty),
                style = LumeTheme.typography.subheadline.copy(color = colors.secondaryLabel),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
            )
        }
        albums.forEach { tile ->
            PickerRow(tileTitle(tile), LocalFormats.number(tile.count), onClick = { onPick(tile) }) { TileImage(tile) }
        }
    }
}

@Composable
internal fun PickerRow(title: String, subtitle: String?, onClick: () -> Unit, image: @Composable () -> Unit) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(64.dp).clip(RoundedRectangle(12.dp))) { image() }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            BasicText(title, style = type.body.copy(color = colors.label), maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) BasicText(subtitle, style = type.subheadline.copy(color = colors.secondaryLabel), maxLines = 1)
        }
    }
}
