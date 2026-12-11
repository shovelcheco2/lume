package io.github.shovelcheco2.lume.feature.memories.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.shovelcheco2.lume.core.media.memories.MemoryLook
import io.github.shovelcheco2.lume.core.media.memories.MemoryMusic
import io.github.shovelcheco2.lume.feature.show.engine.BuiltInTrack
import io.github.shovelcheco2.lume.feature.show.engine.MusicSource
import io.github.shovelcheco2.lume.feature.show.ui.ShowChromeScope
import io.github.shovelcheco2.lume.feature.show.ui.ShowRoute
import io.github.shovelcheco2.lume.feature.show.ui.ShowViewModel

@Composable
fun MemoryPlayerRoute(
    onClose: () -> Unit,
    viewModel: MemoryPlayerViewModel = hiltViewModel(),
    showViewModel: ShowViewModel = hiltViewModel(),
) {
    val ui by viewModel.uiState.collectAsStateWithLifecycle()
    val export by viewModel.exportState.collectAsStateWithLifecycle()
    val share by viewModel.shareUri.collectAsStateWithLifecycle()
    ShowRoute(onClose = onClose, viewModel = showViewModel) {
        MemoryPlayerChrome(ui, viewModel, onShare = viewModel::share)
    }
    MemoryExportAlert(export, onCancel = viewModel::cancelExport, onDismiss = viewModel::dismissExport)
    ShareExportEffect(share, viewModel::onShared)
}

@Composable
fun ShowChromeScope.MemoryPlayerChrome(
    ui: MemoryPlayerUi,
    callbacks: MemoryPlayerCallbacks,
    onShare: () -> Unit,
    initialPanel: MemoryPlayerPanel = MemoryPlayerPanel.None,
) {
    val movie = state.settings.movie
    // The engine's own movie settings drive what is on screen, so a look or track change shows at once; the memory
    // keeps it for the next time it plays.
    val shown = if (ui.adHoc) {
        ui.copy(
            title = movie?.title.orEmpty(),
            look = movie?.look ?: ui.look,
            items = state.scenes.flatMap { it.items },
        )
    } else {
        ui.copy(look = movie?.look ?: ui.look)
    }
    val live = remember(callbacks, this) {
        object : MemoryPlayerCallbacks by callbacks {
            override fun setLook(look: MemoryLook) {
                val settings = state.settings
                settings.movie?.let { actions.updateSettings(settings.copy(movie = it.copy(look = look))) }
                if (!ui.adHoc) callbacks.setLook(look)
            }

            override fun setMusic(music: MemoryMusic) {
                music.toSource()?.let { actions.updateSettings(state.settings.copy(musicSource = it)) }
                if (!ui.adHoc) callbacks.setMusic(music)
            }
        }
    }
    var panel by rememberSaveable { mutableStateOf(initialPanel) }
    var renaming by remember { mutableStateOf(false) }
    var muted by rememberSaveable { mutableStateOf(!state.settings.playVideoSound) }
    MemoryPlayerControls(
        ui = shown,
        callbacks = live,
        panel = panel,
        onPanel = { panel = it },
        onRename = { renaming = true },
        onShare = onShare,
        muted = muted,
        onMutedChange = {
            muted = it
            actions.updateSettings(state.settings.copy(playVideoSound = !it))
        },
    )
    MemoryMusicSheet(
        visible = panel == MemoryPlayerPanel.Music,
        music = ui.music,
        onMusic = live::setMusic,
        onDismiss = { panel = MemoryPlayerPanel.Mixes },
    )
    ManagePhotosSheet(
        visible = panel == MemoryPlayerPanel.ManagePhotos,
        ui = ui,
        onDone = { ids, full ->
            callbacks.setItems(ids, full)
            panel = MemoryPlayerPanel.None
        },
        onDismiss = { panel = MemoryPlayerPanel.None },
    )
    CoverSheet(
        visible = panel == MemoryPlayerPanel.Cover,
        ui = ui,
        onCover = callbacks::setCover,
        onDismiss = { panel = MemoryPlayerPanel.None },
    )
    RenameMemoryAlert(
        memory = if (renaming) MemoryCardUi(ui.id, ui.title, null, null, ui.favorite) else null,
        onRename = { _, title -> callbacks.rename(title) },
        onDismiss = { renaming = false },
    )
}

private fun MemoryMusic.toSource(): MusicSource? = when (this) {
    MemoryMusic.Auto -> null
    MemoryMusic.None -> MusicSource.None
    is MemoryMusic.BuiltIn -> BuiltInTrack.entries.firstOrNull { it.name == name }?.let { MusicSource.BuiltIn(it) }
    is MemoryMusic.Device -> MusicSource.Device(Uri.parse(uri), title)
}
