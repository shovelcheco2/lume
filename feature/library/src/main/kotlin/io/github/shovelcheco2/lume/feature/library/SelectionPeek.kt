package io.github.shovelcheco2.lume.feature.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.media3.common.Player
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Precision
import io.github.shovelcheco2.lume.core.designsystem.components.PeekPopup
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.player.LumePlayerPool
import io.github.shovelcheco2.lume.core.player.PlayerSurface
import io.github.shovelcheco2.lume.core.player.rememberLumePlayer
import io.github.shovelcheco2.lume.core.player.setLumeAudioFocus
import io.github.shovelcheco2.lume.core.player.setLumeMedia

val LocalPeekPlayers = staticCompositionLocalOf<LumePlayerPool?> { null }

@Composable
internal fun SelectionPeek(screen: LibraryScreenState) {
    val target = screen.peekTarget ?: return
    val item = target.item
    PeekPopup(
        expanded = screen.peekExpanded,
        anchor = target.bounds,
        onDismissRequest = { screen.peekExpanded = false },
        onClosed = { screen.peekTarget = null },
        previewAspectRatio = item.previewAspect(),
    ) {
        PeekMedia(item, Modifier.fillMaxSize())
    }
}

@Composable
internal fun PeekMedia(item: MediaItem, modifier: Modifier = Modifier) {
    Box(modifier) {
        MediaImage(item, Modifier.fillMaxSize())
        if (item.isVideo) {
            LocalPeekPlayers.current?.let { PeekVideo(it, item) }
        } else {
            val context = LocalContext.current
            val window = LocalWindowInfo.current.containerSize
            val side = maxOf(window.width, window.height).coerceAtLeast(1)
            val request = remember(item.uri, item.dateModified, side) {
                ImageRequest.Builder(context)
                    .data(item.uri)
                    .memoryCacheKeyExtra("modified", item.dateModified.toString())
                    // The preview grows from the cell's size; sized by its first constraints it would stay blurry.
                    .size(side, side)
                    .precision(Precision.INEXACT)
                    .build()
            }
            AsyncImage(request, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun PeekVideo(pool: LumePlayerPool, item: MediaItem) {
    val player = rememberLumePlayer(pool, "peek:${item.id}")
    LaunchedEffect(player, item.id) {
        // Muted, and without audio focus so music playing elsewhere keeps going.
        player.setLumeAudioFocus(false)
        player.volume = 0f
        player.repeatMode = Player.REPEAT_MODE_ONE
        player.setLumeMedia(item)
        player.playWhenReady = true
    }
    PlayerSurface(
        player,
        Modifier.fillMaxSize(),
        ContentScale.Crop,
        placeholder = { MediaImage(item, Modifier.fillMaxSize()) },
        aspectRatio = item.previewAspect(),
    )
}
