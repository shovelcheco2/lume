package io.github.shovelcheco2.lume.core.media.search.work

import android.content.Context
import androidx.work.BackoffPolicy
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailabilityLight
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import android.os.SystemClock
import io.github.shovelcheco2.lume.core.media.duplicates.DuplicateIndexer
import io.github.shovelcheco2.lume.core.media.people.PeopleIndexer
import io.github.shovelcheco2.lume.core.media.search.PlaceEnricher
import io.github.shovelcheco2.lume.core.media.search.SearchIndex
import io.github.shovelcheco2.lume.core.media.search.ml.SearchMlIndexer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Runs the recognizers only while the phone charges (a catch-up job right away, then a periodic one that also wants
 * the device idle), so indexing never competes with the user for battery or CPU.
 */
@Singleton
class SearchScheduler @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val workManager: WorkManager? by lazy { runCatching { WorkManager.getInstance(context) }.getOrNull() }

    val running: Flow<Boolean> = workManager?.getWorkInfosByTagFlow(TAG)?.map { infos ->
        infos.any { it.state == WorkInfo.State.RUNNING }
    } ?: flowOf(false)

    fun ensureScheduled() {
        val wm = workManager ?: return
        val periodic = PeriodicWorkRequestBuilder<SearchWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiresCharging(true).setRequiresDeviceIdle(true).build())
            .addTag(TAG)
            .build()
        wm.enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, periodic)
        catchUp()
    }

    fun catchUp() {
        val wm = workManager ?: return
        val request = OneTimeWorkRequestBuilder<SearchWorker>()
            .setConstraints(Constraints.Builder().setRequiresCharging(true).setRequiresBatteryNotLow(true).build())
            .setBackoffCriteria(BackoffPolicy.LINEAR, 5, TimeUnit.MINUTES)
            .addTag(TAG)
            .build()
        wm.enqueueUniqueWork(CATCH_UP, ExistingWorkPolicy.KEEP, request)
    }

    companion object {
        const val TAG = "search-index"
        private const val PERIODIC = "search-index-periodic"
        private const val CATCH_UP = "search-index-catch-up"
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SearchWorkerEntryPoint {
    fun index(): SearchIndex
    fun ml(): SearchMlIndexer
    fun places(): PlaceEnricher
    fun people(): PeopleIndexer
    fun duplicates(): DuplicateIndexer
}

class SearchWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val deps = EntryPointAccessors.fromApplication(applicationContext, SearchWorkerEntryPoint::class.java)
        runCatching { deps.places().run() }
        runCatching { deps.index().refresh() }
        val start = SystemClock.elapsedRealtime()
        // Thumbnail hashes are cheap: a whole library takes about a minute, so Duplicados fills in first.
        runCatching { deps.duplicates().run(BUDGET_MS / 4) { isStopped } }
        // Half the run at most for text and labels, so a large first indexing still makes progress on faces.
        val outcome = runCatching { deps.ml().run((BUDGET_MS - (SystemClock.elapsedRealtime() - start)) / 2) { isStopped } }.getOrDefault(SearchMlIndexer.Outcome.FAILED)
        val left = BUDGET_MS - (SystemClock.elapsedRealtime() - start)
        val people = if (isStopped || left < MIN_PEOPLE_MS) {
            PeopleIndexer.Outcome.STOPPED
        } else {
            runCatching { deps.people().run(left) { isStopped } }.getOrDefault(PeopleIndexer.Outcome.FAILED)
        }
        if (outcome == SearchMlIndexer.Outcome.DONE && people != PeopleIndexer.Outcome.DONE) {
            return when (people) {
                PeopleIndexer.Outcome.UNAVAILABLE ->
                    if (hasPlayServices() && runAttemptCount < MAX_WAIT_ATTEMPTS) Result.retry() else Result.success()
                PeopleIndexer.Outcome.FAILED -> if (runAttemptCount < MAX_FAILED_ATTEMPTS) Result.retry() else Result.success()
                else -> Result.retry()
            }
        }
        return when (outcome) {
            SearchMlIndexer.Outcome.DONE -> Result.success()
            // Play services downloads the recognizers on first use, which takes minutes: retry while charging until
            // they arrive. Without Play services there is nothing to wait for.
            SearchMlIndexer.Outcome.UNAVAILABLE ->
                if (hasPlayServices() && runAttemptCount < MAX_WAIT_ATTEMPTS) Result.retry() else Result.success()
            SearchMlIndexer.Outcome.STOPPED -> Result.retry()
            SearchMlIndexer.Outcome.FAILED -> if (runAttemptCount < MAX_FAILED_ATTEMPTS) Result.retry() else Result.success()
        }
    }

    private fun hasPlayServices(): Boolean =
        GoogleApiAvailabilityLight.getInstance().isGooglePlayServicesAvailable(applicationContext) ==
            ConnectionResult.SUCCESS

    private companion object {
        const val MAX_WAIT_ATTEMPTS = 12

        /** Under WorkManager's 10 minute limit, so the run ends on its own terms and is retried to continue. */
        const val BUDGET_MS = 8 * 60_000L
        const val MAX_FAILED_ATTEMPTS = 5
        const val MIN_PEOPLE_MS = 30_000L
    }
}
