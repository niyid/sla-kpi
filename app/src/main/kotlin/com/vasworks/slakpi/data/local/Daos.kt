package com.vasworks.slakpi.data.local

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface CatalogDao {
    @Upsert suspend fun upsertClients(l: List<ClientEntity>)
    @Upsert suspend fun upsertSites(l: List<SiteEntity>)
    @Upsert suspend fun upsertLocations(l: List<LocationEntity>)
    @Upsert suspend fun upsertCategories(l: List<CategoryEntity>)
    @Upsert suspend fun upsertCsfs(l: List<CsfEntity>)
    @Upsert suspend fun upsertSlas(l: List<SlaEntity>)
    @Upsert suspend fun upsertSlaHistory(l: List<SlaHistoryEntity>)
    @Upsert suspend fun upsertSpecs(l: List<SpecEntity>)
    @Upsert suspend fun upsertKpis(l: List<KpiEntity>)

    @Query("SELECT * FROM clients WHERE active = 1 ORDER BY clientName COLLATE NOCASE")
    fun observeClients(): Flow<List<ClientEntity>>

    @Query("SELECT * FROM sites WHERE active = 1 ORDER BY siteName COLLATE NOCASE")
    fun observeSites(): Flow<List<SiteEntity>>

    @Query("SELECT * FROM sites WHERE id = :id")
    fun observeSite(id: Long): Flow<SiteEntity?>

    @Query("SELECT * FROM sites WHERE id = :id")
    suspend fun getSite(id: Long): SiteEntity?

    /** Coarse pre-filter for "sites near me"; exact distance is computed in core.Geo. */
    @Query(
        """SELECT * FROM sites WHERE active = 1 AND lat BETWEEN :minLat AND :maxLat AND
           ((:wraps = 0 AND lon BETWEEN :minLon AND :maxLon) OR (:wraps = 1 AND (lon >= :minLon OR lon <= :maxLon)))"""
    )
    suspend fun sitesInBox(minLat: Double, maxLat: Double, minLon: Double, maxLon: Double, wraps: Int): List<SiteEntity>

    @Query("SELECT * FROM locations WHERE active = 1 ORDER BY locationName COLLATE NOCASE")
    fun observeAllLocations(): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations WHERE siteId = :siteId AND active = 1 ORDER BY locationName COLLATE NOCASE")
    fun observeLocations(siteId: Long): Flow<List<LocationEntity>>

    @Query("SELECT * FROM locations WHERE locationCode = :code")
    suspend fun getLocation(code: String): LocationEntity?

    @Query("SELECT * FROM locations WHERE locationCode = :code")
    fun observeLocation(code: String): Flow<LocationEntity?>

    @Query("SELECT * FROM specs WHERE active = 1")
    fun observeSpecs(): Flow<List<SpecEntity>>

    @Query("SELECT * FROM specs WHERE locationCode = :code AND active = 1")
    fun observeSpecsForLocation(code: String): Flow<List<SpecEntity>>

    @Query("SELECT * FROM kpis WHERE active = 1")
    fun observeKpis(): Flow<List<KpiEntity>>

    @Query("SELECT k.* FROM kpis k JOIN specs s ON k.specId = s.id WHERE s.locationCode = :code AND s.active = 1 AND k.active = 1 ORDER BY k.description COLLATE NOCASE")
    fun observeKpisForLocation(code: String): Flow<List<KpiEntity>>

    @Query("SELECT * FROM kpis WHERE id = :id")
    suspend fun getKpi(id: Long): KpiEntity?

    @Query("SELECT * FROM specs WHERE id = :id")
    suspend fun getSpec(id: Long): SpecEntity?

    @Query("SELECT * FROM slas WHERE active = 1")
    fun observeSlas(): Flow<List<SlaEntity>>

    @Query("SELECT * FROM slas WHERE siteId = :siteId AND active = 1")
    fun observeSlasForSite(siteId: Long): Flow<List<SlaEntity>>

    @Query("SELECT * FROM sla_history WHERE slaId = :slaId ORDER BY entryDate DESC")
    fun observeSlaHistory(slaId: Long): Flow<List<SlaHistoryEntity>>

    @Query("SELECT * FROM categories ORDER BY categoryName")
    fun observeCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT COUNT(*) FROM sites")
    suspend fun siteCount(): Int

    @Query("DELETE FROM clients") suspend fun clearClients()
    @Query("DELETE FROM sites") suspend fun clearSites()
    @Query("DELETE FROM locations") suspend fun clearLocations()
    @Query("DELETE FROM categories") suspend fun clearCategories()
    @Query("DELETE FROM csfs") suspend fun clearCsfs()
    @Query("DELETE FROM slas") suspend fun clearSlas()
    @Query("DELETE FROM sla_history") suspend fun clearSlaHistory()
    @Query("DELETE FROM specs") suspend fun clearSpecs()
    @Query("DELETE FROM kpis") suspend fun clearKpis()
}

@Dao
interface FieldDao {
    @Upsert suspend fun upsertMeasurement(m: MeasurementEntity)
    @Upsert suspend fun upsertMeasurements(l: List<MeasurementEntity>)
    @Upsert suspend fun upsertIncident(i: IncidentEntity)
    @Upsert suspend fun upsertIncidents(l: List<IncidentEntity>)
    @Upsert suspend fun upsertComment(c: CommentEntity)
    @Upsert suspend fun upsertComments(l: List<CommentEntity>)

    @Query("SELECT * FROM measurements WHERE id = :id") suspend fun getMeasurement(id: String): MeasurementEntity?
    @Query("SELECT * FROM measurements WHERE id IN (:ids)") suspend fun measurementsByIds(ids: List<String>): List<MeasurementEntity>
    @Query("SELECT * FROM measurements WHERE id = :id") fun observeMeasurement(id: String): Flow<MeasurementEntity?>

    @Query("SELECT * FROM measurements WHERE locationCode = :code ORDER BY measuredAt DESC LIMIT :limit")
    fun observeMeasurementsForLocation(code: String, limit: Int): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements WHERE measuredAt >= :from ORDER BY measuredAt DESC")
    fun observeMeasurementsSince(from: Long): Flow<List<MeasurementEntity>>

    @Query("SELECT * FROM measurements WHERE measuredAt BETWEEN :from AND :to ORDER BY measuredAt")
    suspend fun measurementsBetween(from: Long, to: Long): List<MeasurementEntity>

    @Query("DELETE FROM measurements WHERE id = :id") suspend fun deleteMeasurement(id: String)

    @Query("SELECT * FROM incidents WHERE id = :id") suspend fun getIncident(id: String): IncidentEntity?
    @Query("SELECT * FROM incidents WHERE id IN (:ids)") suspend fun incidentsByIds(ids: List<String>): List<IncidentEntity>
    @Query("SELECT * FROM incidents WHERE id = :id") fun observeIncident(id: String): Flow<IncidentEntity?>
    @Query("SELECT * FROM incidents ORDER BY reportedAt DESC") fun observeIncidents(): Flow<List<IncidentEntity>>
    @Query("SELECT * FROM incidents WHERE locationCode = :code ORDER BY reportedAt DESC") fun observeIncidentsForLocation(code: String): Flow<List<IncidentEntity>>
    @Query("SELECT * FROM incidents WHERE status IN ('OPEN','ACKNOWLEDGED')") suspend fun activeIncidents(): List<IncidentEntity>
    @Query("DELETE FROM incidents WHERE id = :id") suspend fun deleteIncident(id: String)

    @Query("SELECT * FROM comments WHERE measurementId = :mid ORDER BY notedAt") fun observeComments(mid: String): Flow<List<CommentEntity>>
    @Query("SELECT id FROM comments WHERE id IN (:ids)") suspend fun existingCommentIds(ids: List<String>): List<String>
    @Query("SELECT * FROM comments WHERE id = :id") suspend fun getComment(id: String): CommentEntity?
    @Query("DELETE FROM comments WHERE id = :id") suspend fun deleteComment(id: String)

    /** Retention: only ever prune data that has no pending upload. */
    @Query("DELETE FROM measurements WHERE measuredAt < :before AND id NOT IN (SELECT entityId FROM outbox)")
    suspend fun pruneMeasurements(before: Long): Int

    @Query("DELETE FROM incidents WHERE reportedAt < :before AND status IN ('RESOLVED','CLOSED') AND id NOT IN (SELECT entityId FROM outbox)")
    suspend fun pruneIncidents(before: Long): Int

    @Query("DELETE FROM comments WHERE measurementId NOT IN (SELECT id FROM measurements)")
    suspend fun pruneOrphanComments(): Int

    @Query("DELETE FROM measurements") suspend fun clearMeasurements()
    @Query("DELETE FROM incidents") suspend fun clearIncidents()
    @Query("DELETE FROM comments") suspend fun clearComments()
}

@Dao
interface OutboxDao {
    @androidx.room.Insert suspend fun insert(o: OutboxEntity): Long

    @Query("SELECT * FROM outbox WHERE state = 'PENDING' AND nextAttemptAt <= :now ORDER BY seq LIMIT 1")
    suspend fun nextDue(now: Long): OutboxEntity?

    @Query("SELECT MIN(nextAttemptAt) FROM outbox WHERE state = 'PENDING'") suspend fun earliestNextAttempt(): Long?
    @Query("SELECT COUNT(*) FROM outbox WHERE state = 'PENDING'") fun observePendingCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM outbox WHERE state = 'FAILED'") fun observeFailedCount(): Flow<Int>
    @Query("SELECT COUNT(*) FROM outbox") suspend fun totalCount(): Int
    @Query("SELECT * FROM outbox ORDER BY seq") fun observeAll(): Flow<List<OutboxEntity>>
    @Query("SELECT DISTINCT entityId FROM outbox") fun observePendingEntityIds(): Flow<List<String>>
    @Query("SELECT DISTINCT entityId FROM outbox WHERE entityId IN (:ids)") suspend fun pendingAmong(ids: List<String>): List<String>
    @Query("SELECT * FROM outbox WHERE seq = :seq") suspend fun get(seq: Long): OutboxEntity?

    @Query("DELETE FROM outbox WHERE seq = :seq") suspend fun delete(seq: Long)

    @Query("UPDATE outbox SET attempts = :attempts, nextAttemptAt = :next, lastError = :err, state = :state WHERE seq = :seq")
    suspend fun update(seq: Long, attempts: Int, next: Long, err: String?, state: String)

    @Query("UPDATE outbox SET state = 'PENDING', attempts = 0, nextAttemptAt = 0, lastError = NULL WHERE state = 'FAILED'")
    suspend fun retryFailed()

    @Query("UPDATE outbox SET nextAttemptAt = 0 WHERE state = 'PENDING'")
    suspend fun makeAllDueNow()

    @Query("DELETE FROM outbox") suspend fun clear()
}
