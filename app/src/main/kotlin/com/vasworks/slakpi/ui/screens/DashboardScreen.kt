package com.vasworks.slakpi.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vasworks.slakpi.core.Rag
import com.vasworks.slakpi.data.repo.DashboardRepository
import com.vasworks.slakpi.data.repo.DashboardUi
import com.vasworks.slakpi.ui.Fmt
import com.vasworks.slakpi.ui.components.*
import com.vasworks.slakpi.ui.theme.Amber
import com.vasworks.slakpi.ui.theme.Red
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(repo: DashboardRepository) : ViewModel() {
    val days = MutableStateFlow(7)
    val ui: StateFlow<DashboardUi?> = days.flatMapLatest { repo.dashboard(it) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}

@Composable
fun DashboardScreen(onSite: (Long) -> Unit, onIncidents: () -> Unit, vm: DashboardViewModel = hiltViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val days by vm.days.collectAsStateWithLifecycle()
    ScreenScaffold("Dashboard") { pad ->
        val d = ui
        if (d == null) { Box(Modifier.fillMaxSize().padding(pad), Alignment.Center) { CircularProgressIndicator() }; return@ScreenScaffold }
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                    listOf(7 to "7 days", 30 to "30 days", 90 to "90 days").forEach { (n, label) ->
                        FilterChip(days == n, { vm.days.value = n }, { Text(label) })
                    }
                }
            }
            if (d.result.overall.total == 0 && d.result.sites.isEmpty()) {
                item { EmptyState(Icons.Default.Insights, "No data yet", "Measurements will appear here after your first inspection or sync.") }
                return@LazyColumn
            }
            item {
                Card { Column(Modifier.padding(16.dp)) {
                    Text("Overall compliance", style = MaterialTheme.typography.titleMedium)
                    Gauge(d.result.overall.effectivePct, d.result.overallRag, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    val o = d.result.overall
                    InfoRow("Measurements", "${o.total}  (${o.pass} pass · ${o.warn} at risk · ${o.fail} fail)")
                    InfoRow("Target met", Fmt.pct(o.compliancePct))
                    InfoRow("Inspections completed", if (o.expectedDays == 0) "—" else "${o.coveredDays}/${o.expectedDays} (${Fmt.pct(o.coveragePct)})")
                    Text("Score = target met × inspections completed. A missed inspection counts against the service level.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } }
            }
            if (d.openIncidents > 0) item {
                Card(Modifier.fillMaxWidth().clickable(onClick = onIncidents)) { Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("${d.openIncidents} open incident${if (d.openIncidents == 1) "" else "s"}", style = MaterialTheme.typography.titleMedium)
                        if (d.breachedIncidents > 0) Text("${d.breachedIncidents} past SLA target", color = Red)
                    }
                    TagChip(if (d.breachedIncidents > 0) "ATTENTION" else "OK", if (d.breachedIncidents > 0) Red else Amber)
                } }
            }
            if (d.result.trend.size >= 2) item {
                Card { Column(Modifier.padding(16.dp)) {
                    Text("Trend", style = MaterialTheme.typography.titleMedium)
                    LineChart(d.result.trend.map { it.compliancePct?.toFloat() }, d.result.trend.map { "${it.start.dayOfMonth}/${it.start.monthValue}" }, Modifier.padding(top = 8.dp), targetPct = 95f)
                } }
            }
            item { SectionTitle("Sites (worst first)") }
            items(d.result.sites, key = { it.siteId }) { s ->
                Card(Modifier.fillMaxWidth().clickable { onSite(s.siteId) }) { Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    RagDot(s.rag, 16); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.siteNames[s.siteId] ?: "Site ${s.siteId}", style = MaterialTheme.typography.titleSmall)
                        Text("Target ${"%.0f".format(s.targetPct)}% · coverage ${s.summary.coveragePct?.let { "%.0f%%".format(it) } ?: "—"} · ${s.summary.fail} fail", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(Fmt.pct(s.summary.effectivePct), style = MaterialTheme.typography.titleMedium)
                } }
            }
            if (d.result.worstKpis.isNotEmpty()) {
                item { SectionTitle("KPIs needing attention") }
                items(d.result.worstKpis, key = { it.kpiId }) { k ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(d.kpiNames[k.kpiId] ?: "KPI ${k.kpiId}", Modifier.weight(1f))
                        Text("${k.failed}/${k.total} failed · ${Fmt.pct(k.compliancePct)}", color = Red)
                    }
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
