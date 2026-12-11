package io.github.shovelcheco2.lume.debug

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.cachedIn
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.shovelcheco2.lume.core.media.model.DateGranularity
import io.github.shovelcheco2.lume.core.media.model.MediaCounts
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissions
import io.github.shovelcheco2.lume.core.media.repository.MediaRepository
import io.github.shovelcheco2.lume.core.media.sync.MediaSync
import io.github.shovelcheco2.lume.core.media.thumbnail.ThumbnailPreloader
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class MediaDebugViewModel @Inject constructor(
    repository: MediaRepository,
    val permissions: MediaPermissions,
    val sync: MediaSync,
    val preloader: ThumbnailPreloader,
) : ViewModel() {
    val items = repository.paged().cachedIn(viewModelScope)
    val counts = repository.counts()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MediaCounts())
    val months = repository.dateGroups(DateGranularity.MONTH).map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)
    val albums = repository.albums().map { it.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    override fun onCleared() {
        preloader.clear()
    }
}
