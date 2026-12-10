@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.vasworks.slakpi.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vasworks.slakpi.contract.*
import com.vasworks.slakpi.core.Comparator
import com.vasworks.slakpi.core.KpiTarget
import com.vasworks.slakpi.data.local.*
import com.vasworks.slakpi.data.repo.CatalogRepository
import com.vasworks.slakpi.ui.components.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalTime
import javax.inject.Inject

/**
 * Catalog administration (the legacy app only had clients/sites/locations; the SLA/CSF/KPI/spec save methods were
 * unimplemented `TODO` stubs). Online-only: the server is authoritative and validates; we cache the saved record.
 */
@HiltViewModel
class AdminViewModel @Inject constructor(private val repo: CatalogRepository, dao: CatalogDao) : ViewModel() {
    private fun <T> flow(f: Flow<T>, d: T) = f.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), d)
    val clients = flow(dao.observeClients(), emptyList())
    val sites = flow(dao.observeSites(), emptyList())
    val locations = flow(dao.observeAllLocations(), emptyList())
    val slas = flow(dao.observeSlas(), emptyList())
    val specs = flow(dao.observeSpecs(), emptyList())
    var message by mutableStateOf<String?>(null)

    private fun <T> run(ok: String, block: suspend () -> Result<T>) { viewModelScope.launch { message = block().fold({ ok }, { it.message ?: "Failed" }) } }
    fun client(d: ClientDto) = run("Client saved.") { repo.saveClient(d) }
    fun site(d: SiteDto) = run("Site saved.") { repo.saveSite(d) }
    fun location(d: LocationDto) = run("Location saved.") { repo.saveLocation(d) }
    fun spec(d: SpecDto) = run("Schedule saved.") { repo.saveSpec(d) }
    fun kpi(d: KpiDto) = run("KPI saved.") { repo.saveKpi(d) }
    fun sla(d: SlaDto) = run("SLA saved.") { repo.saveSla(d) }
}

@Composable
private fun <T> Pick(label: String, options: List<Pair<T, String>>, selected: T?, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(open, { open = it }) {
        OutlinedTextField(options.firstOrNull { it.first == selected }?.second ?: "", {}, readOnly = true, label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
        ExposedDropdownMenu(open, { open = false }) { options.forEach { (v, l) -> DropdownMenuItem({ Text(l) }, { onSelect(v); open = false }) } }
    }
}

@Composable
private fun Txt(label: String, value: String, onChange: (String) -> Unit, number: Boolean = false) =
    OutlinedTextField(value, onChange, label = { Text(label) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Decimal else KeyboardType.Text))

@Composable
fun AdminScreen(onBack: () -> Unit, vm: AdminViewModel = hiltViewModel()) {
    val tabs = listOf("Client", "Site", "Location", "Schedule", "KPI", "SLA")
    var tab by remember { mutableIntStateOf(0) }
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(vm.message) { vm.message?.let { snack.showSnackbar(it); vm.message = null } }
    val clients by vm.clients.collectAsStateWithLifecycle(); val sites by vm.sites.collectAsStateWithLifecycle()
    val locs by vm.locations.collectAsStateWithLifecycle(); val slas by vm.slas.collectAsStateWithLifecycle(); val specs by vm.specs.collectAsStateWithLifecycle()

    ScreenScaffold("Administration", onBack, snack) { pad ->
        Column(Modifier.padding(pad)) {
            ScrollableTabRow(tab, edgePadding = 8.dp) { tabs.forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) } }
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when (tab) {
                    0 -> { var n by remember { mutableStateOf("") }
                        Txt("Client name", n, { n = it }); Button({ vm.client(ClientDto(clientName = n.trim())); n = "" }, enabled = n.isNotBlank()) { Text("Add client") } }
                    1 -> { var c by remember { mutableStateOf<Long?>(null) }; var n by remember { mutableStateOf("") }; var lat by remember { mutableStateOf("") }; var lon by remember { mutableStateOf("") }
                        var street by remember { mutableStateOf("") }; var state by remember { mutableStateOf("") }; var r by remember { mutableStateOf("200") }
                        Pick("Client", clients.map { it.id to it.clientName }, c) { c = it }
                        Txt("Site name", n, { n = it }); Txt("Latitude", lat, { lat = it }, true); Txt("Longitude", lon, { lon = it }, true)
                        Txt("Geofence radius (m)", r, { r = it }, true); Txt("Street", street, { street = it }); Txt("State", state, { state = it })
                        val la = lat.toDoubleOrNull(); val lo = lon.toDoubleOrNull()
                        val okCoords = (lat.isBlank() && lon.isBlank()) || com.vasworks.slakpi.core.Geo.isValid(la, lo)
                        if (!okCoords) ErrorText("Enter valid coordinates (or leave both empty).")
                        Button({ vm.site(SiteDto(clientId = c!!, siteName = n.trim(), lat = la, lon = lo, geofenceRadiusM = r.toIntOrNull()?.coerceIn(20, 5000) ?: 200, address = AddressDto(streetName = street.ifBlank { null }, stateName = state.ifBlank { null }))); n = "" },
                            enabled = c != null && n.isNotBlank() && okCoords) { Text("Save site") } }
                    2 -> { var s by remember { mutableStateOf<Long?>(null) }; var code by remember { mutableStateOf("") }; var n by remember { mutableStateOf("") }
                        Pick("Site", sites.map { it.id to it.siteName }, s) { s = it }
                        Txt("Location code (printed on the QR label)", code, { code = it.uppercase().filter { ch -> !ch.isWhitespace() } }); Txt("Location name", n, { n = it })
                        Button({ vm.location(LocationDto(code, s!!, n.trim())); code = ""; n = "" }, enabled = s != null && code.length >= 3 && n.isNotBlank()) { Text("Save location") } }
                    3 -> { var l by remember { mutableStateOf<String?>(null) }; var sla by remember { mutableStateOf<Long?>(null) }
                        var st by remember { mutableStateOf("08:00") }; var en by remember { mutableStateOf("17:00") }; var days by remember { mutableStateOf(setOf(1, 2, 3, 4, 5)) }
                        Pick("Location", locs.map { it.locationCode to "${it.locationName} (${it.locationCode})" }, l) { l = it }
                        Pick("SLA (optional)", slas.map { it.id to it.documentName }, sla) { sla = it }
                        Txt("Window start (HH:mm)", st, { st = it }); Txt("Window end (HH:mm)", en, { en = it })
                        Text("Start later than end = overnight window. Same time = all day.", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { i, d -> FilterChip((i + 1) in days, { days = if ((i + 1) in days) days - (i + 1) else days + (i + 1) }, { Text(d) }) } }
                        val timesOk = runCatching { LocalTime.parse(st); LocalTime.parse(en) }.isSuccess
                        if (!timesOk) ErrorText("Use 24-hour HH:mm, e.g. 08:00.")
                        Button({ vm.spec(SpecDto(locationCode = l!!, slaId = sla, periodStart = st, periodEnd = en, activeDays = days.sorted())) }, enabled = l != null && timesOk) { Text("Save schedule") } }
                    4 -> { var sp by remember { mutableStateOf<Long?>(null) }; var d by remember { mutableStateOf("") }; var u by remember { mutableStateOf("%") }
                        var cmp by remember { mutableStateOf(Comparator.AT_LEAST) }; var t by remember { mutableStateOf("") }; var up by remember { mutableStateOf("") }
                        var tol by remember { mutableStateOf("0") }; var w by remember { mutableStateOf("0") }
                        Pick("Schedule", specs.map { it.id to "${it.locationCode} · ${it.periodStart}–${it.periodEnd}" }, sp) { sp = it }
                        Txt("KPI description", d, { d = it }); Txt("Unit", u, { u = it })
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { Comparator.values().forEach { c -> FilterChip(cmp == c, { cmp = c }, { Text(when (c) { Comparator.AT_LEAST -> "≥"; Comparator.AT_MOST -> "≤"; Comparator.EQUALS -> "="; Comparator.BETWEEN -> "range" }) }) } }
                        Txt(if (cmp == Comparator.BETWEEN) "Lower bound" else "Target", t, { t = it }, true)
                        if (cmp == Comparator.BETWEEN) Txt("Upper bound", up, { up = it }, true)
                        if (cmp == Comparator.EQUALS) Txt("Tolerance (±)", tol, { tol = it }, true)
                        Txt("Warn margin (flag as at-risk within this distance of the limit)", w, { w = it }, true)
                        val target = runCatching { KpiTarget(cmp, t.toDouble(), up.toDoubleOrNull(), tol.toDoubleOrNull() ?: 0.0, w.toDoubleOrNull() ?: 0.0) }
                        target.exceptionOrNull()?.takeIf { t.isNotBlank() }?.let { ErrorText(it.message) }
                        Button({ val k = target.getOrThrow(); vm.kpi(KpiDto(specId = sp!!, description = d.trim(), unit = u.trim(), comparator = cmp.name, target = k.target, upper = k.upper, tolerance = k.tolerance, warnMargin = k.warnMargin)) },
                            enabled = sp != null && d.isNotBlank() && target.isSuccess) { Text("Save KPI") } }
                    5 -> { var s by remember { mutableStateOf<Long?>(null) }; var n by remember { mutableStateOf("") }; var p by remember { mutableStateOf("95") }
                        Pick("Site", sites.map { it.id to it.siteName }, s) { s = it }
                        Txt("Document name", n, { n = it }); Txt("Compliance target (%)", p, { p = it }, true)
                        val pv = p.toDoubleOrNull()
                        Button({ vm.sla(SlaDto(siteId = s!!, documentName = n.trim(), compliancePctTarget = pv!!)); n = "" }, enabled = s != null && n.isNotBlank() && pv != null && pv in 1.0..100.0) { Text("Save SLA") } }
                }
            }
        }
    }
}
