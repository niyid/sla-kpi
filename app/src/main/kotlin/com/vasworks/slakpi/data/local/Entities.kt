package com.vasworks.slakpi.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

// ---- catalog (server-owned, read-mostly) ---------------------------------------------------------------------------
@Entity(tableName = "clients")
data class ClientEntity(@PrimaryKey val id: Long, val clientName: String, val active: Boolean)

@Entity(tableName = "sites", indices = [Index("clientId"), Index("lat", "lon")])
data class SiteEntity(
    @PrimaryKey val id: Long, val clientId: Long, val siteName: String,
    val lat: Double?, val lon: Double?, val coordLoc: String?, val geofenceRadiusM: Int, val active: Boolean,
    val propertyNumber: String?, val streetName: String?, val areaName1: String?, val areaName2: String?, val stateName: String?
) {
    val addressLine: String
        get() = listOfNotNull(propertyNumber, streetName, areaName1, areaName2, stateName).filter { it.isNotBlank() }.joinToString(", ")
}

@Entity(tableName = "locations", indices = [Index("siteId")])
data class LocationEntity(@PrimaryKey val locationCode: String, val siteId: Long, val locationName: String, val active: Boolean)

@Entity(tableName = "categories")
data class CategoryEntity(@PrimaryKey val id: Long, val categoryName: String)

@Entity(tableName = "csfs")
data class CsfEntity(@PrimaryKey val id: Long, val description: String, val categoryId: Long?)

@Entity(tableName = "slas", indices = [Index("siteId")])
data class SlaEntity(@PrimaryKey val id: Long, val siteId: Long, val documentName: String, val compliancePctTarget: Double, val active: Boolean)

@Entity(tableName = "sla_history", indices = [Index("slaId")])
data class SlaHistoryEntity(@PrimaryKey val id: Long, val slaId: Long, val entryDate: Long, val comment: String, val categoryName: String?, val authorName: String?)

@Entity(tableName = "specs", indices = [Index("locationCode"), Index("slaId")])
data class SpecEntity(
    @PrimaryKey val id: Long, val locationCode: String, val slaId: Long?, val csfId: Long?,
    val periodStart: String, val periodEnd: String,
    /** bit0 = Monday … bit6 = Sunday; 0 = every day */
    val activeDaysMask: Int, val active: Boolean
)

@Entity(tableName = "kpis", indices = [Index("specId")])
data class KpiEntity(
    @PrimaryKey val id: Long, val specId: Long, val description: String, val unit: String,
    val comparator: String, val target: Double, val upper: Double?, val tolerance: Double, val warnMargin: Double, val active: Boolean
)

// ---- field data (device-created, synced up) ------------------------------------------------------------------------
@Entity(tableName = "measurements", indices = [Index("locationCode"), Index("kpiId"), Index("measuredAt")])
data class MeasurementEntity(
    @PrimaryKey val id: String,
    val kpiId: Long, val locationCode: String, val value: Double, val targetOnDay: Double?, val status: String,
    val notes: String, val externalMeasurerName: String?, val measuredAt: Long,
    val measurerId: Long?, val measurerName: String?,
    val lat: Double?, val lon: Double?, val accuracyM: Float?, val onSite: Boolean?, val outsideWindow: Boolean,
    val photoId: Long?, val signatureId: Long?,
    /** local evidence files (kept until retention pruning so they stay viewable offline) */
    val photoPath: String?, val signaturePath: String?,
    val voided: Boolean, val voidReason: String?, val updatedAt: Long
)

@Entity(tableName = "incidents", indices = [Index("locationCode"), Index("status")])
data class IncidentEntity(
    @PrimaryKey val id: String, val locationCode: String, val title: String, val comments: String,
    val severity: String, val status: String, val reportedAt: Long,
    val reporterId: Long?, val reporterName: String?, val acknowledgedAt: Long?, val resolvedAt: Long?, val resolutionNote: String?,
    val lat: Double?, val lon: Double?, val photoId: Long?, val photoPath: String?, val updatedAt: Long
)

@Entity(tableName = "comments", indices = [Index("measurementId")])
data class CommentEntity(
    @PrimaryKey val id: String, val measurementId: String, val text: String,
    val authorId: Long?, val authorName: String?, val notedAt: Long, val updatedAt: Long
)

/**
 * Transactional outbox. Every user action that must reach the server is a row here, written in the same
 * transaction as the local change, so an action can never be "saved locally but forgotten" (the legacy
 * web client deleted its localStorage queue before the upload succeeded).
 */
@Entity(tableName = "outbox", indices = [Index("entityId"), Index("state", "nextAttemptAt")])
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val seq: Long = 0,
    val type: String,                 // see OutboxType
    val entityId: String,
    val payload: String? = null,      // small JSON for VOID / STATUS actions
    val createdAt: Long,
    val attempts: Int = 0,
    val nextAttemptAt: Long = 0,
    val state: String = OutboxState.PENDING,
    val lastError: String? = null
)

object OutboxType {
    const val CREATE_MEASUREMENT = "CREATE_MEASUREMENT"
    const val VOID_MEASUREMENT = "VOID_MEASUREMENT"
    const val CREATE_COMMENT = "CREATE_COMMENT"
    const val CREATE_INCIDENT = "CREATE_INCIDENT"
    const val INCIDENT_STATUS = "INCIDENT_STATUS"
}

object OutboxState { const val PENDING = "PENDING"; const val FAILED = "FAILED" }
