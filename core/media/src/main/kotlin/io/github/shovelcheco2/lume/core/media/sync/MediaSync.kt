package io.github.shovelcheco2.lume.core.media.sync

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.shovelcheco2.lume.core.media.di.MediaScope
import io.github.shovelcheco2.lume.core.media.memories.MemoryWork
import io.github.shovelcheco2.lume.core.media.meta.MediaMetaScanner
import io.github.shovelcheco2.lume.core.media.motion.MediaAnalyzer
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissionState
import io.github.shovelcheco2.lume.core.media.permission.MediaPermissions
import io.github.shovelcheco2.lume.core.media.settings.LumeSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import io.github.shovelcheco2.lume.core.media.search.SearchIndex
import io.github.shovelcheco2.lume.core.media.search.work.SearchScheduler
import javax.inject.Singleton

data class SyncStatus(
    val isSyncing: Boolean = false,
    val isAnalyzing: Boolean = false,
    val pending: Int = 0,
    val lastSyncAt: Long = 0,
    val lastResult: SyncResult? = null,
    val firstLoadMs: Long? = null,
    val lastError: String? = null,
)

interface MediaSync {
    val status: StateFlow<SyncStatus>

    fun start()

    fun requestSync(full: Boolean = false)

    suspend fun syncNow(full: Boolean = false): SyncResult?
}

@Singleton
class MediaSyncManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val syncer: MediaSyncer,
    private val analyzer: MediaAnalyzer,
    private val metaScanner: MediaMetaScanner,
    private val permissions: MediaPermissions,
    private val searchIndex: SearchIndex,
    private val searchScheduler: SearchScheduler,
    private val settings: LumeSettings,
    private val memories: MemoryWork,
    @param:MediaScope private val scope: CoroutineScope,
) : MediaSync {
    private val _status = MutableStateFlow(SyncStatus())
    override val status: StateFlow<SyncStatus> = _status.asStateFlow()

    private val started = AtomicBoolean(false)
    private val signals = Channel<Unit>(Channel.CONFLATED)
    private val pendingFull = AtomicBoolean(false)
    private val mutex = Mutex()
    private var startedAt = 0L
    private var analysisJob: Job? = null
    private var observing = false

    private val observerThread by lazy { HandlerThread("lume-media-observer").apply { start() } }
    private val observer by lazy {
        object : ContentObserver(Handler(observerThread.looper)) {
            override fun onChange(selfChange: Boolean, uris: Collection<Uri>, flags: Int) {
                Log.d(TAG, "change notified at ${System.currentTimeMillis()} uris=${uris.size} flags=$flags")
                requestSync()
            }
        }
    }

    override fun start() {
        if (!started.compareAndSet(false, true)) return
        startedAt = SystemClock.elapsedRealtime()
        scope.launch { loop() }
        scope.launch {
            var previous: MediaPermissionState? = null
            permissions.state.collect { state ->
                if (state.canRead) {
                    registerObserver()
                    // Items that just became visible can carry generations older than the last sync.
                    requestSync(full = previous != null && previous != state)
                } else {
                    unregisterObserver()
                }
                previous = state
            }
        }
        scope.launch {
            // The filter changes which rows MediaStore returns without bumping any generation.
            settings.hideWhatsApp.drop(1).collect {
                syncNow(full = true)
                memories.runNow()
            }
        }
    }

    override fun requestSync(full: Boolean) {
        if (full) pendingFull.set(true)
        signals.trySend(Unit)
    }

    override suspend fun syncNow(full: Boolean): SyncResult? = mutex.withLock {
        val state = permissions.refresh()
        if (!state.canRead) return null
        _status.update { it.copy(isSyncing = true) }
        // A partial grant can change selection without any MediaStore notification or generation bump.
        val forceFull = full || pendingFull.getAndSet(false) || state == MediaPermissionState.Partial
        val result = runCatching { syncer.sync(forceFull) }
        result.onSuccess { r ->
            Log.i(TAG, "sync full=${r.full} ins=${r.inserted} upd=${r.updated} del=${r.deleted} ms=${r.durationMs} at=${System.currentTimeMillis()}")
            _status.update {
                it.copy(
                    isSyncing = false,
                    lastSyncAt = System.currentTimeMillis(),
                    lastResult = r,
                    firstLoadMs = it.firstLoadMs ?: (SystemClock.elapsedRealtime() - startedAt),
                    lastError = null,
                )
            }
            if (r.changed || analysisJob == null) analyze()
        }.onFailure { e ->
            Log.w(TAG, "sync failed", e)
            _status.update { it.copy(isSyncing = false, lastError = e.message ?: e.javaClass.simpleName) }
        }
        result.getOrNull()
    }

    private suspend fun loop() {
        for (signal in signals) {
            // Coalesces bursts (a camera save fires several notifications) without hurting latency much.
            delay(COALESCE_MS)
            syncNow()
        }
    }

    private fun analyze() {
        analysisJob?.cancel()
        analysisJob = scope.launch {
            _status.update { it.copy(isAnalyzing = true) }
            runCatching {
                analyzer.pairLivePhotos()
                val n = analyzer.scanMotionPhotos()
                if (n > 0) Log.i(TAG, "motion scan checked $n")
                val m = metaScanner.scan { left -> _status.update { it.copy(pending = left) } }
                val g = metaScanner.geocode()
                if (m + g > 0) Log.i(TAG, "metadata scan checked $m, geocoded $g")
                searchIndex.refresh()
                searchScheduler.catchUp()
            }.onFailure { Log.w(TAG, "analysis failed", it) }
            _status.update { it.copy(isAnalyzing = false, pending = 0) }
        }
    }

    @Synchronized
    private fun registerObserver() {
        if (observing) return
        val resolver = context.contentResolver
        OBSERVED.forEach { resolver.registerContentObserver(it, true, observer) }
        observing = true
    }

    @Synchronized
    private fun unregisterObserver() {
        if (!observing) return
        context.contentResolver.unregisterContentObserver(observer)
        observing = false
    }

    private companion object {
        const val TAG = "LumeSync"
        const val COALESCE_MS = 60L
        val OBSERVED = listOf(
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL),
        )
    }
}
