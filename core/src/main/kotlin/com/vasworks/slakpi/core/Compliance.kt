package com.vasworks.slakpi.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

data class ComplianceSummary(
    val total: Int,
    val pass: Int,
    val warn: Int,
    val fail: Int,
    val voided: Int,
    /** Share of measurements that met the target (PASS + WARN). Null when there is no data. */
    val compliancePct: Double?,
    val expectedDays: Int,
    val coveredDays: Int,
    /** Share of expected measurement days that actually have a measurement. Null when nothing was expected. */
    val coveragePct: Double?,
    val missedDates: List<LocalDate>
) {
    val met: Int get() = pass + warn

    /** Compliance discounted by missed inspections: an inspection that never happened is not a pass. */
    val effectivePct: Double?
        get() = when {
            compliancePct == null -> null
            coveragePct == null -> compliancePct
            else -> compliancePct * coveragePct / 100.0
        }

    companion object {
        val EMPTY = ComplianceSummary(0, 0, 0, 0, 0, null, 0, 0, null, emptyList())
    }
}

enum class Bucket { DAY, WEEK, MONTH }

data class TrendPoint(val start: LocalDate, val total: Int, val met: Int, val compliancePct: Double?)

object ComplianceCalculator {

    /**
     * @param range inclusive date range (in [zone]) the report covers
     * @param window schedule used to derive expected inspections; null skips coverage
     * @param asOf expected days are only counted once their window has closed, so "today" is never a false miss
     */
    fun summarize(
        points: List<MeasurementPoint>,
        range: ClosedRange<LocalDate>,
        zone: ZoneId,
        window: ScheduleWindow? = null,
        asOf: Instant = Instant.now()
    ): ComplianceSummary {
        val inRange = points.filter {
            val d = it.measuredAt.atZone(zone).toLocalDate()
            d >= range.start && d <= range.endInclusive
        }
        val voided = inRange.count { it.voided }
        val live = inRange.filterNot { it.voided }
        val pass = live.count { it.status == KpiStatus.PASS }
        val warn = live.count { it.status == KpiStatus.WARN }
        val fail = live.count { it.status == KpiStatus.FAIL }
        val total = live.size
        val pct = if (total == 0) null else (pass + warn) * 100.0 / total

        var expected = 0
        var covered = 0
        var missed: List<LocalDate> = emptyList()
        if (window != null) {
            val due = window.expectedDates(range.start, range.endInclusive)
                .filter { !window.windowEnd(it, zone).isAfter(asOf) }
            val coveredDates = live.mapNotNull { window.windowDate(it.measuredAt, zone) }.toSet()
            expected = due.size
            missed = due.filter { it !in coveredDates }
            covered = expected - missed.size
        }
        val cov = if (expected == 0) null else covered * 100.0 / expected
        return ComplianceSummary(total, pass, warn, fail, voided, pct, expected, covered, cov, missed)
    }

    /** Combine summaries (e.g. several locations of a site) without averaging percentages of different sizes. */
    fun rollup(parts: Collection<ComplianceSummary>): ComplianceSummary {
        if (parts.isEmpty()) return ComplianceSummary.EMPTY
        val total = parts.sumOf { it.total }
        val pass = parts.sumOf { it.pass }
        val warn = parts.sumOf { it.warn }
        val expected = parts.sumOf { it.expectedDays }
        val covered = parts.sumOf { it.coveredDays }
        return ComplianceSummary(
            total = total, pass = pass, warn = warn, fail = parts.sumOf { it.fail },
            voided = parts.sumOf { it.voided },
            compliancePct = if (total == 0) null else (pass + warn) * 100.0 / total,
            expectedDays = expected, coveredDays = covered,
            coveragePct = if (expected == 0) null else covered * 100.0 / expected,
            missedDates = emptyList()
        )
    }

    /**
     * RAG against the SLA's compliance target (default 95%).
     * Amber band: within [amberBand] percentage points below target.
     */
    fun rag(summary: ComplianceSummary, targetPct: Double = 95.0, amberBand: Double = 10.0, includeCoverage: Boolean = true): Rag {
        val v = (if (includeCoverage) summary.effectivePct else summary.compliancePct) ?: return Rag.GREY
        return when {
            v >= targetPct -> Rag.GREEN
            v >= targetPct - amberBand -> Rag.AMBER
            else -> Rag.RED
        }
    }

    fun trend(points: List<MeasurementPoint>, bucket: Bucket, zone: ZoneId): List<TrendPoint> =
        points.filterNot { it.voided }
            .groupBy { bucketStart(it.measuredAt.atZone(zone).toLocalDate(), bucket) }
            .toSortedMap()
            .map { (start, list) ->
                val met = list.count { it.status != KpiStatus.FAIL }
                TrendPoint(start, list.size, met, met * 100.0 / list.size)
            }

    fun bucketStart(d: LocalDate, bucket: Bucket): LocalDate = when (bucket) {
        Bucket.DAY -> d
        Bucket.WEEK -> d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        Bucket.MONTH -> d.withDayOfMonth(1)
    }
}
