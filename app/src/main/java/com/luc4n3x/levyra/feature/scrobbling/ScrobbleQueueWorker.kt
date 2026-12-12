package com.luc4n3x.levyra.feature.scrobbling

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.luc4n3x.levyra.data.local.LevyraDatabase
import com.luc4n3x.levyra.data.security.AndroidKeystoreCredentialStore
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CancellationException
import timber.log.Timber

class ScrobbleQueueWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = try {
        val queue = ScrobbleQueueScheduler.queue(applicationContext)
        when (queue.drain(respectBackoff = true)) {
            ScrobbleDrainOutcome.RetryLater -> Result.retry()
            else -> Result.success()
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Throwable) {
        Timber.w("Scrobble queue worker failed: %s", error.javaClass.simpleName)
        Result.retry()
    }
}

object ScrobbleQueueScheduler {
    private const val WORK_NAME = "levyra_scrobble_queue"
    private const val INITIAL_DELAY_SECONDS = 30L

    fun queue(context: Context): OfflineScrobbleQueue {
        val credentials = AndroidKeystoreCredentialStore(context.applicationContext)
        return OfflineScrobbleQueue(
            dao = LevyraDatabase.get(context).pendingScrobblesDao(),
            providers = listOf(LastFmScrobbleProvider(credentials), ListenBrainzScrobbleProvider(credentials))
        )
    }

    fun schedule(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<ScrobbleQueueWorker>()
            .setConstraints(constraints)
            .setInitialDelay(INITIAL_DELAY_SECONDS, TimeUnit.SECONDS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, INITIAL_DELAY_SECONDS, TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context.applicationContext)
            .enqueueUniqueWork(WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }
}
