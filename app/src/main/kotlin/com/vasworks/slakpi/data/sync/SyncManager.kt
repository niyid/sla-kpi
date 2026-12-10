package com.vasworks.slakpi.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SyncManager @Inject constructor(@ApplicationContext private val ctx: Context) {
    private val wm get() = WorkManager.getInstance(ctx)
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /** Run a sync as soon as the network allows. KEEP: bursts of user actions collapse into one run. */
    fun requestSync() {
        wm.enqueueUniqueWork(
            ONE_SHOT,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(online)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS).build()
        )
    }

    /** Safety net: also sync every 15 minutes (the platform minimum) while online. */
    fun schedulePeriodic() {
        wm.enqueueUniquePeriodicWork(
            PERIODIC, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setConstraints(online).build()
        )
    }

    fun cancelAll() { wm.cancelUniqueWork(ONE_SHOT); wm.cancelUniqueWork(PERIODIC) }

    private companion object { const val ONE_SHOT = "sync-now"; const val PERIODIC = "sync-periodic" }
}
