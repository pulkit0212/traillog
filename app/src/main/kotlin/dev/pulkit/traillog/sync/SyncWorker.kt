package dev.pulkit.traillog.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.pulkit.traillog.core.ReportRepository
import dev.pulkit.traillog.core.SyncResult

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: ReportRepository,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = when (repository.syncNow()) {
        is SyncResult.Success -> Result.success()
        SyncResult.Unreachable, SyncResult.PendingChanges ->
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
    }

    private companion object {
        /** After this, pending rows wait for the next edit, refresh or app start. */
        const val MAX_RETRIES = 5
    }
}
