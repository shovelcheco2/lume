package io.github.shovelcheco2.lume.launch

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.compose.collectAsLazyPagingItems
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.model.MediaType
import io.github.shovelcheco2.lume.core.media.model.SortOrder
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.feature.viewer.MediaViewerRoute
import io.github.shovelcheco2.lume.feature.viewer.ViewerRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

sealed interface ExternalShown {
    data class InLibrary(val item: MediaItem, val filter: MediaFilter, val index: Int, val pages: Flow<PagingData<MediaItem>>) : ExternalShown
    data class Standalone(val item: MediaItem) : ExternalShown
    data object Failed : ExternalShown
}

@HiltViewModel
class ExternalViewerViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val media: MediaRepository,
) : ViewModel() {

    private val _shown = MutableStateFlow<ExternalShown?>(null)
    val shown: StateFlow<ExternalShown?> = _shown.asStateFlow()
    private var loaded: LaunchTarget? = null

    fun load(target: LaunchTarget) {
        if (target == loaded) return
        loaded = target
        _shown.value = null
        viewModelScope.launch {
            _shown.value = when (target) {
                is LaunchTarget.Media -> media.get(target.id)?.takeIf(::isVisible)?.let { inLibrary(it, MediaFilter.All) }
                    ?: ExternalShown.Failed
                is LaunchTarget.External -> resolveExternal(target)
                else -> ExternalShown.Failed
            }
        }
    }

    private suspend fun resolveExternal(target: LaunchTarget.External): ExternalShown {
        val known = target.mediaStoreId?.let { media.get(it) }?.takeIf(::isVisible)
        // A library item pages through its device folder, as the album it sits in.
        if (known != null) return inLibrary(known, MediaFilter.Album(known.bucketId))
        return standalone(target.uri.toUri(), target.mimeType)?.let(ExternalShown::Standalone) ?: ExternalShown.Failed
    }

    private suspend fun inLibrary(item: MediaItem, filter: MediaFilter): ExternalShown {
        val index = media.ids(filter, SortOrder.OLDEST_FIRST).indexOf(item.id)
        if (index < 0) return ExternalShown.Standalone(item)
        val pages = media.paged(filter, SortOrder.OLDEST_FIRST, initialPosition = index).cachedIn(viewModelScope)
        return ExternalShown.InLibrary(item, filter, index, pages)
    }

    private fun isVisible(item: MediaItem) = !item.isHidden && !item.isInVault && !item.isTrashed

    private suspend fun standalone(uri: Uri, declaredType: String?): MediaItem? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mime = runCatching { resolver.getType(uri) }.getOrNull() ?: declaredType ?: return@withContext null
        val video = mime.startsWith("video/")
        if (!video && !mime.startsWith("image/")) return@withContext null
        var name = uri.lastPathSegment ?: ""
        var size = 0L
        runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    c.getString(0)?.let { name = it }
                    size = c.getLong(1)
                }
            }
        }
        var width = 0
        var height = 0
        var duration = 0L
        var rotation = 0
        runCatching {
            if (video) {
                MediaMetadataRetriever().use { r ->
                    r.setDataSource(context, uri)
                    width = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    height = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    rotation = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                }
            } else {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                width = options.outWidth.coerceAtLeast(0)
                height = options.outHeight.coerceAtLeast(0)
                rotation = resolver.openInputStream(uri)?.use { androidx.exifinterface.media.ExifInterface(it).rotationDegrees } ?: 0
            }
        }
        MediaItem(
            id = STANDALONE_ID,
            volume = MediaStore.VOLUME_EXTERNAL,
            uri = uri,
            displayName = name,
            mimeType = mime,
            type = if (video) MediaType.VIDEO else MediaType.IMAGE,
            dateTaken = 0L,
            localDay = 0,
            dateModified = 0L,
            width = width,
            height = height,
            orientation = rotation,
            durationMs = duration,
            sizeBytes = size,
            bucketId = 0L,
            bucketName = null,
            relativePath = null,
            isFavorite = false,
            isTrashed = false,
            isHidden = false,
            motionPhoto = null,
            livePhotoVideo = null,
        )
    }

    private companion object {
        // No MediaStore row has it, so it never matches faces, edits or favorites of a real item.
        const val STANDALONE_ID = Long.MIN_VALUE
    }
}

@Composable
fun ExternalViewer(
    target: LaunchTarget,
    onClosed: () -> Unit,
    onOpenPlace: (latitude: Double, longitude: Double, city: String?) -> Unit,
    onOpenPerson: (personId: Long) -> Unit,
    viewModel: ExternalViewerViewModel = hiltViewModel(),
) {
    LaunchedEffect(target) { viewModel.load(target) }
    val shown by viewModel.shown.collectAsStateWithLifecycle()
    when (val s = shown) {
        null -> Unit
        ExternalShown.Failed -> LaunchedEffect(s) { onClosed() }
        is ExternalShown.InLibrary -> MediaViewerRoute(
            items = s.pages.collectAsLazyPagingItems(),
            request = ViewerRequest(s.item.id, s.index),
            sourceBounds = { null },
            onCurrentChanged = { _, _ -> },
            onClosed = onClosed,
            onOpenPlace = onOpenPlace,
            onOpenPerson = onOpenPerson,
        )
        is ExternalShown.Standalone -> {
            val single = remember(s.item) { flowOf(PagingData.from(listOf(s.item))) }
            MediaViewerRoute(
                items = single.collectAsLazyPagingItems(),
                request = ViewerRequest(s.item.id, 0),
                sourceBounds = { null },
                onCurrentChanged = { _, _ -> },
                onClosed = onClosed,
                standalone = true,
            )
        }
    }
}
