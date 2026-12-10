package com.vasworks.slakpi.data

import com.vasworks.slakpi.contract.*
import com.vasworks.slakpi.core.Comparator
import com.vasworks.slakpi.core.KpiStatus
import com.vasworks.slakpi.core.KpiTarget
import com.vasworks.slakpi.core.MeasurementPoint
import com.vasworks.slakpi.core.ScheduleWindow
import com.vasworks.slakpi.data.local.*
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime

// ---- weekday mask ------------------------------------------------------------------------------------------------
fun daysToMask(days: Collection<Int>): Int = days.filter { it in 1..7 }.fold(0) { acc, d -> acc or (1 shl (d - 1)) }
fun maskToDays(mask: Int): Set<DayOfWeek> = DayOfWeek.values().filter { mask and (1 shl (it.value - 1)) != 0 }.toSet()
fun maskToIsoList(mask: Int): List<Int> = maskToDays(mask).map { it.value }.sorted()

// ---- DTO -> entity -----------------------------------------------------------------------------------------------
fun ClientDto.toEntity() = ClientEntity(id, clientName, active)

fun SiteDto.toEntity() = SiteEntity(
    id, clientId, siteName, lat, lon, coordLoc, geofenceRadiusM, active,
    address?.propertyNumber, address?.streetName, address?.areaName1, address?.areaName2, address?.stateName
)

fun LocationDto.toEntity() = LocationEntity(locationCode, siteId, locationName, active)
fun FmCategoryDto.toEntity() = CategoryEntity(id, categoryName)
fun CsfDto.toEntity() = CsfEntity(id, description, categoryId)
fun SlaDto.toEntity() = SlaEntity(id, siteId, documentName, compliancePctTarget, active)
fun SlaHistoryDto.toEntity() = SlaHistoryEntity(id, slaId, entryDate, comment, categoryName, authorName)
fun SpecDto.toEntity() = SpecEntity(id, locationCode, slaId, csfId, periodStart, periodEnd, daysToMask(activeDays), active)
fun KpiDto.toEntity() = KpiEntity(id, specId, description, unit, comparator, target, upper, tolerance, warnMargin, active)

fun MeasurementDto.toEntity(photoPath: String? = null, signaturePath: String? = null) = MeasurementEntity(
    id, kpiId, locationCode, value, targetOnDay, status, notes, externalMeasurerName, measuredAt, measurerId, measurerName,
    lat, lon, accuracyM, onSite, outsideWindow, photoId, signatureId, photoPath, signaturePath, voided, voidReason, updatedAt
)

fun IncidentDto.toEntity(photoPath: String? = null) = IncidentEntity(
    id, locationCode, title, comments, severity, status, reportedAt, reporterId, reporterName,
    acknowledgedAt, resolvedAt, resolutionNote, lat, lon, photoId, photoPath, updatedAt
)

fun CommentDto.toEntity() = CommentEntity(id, measurementId, text, authorId, authorName, notedAt, updatedAt)

// ---- entity -> DTO (admin edits) ---------------------------------------------------------------------------------
fun SiteEntity.toDto() = SiteDto(
    id, clientId, siteName, lat, lon, coordLoc, geofenceRadiusM, active,
    AddressDto(propertyNumber, streetName, areaName1, areaName2, stateName)
)

// ---- entity -> core ------------------------------------------------------------------------------------------------
/** Bad server data must never crash the UI: an unusable KPI definition simply yields null. */
fun KpiEntity.toTargetOrNull(): KpiTarget? = runCatching {
    KpiTarget(
        comparator = runCatching { Comparator.valueOf(comparator) }.getOrDefault(Comparator.AT_LEAST),
        target = target, upper = upper, tolerance = tolerance, warnMargin = warnMargin
    )
}.getOrNull()

fun SpecEntity.toWindowOrNull(): ScheduleWindow? = runCatching {
    ScheduleWindow(LocalTime.parse(periodStart), LocalTime.parse(periodEnd), maskToDays(activeDaysMask))
}.getOrNull()

fun MeasurementEntity.toPoint() = MeasurementPoint(
    id, kpiId, locationCode, value, Instant.ofEpochMilli(measuredAt),
    runCatching { KpiStatus.valueOf(status) }.getOrDefault(KpiStatus.FAIL), voided
)
