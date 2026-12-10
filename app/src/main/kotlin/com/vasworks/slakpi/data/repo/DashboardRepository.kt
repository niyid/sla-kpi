package com.vasworks.slakpi.data.repo

import com.vasworks.slakpi.core.*
import com.vasworks.slakpi.data.local.*
import com.vasworks.slakpi.data.prefs.SettingsStore
import com.vasworks.slakpi.data.toPoint
import com.vasworks.slakpi.domain.buildSpecInfos
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

data class DashboardUi(
    val days: Int, val result: DashboardResult, val siteNames: Map<Long, String>, val kpiNames: Map<Long, String>,
    val openIncidents: Int, val breachedIncidents: Int
)

data class InspectionItem(val due: InspectionDue, val siteName: String, val locationName: String, val siteId: Long)

@Singleton
class DashboardRepository @Inject constructor(db: AppDatabase, private val settings: SettingsStore) {
    private val cat = db.catalog()
    private val field = db.field()

    private data class Catalog(val specs: List<SpecEntity>, val kpis: List<KpiEntity>, val locs: List<LocationEntity>, val slas: List<SlaEntity>, val sites: List<SiteEntity>)

    private val catalog: Flow<Catalog> = combine(cat.observeSpecs(), cat.observeKpis(), cat.observeAllLocations(), cat.observeSlas(), cat.observeSites(), ::Catalog)

    fun dashboard(days: Int): Flow<DashboardUi> {
        return settings.settings.let { s ->
            combine(catalog, field.observeMeasurementsSince(0), field.observeIncidents(), s) { c, ms, incidents, st ->
                val zone = st.zone
                val today = LocalDate.now(zone)
                val range = today.minusDays(days - 1L)..today
                val points = ms.map { it.toPoint() }
                val specs = buildSpecInfos(c.specs, c.kpis, c.locs, c.slas)
                val r = DashboardCalculator.compute(specs, points, range, zone, Instant.now(), if (days > 31) Bucket.WEEK else Bucket.DAY)
                val now = Instant.now()
                val active = incidents.filter { it.status == "OPEN" || it.status == "ACKNOWLEDGED" }
                val breached = active.count { i ->
                    val sev = runCatching { Severity.valueOf(i.severity) }.getOrDefault(Severity.MEDIUM)
                    val rep = Instant.ofEpochMilli(i.reportedAt)
                    IncidentSla.responseState(sev, rep, i.acknowledgedAt?.let(Instant::ofEpochMilli), now) == IncidentSlaState.BREACHED ||
                        IncidentSla.resolutionState(sev, rep, null, now) == IncidentSlaState.BREACHED
                }
                DashboardUi(days, r, c.sites.associate { it.id to it.siteName }, c.kpis.associate { it.id to it.description }, active.size, breached)
            }
        }
    }

    /** "What do I need to inspect now?" – recomputed every minute so statuses roll over without user action. */
    fun inspections(): Flow<List<InspectionItem>> {
        val tick = flow { while (true) { emit(Unit); delay(60_000) } }
        return combine(catalog, field.observeMeasurementsSince(System.currentTimeMillis() - 3 * 86_400_000L), settings.settings, tick) { c, ms, st, _ ->
            val now = Instant.now()
            val pts = ms.map { it.toPoint() }
            val sites = c.sites.associateBy { it.id }
            val locs = c.locs.associateBy { it.locationCode }
            buildSpecInfos(c.specs, c.kpis, c.locs, c.slas).filter { it.kpiIds.isNotEmpty() }.mapNotNull { spec ->
                InspectionTracker.status(spec, pts, now, st.zone)?.let {
                    InspectionItem(it, sites[spec.siteId]?.siteName ?: "Site ${spec.siteId}", locs[spec.locationCode]?.locationName ?: spec.locationCode, spec.siteId)
                }
            }.sortedWith(compareBy({ order(it.due.status) }, { it.due.closesAt }))
        }
    }

    private fun order(s: InspectionStatus) = when (s) {
        InspectionStatus.MISSED -> 0; InspectionStatus.CLOSING_SOON -> 1; InspectionStatus.OPEN -> 2; InspectionStatus.UPCOMING -> 3; InspectionStatus.DONE -> 4
    }
}
