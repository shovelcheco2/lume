package io.github.shovelcheco2.lume.feature.viewer

import android.content.Context
import android.content.IntentSender
import androidx.compose.runtime.Stable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.actions.MediaActions
import io.github.shovelcheco2.lume.core.media.collections.CollectionsRepository
import io.github.shovelcheco2.lume.core.media.edit.EditRepository
import io.github.shovelcheco2.lume.core.media.edit.MotionPlayback
import io.github.shovelcheco2.lume.core.media.livetext.LiveText
import io.github.shovelcheco2.lume.core.media.livetext.LiveTextRepository
import io.github.shovelcheco2.lume.core.media.model.MediaItem
import io.github.shovelcheco2.lume.core.media.people.PeopleRepository
import io.github.shovelcheco2.lume.core.media.people.PhotoFace
import io.github.shovelcheco2.lume.core.media.settings.LumeSettings
import io.github.shovelcheco2.lume.core.media.vault.Vault
import io.github.shovelcheco2.lume.core.media.vault.VaultRequests
import io.github.shovelcheco2.lume.core.player.LumePlayerPool
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

class ViewerConfirm(val sender: IntentSender, val onResult: (Boolean) -> Unit)

@Stable
interface ViewerCallbacks {
    val playerPool: LumePlayerPool? get() = null
    val muted: StateFlow<Boolean> get() = MutableStateFlow(false)
    val loop: StateFlow<Boolean> get() = MutableStateFlow(false)

    val autoPlayMotion: StateFlow<Boolean> get() = MutableStateFlow(false)

    val fullHdr: StateFlow<Boolean> get() = MutableStateFlow(false)
    val favoriteOverrides: StateFlow<Map<Long, Boolean>> get() = MutableStateFlow(emptyMap())
    val confirms: Flow<ViewerConfirm> get() = emptyFlow()

    fun setMuted(muted: Boolean) {}
    fun setFavorite(item: MediaItem, favorite: Boolean) {}
    fun trash(item: MediaItem, onTrashed: () -> Unit) {}
    fun hide(item: MediaItem) {}
    fun unhide(item: MediaItem) {}
    fun duplicate(item: MediaItem) {}

    fun setCaption(item: MediaItem, caption: String) {}

    fun onLocationAccessChanged() {}
    suspend fun details(item: MediaItem): MediaDetails = MediaDetails.Empty

    fun facesIn(mediaId: Long): Flow<List<PhotoFace>> = emptyFlow()

    fun motionPlayback(item: MediaItem): Flow<MotionPlayback> = flowOf(MotionPlayback.Original)

    suspend fun liveText(item: MediaItem): LiveText? = null
}

@HiltViewModel
class ViewerViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val actions: MediaActions,
    pool: LumePlayerPool,
    private val vaultRequests: VaultRequests,
    private val vault: Vault,
    settings: LumeSettings,
    private val people: PeopleRepository,
    private val edits: EditRepository,
    private val collections: CollectionsRepository,
    private val liveTexts: LiveTextRepository,
) : ViewModel(), ViewerCallbacks {
    override suspend fun liveText(item: MediaItem): LiveText? = liveTexts.liveText(item)

    override fun motionPlayback(item: MediaItem): Flow<MotionPlayback> {
        if (item.motionPhoto == null && item.livePhotoVideo == null) return flowOf(MotionPlayback.Original)
        // Saving rewrites the clip inside a Motion Photo file; the vault and iPhone MOVs keep theirs and play the recipe.
        val rewritten = item.motionPhoto != null && !item.isInVault
        return edits.observe(item.id).map { MotionPlayback.of(it, rewritten) }
    }

    override val playerPool: LumePlayerPool = pool

    // Lives as long as the activity, so the choice carries over from one video (and one opening) to the next.
    private val _muted = MutableStateFlow(false)
    override val muted: StateFlow<Boolean> = _muted.asStateFlow()

    override val loop: StateFlow<Boolean> = settings.loopVideos
    override val autoPlayMotion: StateFlow<Boolean> = settings.autoPlayMotion
    override val fullHdr: StateFlow<Boolean> = settings.fullHdr

    /** Favorite state confirmed by the system but not yet mirrored back through the sync. */
    private val _favorites = MutableStateFlow<Map<Long, Boolean>>(emptyMap())
    override val favoriteOverrides: StateFlow<Map<Long, Boolean>> = _favorites.asStateFlow()

    private val _confirms = Channel<ViewerConfirm>(Channel.BUFFERED)
    override val confirms: Flow<ViewerConfirm> = _confirms.receiveAsFlow()

    private val detailsCache = object : LinkedHashMap<Long, MediaDetails>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, MediaDetails>?) = size > 64
    }

    override fun setMuted(muted: Boolean) {
        _muted.value = muted
    }

    override fun setFavorite(item: MediaItem, favorite: Boolean) {
        if (item.isInVault) {
            _favorites.update { it + (item.id to favorite) }
            viewModelScope.launch { vault.setFavorite(listOf(item.id), favorite) }
            return
        }
        val sender = runCatching { actions.favoriteRequest(listOf(item), favorite) }.getOrNull() ?: return
        _confirms.trySend(
            ViewerConfirm(sender) { ok ->
                if (ok) {
                    _favorites.update { it + (item.id to favorite) }
                    actions.onRequestCompleted()
                }
            },
        )
    }

    override fun trash(item: MediaItem, onTrashed: () -> Unit) {
        if (item.isInVault) {
            vaultRequests.delete(listOf(item.id)) { done -> if (done) onTrashed() }
            return
        }
        val sender = runCatching { actions.trashRequest(listOf(item)) }.getOrNull() ?: return
        _confirms.trySend(
            ViewerConfirm(sender) { ok ->
                if (ok) {
                    actions.onRequestCompleted()
                    onTrashed()
                }
            },
        )
    }

    override fun hide(item: MediaItem) {
        vaultRequests.hide(listOf(item.id))
    }

    override fun unhide(item: MediaItem) {
        vaultRequests.unhide(listOf(item.id))
    }

    override fun duplicate(item: MediaItem) {
        viewModelScope.launch { actions.duplicate(item) }
    }

    override fun setCaption(item: MediaItem, caption: String) {
        viewModelScope.launch { collections.setCaption(item.id, caption) }
    }

    override fun onLocationAccessChanged() {
        synchronized(detailsCache) { detailsCache.clear() }
    }

    override fun facesIn(mediaId: Long): Flow<List<PhotoFace>> = people.facesIn(mediaId)

    override suspend fun details(item: MediaItem): MediaDetails {
        synchronized(detailsCache) { detailsCache[item.id] }?.let { return it }
        val loaded = loadMediaDetails(context, item)
        synchronized(detailsCache) { detailsCache[item.id] = loaded }
        return loaded
    }
}
