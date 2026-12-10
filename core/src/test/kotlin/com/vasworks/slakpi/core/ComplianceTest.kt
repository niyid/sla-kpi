package com.vasworks.slakpi.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ComplianceTest {
    private val z = ZoneId.of("Africa/Lagos")
    private fun at(d: Int, h: Int): Instant = LocalDateTime.of(2026, 12, d, h, 0).atZone(z).toInstant()
    private var n = 0
    private fun p(d: Int, h: Int, s: KpiStatus, voided: Boolean = false) =
        MeasurementPoint("m${n++}", 1, "LOC1", 1.0, at(d, h), s, voided)

    private val week = LocalDate.of(2026, 12, 7)..LocalDate.of(2026, 12, 13)

    @Test fun counts_and_percentages_exclude_voided() {
        val pts = listOf(p(7, 9, KpiStatus.PASS), p(8, 9, KpiStatus.WARN), p(9, 9, KpiStatus.FAIL), p(10, 9, KpiStatus.PASS), p(10, 10, KpiStatus.FAIL, voided = true))
        val s = ComplianceCalculator.summarize(pts, week, z)
        assertEquals(4, s.total); assertEquals(2, s.pass); assertEquals(1, s.warn); assertEquals(1, s.fail); assertEquals(1, s.voided)
        assertEquals(75.0, s.compliancePct)
    }

    @Test fun no_data_is_null_not_zero_or_hundred() {
        val s = ComplianceCalculator.summarize(emptyList(), week, z)
        assertNull(s.compliancePct); assertNull(s.coveragePct)
        assertEquals(Rag.GREY, ComplianceCalculator.rag(s))
    }

    @Test fun out_of_range_measurements_are_ignored() {
        val s = ComplianceCalculator.summarize(listOf(p(6, 9, KpiStatus.FAIL), p(14, 9, KpiStatus.FAIL), p(8, 9, KpiStatus.PASS)), week, z)
        assertEquals(1, s.total)
    }

    @Test fun coverage_detects_missed_days_and_ignores_open_windows() {
        val office = ScheduleWindow(LocalTime.of(8, 0), LocalTime.of(17, 0), setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY))
        // Measured Mon, Tue, Thu. Wed missed. As-of Thu 12:00 → Thu's window (closes 17:00) is not yet due, Fri not due.
        val pts = listOf(p(7, 9, KpiStatus.PASS), p(8, 9, KpiStatus.PASS), p(10, 9, KpiStatus.PASS))
        val s = ComplianceCalculator.summarize(pts, week, z, office, asOf = at(10, 12))
        assertEquals(3, s.expectedDays)          // Mon, Tue, Wed
        assertEquals(2, s.coveredDays)
        assertEquals(listOf(LocalDate.of(2026, 12, 9)), s.missedDates)
        assertEquals(66.66, s.coveragePct!!, 0.01)
    }

    @Test fun measurement_outside_the_window_does_not_cover_the_day() {
        val office = ScheduleWindow(LocalTime.of(8, 0), LocalTime.of(17, 0))
        val s = ComplianceCalculator.summarize(listOf(p(7, 20, KpiStatus.PASS)), week, z, office, asOf = at(14, 0))
        assertEquals(0, s.coveredDays)
        assertEquals(7, s.expectedDays)
    }

    @Test fun effective_pct_discounts_missed_inspections() {
        val office = ScheduleWindow(LocalTime.of(8, 0), LocalTime.of(17, 0))
        val pts = (7..10).map { p(it, 9, KpiStatus.PASS) } // 4 of 7 days covered, all pass
        val s = ComplianceCalculator.summarize(pts, week, z, office, asOf = at(14, 0))
        assertEquals(100.0, s.compliancePct)
        assertEquals(57.14, s.effectivePct!!, 0.01)
        assertEquals(Rag.RED, ComplianceCalculator.rag(s))
        assertEquals(Rag.GREEN, ComplianceCalculator.rag(s, includeCoverage = false))
    }

    @Test fun rag_bands() {
        fun s(pct: Double) = ComplianceSummary(100, pct.toInt(), 0, 100 - pct.toInt(), 0, pct, 0, 0, null, emptyList())
        assertEquals(Rag.GREEN, ComplianceCalculator.rag(s(95.0), 95.0))
        assertEquals(Rag.AMBER, ComplianceCalculator.rag(s(90.0), 95.0))
        assertEquals(Rag.AMBER, ComplianceCalculator.rag(s(85.0), 95.0))
        assertEquals(Rag.RED, ComplianceCalculator.rag(s(84.0), 95.0))
    }

    @Test fun rollup_weights_by_volume_not_by_average_of_percentages() {
        val big = ComplianceSummary(100, 50, 0, 50, 0, 50.0, 10, 10, 100.0, emptyList())
        val small = ComplianceSummary(2, 2, 0, 0, 0, 100.0, 2, 1, 50.0, emptyList())
        val r = ComplianceCalculator.rollup(listOf(big, small))
        assertEquals(52.0 / 102.0 * 100, r.compliancePct!!, 1e-9)   // not (50+100)/2 = 75
        assertEquals(11.0 / 12.0 * 100, r.coveragePct!!, 1e-9)
        assertEquals(ComplianceSummary.EMPTY, ComplianceCalculator.rollup(emptyList()))
    }

    @Test fun weekly_trend_starts_on_monday_and_is_sorted() {
        val pts = listOf(p(13, 9, KpiStatus.FAIL), p(7, 9, KpiStatus.PASS), p(14, 9, KpiStatus.PASS), p(8, 9, KpiStatus.WARN))
        val t = ComplianceCalculator.trend(pts, Bucket.WEEK, z)
        assertEquals(listOf(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 14)), t.map { it.start })
        assertEquals(66.66, t[0].compliancePct!!, 0.01)
        assertEquals(100.0, t[1].compliancePct!!)
        assertTrue(ComplianceCalculator.trend(emptyList(), Bucket.DAY, z).isEmpty())
    }

    @Test fun monthly_bucket() {
        assertEquals(LocalDate.of(2026, 12, 1), ComplianceCalculator.bucketStart(LocalDate.of(2026, 12, 31), Bucket.MONTH))
    }
}
