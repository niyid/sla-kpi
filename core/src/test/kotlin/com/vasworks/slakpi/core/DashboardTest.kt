package com.vasworks.slakpi.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DashboardTest {
    private val z = ZoneId.of("Africa/Lagos")
    private fun at(d: Int, h: Int, m: Int = 0): Instant = LocalDateTime.of(2026, 12, d, h, m).atZone(z).toInstant()
    private var n = 0
    private fun p(kpi: Long, d: Int, s: KpiStatus) = MeasurementPoint("m${n++}", kpi, "L", 1.0, at(d, 9), s)
    private val daily = ScheduleWindow(LocalTime.of(8, 0), LocalTime.of(17, 0))
    private val week = LocalDate.of(2026, 12, 7)..LocalDate.of(2026, 12, 13)

    @Test fun per_spec_coverage_and_site_ranking() {
        val specs = listOf(
            SpecInfo(1, siteId = 10, locationCode = "A", window = daily, kpiIds = setOf(100)),
            SpecInfo(2, siteId = 20, locationCode = "B", window = daily, kpiIds = setOf(200), compliancePctTarget = 90.0)
        )
        val pts = (7..13).map { p(100, it, KpiStatus.PASS) } +                     // site 10: perfect
            (7..13).map { p(200, it, if (it % 2 == 0) KpiStatus.FAIL else KpiStatus.PASS) }   // site 20: 4 pass, 3 fail
        val r = DashboardCalculator.compute(specs, pts, week, z, asOf = at(14, 0))
        assertEquals(listOf(20L, 10L), r.sites.map { it.siteId }, "worst site first")
        assertEquals(Rag.GREEN, r.sites.first { it.siteId == 10L }.rag)
        assertEquals(Rag.RED, r.sites.first { it.siteId == 20L }.rag)
        assertEquals(90.0, r.sites.first { it.siteId == 20L }.targetPct)
        assertEquals(14, r.overall.total)
        assertEquals(100.0, r.overall.coveragePct)
        assertEquals(listOf(200L), r.worstKpis.map { it.kpiId })
        assertEquals(3, r.worstKpis[0].failed)
        assertEquals(7, r.trend.size)
    }

    @Test fun strictest_sla_target_governs_site_rag() {
        val specs = listOf(
            SpecInfo(1, 10, "A", daily, setOf(1), compliancePctTarget = 80.0),
            SpecInfo(2, 10, "B", daily, setOf(2), compliancePctTarget = 99.0)
        )
        val pts = (7..13).flatMap { listOf(p(1, it, KpiStatus.PASS), p(2, it, KpiStatus.PASS)) }.toMutableList()
        pts[0] = p(1, 7, KpiStatus.FAIL) // 13/14 = 92.9%: comfortably green for 80%, but short of 99%
        val r = DashboardCalculator.compute(specs, pts, week, z, asOf = at(14, 0))
        assertEquals(99.0, r.sites[0].targetPct)
        assertEquals(Rag.AMBER, r.sites[0].rag)                       // within the 10-point amber band below 99
        assertEquals(Rag.GREEN, ComplianceCalculator.rag(r.sites[0].summary, 80.0))
        pts[1] = p(1, 8, KpiStatus.FAIL); pts[2] = p(2, 7, KpiStatus.FAIL)
        assertEquals(Rag.RED, DashboardCalculator.compute(specs, pts, week, z, asOf = at(14, 0)).sites[0].rag) // 11/14 = 78.6%
    }

    @Test fun no_specs_or_no_data_is_grey_not_crash() {
        val r = DashboardCalculator.compute(emptyList(), emptyList(), week, z)
        assertEquals(Rag.GREY, r.overallRag); assertTrue(r.sites.isEmpty()); assertTrue(r.trend.isEmpty())
        val r2 = DashboardCalculator.compute(listOf(SpecInfo(1, 1, "A", daily, setOf(1))), emptyList(), week, z, asOf = at(8, 0))
        assertEquals(Rag.GREY, r2.sites[0].rag)
    }

    @Test fun points_for_unknown_kpis_are_ignored() {
        val specs = listOf(SpecInfo(1, 1, "A", daily, setOf(1)))
        val r = DashboardCalculator.compute(specs, listOf(p(999, 8, KpiStatus.FAIL)), week, z, asOf = at(14, 0))
        assertEquals(0, r.overall.total); assertTrue(r.worstKpis.isEmpty())
    }
}

class InspectionTrackerTest {
    private val z = ZoneId.of("Africa/Lagos")
    private fun at(d: Int, h: Int, m: Int = 0): Instant = LocalDateTime.of(2026, 12, d, h, m).atZone(z).toInstant()
    private val spec = SpecInfo(1, 1, "A", ScheduleWindow(LocalTime.of(8, 0), LocalTime.of(17, 0), setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY)), setOf(5))
    private fun pt(d: Int, h: Int) = MeasurementPoint("x$d$h", 5, "A", 1.0, at(d, h), KpiStatus.PASS)

    @Test fun upcoming_before_window() =
        assertEquals(InspectionStatus.UPCOMING, InspectionTracker.status(spec, emptyList(), at(7, 6), z)!!.status)

    @Test fun open_then_closing_soon_then_missed() {
        assertEquals(InspectionStatus.OPEN, InspectionTracker.status(spec, emptyList(), at(7, 10), z)!!.status)
        assertEquals(InspectionStatus.CLOSING_SOON, InspectionTracker.status(spec, emptyList(), at(7, 16, 30), z)!!.status)
        assertEquals(InspectionStatus.MISSED, InspectionTracker.status(spec, emptyList(), at(7, 18), z)!!.status)
    }

    @Test fun done_when_measured_in_window() {
        assertEquals(InspectionStatus.DONE, InspectionTracker.status(spec, listOf(pt(7, 9)), at(7, 10), z)!!.status)
        assertEquals(InspectionStatus.DONE, InspectionTracker.status(spec, listOf(pt(7, 9)), at(7, 18), z)!!.status)
    }

    @Test fun measurement_outside_window_does_not_count() =
        assertEquals(InspectionStatus.OPEN, InspectionTracker.status(spec, listOf(pt(7, 7)), at(7, 10), z)!!.status)

    @Test fun voided_measurements_do_not_count() {
        val v = pt(7, 9).copy(voided = true)
        assertEquals(InspectionStatus.OPEN, InspectionTracker.status(spec, listOf(v), at(7, 10), z)!!.status)
    }

    @Test fun inactive_day_shows_next_active_window_or_nothing_stale() {
        // Wednesday: no window today; yesterday (Tue) closed yesterday → not "today's" miss; no upcoming candidate within 2 days.
        val r = InspectionTracker.status(spec, emptyList(), at(9, 10), z)
        assertTrue(r == null || r.status == InspectionStatus.UPCOMING)
    }

    @Test fun overnight_window_spanning_midnight_is_open_after_midnight() {
        val night = SpecInfo(2, 1, "B", ScheduleWindow(LocalTime.of(22, 0), LocalTime.of(6, 0)), setOf(5))
        val r = assertNotNull(InspectionTracker.status(night, emptyList(), at(8, 2), z))
        assertEquals(InspectionStatus.OPEN, r.status)
        assertEquals(java.time.LocalDate.of(2026, 12, 7), r.windowDate)
        val done = assertNotNull(InspectionTracker.status(night, listOf(pt(7, 23)), at(8, 2), z))
        assertEquals(InspectionStatus.DONE, done.status)
    }
}
