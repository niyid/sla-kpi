package com.vasworks.slakpi.data.sync

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vasworks.slakpi.data.prefs.SettingsStore
import com.vasworks.slakpi.notify.Notifier
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

@HiltWorker
class SyncWorker @AssistedInject constructor(
    @Assisted ctx: Context,
    @Assisted params: WorkerParameters,
    private val sync: SyncRepository,
    private val settings: SettingsStore,
    private val notifier: Notifier
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result = when (sync.syncAll()) {
        SyncResult.Success -> {
            sync.prune(settings.settings.first().retentionDays)
            notifier.checkIncidentSlas()
            Result.success()
        }
        SyncResult.Offline -> Result.retry()
        SyncResult.AuthRequired, SyncResult.Skipped -> Result.success()   // nothing useful to retry until the user signs in
        is SyncResult.Failed -> if (runAttemptCount < 5) Result.retry() else Result.failure()
    }
}
