package io.github.shovelcheco2.lume.feature.collections.map

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.shovelcheco2.lume.core.media.collections.CollectionsRepository
import io.github.shovelcheco2.lume.core.media.model.MediaFilter
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.feature.collections.DetailKeys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@Immutable
internal data class MapMarker(val cluster: MapCluster, val cover: MediaItem?)

@Immutable
internal data class GeoBounds(
    val minLat: Double,
    val maxLat: Double,
    val minLon: Double,
    val maxLon: Double,
    val empty: Boolean = false,
)

internal data class SavedCamera(val latitude: Double, val longitude: Double, val zoom: Double)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
internal class MapViewModel @Inject constructor(
    collections: CollectionsRepository,
    private val media: MediaRepository,
) : ViewModel() {
    private val points: StateFlow<List<ProjectedPoint>?> = collections.located()
        .map { list -> list.map(::ProjectedPoint) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val bounds: StateFlow<GeoBounds?> = points.filterNotNull()
        .map { list ->
            if (list.isEmpty()) {
                GeoBounds(0.0, 0.0, 0.0, 0.0, empty = true)
            } else {
                GeoBounds(
                    minLat = list.minOf { it.point.latitude },
                    maxLat = list.maxOf { it.point.latitude },
                    minLon = list.minOf { it.point.longitude },
                    maxLon = list.maxOf { it.point.longitude },
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val viewport = MutableStateFlow<Pair<MapViewport, Double>?>(null)
    private val covers = HashMap<Long, MediaItem>()

    var savedCamera: SavedCamera? = null
        private set

    val markers: StateFlow<List<MapMarker>> = combine(points.filterNotNull(), viewport.filterNotNull()) { p, v -> p to v }
        .mapLatest { (p, v) ->
            val clusters = MapClustering.cluster(p, v.first, v.second)
            val missing = clusters.map { it.coverId }.filter { it !in covers }
            if (missing.isNotEmpty()) media.getAll(missing).forEach { covers[it.id] = it }
            clusters.map { MapMarker(it, covers[it.coverId]) }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun onCameraIdle(viewport: MapViewport, markerPx: Double) {
        savedCamera = SavedCamera(viewport.latitude, viewport.longitude, viewport.zoom)
        this.viewport.value = viewport to markerPx
    }

    fun keyFor(cluster: MapCluster): String =
        DetailKeys.area(MediaFilter.Area(cluster.minLat, cluster.maxLat, cluster.minLon, cluster.maxLon), cluster.city)
}
