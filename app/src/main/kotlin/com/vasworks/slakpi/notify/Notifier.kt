package com.vasworks.slakpi.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.vasworks.slakpi.MainActivity
import com.vasworks.slakpi.R
import com.vasworks.slakpi.core.IncidentSla
import com.vasworks.slakpi.core.IncidentSlaState
import com.vasworks.slakpi.core.Severity
import com.vasworks.slakpi.data.local.AppDatabase
import com.vasworks.slakpi.data.prefs.SettingsStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class Notifier @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val db: AppDatabase,
    private val settings: SettingsStore
) {
    fun createChannels() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_REMINDERS, ctx.getString(R.string.channel_reminders), NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_ALERTS, ctx.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_HIGH))
    }

    private fun canNotify(): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    /** De-duplicated by [key] so a 15-minute worker doesn't nag. */
    suspend fun notifyOnce(key: String, channel: String, title: String, text: String) {
        if (settings.wasNotified(key) || !canNotify()) return
        val open = PendingIntentFactory.openApp(ctx)
        val n = NotificationCompat.Builder(ctx, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text)).setContentIntent(open).setAutoCancel(true).build()
        @Suppress("MissingPermission") NotificationManagerCompat.from(ctx).notify(key.hashCode(), n)
        settings.markNotified(key)
    }

    /** Alerts for incidents whose response or resolution clock has run out. */
    suspend fun checkIncidentSlas(now: Instant = Instant.now()) {
        for (i in db.field().activeIncidents()) {
            val sev = runCatching { Severity.valueOf(i.severity) }.getOrDefault(Severity.MEDIUM)
            val reported = Instant.ofEpochMilli(i.reportedAt)
            val resp = IncidentSla.responseState(sev, reported, i.acknowledgedAt?.let(Instant::ofEpochMilli), now)
            val res = IncidentSla.resolutionState(sev, reported, i.resolvedAt?.let(Instant::ofEpochMilli), now)
            if (resp == IncidentSlaState.BREACHED && i.acknowledgedAt == null)
                notifyOnce("inc:${i.id}:resp", CH_ALERTS, "Response SLA breached", "${i.severity} incident “${i.title}” has not been acknowledged.")
            else if (res == IncidentSlaState.BREACHED)
                notifyOnce("inc:${i.id}:res", CH_ALERTS, "Resolution SLA breached", "${i.severity} incident “${i.title}” is past its resolution target.")
        }
    }

    companion object { const val CH_REMINDERS = "reminders"; const val CH_ALERTS = "alerts" }
}

object PendingIntentFactory {
    fun openApp(ctx: Context): android.app.PendingIntent = android.app.PendingIntent.getActivity(
        ctx, 0, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT
    )
}
