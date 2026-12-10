@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.vasworks.slakpi.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vasworks.slakpi.core.Permission
import com.vasworks.slakpi.data.local.AppDatabase
import com.vasworks.slakpi.data.local.OutboxEntity
import com.vasworks.slakpi.data.local.OutboxState
import com.vasworks.slakpi.data.local.SiteEntity
import com.vasworks.slakpi.data.prefs.AppSettings
import com.vasworks.slakpi.data.prefs.ServerUrl
import com.vasworks.slakpi.data.prefs.SettingsStore
import com.vasworks.slakpi.data.repo.FieldRepository
import com.vasworks.slakpi.data.sync.SyncManager
import com.vasworks.slakpi.data.sync.SyncRepository
import com.vasworks.slakpi.media.ReportExporter
import com.vasworks.slakpi.ui.AppViewModel
import com.vasworks.slakpi.ui.Fmt
import com.vasworks.slakpi.ui.components.*
import com.vasworks.slakpi.ui.nav.Routes
import com.vasworks.slakpi.ui.theme.Amber
import com.vasworks.slakpi.ui.theme.Red
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import javax.inject.Inject

// ---------------------------------------------------------------------------------------------------- More
@Composable
fun MoreScreen(nav: (String) -> Unit, vm: AppViewModel = hiltViewModel()) {
    val session by vm.session.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val failed by vm.failed.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var blocked by remember { mutableStateOf<Int?>(null) }
    val role = session?.role

    blocked?.let { n ->
        AlertDialog(
            onDismissRequest = { blocked = null }, title = { Text("Unsynced data") },
            text = { Text("$n item${if (n == 1) "" else "s"} haven't been uploaded yet. Signing out now will permanently discard them. Connect to the internet and sync first, or sign out anyway.") },
            confirmButton = { TextButton({ scope.launch { vm.logout(true) }; blocked = null }) { Text("Sign out anyway", color = Red) } },
            dismissButton = { TextButton({ blocked = null; vm.syncNow() }) { Text("Sync first") } }
        )
    }

    ScreenScaffold("More") { pad ->
        Column(Modifier.padding(pad).verticalScroll(rememberScrollState())) {
            ListItem(headlineContent = { Text(session?.user?.fullName ?: "") },
                supportingContent = { Text("${role?.name?.lowercase()?.replaceFirstChar { it.uppercase() }}${if (session?.demo == true) " · demo data" else ""}") },
                leadingContent = { Icon(Icons.Default.AccountCircle, null) })
            HorizontalDivider()
            MenuItem(Icons.Default.Sync, "Sync status", if (failed > 0) "$failed need attention" else if (pending > 0) "$pending waiting to upload" else "Everything is uploaded") { nav(Routes.SYNC) }
            if (role?.can(Permission.EXPORT) == true) MenuItem(Icons.Default.FileDownload, "Reports", "Export CSV or PDF") { nav(Routes.REPORTS) }
            if (role?.can(Permission.MANAGE_CATALOG) == true) MenuItem(Icons.Default.AdminPanelSettings, "Administration", "Clients, sites, locations, KPIs, SLAs") { nav(Routes.ADMIN) }
            MenuItem(Icons.Default.Settings, "Settings", null) { nav(Routes.SETTINGS) }
            HorizontalDivider()
            MenuItem(Icons.AutoMirrored.Filled.Logout, "Sign out", null) { scope.launch { val n = vm.logout(false); if (n > 0) blocked = n } }
        }
    }
}

@Composable
private fun MenuItem(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String?, onClick: () -> Unit) =
    ListItem(headlineContent = { Text(title) }, supportingContent = sub?.let { { Text(it) } }, leadingContent = { Icon(icon, null) }, modifier = Modifier.clickable(onClick = onClick))

// ---------------------------------------------------------------------------------------------------- Sync
@HiltViewModel
class SyncViewModel @Inject constructor(db: AppDatabase, private val sync: SyncRepository, private val manager: SyncManager, private val field: FieldRepository, settings: SettingsStore) : ViewModel() {
    val items: StateFlow<List<OutboxEntity>> = db.outbox().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val lastSync = settings.lastSyncAt.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)
    val demo = settings.settings.map { it.demoMode }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    fun syncNow() = viewModelScope.launch { sync.retryNow(); manager.requestSync() }
    fun retryFailed() = viewModelScope.launch { sync.retryFailed(); manager.requestSync() }
    fun discard(seq: Long) = viewModelScope.launch { field.discardFailed(seq) }
}

private fun label(t: String) = when (t) {
    "CREATE_MEASUREMENT" -> "New measurement"; "VOID_MEASUREMENT" -> "Void measurement"; "CREATE_COMMENT" -> "Comment"
    "CREATE_INCIDENT" -> "New incident"; "INCIDENT_STATUS" -> "Incident status"; else -> t
}

@Composable
fun SyncScreen(onBack: () -> Unit, vm: SyncViewModel = hiltViewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    val last by vm.lastSync.collectAsStateWithLifecycle()
    val demo by vm.demo.collectAsStateWithLifecycle()
    ScreenScaffold("Sync status", onBack) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                if (demo) Banner("Demo mode: data stays on this device and is never uploaded.", Amber)
                InfoRow("Last successful sync", if (last == 0L) "Never" else Fmt.dateTime(last))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                    Button(onClick = vm::syncNow, enabled = !demo) { Icon(Icons.Default.Sync, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Sync now") }
                    if (items.any { it.state == OutboxState.FAILED }) OutlinedButton(onClick = vm::retryFailed) { Text("Retry failed") }
                }
                SectionTitle("Upload queue (${items.size})")
                if (items.isEmpty()) Text("Nothing waiting. All your work is on the server.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(items, key = { it.seq }) { o ->
                val failed = o.state == OutboxState.FAILED
                Card(Modifier.fillMaxWidth()) { Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(label(o.type), style = MaterialTheme.typography.titleSmall)
                        Text(Fmt.dateTime(o.createdAt) + if (o.attempts > 0) " · ${o.attempts} attempt${if (o.attempts == 1) "" else "s"}" else "", style = MaterialTheme.typography.bodySmall)
                        o.lastError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = if (failed) Red else MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                    if (failed) TextButton({ vm.discard(o.seq) }) { Text("Discard", color = Red) } else TagChip("Queued", Amber)
                } }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------- Reports
@HiltViewModel
class ReportsViewModel @Inject constructor(db: AppDatabase, private val exporter: ReportExporter, private val settings: SettingsStore) : ViewModel() {
    val sites: StateFlow<List<SiteEntity>> = db.catalog().observeSites().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null)

    fun export(days: Int, siteId: Long?, pdf: Boolean, onFile: (File) -> Unit) {
        viewModelScope.launch {
            busy = true; error = null
            runCatching {
                val zone = settings.settings.first().zone
                val to = LocalDate.now(zone); val from = to.minusDays(days - 1L)
                if (pdf) exporter.pdf(from, to, siteId, zone) else exporter.csv(from, to, siteId, zone)
            }.onSuccess(onFile).onFailure { error = "Couldn't create the report: ${it.message}" }
            busy = false
        }
    }
}

@Composable
fun ReportsScreen(onBack: () -> Unit, vm: ReportsViewModel = hiltViewModel()) {
    val ctx = LocalContext.current
    val sites by vm.sites.collectAsStateWithLifecycle()
    var days by remember { mutableIntStateOf(30) }
    var siteId by remember { mutableStateOf<Long?>(null) }
    var open by remember { mutableStateOf(false) }

    fun share(f: File) {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = if (f.extension == "pdf") "application/pdf" else "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "Share report"))
    }

    ScreenScaffold("Reports", onBack) { pad ->
        Column(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Period", style = MaterialTheme.typography.titleSmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(7, 30, 90, 365).forEach { n -> FilterChip(days == n, { days = n }, { Text("$n d") }) } }
            ExposedDropdownMenuBox(open, { open = it }) {
                OutlinedTextField(sites.firstOrNull { it.id == siteId }?.siteName ?: "All sites", {}, readOnly = true, label = { Text("Site") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                ExposedDropdownMenu(open, { open = false }) {
                    DropdownMenuItem({ Text("All sites") }, { siteId = null; open = false })
                    sites.forEach { s -> DropdownMenuItem({ Text(s.siteName) }, { siteId = s.id; open = false }) }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ vm.export(days, siteId, false, ::share) }, enabled = !vm.busy) { Text("Export CSV") }
                Button({ vm.export(days, siteId, true, ::share) }, enabled = !vm.busy) { Text("Export PDF") }
                if (vm.busy) CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            }
            ErrorText(vm.error)
            Text("Voided measurements are included and marked. CSV cells that start with = + - @ are neutralised so spreadsheets can't run them as formulas.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------------------------------------------------------------------------------------------- Settings
@HiltViewModel
class SettingsViewModel @Inject constructor(private val store: SettingsStore) : ViewModel() {
    val settings: StateFlow<AppSettings> = store.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    fun update(t: (AppSettings) -> AppSettings) = viewModelScope.launch { store.update(t) }
}

@Composable
fun SettingsScreen(onBack: () -> Unit, vm: SettingsViewModel = hiltViewModel()) {
    val s by vm.settings.collectAsStateWithLifecycle()
    var server by remember(s.serverUrl) { mutableStateOf(s.serverUrl) }
    var serverError by remember { mutableStateOf<String?>(null) }
    ScreenScaffold("Settings", onBack) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(server, { server = it; serverError = null }, label = { Text("Server address") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                isError = serverError != null, enabled = !s.demoMode,
                trailingIcon = { TextButton({ ServerUrl.normalize(server)?.let { n -> vm.update { it.copy(serverUrl = n) } } ?: run { serverError = "Enter a valid address." } }, enabled = !s.demoMode) { Text("Save") } })
            ErrorText(serverError)

            SectionTitle("Nearby sites")
            Text("Search radius: ${s.radiusM} m", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(100, 200, 500, 1000).forEach { r -> FilterChip(s.radiusM == r, { vm.update { it.copy(radiusM = r) } }, { Text("$r m") }) } }

            SectionTitle("Security")
            SwitchRow("Lock with biometrics / screen lock", s.biometricLock) { v -> vm.update { it.copy(biometricLock = v) } }
            if (s.biometricLock) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(30 to "30 s", 120 to "2 min", 600 to "10 min").forEach { (sec, l) -> FilterChip(s.lockTimeoutSec == sec, { vm.update { it.copy(lockTimeoutSec = sec) } }, { Text(l) }) }
            }

            SectionTitle("Reminders")
            SwitchRow("Inspection reminders & SLA alerts", s.remindersEnabled) { v -> vm.update { it.copy(remindersEnabled = v) } }

            SectionTitle("Storage")
            Text("Keep synced data on this device for ${s.retentionDays} days", style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { listOf(30, 90, 180, 365).forEach { d -> FilterChip(s.retentionDays == d, { vm.update { it.copy(retentionDays = d) } }, { Text("$d d") }) } }
            Text("Items waiting to upload are never removed by this setting.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            SectionTitle("Time zone")
            Text("Inspection windows are evaluated in ${s.zoneId}.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun SwitchRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) =
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(text, Modifier.weight(1f)); Switch(checked, onChange) }
