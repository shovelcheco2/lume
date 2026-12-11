package io.github.shovelcheco2.lume.feature.editor

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import android.net.Uri
import java.io.File
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.github.shovelcheco2.lume.core.designsystem.LumeTheme
import io.github.shovelcheco2.lume.core.media.edit.EditSource
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.thumbnail.MediaThumbnail

@Composable
fun EditorRoute(
    mediaId: Long,
    onClose: () -> Unit,
    onDuplicated: (Long) -> Unit = {},
    viewModel: EditorViewModel = hiltViewModel(),
) {
    LaunchedEffect(mediaId) { viewModel.open(mediaId) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        viewModel.access?.onResult?.invoke(result.resultCode == Activity.RESULT_OK)
    }
    val access = viewModel.access
    LaunchedEffect(access) {
        if (access != null) launcher.launch(IntentSenderRequest.Builder(access.sender).build())
    }
    val doc = viewModel.document?.takeIf { it.item.id == mediaId }
    // The viewer stays composed underneath; this keeps its pager and gestures from seeing touches meant for the editor.
    val shield = Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
    if (doc == null) {
        Box(shield.background(LumeTheme.colors.background))
        return
    }
    val item = doc.item
    val live = rememberLiveClip(doc.source.motion)
    val video = if (item.isVideo) {
        val uri = remember(doc.source) { (doc.source.model as? File)?.let(Uri::fromFile) ?: doc.source.model as Uri }
        rememberEditorVideo(viewModel.players, uri, doc.session.recipe.motion.muted)
    } else {
        null
    }
    val photo = if (item.isVideo) {
        remember(video) {
            val draw: EditorPhoto = { recipe, thumbnail, modifier -> if (video != null) VideoSurface(video, recipe, thumbnail, modifier) }
            draw
        }
    } else {
        rememberEditorPhoto(item, doc.source, live)
    }
    val exportProgress by viewModel.exportProgress.collectAsState()
    fun finish() {
        viewModel.close()
        onClose()
    }
    EditorScreen(
        session = doc.session,
        aspect = doc.source.width.toFloat() / doc.source.height.coerceAtLeast(1),
        isLive = doc.source.motion != null,
        live = live,
        photo = photo,
        menu = EditorMenuActions(
            copy = viewModel::copyEdits,
            paste = if (viewModel.canPaste) viewModel::pasteEdits else null,
            saveCopy = if (item.isInVault) {
                null
            } else {
                {
                    video?.pause()
                    viewModel.saveCopy { id ->
                        finish()
                        onDuplicated(id)
                    }
                }
            },
        ),
        onCancel = ::finish,
        onDone = {
            video?.pause()
            viewModel.save(::finish)
        },
        onRevert = if (doc.revertible) ({ viewModel.revert(::finish) }) else null,
        busy = viewModel.busy,
        failed = viewModel.failed,
        onDismissFailure = viewModel::dismissFailure,
        modifier = shield,
        initialTool = if (item.isVideo) EditorTool.VIDEO else EditorTool.ADJUST,
        isVideo = item.isVideo,
        video = video,
        exportProgress = exportProgress,
    )
}

/** Draws [source]: after a saved edit that is the kept original, never the file with the edit already in it. */
@Composable
private fun rememberEditorPhoto(item: MediaItem, source: EditSource, live: LiveClip?): EditorPhoto {
    val context = LocalContext.current
    val full = remember(source, item.dateModified) {
        ImageRequest.Builder(context)
            .data(source.model)
            .memoryCacheKeyExtra("modified", item.dateModified.toString())
            .build()
    }
    val thumb: Any = remember(source, item.dateModified) {
        if (source.fromOriginal) {
            ImageRequest.Builder(context).data(source.model).size(ThumbnailPx).build()
        } else {
            MediaThumbnail.of(item)
        }
    }
    val image = rememberEditImage(source.model, item.dateModified)
    return remember(full, thumb, image, live) {
        { recipe, thumbnail, modifier ->
            val frame = live?.frame
            if (!thumbnail && frame != null) {
                Image(frame, item.displayName, contentScale = ContentScale.Crop, modifier = modifier.editPreview(recipe, image))
            } else {
                AsyncImage(
                    model = if (thumbnail) thumb else full,
                    contentDescription = if (thumbnail) null else item.displayName,
                    contentScale = if (thumbnail) ContentScale.Crop else ContentScale.Fit,
                    modifier = modifier.editPreview(recipe, image),
                )
            }
        }
    }
}

private const val ThumbnailPx = 256
