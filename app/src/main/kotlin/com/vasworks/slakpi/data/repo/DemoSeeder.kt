package com.vasworks.slakpi.data.repo

import com.vasworks.slakpi.core.*
import com.vasworks.slakpi.data.local.*
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.Random
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Deterministic sample data (Asaba area) so the app can be explored without a server:
 * 3 sites, 7 locations, 11 KPIs, 3 SLAs and 3 weeks of history with realistic misses and failures.
 */
@Singleton
class DemoSeeder @Inject constructor(private val db: AppDatabase) {

    private data class Loc(val code: String, val name: String, val start: String, val end: String, val mask: Int, val kpis: List<K>)
    private data class K(val desc: String, val unit: String, val cmp: Comparator, val target: Double, val upper: Double?, val warn: Double, val typical: Double, val spread: Double)
    private data class S(val id: Long, val name: String, val lat: Double, val lon: Double, val addr: String, val slaTarget: Double, val passRate: Double, val coverage: Double, val locs: List<Loc>)

    private val weekdays = 0b0011111
    private val sixDays = 0b0111111

    private val sites = listOf(
        S(1, "Summit Plaza", 6.1982, 6.7335, "Summit Road, Asaba", 95.0, 0.95, 0.95, listOf(
            Loc("SUM-LOB", "Main lobby", "08:00", "17:00", weekdays, listOf(
                K("Cleanliness score", "%", Comparator.AT_LEAST, 80.0, null, 5.0, 88.0, 8.0),
                K("Reception staffed", "%", Comparator.AT_LEAST, 100.0, null, 0.0, 100.0, 0.0))),
            Loc("SUM-SRV", "Server room", "00:00", "00:00", 0, listOf(
                K("Room temperature", "°C", Comparator.BETWEEN, 18.0, 26.0, 1.0, 22.0, 2.2))))),
        S(2, "Okpanam Road Office Complex", 6.2054, 6.7141, "Okpanam Road, Asaba", 90.0, 0.85, 0.85, listOf(
            Loc("OKP-GEN", "Generator house", "06:00", "18:00", 0, listOf(
                K("Diesel level", "%", Comparator.AT_LEAST, 30.0, null, 10.0, 55.0, 20.0),
                K("Power availability", "%", Comparator.AT_LEAST, 98.0, null, 1.0, 99.0, 1.5))),
            Loc("OKP-WSH", "Washrooms", "08:00", "17:00", sixDays, listOf(
                K("Cleanliness score", "%", Comparator.AT_LEAST, 80.0, null, 5.0, 84.0, 10.0),
                K("Consumables stocked", "%", Comparator.AT_LEAST, 90.0, null, 5.0, 93.0, 6.0))))),
        S(3, "Ibusa Depot", 6.1535, 6.6362, "Ibusa–Asaba Expressway, Ibusa", 97.0, 0.6, 0.75, listOf(
            Loc("IBU-WHS", "Warehouse floor", "08:00", "16:00", sixDays, listOf(
                K("Stock count accuracy", "%", Comparator.AT_LEAST, 97.0, null, 1.0, 97.5, 2.5),
                K("Dock response time", "min", Comparator.AT_MOST, 30.0, null, 5.0, 24.0, 9.0))),
            Loc("IBU-GEN", "Generator", "06:00", "18:00", 0, listOf(
                K("Diesel level", "%", Comparator.AT_LEAST, 30.0, null, 10.0, 40.0, 18.0)))))
    )

    suspend fun seed(zone: ZoneId = ZoneId.systemDefault(), today: LocalDate = LocalDate.now(zone)) {
        val rnd = Random(42)
        val cat = db.catalog(); val field = db.field()
        var specId = 0L; var kpiId = 0L
        val clients = listOf(ClientEntity(1, "Delta Facilities Ltd", true), ClientEntity(2, "Niger Delta Logistics", true))
        val siteE = sites.map { SiteEntity(it.id, if (it.id == 3L) 2 else 1, it.name, it.lat, it.lon, "Entrance gate", 200, true, null, it.addr.substringBefore(","), it.addr.substringAfter(", ", ""), null, "Delta") }
        val locE = ArrayList<LocationEntity>(); val specE = ArrayList<SpecEntity>(); val kpiE = ArrayList<KpiEntity>()
        val slaE = sites.map { SlaEntity(it.id, it.id, "SLA-${it.name.take(3).uppercase()}-2026.pdf", it.slaTarget, true) }
        val points = ArrayList<MeasurementEntity>()
        val now = System.currentTimeMillis()

        for (s in sites) for (l in s.locs) {
            locE += LocationEntity(l.code, s.id, l.name, true)
            val sid = ++specId
            specE += SpecEntity(sid, l.code, s.id, null, l.start, l.end, l.mask, true)
            val window = ScheduleWindow(LocalTime.parse(l.start), LocalTime.parse(l.end), maskToDaysLocal(l.mask))
            val ks = l.kpis.map { k ->
                val e = KpiEntity(++kpiId, sid, k.desc, k.unit, k.cmp.name, k.target, k.upper, 0.0, k.warn, true); kpiE += e; e to k
            }
            for (back in 21 downTo 1) {                                  // history up to yesterday
                val d = today.minusDays(back.toLong())
                if (window.expectedDates(d, d).isEmpty() || rnd.nextDouble() > s.coverage) continue   // skipped inspection
                val startT = if (window.allDay) LocalTime.of(9, 0) else window.start.plusMinutes(20L + rnd.nextInt(180))
                val at = d.atTime(startT).atZone(zone).toInstant().toEpochMilli()
                for ((e, k) in ks) {
                    val bad = rnd.nextDouble() > s.passRate
                    val tgt = KpiTarget(k.cmp, k.target, k.upper, 0.0, k.warn)
                    var v = k.typical + rnd.nextGaussian() * k.spread
                    if (bad) v = when (k.cmp) { Comparator.AT_MOST -> k.target + 3 + rnd.nextInt(10); Comparator.BETWEEN -> (k.upper ?: k.target) + 2.5; else -> k.target - 4 - rnd.nextInt(15) }
                    if (k.cmp == Comparator.AT_LEAST && k.unit == "%") v = v.coerceIn(0.0, 100.0)
                    v = Math.round(v * 10) / 10.0
                    val st = KpiEvaluator.evaluate(v, tgt)
                    points += MeasurementEntity(
                        "demo-${e.id}-$back", e.id, l.code, v, k.target, st.name,
                        if (st == KpiStatus.FAIL) "Below target on inspection." else "Routine inspection.", null, at, 1, "Demo Inspector",
                        s.lat, s.lon, 8f, true, false, null, null, null, null, false, null, at)
                }
            }
        }
        cat.upsertClients(clients); cat.upsertSites(siteE); cat.upsertLocations(locE); cat.upsertSpecs(specE); cat.upsertKpis(kpiE)
        cat.upsertSlas(slaE); cat.upsertCategories(listOf(CategoryEntity(1, "Cleaning"), CategoryEntity(2, "Power"), CategoryEntity(3, "Environment")))
        cat.upsertSlaHistory(slaE.map { SlaHistoryEntity(it.id, it.id, now - 120 * 86_400_000L, "Initial agreement signed.", "Contract", "Demo Admin") })
        field.upsertMeasurements(points)
        field.upsertIncidents(listOf(
            IncidentEntity("demo-inc-1", "IBU-GEN", "Generator failed to start", "Auto-start did not trigger during outage. Manual start required.", "HIGH", "OPEN", now - 3 * 3_600_000L, 1, "Demo Inspector", null, null, null, null, null, null, null, now),
            IncidentEntity("demo-inc-2", "OKP-WSH", "Leaking tap in washroom 2", "Water on floor, slip hazard cordoned off.", "MEDIUM", "ACKNOWLEDGED", now - 20 * 3_600_000L, 1, "Demo Inspector", now - 18 * 3_600_000L, null, null, null, null, null, null, now),
            IncidentEntity("demo-inc-3", "SUM-LOB", "Broken lobby light", "Two panels out.", "LOW", "RESOLVED", now - 5 * 86_400_000L, 1, "Demo Inspector", now - 5 * 86_400_000L + 3_600_000L, now - 4 * 86_400_000L, "Panels replaced.", null, null, null, null, now)
        ))
    }

    private fun maskToDaysLocal(mask: Int) = com.vasworks.slakpi.data.maskToDays(mask)
}
