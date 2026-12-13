package io.github.shovelcheco2.lume.feature.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.collectAsLazyPagingItems
import io.github.shovelcheco2.lume.feature.collections.CollectionsRoutes
import io.github.shovelcheco2.lume.feature.viewer.MediaViewerRoute
import io.github.shovelcheco2.lume.feature.viewer.ViewerRequest

@Composable
fun SearchRoute(
    onClose: () -> Unit,
    onNavigate: (String) -> Unit,
    onPlayMemory: (Long) -> Unit,
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val photos = viewModel.photos.collectAsLazyPagingItems()
    val textPhotos = viewModel.textPhotos.collectAsLazyPagingItems()
    var viewer by rememberSaveable(stateSaver = ViewerRequest.Saver) { mutableStateOf<ViewerRequest?>(null) }
    var viewerOnText by rememberSaveable { mutableStateOf(false) }
    var viewerHighlight by rememberSaveable { mutableStateOf<String?>(null) }

    Box(Modifier.fillMaxSize()) {
        SearchScreen(
            ui = ui,
            photos = photos,
            textPhotos = textPhotos,
            callbacks = viewModel,
            onClose = onClose,
            onNavigate = onNavigate,
            onPlayMemory = onPlayMemory,
            onOpen = { list, item, index ->
                viewerOnText = list == ResultList.TEXT
                viewerHighlight = highlightQueryFor(list, viewModel.plainTerms(ui.text))
                viewer = ViewerRequest(item.id, index)
            },
        )
        viewer?.let { request ->
            MediaViewerRoute(
                items = if (viewerOnText) textPhotos else photos,
                request = request,
                sourceBounds = { null },
                onCurrentChanged = { _, _ -> },
                onClosed = { viewer = null },
                highlightQuery = viewerHighlight,
                onOpenPlace = { lat, lon, city ->
                    viewer = null
                    onNavigate(CollectionsRoutes.place(lat, lon, city))
                },
                onOpenPerson = { id ->
                    viewer = null
                    onNavigate(CollectionsRoutes.person(id))
                },
            )
        }
    }
}

/**
 * Text to highlight in photos opened from search results: only the "Fotos" results list, as on iOS, where the
 * collection of photos with text opens them plain.
 */
internal fun highlightQueryFor(list: ResultList, terms: List<String>): String? =
    if (list == ResultList.PHOTOS) terms.joinToString(" ").ifBlank { null } else null
