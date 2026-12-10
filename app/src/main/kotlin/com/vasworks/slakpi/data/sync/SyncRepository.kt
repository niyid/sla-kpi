package com.vasworks.slakpi.data.sync

import android.util.Base64
import androidx.room.withTransaction
import com.vasworks.slakpi.contract.*
import com.vasworks.slakpi.core.PushOutcome
import com.vasworks.slakpi.core.SyncPolicy
import com.vasworks.slakpi.data.local.*
import com.vasworks.slakpi.data.prefs.SessionStore
import com.vasworks.slakpi.data.prefs.SettingsStore
import com.vasworks.slakpi.data.remote.ApiService
import com.vasworks.slakpi.data.toEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import retrofit2.Response
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

sealed interface SyncResult {
    object Success : SyncResult
    object Offline : SyncResult
    object AuthRequired : SyncResult
    object Skipped : SyncResult                      // demo mode / not signed in
    data class Failed(val message: String) : SyncResult
}

/**
 * Push first (so the server has our changes when we pull), then pull.
 * Push is strictly FIFO and stops at the first transient failure: a comment must not overtake the
 * measurement it belongs to.
 */
@Singleton
class SyncRepository @Inject constructor(
    private val db: AppDatabase,
    private val api: ApiService,
    private val sessions: SessionStore,
    private val settings: SettingsStore,
    private val json: Json
) {
    private val mutex = Mutex()                     // one sync at a time (worker + manual refresh)
    private val outbox = db.outbox()
    private val field = db.field()
    private val catalog = db.catalog()

    suspend fun syncAll(): SyncResult = mutex.withLock {
        val s = sessions.current() ?: return SyncResult.Skipped
        if (s.demo) return SyncResult.Skipped
        try {
            when (push()) { PushStop.NONE -> Unit; PushStop.AUTH -> return SyncResult.AuthRequired; PushStop.OFFLINE -> return SyncResult.Offline }
            pull()
            settings.markSynced(System.currentTimeMillis())
            SyncResult.Success
        } catch (e: CancellationException) { throw e
        } catch (e: IOException) { SyncResult.Offline
        } catch (e: retrofit2.HttpException) {
            if (e.code() == 401) SyncResult.AuthRequired else SyncResult.Failed("Server error ${e.code()}")
        } catch (e: Exception) { SyncResult.Failed(e.message ?: e.javaClass.simpleName) }
    }

    // ------------------------------------------------------------------------------------------------------ push
    private enum class PushStop { NONE, AUTH, OFFLINE }

    private suspend fun push(): PushStop {
        while (true) {
            val item = outbox.nextDue(System.currentTimeMillis()) ?: return PushStop.NONE
            val resp: Response<*>? = try { send(item) } catch (e: CancellationException) { throw e } catch (e: IOException) { null }
            when (val o = SyncPolicy.classify(resp?.code())) {
                PushOutcome.Success, PushOutcome.Duplicate -> outbox.delete(item.seq)
                is PushOutcome.Rejected -> outbox.update(item.seq, item.attempts + 1, 0, rejectionText(o.httpCode, resp), OutboxState.FAILED)
                PushOutcome.AuthRequired -> return PushStop.AUTH
                PushOutcome.RetryLater -> {
                    val attempts = item.attempts + 1
                    val park = SyncPolicy.shouldPark(attempts)
                    outbox.update(item.seq, attempts, System.currentTimeMillis() + SyncPolicy.backoffMillis(attempts - 1),
                        resp?.let { "HTTP ${it.code()}" } ?: "Offline", if (park) OutboxState.FAILED else OutboxState.PENDING)
                    return PushStop.OFFLINE     // preserve ordering: don't skip ahead
                }
            }
        }
    }

    private fun rejectionText(code: Int, r: Response<*>?): String {
        val msg = runCatching { r?.errorBody()?.string()?.let { json.decodeFromString(ApiError.serializer(), it).message } }.getOrNull()
        return "HTTP $code" + (msg?.let { ": $it" } ?: "")
    }

    private fun b64(path: String?): String? = path?.let { File(it) }?.takeIf { it.exists() }?.readBytes()?.let { Base64.encodeToString(it, Base64.NO_WRAP) }

    /** Returns null result for records that vanished locally (nothing to send → treated as done). */
    private suspend fun send(o: OutboxEntity): Response<*> = when (o.type) {
        OutboxType.CREATE_MEASUREMENT -> {
            val m = field.getMeasurement(o.entityId)
            if (m == null) Response.success(Unit) else {
                val r = api.createMeasurement(MeasurementCreate(
                    m.id, m.kpiId, m.locationCode, m.value, m.notes, m.externalMeasurerName, m.measuredAt,
                    m.lat, m.lon, m.accuracyM, m.onSite, b64(m.photoPath), b64(m.signaturePath)))
                r.body()?.let { dto -> field.upsertMeasurement(dto.toEntity(m.photoPath, m.signaturePath)) }
                r
            }
        }
        OutboxType.VOID_MEASUREMENT -> {
            val req = json.decodeFromString(VoidRequest.serializer(), o.payload ?: "{\"reason\":\"\"}")
            val r = api.voidMeasurement(o.entityId, req)
            r.body()?.let { dto -> field.getMeasurement(dto.id)?.let { old -> field.upsertMeasurement(dto.toEntity(old.photoPath, old.signaturePath)) } }
            r
        }
        OutboxType.CREATE_COMMENT -> {
            val c = field.getComment(o.entityId)
            if (c == null) Response.success(Unit) else api.addComment(c.measurementId, CommentCreate(c.id, c.text, c.notedAt))
        }
        OutboxType.CREATE_INCIDENT -> {
            val i = field.getIncident(o.entityId)
            if (i == null) Response.success(Unit) else {
                val r = api.createIncident(IncidentCreate(i.id, i.locationCode, i.title, i.comments, i.severity, i.reportedAt, i.lat, i.lon, b64(i.photoPath)))
                r.body()?.let { dto -> field.upsertIncident(dto.toEntity(i.photoPath)) }
                r
            }
        }
        OutboxType.INCIDENT_STATUS -> {
            val req = json.decodeFromString(IncidentStatusChange.serializer(), o.payload ?: "{\"status\":\"OPEN\"}")
            val r = api.changeIncidentStatus(o.entityId, req)
            r.body()?.let { dto -> field.getIncident(dto.id)?.let { old -> field.upsertIncident(dto.toEntity(old.photoPath)) } }
            r
        }
        else -> Response.success(Unit)   // unknown type from a newer app version: drop rather than block the queue
    }

    // ------------------------------------------------------------------------------------------------------ pull
    private suspend fun pull() {
        var cursor = settings.cursorNow()
        repeat(MAX_PAGES) {
            val p = api.changes(cursor)
            apply(p)
            val advanced = p.cursor > cursor
            cursor = maxOf(cursor, p.cursor)
            settings.setCursor(cursor)
            if (!p.hasMore || !advanced) return
        }
    }

    private suspend fun apply(p: SyncPayload) = db.withTransaction {
        if (p.full) { /* first sync: catalog arrives complete, upserts below are sufficient */ }
        catalog.upsertClients(p.clients.map { it.toEntity() })
        catalog.upsertSites(p.sites.map { it.toEntity() })
        catalog.upsertLocations(p.locations.map { it.toEntity() })
        catalog.upsertCategories(p.categories.map { it.toEntity() })
        catalog.upsertCsfs(p.csfs.map { it.toEntity() })
        catalog.upsertSlas(p.slas.map { it.toEntity() })
        catalog.upsertSlaHistory(p.slaHistory.map { it.toEntity() })
        catalog.upsertSpecs(p.specs.map { it.toEntity() })
        catalog.upsertKpis(p.kpis.map { it.toEntity() })

        // Field data: never overwrite a record that still has an un-pushed local action, and keep local evidence paths.
        val pendingM = pendingAmong(p.measurements.map { it.id })
        val existingM = p.measurements.map { it.id }.chunked(CHUNK).flatMap { field.measurementsByIds(it) }.associateBy { it.id }
        field.upsertMeasurements(p.measurements.filter { it.id !in pendingM }.map { it.toEntity(existingM[it.id]?.photoPath, existingM[it.id]?.signaturePath) })

        val pendingI = pendingAmong(p.incidents.map { it.id })
        val existingI = p.incidents.map { it.id }.chunked(CHUNK).flatMap { field.incidentsByIds(it) }.associateBy { it.id }
        field.upsertIncidents(p.incidents.filter { it.id !in pendingI }.map { it.toEntity(existingI[it.id]?.photoPath) })

        field.upsertComments(p.comments.map { it.toEntity() })
    }

    private suspend fun pendingAmong(ids: List<String>): Set<String> = ids.chunked(CHUNK).flatMap { outbox.pendingAmong(it) }.toSet()

    /** Retention housekeeping, run after a successful sync. Never touches rows that still have a queued upload. */
    suspend fun prune(retentionDays: Int) {
        val cutoff = System.currentTimeMillis() - retentionDays * 86_400_000L
        field.pruneMeasurements(cutoff); field.pruneIncidents(cutoff); field.pruneOrphanComments()
    }

    suspend fun retryFailed() { outbox.retryFailed() }
    suspend fun retryNow() { outbox.makeAllDueNow() }

    private companion object { const val CHUNK = 500; const val MAX_PAGES = 50 }
}
