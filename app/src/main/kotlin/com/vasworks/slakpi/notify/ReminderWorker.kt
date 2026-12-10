package com.vasworks.slakpi.notify

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.vasworks.slakpi.core.InspectionStatus
import com.vasworks.slakpi.core.InspectionTracker
import com.vasworks.slakpi.core.Permission
import com.vasworks.slakpi.data.local.AppDatabase
import com.vasworks.slakpi.data.prefs.SessionStore
import com.vasworks.slakpi.data.prefs.SettingsStore
import com.vasworks.slakpi.data.toPoint
import com.vasworks.slakpi.domain.buildSpecInfos
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.Instant

/** Every ~15 min: remind inspectors about windows that are closing or were missed. Works fully offline. */
@HiltWorker
class ReminderWorker @AssistedInject constructor(
    @Assisted ctx: Context, @Assisted params: WorkerParameters,
    private val db: AppDatabase, private val settings: SettingsStore, private val sessions: SessionStore, private val notifier: Notifier
) : CoroutineWorker(ctx, params) {

    override suspend fun doWork(): Result {
        val s = settings.settings.first()
        val session = sessions.current() ?: return Result.success()
        if (!s.remindersEnabled || !session.role.can(Permission.MEASURE)) return Result.success()

        val cat = db.catalog()
        val sites = cat.observeSites().first().associateBy { it.id }
        val locs = cat.observeAllLocations().first()
        val specs = buildSpecInfos(cat.observeSpecs().first(), cat.observeKpis().first(), locs, cat.observeSlas().first())
        val now = Instant.now()
        val points = db.field().observeMeasurementsSince(now.toEpochMilli() - 2 * 86_400_000L).first().map { it.toPoint() }
        val locName = locs.associate { it.locationCode to it.locationName }

        for (spec in specs.filter { it.kpiIds.isNotEmpty() }) {
            val due = InspectionTracker.status(spec, points, now, s.zone) ?: continue
            val where = "${sites[spec.siteId]?.siteName ?: "Site"} – ${locName[spec.locationCode] ?: spec.locationCode}"
            val key = "spec:${spec.id}:${due.windowDate}"
            when (due.status) {
                InspectionStatus.CLOSING_SOON -> notifier.notifyOnce("$key:soon", Notifier.CH_REMINDERS, "Inspection closing soon", "$where is due before ${due.closesAt.atZone(s.zone).toLocalTime().withSecond(0).withNano(0)}.")
                InspectionStatus.MISSED -> notifier.notifyOnce("$key:missed", Notifier.CH_ALERTS, "Inspection missed", "$where was not inspected in its scheduled window.")
                else -> Unit
            }
        }
        return Result.success()
    }
}
