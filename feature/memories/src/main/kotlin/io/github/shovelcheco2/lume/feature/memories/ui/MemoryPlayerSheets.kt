package io.github.shovelcheco2.lume.feature.memories.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.designsystem.components.InsetGroup
import io.github.shovelcheco2.lume.core.designsystem.components.LumeListRow
import io.github.shovelcheco2.lume.core.designsystem.components.LumeSheet
import io.github.shovelcheco2.lume.core.designsystem.components.LumeToggleRow
import io.github.shovelcheco2.lume.core.designsystem.components.SheetDetent
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcon
import io.github.shovelcheco2.lume.core.designsystem.icons.LumeIcons
import io.github.shovelcheco2.lume.core.media.memories.MemoryMusic
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.feature.library.LocalMediaImage
import io.github.shovelcheco2.lume.feature.memories.R
import io.github.shovelcheco2.lume.feature.show.audio.rememberMusicPicker
import io.github.shovelcheco2.lume.feature.show.audio.titleRes
import io.github.shovelcheco2.lume.feature.show.engine.BuiltInTrack
import java.text.NumberFormat
import io.github.shovelcheco2.lume.feature.show.R as ShowR

@Composable
fun musicLabel(music: MemoryMusic): String = when (music) {
    MemoryMusic.Auto -> stringResource(R.string.memories_ui_music_auto)
    MemoryMusic.None -> stringResource(ShowR.string.show_music_none)
    is MemoryMusic.BuiltIn -> BuiltInTrack.entries.firstOrNull { it.name == music.name }
        ?.let { stringResource(it.titleRes) } ?: music.name
    is MemoryMusic.Device -> music.title ?: stringResource(R.string.memories_ui_music_device)
}

@Composable
private fun SheetHeader(title: String, onDone: () -> Unit) {
    val colors = LumeTheme.colors
    val type = LumeTheme.typography
    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(44.dp)) {
        BasicText(
            title,
            style = type.headline.copy(color = colors.label, textAlign = TextAlign.Center),
            modifier = Modifier.align(Alignment.Center).semantics { heading() },
        )
        BasicText(
            stringResource(R.string.memories_ui_done),
            style = type.body.copy(color = colors.tint, fontWeight = FontWeight.SemiBold),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .clip(RoundedRectangle(8.dp))
                .clickable(role = Role.Button, onClick = onDone)
                .padding(horizontal = 6.dp, vertical = 8.dp),
        )
    }
}

@Composable
fun MemoryMusicSheet(visible: Boolean, music: MemoryMusic, onMusic: (MemoryMusic) -> Unit, onDismiss: () -> Unit) {
    LumeSheet(visible = visible, onDismissRequest = onDismiss) {
        MemoryMusicContent(music, onMusic, onDismiss)
    }
}

@Composable
fun ColumnScope.MemoryMusicContent(music: MemoryMusic, onMusic: (MemoryMusic) -> Unit, onDone: () -> Unit) {
    val pick = rememberMusicPicker { onMusic(MemoryMusic.Device(it.uri.toString(), it.title)) }
    SheetHeader(stringResource(R.string.memories_ui_music), onDone)
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
        InsetGroup {
            CheckRow(stringResource(R.string.memories_ui_music_auto), music == MemoryMusic.Auto) { onMusic(MemoryMusic.Auto) }
            CheckRow(stringResource(ShowR.string.show_music_none), music == MemoryMusic.None) { onMusic(MemoryMusic.None) }
        }
        InsetGroup(header = stringResource(R.string.memories_ui_music_builtin)) {
            BuiltInTrack.entries.forEach { track ->
                CheckRow(stringResource(track.titleRes), (music as? MemoryMusic.BuiltIn)?.name == track.name) {
                    onMusic(MemoryMusic.BuiltIn(track.name))
                }
            }
        }
        InsetGroup {
            val device = music as? MemoryMusic.Device
            LumeListRow(
                title = device?.title ?: stringResource(R.string.memories_ui_music_device),
                icon = LumeIcons.MusicNote,
                showChevron = device == null,
                onClick = pick,
                trailing = if (device != null) ({ Check() }) else null,
            )
        }
    }
}

@Composable
private fun CheckRow(title: String, checked: Boolean, onClick: () -> Unit) {
    LumeListRow(title = title, onClick = onClick, trailing = if (checked) ({ Check() }) else null)
}

@Composable
private fun Check() {
    LumeIcon(LumeIcons.Checkmark, null, tint = LumeTheme.colors.tint, size = 17.dp)
}

@Composable
fun ManagePhotosSheet(
    visible: Boolean,
    ui: MemoryPlayerUi,
    onDone: (ids: List<Long>, fullVideos: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    LumeSheet(visible = visible, onDismissRequest = onDismiss, detents = listOf(SheetDetent.Large)) {
        ManagePhotosContent(ui, onDone)
    }
}

@Composable
fun ColumnScope.ManagePhotosContent(ui: MemoryPlayerUi, onDone: (ids: List<Long>, fullVideos: Boolean) -> Unit) {
    val colors = LumeTheme.colors
    val number = NumberFormat.getIntegerInstance()
    var included by remember(ui.items) { mutableStateOf(ui.items.map { it.id }.toSet()) }
    var fullVideos by remember(ui.fullVideos) { mutableStateOf(ui.fullVideos) }
    SheetHeader(stringResource(R.string.memories_ui_manage_photos)) {
        onDone(ui.candidates.map { it.id }.filter { it in included }, fullVideos)
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        contentPadding = PaddingValues(bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.weight(1f).fillMaxWidth(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "options") {
            Column {
                InsetGroup(footer = stringResource(R.string.memories_ui_full_videos_footer)) {
                    LumeToggleRow(stringResource(R.string.memories_ui_full_videos), fullVideos, { fullVideos = it })
                }
                BasicText(
                    pluralStringResource(
                        R.plurals.memories_ui_included,
                        ui.candidates.size,
                        number.format(included.size),
                        number.format(ui.candidates.size),
                    ),
                    style = LumeTheme.typography.footnote.copy(color = colors.secondaryLabel),
                    modifier = Modifier.padding(start = 20.dp, bottom = 8.dp),
                )
            }
        }
        items(ui.candidates, key = { it.id }) { item ->
            val on = item.id in included
            PickCell(
                item = item,
                checked = on,
                dimmed = !on,
                state = stringResource(if (on) R.string.memories_ui_included_state else R.string.memories_ui_excluded_state),
                onClick = { included = if (on) included - item.id else included + item.id },
            )
        }
    }
}

@Composable
fun CoverSheet(visible: Boolean, ui: MemoryPlayerUi, onCover: (Long) -> Unit, onDismiss: () -> Unit) {
    LumeSheet(visible = visible, onDismissRequest = onDismiss) {
        CoverContent(ui, onCover, onDismiss)
    }
}

@Composable
fun ColumnScope.CoverContent(ui: MemoryPlayerUi, onCover: (Long) -> Unit, onDone: () -> Unit) {
    SheetHeader(stringResource(R.string.memories_ui_choose_cover), onDone)
    val cover = ui.cover?.id
    LazyVerticalGrid(
        columns = GridCells.Fixed(4),
        contentPadding = PaddingValues(bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.weight(1f).fillMaxWidth(),
    ) {
        items(ui.items.filter { !it.isVideo }, key = { it.id }) { item ->
            PickCell(
                item = item,
                checked = item.id == cover,
                dimmed = false,
                state = if (item.id == cover) stringResource(R.string.memories_ui_cover_state) else "",
                onClick = { onCover(item.id) },
            )
        }
    }
}

@Composable
private fun PickCell(item: MediaItem, checked: Boolean, dimmed: Boolean, state: String, onClick: () -> Unit) {
    val colors = LumeTheme.colors
    Box(
        Modifier
            .aspectRatio(1f)
            .clickable(role = Role.Checkbox, onClick = onClick)
            .semantics { stateDescription = state },
    ) {
        LocalMediaImage.current(item, ContentScale.Crop, Modifier.fillMaxSize())
        if (dimmed) Box(Modifier.fillMaxSize().background(colors.background.copy(alpha = 0.55f)))
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .padding(5.dp)
                .size(22.dp)
                .clip(CircleShape)
                .background(if (checked) colors.tint else Color.Black.copy(alpha = 0.15f))
                .border(1.5.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) LumeIcon(LumeIcons.Checkmark, null, tint = Color.White, size = 12.dp)
        }
    }
}
