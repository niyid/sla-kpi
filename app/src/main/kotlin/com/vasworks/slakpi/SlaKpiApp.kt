package com.vasworks.slakpi

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.vasworks.slakpi.data.sync.SyncManager
import com.vasworks.slakpi.notify.Notifier
import com.vasworks.slakpi.notify.ReminderWorker
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import javax.inject.Inject

@HiltAndroidApp
class SlaKpiApp : Application(), Configuration.Provider, ImageLoaderFactory {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var notifier: Notifier
    @Inject lateinit var sync: SyncManager
    @Inject lateinit var okHttp: Lazy<OkHttpClient>

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()

    override fun onCreate() {
        super.onCreate()
        notifier.createChannels()
        sync.schedulePeriodic()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "reminders", ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<ReminderWorker>(15, TimeUnit.MINUTES).build()
        )
    }

    /** Evidence photos come from an authenticated endpoint, so Coil must use the app's OkHttp client. */
    override fun newImageLoader(): ImageLoader = ImageLoader.Builder(this).okHttpClient { okHttp.get() }.crossfade(true).build()
}
