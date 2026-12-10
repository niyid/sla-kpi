package com.vasworks.slakpi.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.rememberCameraPositionState
import com.vasworks.slakpi.BuildConfig
import com.vasworks.slakpi.core.KpiEvaluator
import com.vasworks.slakpi.core.KpiStatus
import com.vasworks.slakpi.core.Permission
import com.vasworks.slakpi.data.local.*
import com.vasworks.slakpi.data.prefs.SessionStore
import com.vasworks.slakpi.data.repo.CatalogRepository
import com.vasworks.slakpi.data.repo.FieldRepository
import com.vasworks.slakpi.data.toTargetOrNull
import com.vasworks.slakpi.data.maskToDays
import com.vasworks.slakpi.ui.Fmt
import com.vasworks.slakpi.ui.components.*
import com.vasworks.slakpi.ui.theme.Red
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

// ---------------------------------------------------------------------------------------------------- sites list
@HiltViewModel
class SitesViewModel @Inject constructor(catalog: CatalogRepository) : ViewModel() {
    val query = MutableStateFlow("")
    val state: StateFlow<List<Pair<ClientEntity?, List<SiteEntity>>>> =
        combine(catalog.clients(), catalog.sites(), query) { clients, sites, q ->
            val byClient = clients.associateBy { it.id }
            sites.filter { q.isBlank() || it.siteName.contains(q, true) || it.addressLine.contains(q, true) }
                .groupBy { byClient[it.clientId] }.toList().sortedBy { it.first?.clientName?.lowercase() ?: "~" }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

@Composable
fun SitesScreen(onSite: (Long) -> Unit, vm: SitesViewModel = hiltViewModel()) {
    val groups by vm.state.collectAsStateWithLifecycle()
    val q by vm.query.collectAsStateWithLifecycle()
    ScreenScaffold("Sites") { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp)) {
            item {
                OutlinedTextField(q, { vm.query.value = it }, placeholder = { Text("Search sites") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    leadingIcon = { Icon(Icons.Default.Search, null) })
            }
            if (groups.isEmpty()) item { EmptyState(Icons.Default.Business, "No sites", "Sites appear after your first sync.") }
            groups.forEach { (client, sites) ->
                item(key = "c${client?.id}") { SectionTitle(client?.clientName ?: "Other") }
                items(sites, key = { it.id }) { s ->
                    ListItem(headlineContent = { Text(s.siteName) }, supportingContent = { Text(s.addressLine.ifBlank { "No address" }) },
                        leadingContent = { Icon(Icons.Default.Apartment, null) }, modifier = Modifier.clickable { onSite(s.id) })
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------- site detail
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SiteDetailViewModel @Inject constructor(handle: SavedStateHandle, catalog: CatalogRepository) : ViewModel() {
    private val id: Long = checkNotNull(handle["id"])
    val site: StateFlow<SiteEntity?> = catalog.site(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val locations: StateFlow<List<LocationEntity>> = catalog.locations(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val slas: StateFlow<List<SlaEntity>> = catalog.slasForSite(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val siteId get() = id
}

@Composable
fun SiteMap(lat: Double, lon: Double, title: String, modifier: Modifier = Modifier) {
    if (!BuildConfig.MAPS_ENABLED) return        // no API key configured: fall back to the text address
    val pos = rememberCameraPositionState { position = CameraPosition.fromLatLngZoom(LatLng(lat, lon), 16f) }
    GoogleMap(modifier.fillMaxWidth().height(180.dp).clip(MaterialTheme.shapes.medium), cameraPositionState = pos) {
        Marker(state = MarkerState(LatLng(lat, lon)), title = title)
    }
}

@Composable
fun SiteDetailScreen(onBack: () -> Unit, onLocation: (String) -> Unit, onSla: (Long) -> Unit, vm: SiteDetailViewModel = hiltViewModel()) {
    val site by vm.site.collectAsStateWithLifecycle()
    val locs by vm.locations.collectAsStateWithLifecycle()
    val slas by vm.slas.collectAsStateWithLifecycle()
    ScreenScaffold(site?.siteName ?: "Site", onBack) { pad ->
        val s = site ?: return@ScreenScaffold
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item {
                if (s.lat != null && s.lon != null) SiteMap(s.lat, s.lon, s.siteName)
                Spacer(Modifier.height(8.dp))
                InfoRow("Address", s.addressLine.ifBlank { "—" })
                if (!s.coordLoc.isNullOrBlank()) InfoRow("Where on site", s.coordLoc)
                InfoRow("Geofence", "${s.geofenceRadiusM} m")
                OutlinedButton(onClick = { onSla(vm.siteId) }, Modifier.padding(top = 8.dp)) {
                    Icon(Icons.Default.Description, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp))
                    Text(if (slas.isEmpty()) "Service level agreements" else "SLA: ${slas.first().documentName}")
                }
            }
            item { SectionTitle("Locations") }
            if (locs.isEmpty()) item { Text("No locations configured.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(locs, key = { it.locationCode }) { l ->
                ListItem(headlineContent = { Text(l.locationName) }, supportingContent = { Text("Code ${l.locationCode}") },
                    leadingContent = { Icon(Icons.Default.MeetingRoom, null) }, modifier = Modifier.clickable { onLocation(l.locationCode) })
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------- location detail
data class KpiRow(val kpi: KpiEntity, val targetText: String, val latest: MeasurementEntity?)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LocationDetailViewModel @Inject constructor(
    handle: SavedStateHandle, catalog: CatalogRepository, private val field: FieldRepository, sessions: SessionStore
) : ViewModel() {
    val code: String = checkNotNull(handle["code"])
    val role = sessions.current()?.role
    val location = catalog.location(code).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val specs = catalog.specsForLocation(code).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val measurements = field.measurementsForLocation(code).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val incidents = field.incidentsForLocation(code).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val pending = field.pendingIds().map { it.toSet() }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())
    val kpis: StateFlow<List<KpiRow>> = combine(catalog.kpisForLocation(code), measurements) { ks, ms ->
        ks.map { k -> KpiRow(k, k.toTargetOrNull()?.let { KpiEvaluator.describe(it, k.unit) } ?: "target not set", ms.firstOrNull { it.kpiId == k.id && !it.voided }) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

@Composable
fun LocationDetailScreen(
    onBack: () -> Unit, onMeasure: (String, Long?) -> Unit, onIncident: (String) -> Unit,
    onOpenMeasurement: (String) -> Unit, onOpenIncident: (String) -> Unit, vm: LocationDetailViewModel = hiltViewModel()
) {
    val loc by vm.location.collectAsStateWithLifecycle()
    val kpis by vm.kpis.collectAsStateWithLifecycle()
    val specs by vm.specs.collectAsStateWithLifecycle()
    val ms by vm.measurements.collectAsStateWithLifecycle()
    val incidents by vm.incidents.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val canMeasure = vm.role?.can(Permission.MEASURE) == true
    val canReport = vm.role?.can(Permission.REPORT_INCIDENT) == true

    ScreenScaffold(loc?.locationName ?: "Location", onBack) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                Text("Code ${vm.code}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                specs.forEach { s ->
                    val days = if (s.activeDaysMask == 0) "daily" else maskToDays(s.activeDaysMask).sorted().joinToString(" ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
                    Text("Inspect ${s.periodStart}–${s.periodEnd} · $days", style = MaterialTheme.typography.bodyMedium)
                }
                if (canReport) OutlinedButton(onClick = { onIncident(vm.code) }, Modifier.padding(top = 8.dp)) {
                    Icon(Icons.Default.ReportProblem, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Report incident")
                }
            }
            item { SectionTitle("KPIs") }
            if (kpis.isEmpty()) item { Text("No KPIs are configured for this location.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(kpis, key = { it.kpi.id }) { r ->
                Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(r.kpi.description, style = MaterialTheme.typography.titleSmall)
                        Text("Target ${r.targetText}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        r.latest?.let { Text("Last: ${Fmt.num(it.value)} ${r.kpi.unit} · ${Fmt.dateTime(it.measuredAt)}", style = MaterialTheme.typography.bodySmall) }
                    }
                    r.latest?.let { StatusChip(runCatching { KpiStatus.valueOf(it.status) }.getOrDefault(KpiStatus.FAIL)) }
                    if (canMeasure) { Spacer(Modifier.width(8.dp)); FilledTonalButton(onClick = { onMeasure(vm.code, r.kpi.id) }) { Text("Record") } }
                } }
            }
            val kpiNames = kpis.associate { it.kpi.id to it.kpi.description }
            item { SectionTitle("Recent measurements") }
            if (ms.isEmpty()) item { Text("None yet.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(ms.take(15), key = { it.id }) { m ->
                ListItem(
                    headlineContent = { Text("${kpiNames[m.kpiId] ?: "KPI ${m.kpiId}"}: ${Fmt.num(m.value)}") },
                    supportingContent = { Text(Fmt.dateTime(m.measuredAt) + if (m.id in pending) " · waiting to upload" else "") },
                    trailingContent = { if (m.voided) TagChip("VOID", Red) else StatusChip(runCatching { KpiStatus.valueOf(m.status) }.getOrDefault(KpiStatus.FAIL)) },
                    modifier = Modifier.clickable { onOpenMeasurement(m.id) })
            }
            if (incidents.isNotEmpty()) {
                item { SectionTitle("Incidents") }
                items(incidents.take(10), key = { it.id }) { i ->
                    ListItem(headlineContent = { Text(i.title) }, supportingContent = { Text("${i.severity} · ${i.status} · ${Fmt.dateTime(i.reportedAt)}") },
                        modifier = Modifier.clickable { onOpenIncident(i.id) })
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
