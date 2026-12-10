package com.vasworks.slakpi.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vasworks.slakpi.core.Geo
import com.vasworks.slakpi.core.InspectionStatus
import com.vasworks.slakpi.data.local.SiteEntity
import com.vasworks.slakpi.data.prefs.SettingsStore
import com.vasworks.slakpi.data.repo.CatalogRepository
import com.vasworks.slakpi.data.repo.DashboardRepository
import com.vasworks.slakpi.data.repo.InspectionItem
import com.vasworks.slakpi.media.LocationProvider
import com.vasworks.slakpi.ui.Fmt
import com.vasworks.slakpi.ui.components.*
import com.vasworks.slakpi.ui.theme.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TodayViewModel @Inject constructor(
    dashboard: DashboardRepository, private val catalog: CatalogRepository, private val loc: LocationProvider, private val settings: SettingsStore
) : ViewModel() {
    val inspections: StateFlow<List<InspectionItem>> = dashboard.inspections().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    var nearby by mutableStateOf<List<Geo.Located<SiteEntity>>?>(null); private set
    var locating by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null)

    fun findNearby() {
        viewModelScope.launch {
            locating = true; message = null
            val fix = loc.currentFix()
            if (fix == null) { message = "Couldn't get your location. Check that GPS is on and permission is granted."; nearby = null }
            else {
                val radius = settings.settings.first().radiusM.toDouble()
                nearby = catalog.sitesNear(fix.lat, fix.lon, radius)
                if (nearby.isNullOrEmpty()) message = "No sites within ${radius.toInt()} m. Move closer or search by code."
            }
            locating = false
        }
    }

    /** Resolves a scanned / typed code to a location; returns its code or sets an error message. */
    fun resolve(raw: String, onFound: (String) -> Unit) {
        val code = raw.trim()
        if (code.isEmpty()) return
        viewModelScope.launch {
            val l = catalog.getLocation(code) ?: catalog.getLocation(code.uppercase())
            if (l == null) message = "No location with code “$code”. Sync, or check the code." else { message = null; onFound(l.locationCode) }
        }
    }
}

@Composable
fun TodayScreen(onSite: (Long) -> Unit, onLocation: (String) -> Unit, vm: TodayViewModel = hiltViewModel()) {
    val items by vm.inspections.collectAsStateWithLifecycle()
    var code by remember { mutableStateOf("") }
    val scan = rememberCodeScanner(onCode = { vm.resolve(it, onLocation) }, onError = { vm.message = it })
    val askLocation = rememberLocationPermission { if (it) vm.findNearby() else vm.message = "Location permission is needed to find nearby sites." }

    ScreenScaffold("Today") { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Card { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Find where you are", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = askLocation, enabled = !vm.locating) {
                            if (vm.locating) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Icon(Icons.Default.MyLocation, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp)); Text("Sites near me")
                        }
                        OutlinedButton(onClick = scan) { Icon(Icons.Default.QrCodeScanner, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text("Scan code") }
                    }
                    OutlinedTextField(code, { code = it }, label = { Text("Location code") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                        trailingIcon = { IconButton({ vm.resolve(code, onLocation) }) { Icon(Icons.Default.Search, "Go") } },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { vm.resolve(code, onLocation) }))
                    ErrorText(vm.message)
                } }
            }
            vm.nearby?.takeIf { it.isNotEmpty() }?.let { near ->
                item { SectionTitle("Near you") }
                items(near, key = { it.item.id }) { n ->
                    ListItem(headlineContent = { Text(n.item.siteName) }, supportingContent = { Text(n.item.addressLine.ifBlank { "—" }) },
                        trailingContent = { Text(Fmt.distance(n.distanceM)) }, leadingContent = { Icon(Icons.Default.Place, null) },
                        modifier = Modifier.clickable { onSite(n.item.id) })
                }
            }
            item { SectionTitle("Inspections") }
            if (items.isEmpty()) item { EmptyState(Icons.Default.Checklist, "Nothing scheduled", "Scheduled inspections for your sites appear here.") }
            items(items, key = { "${it.due.spec.id}-${it.due.windowDate}" }) { i -> InspectionRow(i, onClick = { onLocation(i.due.spec.locationCode) }) }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun InspectionRow(i: InspectionItem, onClick: () -> Unit) {
    val (label, color) = when (i.due.status) {
        InspectionStatus.MISSED -> "Missed" to Red
        InspectionStatus.CLOSING_SOON -> "Closing soon" to Amber
        InspectionStatus.OPEN -> "Due" to MaterialTheme.colorScheme.primary
        InspectionStatus.UPCOMING -> "Upcoming" to Grey
        InspectionStatus.DONE -> "Done" to Green
    }
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(i.locationName, style = MaterialTheme.typography.titleSmall)
                Text("${i.siteName} · until ${Fmt.time(i.due.closesAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            TagChip(label, color)
        }
    }
}
