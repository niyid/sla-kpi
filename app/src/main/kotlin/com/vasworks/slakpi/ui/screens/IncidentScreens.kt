package com.vasworks.slakpi.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.vasworks.slakpi.core.*
import com.vasworks.slakpi.data.local.IncidentEntity
import com.vasworks.slakpi.data.prefs.SessionStore
import com.vasworks.slakpi.data.repo.FieldRepository
import com.vasworks.slakpi.data.repo.IncidentDraft
import com.vasworks.slakpi.media.LocationProvider
import com.vasworks.slakpi.ui.Fmt
import com.vasworks.slakpi.ui.components.*
import com.vasworks.slakpi.ui.theme.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import javax.inject.Inject

private fun sevColor(s: String) = when (s) { "CRITICAL" -> Red; "HIGH" -> Color(0xFFEF6C00); "MEDIUM" -> Amber; else -> Grey }
private typealias Color = androidx.compose.ui.graphics.Color

private fun slaTag(i: IncidentEntity, now: Instant): Pair<String, Color>? {
    if (i.status == "CLOSED") return null
    val sev = runCatching { Severity.valueOf(i.severity) }.getOrDefault(Severity.MEDIUM)
    val rep = Instant.ofEpochMilli(i.reportedAt)
    val resp = IncidentSla.responseState(sev, rep, i.acknowledgedAt?.let(Instant::ofEpochMilli), now)
    val res = IncidentSla.resolutionState(sev, rep, i.resolvedAt?.let(Instant::ofEpochMilli), now)
    return when {
        i.status == "RESOLVED" -> if (res == IncidentSlaState.BREACHED) "Resolved late" to Amber else "Resolved in SLA" to Green
        res == IncidentSlaState.BREACHED -> "Resolution overdue" to Red
        resp == IncidentSlaState.BREACHED -> "Response overdue" to Red
        resp == IncidentSlaState.DUE_SOON || res == IncidentSlaState.DUE_SOON -> "Due soon" to Amber
        else -> "On track" to Green
    }
}

// ---------------------------------------------------------------------------------------------------- list
@HiltViewModel
class IncidentListViewModel @Inject constructor(repo: FieldRepository) : ViewModel() {
    val activeOnly = MutableStateFlow(true)
    val items: StateFlow<List<IncidentEntity>> = combine(repo.incidents(), activeOnly) { l, a -> if (a) l.filter { it.status == "OPEN" || it.status == "ACKNOWLEDGED" } else l }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
}

@Composable
fun IncidentListScreen(onOpen: (String) -> Unit, vm: IncidentListViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    val active by vm.activeOnly.collectAsStateWithLifecycle()
    val now = remember(items) { Instant.now() }
    ScreenScaffold("Incidents") { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                FilterChip(active, { vm.activeOnly.value = true }, { Text("Open") }); FilterChip(!active, { vm.activeOnly.value = false }, { Text("All") })
            } }
            if (items.isEmpty()) item { EmptyState(Icons.Default.CheckCircle, if (active) "No open incidents" else "No incidents") }
            items(items, key = { it.id }) { i ->
                Card(Modifier.fillMaxWidth().clickable { onOpen(i.id) }) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(i.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                        TagChip(i.severity, sevColor(i.severity))
                    }
                    Text("${i.locationCode} · ${i.status} · ${Fmt.dateTime(i.reportedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    slaTag(i, now)?.let { (t, c) -> TagChip(t, c) }
                } }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------- new
@HiltViewModel
class IncidentEditorViewModel @Inject constructor(handle: SavedStateHandle, private val repo: FieldRepository, private val loc: LocationProvider) : ViewModel() {
    val code: String = checkNotNull(handle["code"])
    var title by mutableStateOf(""); var details by mutableStateOf(""); var severity by mutableStateOf(Severity.MEDIUM)
    var photo by mutableStateOf<File?>(null)
    var error by mutableStateOf<String?>(null); var saving by mutableStateOf(false); private set

    fun save(done: () -> Unit) {
        if (title.trim().length < 3) { error = "Give the incident a short title (at least 3 characters)."; return }
        saving = true
        viewModelScope.launch {
            val ok = repo.reportIncident(IncidentDraft(code, title, details, severity, photo, loc.currentFix(4_000)))   // short timeout: never block a report on GPS
            saving = false
            if (ok) done() else error = "You don't have permission to report incidents."
        }
    }
}

@Composable
fun IncidentEditorScreen(onBack: () -> Unit, vm: IncidentEditorViewModel = hiltViewModel()) {
    val takePhoto = rememberPhotoCapture { vm.photo = it ?: vm.photo }
    ScreenScaffold("Report incident", onBack) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Location ${vm.code}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(vm.title, { vm.title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(vm.details, { vm.details = it }, label = { Text("What happened?") }, minLines = 4, modifier = Modifier.fillMaxWidth())
            Text("Severity", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Severity.values().forEach { s -> FilterChip(vm.severity == s, { vm.severity = s }, { Text(s.name.lowercase().replaceFirstChar { it.uppercase() }) }) } }
            val t = IncidentSla.targets(vm.severity)
            Text("Target: respond within ${t.respond.toMinutes().let { if (it >= 60) "${it / 60} h" else "$it min" }}, resolve within ${t.resolve.toHours()} h.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = takePhoto) { Icon(Icons.Default.PhotoCamera, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (vm.photo == null) "Add photo" else "Retake") }
                vm.photo?.let { AsyncImage(it, null, Modifier.size(72.dp), contentScale = ContentScale.Crop) }
            }
            ErrorText(vm.error)
            Button(onClick = { vm.save(onBack) }, enabled = !vm.saving, modifier = Modifier.fillMaxWidth()) { Text("Submit incident") }
        }
    }
}

// ---------------------------------------------------------------------------------------------------- detail
@HiltViewModel
class IncidentDetailViewModel @Inject constructor(handle: SavedStateHandle, private val repo: FieldRepository, sessions: SessionStore) : ViewModel() {
    val id: String = checkNotNull(handle["id"])
    val role = sessions.current()?.role ?: Role.MEMBER
    val incident = repo.incident(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val pending = repo.pendingIds().map { id in it }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    fun move(to: IncidentStatus, note: String?) = viewModelScope.launch { repo.changeIncidentStatus(id, to, note) }
}

@Composable
fun IncidentDetailScreen(onBack: () -> Unit, vm: IncidentDetailViewModel = hiltViewModel()) {
    val i by vm.incident.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    var note by remember { mutableStateOf("") }
    ScreenScaffold("Incident", onBack) { pad ->
        val inc = i ?: return@ScreenScaffold
        val status = runCatching { IncidentStatus.valueOf(inc.status) }.getOrDefault(IncidentStatus.OPEN)
        val sev = runCatching { Severity.valueOf(inc.severity) }.getOrDefault(Severity.MEDIUM)
        val now = Instant.now()
        val rep = Instant.ofEpochMilli(inc.reportedAt)
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (pending) Banner("Waiting to upload. It will sync automatically.", Amber)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(inc.title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge); TagChip(inc.severity, sevColor(inc.severity))
            }
            InfoRow("Status", inc.status); InfoRow("Location", inc.locationCode)
            InfoRow("Reported", Fmt.dateTime(inc.reportedAt) + (inc.reporterName?.let { " by $it" } ?: ""))
            inc.acknowledgedAt?.let { InfoRow("Acknowledged", Fmt.dateTime(it)) }
            inc.resolvedAt?.let { InfoRow("Resolved", Fmt.dateTime(it)) }
            val t = IncidentSla.targets(sev)
            val respState = IncidentSla.responseState(sev, rep, inc.acknowledgedAt?.let(Instant::ofEpochMilli), now)
            val resState = IncidentSla.resolutionState(sev, rep, inc.resolvedAt?.let(Instant::ofEpochMilli), now)
            InfoRow("Response SLA", "${t.respond.toMinutes()} min · ${respState.name.lowercase().replace('_', ' ')}")
            InfoRow("Resolution SLA", "${t.resolve.toHours()} h · ${resState.name.lowercase().replace('_', ' ')}")
            if (inc.comments.isNotBlank()) { SectionTitle("Details"); Text(inc.comments) }
            inc.resolutionNote?.let { SectionTitle("Resolution"); Text(it) }
            EvidenceImage("Photo", inc.photoPath, inc.photoId)

            val next = IncidentWorkflow.allowedNext(status).filter { IncidentWorkflow.canTransition(vm.role, status, it) }
            if (next.isNotEmpty()) {
                SectionTitle("Update status")
                OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    next.forEach { n -> Button({ vm.move(n, note.ifBlank { null }); note = "" }) { Text(when (n) { IncidentStatus.ACKNOWLEDGED -> "Acknowledge"; IncidentStatus.RESOLVED -> "Resolve"; IncidentStatus.CLOSED -> "Close"; IncidentStatus.OPEN -> "Reopen" }) } }
                }
            }
        }
    }
}
