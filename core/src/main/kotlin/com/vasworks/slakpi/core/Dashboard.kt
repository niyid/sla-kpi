package com.vasworks.slakpi.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** One scheduled inspection definition (legacy SiteLocationSpec) with the KPIs measured under it. */
data class SpecInfo(
    val id: Long,
    val siteId: Long,
    val locationCode: String,
    val window: ScheduleWindow,
    val kpiIds: Set<Long>,
    val compliancePctTarget: Double = DEFAULT_TARGET
) {
    companion object { const val DEFAULT_TARGET = 95.0 }
}

data class SiteHealth(
    val siteId: Long,
    val summary: ComplianceSummary,
    val rag: Rag,
    val targetPct: Double
)

data class KpiStat(val kpiId: Long, val total: Int, val failed: Int, val compliancePct: Double)

data class DashboardResult(
    val overall: ComplianceSummary,
    val overallRag: Rag,
    val sites: List<SiteHealth>,
    val trend: List<TrendPoint>,
    val worstKpis: List<KpiStat>
)

object DashboardCalculator {

    fun compute(
        specs: List<SpecInfo>,
        points: List<MeasurementPoint>,
        range: ClosedRange<LocalDate>,
        zone: ZoneId,
        asOf: Instant = Instant.now(),
        bucket: Bucket = Bucket.DAY,
        worstLimit: Int = 5
    ): DashboardResult {
        val byKpi = points.groupBy { it.kpiId }

        // Coverage must be evaluated per spec (each has its own window); aggregate afterwards.
        val perSpec = specs.map { spec ->
            val pts = spec.kpiIds.flatMap { byKpi[it].orEmpty() }
            spec to ComplianceCalculator.summarize(pts, range, zone, spec.window, asOf)
        }

        val sites = perSpec.groupBy { it.first.siteId }.map { (siteId, list) ->
            val summary = ComplianceCalculator.rollup(list.map { it.second })
            val target = list.maxOf { it.first.compliancePctTarget }   // strictest SLA on the site governs its RAG
            SiteHealth(siteId, summary, ComplianceCalculator.rag(summary, target), target)
        }.sortedWith(compareBy({ -severity(it.rag) }, { it.summary.effectivePct ?: 101.0 }))

        val overall = ComplianceCalculator.rollup(perSpec.map { it.second })
        val overallTarget = specs.maxOfOrNull { it.compliancePctTarget } ?: SpecInfo.DEFAULT_TARGET

        val specKpis = specs.flatMap { it.kpiIds }.toSet()
        val scoped = points.filter { it.kpiId in specKpis }
        val worst = scoped.filterNot { it.voided }
            .filter { !it.measuredAt.atZone(zone).toLocalDate().let { d -> d < range.start || d > range.endInclusive } }
            .groupBy { it.kpiId }
            .map { (id, l) ->
                val failed = l.count { it.status == KpiStatus.FAIL }
                KpiStat(id, l.size, failed, (l.size - failed) * 100.0 / l.size)
            }
            .filter { it.failed > 0 }
            .sortedWith(compareBy({ it.compliancePct }, { -it.failed }))
            .take(worstLimit)

        return DashboardResult(
            overall, ComplianceCalculator.rag(overall, overallTarget), sites,
            ComplianceCalculator.trend(scoped.filter { p -> p.measuredAt.atZone(zone).toLocalDate().let { it >= range.start && it <= range.endInclusive } }, bucket, zone),
            worst
        )
    }

    /** Worse RAG sorts first. GREY (no data) sorts after RED/AMBER but before GREEN so it stays visible. */
    private fun severity(r: Rag) = when (r) { Rag.RED -> 3; Rag.AMBER -> 2; Rag.GREY -> 1; Rag.GREEN -> 0 }
}

enum class InspectionStatus { UPCOMING, OPEN, CLOSING_SOON, DONE, MISSED }

data class InspectionDue(val spec: SpecInfo, val status: InspectionStatus, val windowDate: LocalDate, val closesAt: Instant)

/** "What needs inspecting right now?" – drives the Today list and reminder notifications. */
object InspectionTracker {
    const val CLOSING_SOON_MINUTES = 60L

    /**
     * Status of the most relevant window instance for [spec] at [now]:
     * the open one if any, otherwise the one that closed most recently today/yesterday (DONE or MISSED),
     * otherwise UPCOMING today.
     */
    fun status(spec: SpecInfo, points: List<MeasurementPoint>, now: Instant, zone: ZoneId): InspectionDue? {
        val today = now.atZone(zone).toLocalDate()
        val live = points.filter { !it.voided && it.kpiId in spec.kpiIds }
        val doneDates = live.mapNotNull { spec.window.windowDate(it.measuredAt, zone) }.toSet()

        // Candidate window dates: yesterday (overnight tail / just missed) and today.
        val candidates = listOf(today.minusDays(1), today).filter { spec.window.expectedDates(it, it).isNotEmpty() }
        val open = candidates.firstOrNull { d ->
            val end = spec.window.windowEnd(d, zone)
            val start = windowStart(spec.window, d, zone)
            !now.isBefore(start) && !now.isAfter(end)
        }
        if (open != null) {
            val end = spec.window.windowEnd(open, zone)
            val st = when {
                open in doneDates -> InspectionStatus.DONE
                java.time.Duration.between(now, end).toMinutes() <= CLOSING_SOON_MINUTES -> InspectionStatus.CLOSING_SOON
                else -> InspectionStatus.OPEN
            }
            return InspectionDue(spec, st, open, end)
        }
        // Not inside any window: look at the most recent closed one, else the upcoming one.
        val closed = candidates.filter { !spec.window.windowEnd(it, zone).isAfter(now) }.maxOrNull()
        if (closed != null && today == closed.let { spec.window.windowEnd(it, zone).atZone(zone).toLocalDate() }) {
            val end = spec.window.windowEnd(closed, zone)
            return InspectionDue(spec, if (closed in doneDates) InspectionStatus.DONE else InspectionStatus.MISSED, closed, end)
        }
        val upcoming = candidates.firstOrNull { windowStart(spec.window, it, zone).isAfter(now) }
        return upcoming?.let { InspectionDue(spec, InspectionStatus.UPCOMING, it, spec.window.windowEnd(it, zone)) }
    }

    private fun windowStart(w: ScheduleWindow, d: LocalDate, zone: ZoneId): Instant =
        d.atTime(if (w.allDay) java.time.LocalTime.MIDNIGHT else w.start).atZone(zone).toInstant()
}
