package com.vasworks.slakpi.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Description
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.vasworks.slakpi.core.Permission
import com.vasworks.slakpi.data.local.SlaEntity
import com.vasworks.slakpi.data.local.SlaHistoryEntity
import com.vasworks.slakpi.data.prefs.SessionStore
import com.vasworks.slakpi.data.repo.CatalogRepository
import com.vasworks.slakpi.ui.Fmt
import com.vasworks.slakpi.ui.components.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Implements what the legacy `saveSla` / `saveSlaRevision` / `listSlaHistory` service stubs never did. */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SlaViewModel @Inject constructor(handle: SavedStateHandle, private val catalog: CatalogRepository, sessions: SessionStore) : ViewModel() {
    private val siteId: Long = checkNotNull(handle["id"])
    val canEdit = sessions.current()?.role?.can(Permission.MANAGE_SLA) == true
    val slas: StateFlow<List<SlaEntity>> = catalog.slasForSite(siteId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val selected = MutableStateFlow<Long?>(null)
    val history: StateFlow<List<SlaHistoryEntity>> = selected.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else catalog.slaHistory(id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val categories = catalog.categories().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    var message by mutableStateOf<String?>(null)

    fun addRevision(slaId: Long, comment: String, category: String?) {
        viewModelScope.launch { message = catalog.addSlaRevision(slaId, comment.trim(), category).fold({ "Revision added." }, { it.message }) }
    }
}

@Composable
fun SlaScreen(onBack: () -> Unit, vm: SlaViewModel = hiltViewModel()) {
    val slas by vm.slas.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val categories by vm.categories.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    var adding by remember { mutableStateOf(false) }
    var comment by remember { mutableStateOf("") }
    var cat by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(slas) { if (selected == null) vm.selected.value = slas.firstOrNull()?.id }
    LaunchedEffect(vm.message) { vm.message?.let { snack.showSnackbar(it); vm.message = null } }

    if (adding) AlertDialog(
        onDismissRequest = { adding = false }, title = { Text("Add revision entry") },
        text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(comment, { comment = it }, label = { Text("What changed?") }, minLines = 3)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { categories.take(3).forEach { c -> FilterChip(cat == c.categoryName, { cat = c.categoryName }, { Text(c.categoryName) }) } }
        } },
        confirmButton = { TextButton({ selected?.let { vm.addRevision(it, comment, cat) }; adding = false; comment = "" }, enabled = comment.isNotBlank()) { Text("Add") } },
        dismissButton = { TextButton({ adding = false }) { Text("Cancel") } }
    )

    ScreenScaffold("Service level agreements", onBack, snack,
        fab = { if (vm.canEdit && selected != null) FloatingActionButton({ adding = true }) { Icon(Icons.Default.Add, "Add revision") } }) { pad ->
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (slas.isEmpty()) item { EmptyState(Icons.Default.Description, "No SLA on file for this site") }
            items(slas, key = { it.id }) { s ->
                Card(onClick = { vm.selected.value = s.id }, modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = if (s.id == selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                    Column(Modifier.padding(14.dp)) {
                        Text(s.documentName, style = MaterialTheme.typography.titleSmall)
                        Text("Compliance target ${"%.1f".format(s.compliancePctTarget)}%", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (selected != null) item { SectionTitle("Revision history") }
            if (selected != null && history.isEmpty()) item { Text("No revisions recorded.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(history, key = { it.id }) { h ->
                ListItem(headlineContent = { Text(h.comment) }, supportingContent = { Text("${Fmt.date(h.entryDate)} · ${h.categoryName ?: "General"}${h.authorName?.let { " · $it" } ?: ""}") })
            }
        }
    }
}
