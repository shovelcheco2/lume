package io.github.shovelcheco2.lume.core.media.memories.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import io.github.shovelcheco2.lume.core.media.di.MediaScope
import io.github.shovelcheco2.lume.core.media.memories.MemoryGenerationState
import io.github.shovelcheco2.lume.core.media.memories.MemoryWork
import io.github.shovelcheco2.lume.core.media.memories.generator.MemoryGenerator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules the generator: nightly while charging and idle, once after install or upgrade, and on demand.
 * Plain WorkManager with a Hilt entry point, so the app needs no custom WorkManager configuration.
 */
@Singleton
class MemoryScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
    @param:MediaScope private val scope: CoroutineScope,
) : MemoryWork {
    private val _state = MutableStateFlow<MemoryGenerationState>(MemoryGenerationState.Idle)
    override val state: StateFlow<MemoryGenerationState> = _state.asStateFlow()

    private val workManager: WorkManager? by lazy { runCatching { WorkManager.getInstance(context) }.getOrNull() }
    private var observing = false

    fun ensureScheduled() {
        val wm = workManager ?: return
        observe(wm)
        val nightly = PeriodicWorkRequestBuilder<MemoryWorker>(1, TimeUnit.DAYS)
            .setConstraints(Constraints.Builder().setRequiresCharging(true).setRequiresDeviceIdle(true).build())
            .setInitialDelay(delayUntilNight(LocalDateTime.now()).toMillis(), TimeUnit.MILLISECONDS)
            .addTag(TAG)
            .build()
        wm.enqueueUniquePeriodicWork(NIGHTLY, ExistingPeriodicWorkPolicy.KEEP, nightly)

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val version = runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
        }.getOrDefault(0L)
        if (prefs.getLong(KEY_VERSION, -1L) != version) {
            prefs.edit().putLong(KEY_VERSION, version).apply()
            runNow()
        }
    }

    override fun runNow() {
        val wm = workManager ?: return
        observe(wm)
        val request = OneTimeWorkRequestBuilder<MemoryWorker>().addTag(TAG).build()
        wm.enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, request)
    }

    private fun observe(wm: WorkManager) {
        if (observing) return
        observing = true
        wm.getWorkInfosByTagFlow(TAG).onEach { infos ->
            _state.value = when {
                infos.any { it.state == WorkInfo.State.RUNNING } -> MemoryGenerationState.Running
                else -> infos.filter { it.state == WorkInfo.State.SUCCEEDED || it.state == WorkInfo.State.ENQUEUED }
                    .mapNotNull { info ->
                        val at = info.outputData.getLong(OUT_AT, 0L).takeIf { it > 0 }
                            ?: info.progress.getLong(OUT_AT, 0L).takeIf { it > 0 }
                        at?.let { MemoryGenerationState.Done(info.outputData.getInt(OUT_COUNT, 0), it) }
                    }
                    .maxByOrNull { it.at } ?: (_state.value as? MemoryGenerationState.Done ?: MemoryGenerationState.Idle)
            }
        }.launchIn(scope)
    }

    companion object {
        const val TAG = "memories"
        private const val NIGHTLY = "memories-nightly"
        private const val NOW = "memories-now"
        private const val PREFS = "memories"
        private const val KEY_VERSION = "generated_version"
        internal const val OUT_COUNT = "count"
        internal const val OUT_AT = "at"

        fun delayUntilNight(now: LocalDateTime): Duration {
            var next = now.toLocalDate().atTime(LocalTime.of(3, 0))
            if (!next.isAfter(now)) next = next.plusDays(1)
            return Duration.between(now, next)
        }
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface MemoryWorkerEntryPoint {
    fun generator(): MemoryGenerator
}

class MemoryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val generator = EntryPointAccessors.fromApplication(applicationContext, MemoryWorkerEntryPoint::class.java).generator()
        return runCatching { generator.run() }.fold(
            onSuccess = { count ->
                Result.success(
                    workDataOf(MemoryScheduler.OUT_COUNT to count, MemoryScheduler.OUT_AT to System.currentTimeMillis()),
                )
            },
            onFailure = { if (runAttemptCount < 2) Result.retry() else Result.failure() },
        )
    }
}
