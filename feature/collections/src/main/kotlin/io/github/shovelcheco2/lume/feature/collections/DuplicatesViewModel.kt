package io.github.shovelcheco2.lume.feature.collections

import android.content.IntentSender
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.shovelcheco2.lume.core.media.actions.MediaActions
import io.github.shovelcheco2.lume.core.media.duplicates.DuplicateGroup
import io.github.shovelcheco2.lume.core.media.duplicates.DuplicatesRepository
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class DuplicatesUi(val groups: List<DuplicateGroup>? = null)

@HiltViewModel
class DuplicatesViewModel @Inject constructor(
    private val duplicates: DuplicatesRepository,
    private val actions: MediaActions,
) : ViewModel() {
    val uiState: StateFlow<DuplicatesUi> = duplicates.groups().map { DuplicatesUi(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DuplicatesUi())

    private val _events = Channel<DetailEvent>(Channel.BUFFERED)
    val events: Flow<DetailEvent> = _events.receiveAsFlow()

    // The system lets one confirmation be open at a time, so the trash request waits for the favorite one.
    private var queued: IntentSender? = null

    fun merge(group: DuplicateGroup) = merge(listOf(group))

    fun mergeAll() {
        val groups = uiState.value.groups.orEmpty()
        if (groups.isNotEmpty()) merge(groups)
    }

    private fun merge(groups: List<DuplicateGroup>) {
        viewModelScope.launch {
            val favorites = groups.flatMap { duplicates.prepareMerge(it) }.distinctBy { it.id }
            val trash = actions.trashRequest(groups.flatMap { it.extra }.distinctBy { it.id })
            if (favorites.isEmpty()) {
                _events.send(DetailEvent.Confirm(trash))
            } else {
                queued = trash
                _events.send(DetailEvent.Confirm(actions.favoriteRequest(favorites, true)))
            }
        }
    }

    fun onConfirmResult(ok: Boolean) {
        val next = queued
        queued = null
        if (!ok) return
        actions.onRequestCompleted()
        if (next != null) _events.trySend(DetailEvent.Confirm(next))
    }
}
