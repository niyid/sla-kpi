package com.vasworks.slakpi.contract

import kotlinx.serialization.Serializable

/*
 * Wire contract shared by the Android app (kotlinx.serialization) and the server (Jackson + kotlin module).
 * Conventions: timestamps are epoch milliseconds (UTC); measurement/incident/comment ids are client-generated UUIDs
 * (idempotency keys); catalog ids are server-generated longs; times of day are "HH:mm"; weekdays are ISO 1=Mon..7=Sun.
 */

// ---- auth -------------------------------------------------------------------------------------------------------
@Serializable data class LoginRequest(val username: String, val password: String, val deviceId: String? = null)
@Serializable data class RefreshRequest(val refreshToken: String)
@Serializable data class UserDto(val id: Long, val username: String, val fullName: String, val role: String, val clientId: Long? = null)
@Serializable data class TokenResponse(val accessToken: String, val refreshToken: String, val expiresInSec: Long, val user: UserDto)

// ---- catalog ----------------------------------------------------------------------------------------------------
@Serializable data class ClientDto(val id: Long = 0, val clientName: String, val active: Boolean = true)

@Serializable data class AddressDto(
    val propertyNumber: String? = null, val streetName: String? = null,
    val areaName1: String? = null, val areaName2: String? = null, val stateName: String? = null
)

@Serializable data class SiteDto(
    val id: Long = 0, val clientId: Long, val siteName: String,
    val lat: Double? = null, val lon: Double? = null, val coordLoc: String? = null,
    val geofenceRadiusM: Int = 200, val active: Boolean = true, val address: AddressDto? = null
)

@Serializable data class LocationDto(val locationCode: String, val siteId: Long, val locationName: String, val active: Boolean = true)
@Serializable data class FmCategoryDto(val id: Long = 0, val categoryName: String)
@Serializable data class CsfDto(val id: Long = 0, val description: String, val categoryId: Long? = null)

@Serializable data class SlaDto(
    val id: Long = 0, val siteId: Long, val documentName: String,
    val compliancePctTarget: Double = 95.0, val active: Boolean = true
)

@Serializable data class SlaHistoryDto(
    val id: Long = 0, val slaId: Long, val entryDate: Long = 0, val comment: String,
    val categoryName: String? = null, val authorName: String? = null
)

@Serializable data class SpecDto(
    val id: Long = 0, val locationCode: String, val slaId: Long? = null, val csfId: Long? = null,
    val periodStart: String, val periodEnd: String, val activeDays: List<Int> = emptyList(), val active: Boolean = true
)

@Serializable data class KpiDto(
    val id: Long = 0, val specId: Long, val description: String, val unit: String = "",
    val comparator: String = "AT_LEAST", val target: Double = 0.0, val upper: Double? = null,
    val tolerance: Double = 0.0, val warnMargin: Double = 0.0, val active: Boolean = true
)

// ---- measurements -----------------------------------------------------------------------------------------------
@Serializable data class MeasurementDto(
    val id: String, val kpiId: Long, val locationCode: String, val value: Double, val targetOnDay: Double? = null,
    val status: String, val notes: String, val externalMeasurerName: String? = null,
    val measuredAt: Long, val measurerId: Long? = null, val measurerName: String? = null,
    val lat: Double? = null, val lon: Double? = null, val accuracyM: Float? = null,
    val onSite: Boolean? = null, val outsideWindow: Boolean = false,
    val photoId: Long? = null, val signatureId: Long? = null,
    val voided: Boolean = false, val voidReason: String? = null, val updatedAt: Long = 0
)

/** Upload payload. The server recomputes [MeasurementDto.status] from the KPI definition; the client value is advisory. */
@Serializable data class MeasurementCreate(
    val id: String, val kpiId: Long, val locationCode: String, val value: Double, val notes: String,
    val externalMeasurerName: String? = null, val measuredAt: Long,
    val lat: Double? = null, val lon: Double? = null, val accuracyM: Float? = null, val onSite: Boolean? = null,
    val photoBase64: String? = null, val signatureBase64: String? = null
)

@Serializable data class VoidRequest(val reason: String)

@Serializable data class CommentDto(
    val id: String, val measurementId: String, val text: String,
    val authorId: Long? = null, val authorName: String? = null, val notedAt: Long, val updatedAt: Long = 0
)
@Serializable data class CommentCreate(val id: String, val text: String, val notedAt: Long)

// ---- incidents --------------------------------------------------------------------------------------------------
@Serializable data class IncidentDto(
    val id: String, val locationCode: String, val title: String, val comments: String,
    val severity: String, val status: String, val reportedAt: Long,
    val reporterId: Long? = null, val reporterName: String? = null,
    val acknowledgedAt: Long? = null, val resolvedAt: Long? = null, val resolutionNote: String? = null,
    val lat: Double? = null, val lon: Double? = null, val photoId: Long? = null, val updatedAt: Long = 0
)

@Serializable data class IncidentCreate(
    val id: String, val locationCode: String, val title: String, val comments: String, val severity: String,
    val reportedAt: Long, val lat: Double? = null, val lon: Double? = null, val photoBase64: String? = null
)

@Serializable data class IncidentStatusChange(val status: String, val note: String? = null, val changedAt: Long? = null)

// ---- sync -------------------------------------------------------------------------------------------------------
/**
 * Incremental pull. Send `since` = the `cursor` of the previous response (0 / absent for the first sync).
 * When [SyncPayload.hasMore] is true call again with the returned cursor. Delivery is at-least-once; clients must upsert by id. Removed catalog records are delivered with active=false.
 */
@Serializable data class SyncPayload(
    val cursor: Long, val full: Boolean, val hasMore: Boolean = false,
    val clients: List<ClientDto> = emptyList(), val sites: List<SiteDto> = emptyList(),
    val locations: List<LocationDto> = emptyList(), val categories: List<FmCategoryDto> = emptyList(),
    val csfs: List<CsfDto> = emptyList(), val slas: List<SlaDto> = emptyList(),
    val slaHistory: List<SlaHistoryDto> = emptyList(), val specs: List<SpecDto> = emptyList(),
    val kpis: List<KpiDto> = emptyList(), val measurements: List<MeasurementDto> = emptyList(),
    val incidents: List<IncidentDto> = emptyList(), val comments: List<CommentDto> = emptyList()
)

@Serializable data class ApiError(val code: String, val message: String, val fields: Map<String, String> = emptyMap())
