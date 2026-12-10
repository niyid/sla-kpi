package com.vasworks.slakpi.data.repo

import android.content.Context
import androidx.room.withTransaction
import com.vasworks.slakpi.contract.IncidentStatusChange
import com.vasworks.slakpi.contract.VoidRequest
import com.vasworks.slakpi.core.*
import com.vasworks.slakpi.data.*
import com.vasworks.slakpi.data.local.*
import com.vasworks.slakpi.data.prefs.SessionStore
import com.vasworks.slakpi.data.prefs.SettingsStore
import com.vasworks.slakpi.data.sync.SyncManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

data class MeasurementDraft(
    val kpiId: Long, val value: Double, val notes: String, val externalSupervisor: String?,
    val photo: File?, val signature: File?, val fix: GeoFix?
)

data class IncidentDraft(val locationCode: String, val title: String, val comments: String, val severity: Severity, val photo: File?, val fix: GeoFix?)

sealed interface SaveResult {
    data class Saved(val id: String, val status: KpiStatus, val outsideWindow: Boolean, val verification: SiteVerification) : SaveResult
    data class Denied(val reason: String) : SaveResult
}

/**
 * All field writes go through here. Each write = local row + outbox row in ONE Room transaction,
 * then a sync is requested. The UI never waits for the network.
 */
@Singleton
class FieldRepository @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val db: AppDatabase,
    private val sessions: SessionStore,
    private val settings: SettingsStore,
    private val sync: SyncManager,
    private val json: Json
) {
    private val field = db.field()
    private val catalog = db.catalog()
    private val outbox = db.outbox()

    fun measurement(id: String): Flow<MeasurementEntity?> = field.observeMeasurement(id)
    fun measurementsForLocation(code: String, limit: Int = 50) = field.observeMeasurementsForLocation(code, limit)
    fun measurementsSince(from: Long) = field.observeMeasurementsSince(from)
    fun comments(mid: String) = field.observeComments(mid)
    fun incident(id: String) = field.observeIncident(id)
    fun incidents() = field.observeIncidents()
    fun incidentsForLocation(code: String) = field.observeIncidentsForLocation(code)
    fun pendingIds() = outbox.observePendingEntityIds()

    private fun role() = sessions.current()?.role ?: Role.MEMBER

    suspend fun saveMeasurement(d: MeasurementDraft): SaveResult {
        if (!role().can(Permission.MEASURE)) return SaveResult.Denied("Your role can't record measurements.")
        val kpi = catalog.getKpi(d.kpiId) ?: return SaveResult.Denied("KPI no longer exists. Sync and try again.")
        val spec = catalog.getSpec(kpi.specId) ?: return SaveResult.Denied("KPI has no schedule. Sync and try again.")
        val target = kpi.toTargetOrNull() ?: return SaveResult.Denied("This KPI's target is misconfigured. Contact an administrator.")
        val loc = catalog.getLocation(spec.locationCode) ?: return SaveResult.Denied("Location not found.")
        val site = catalog.getSite(loc.siteId)
        val s = settings.settings.first()
        val now = Instant.now()
        val user = sessions.current()?.user

        val status = KpiEvaluator.evaluate(d.value, target)
        val outside = spec.toWindowOrNull()?.contains(now, s.zone)?.not() ?: false
        val verification = SiteVerifier.verify(d.fix, site?.lat, site?.lon, (site?.geofenceRadiusM ?: s.radiusM).toDouble())

        val id = UUID.randomUUID().toString()
        val m = MeasurementEntity(
            id, kpi.id, loc.locationCode, d.value, kpi.target, status.name, d.notes.trim(),
            d.externalSupervisor?.trim()?.ifBlank { null }, now.toEpochMilli(), user?.id, user?.fullName,
            d.fix?.lat, d.fix?.lon, d.fix?.accuracyM, (verification as? SiteVerification.Within)?.let { true }
                ?: (verification as? SiteVerification.Outside)?.let { false },
            outside, null, null, d.photo?.absolutePath, d.signature?.absolutePath, false, null, now.toEpochMilli()
        )
        db.withTransaction {
            field.upsertMeasurement(m)
            outbox.insert(OutboxEntity(type = OutboxType.CREATE_MEASUREMENT, entityId = id, createdAt = now.toEpochMilli()))
        }
        sync.requestSync()
        return SaveResult.Saved(id, status, outside, verification)
    }

    suspend fun voidMeasurement(id: String, reason: String): Boolean {
        if (!role().can(Permission.VOID_MEASUREMENT) || reason.trim().length < 3) return false
        val m = field.getMeasurement(id) ?: return false
        db.withTransaction {
            field.upsertMeasurement(m.copy(voided = true, voidReason = reason.trim()))
            outbox.insert(OutboxEntity(type = OutboxType.VOID_MEASUREMENT, entityId = id,
                payload = json.encodeToString(VoidRequest.serializer(), VoidRequest(reason.trim())), createdAt = System.currentTimeMillis()))
        }
        sync.requestSync(); return true
    }

    suspend fun addComment(measurementId: String, text: String): Boolean {
        if (!role().can(Permission.COMMENT) || text.isBlank()) return false
        val user = sessions.current()?.user
        val now = System.currentTimeMillis()
        val c = CommentEntity(UUID.randomUUID().toString(), measurementId, text.trim(), user?.id, user?.fullName, now, now)
        db.withTransaction {
            field.upsertComment(c)
            outbox.insert(OutboxEntity(type = OutboxType.CREATE_COMMENT, entityId = c.id, payload = measurementId, createdAt = now))
        }
        sync.requestSync(); return true
    }

    suspend fun reportIncident(d: IncidentDraft): Boolean {
        if (!role().can(Permission.REPORT_INCIDENT) || d.title.trim().length < 3) return false
        val user = sessions.current()?.user
        val now = System.currentTimeMillis()
        val i = IncidentEntity(
            UUID.randomUUID().toString(), d.locationCode, d.title.trim(), d.comments.trim(), d.severity.name,
            IncidentStatus.OPEN.name, now, user?.id, user?.fullName, null, null, null, d.fix?.lat, d.fix?.lon, null, d.photo?.absolutePath, now
        )
        db.withTransaction {
            field.upsertIncident(i)
            outbox.insert(OutboxEntity(type = OutboxType.CREATE_INCIDENT, entityId = i.id, createdAt = now))
        }
        sync.requestSync(); return true
    }

    suspend fun changeIncidentStatus(id: String, to: IncidentStatus, note: String?): Boolean {
        val i = field.getIncident(id) ?: return false
        val from = runCatching { IncidentStatus.valueOf(i.status) }.getOrNull() ?: return false
        if (!IncidentWorkflow.canTransition(role(), from, to)) return false
        val now = System.currentTimeMillis()
        val updated = i.copy(
            status = to.name,
            acknowledgedAt = if (to == IncidentStatus.ACKNOWLEDGED) now else i.acknowledgedAt,
            resolvedAt = if (to == IncidentStatus.RESOLVED) now else if (to == IncidentStatus.OPEN) null else i.resolvedAt,
            resolutionNote = note?.ifBlank { null } ?: i.resolutionNote, updatedAt = now
        )
        db.withTransaction {
            field.upsertIncident(updated)
            outbox.insert(OutboxEntity(type = OutboxType.INCIDENT_STATUS, entityId = id,
                payload = json.encodeToString(IncidentStatusChange.serializer(), IncidentStatusChange(to.name, note, now)), createdAt = now))
        }
        sync.requestSync(); return true
    }

    /** User chose to give up on a permanently-rejected upload. Removes the local record so it can't resurface. */
    suspend fun discardFailed(seq: Long) {
        db.withTransaction {
            val o = outbox.get(seq) ?: return@withTransaction
            when (o.type) {
                OutboxType.CREATE_MEASUREMENT -> field.deleteMeasurement(o.entityId)
                OutboxType.CREATE_INCIDENT -> field.deleteIncident(o.entityId)
                OutboxType.CREATE_COMMENT -> field.deleteComment(o.entityId)
                // VOID / STATUS: drop the queued action; the next pull restores the server's truth.
            }
            outbox.delete(seq)
        }
    }
}
