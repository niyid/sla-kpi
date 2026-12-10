package com.vasworks.slakpi.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil.compose.AsyncImage
import com.vasworks.slakpi.core.*
import com.vasworks.slakpi.data.local.CatalogDao
import com.vasworks.slakpi.data.local.KpiEntity
import com.vasworks.slakpi.data.local.MeasurementEntity
import com.vasworks.slakpi.data.prefs.SessionStore
import com.vasworks.slakpi.data.prefs.SettingsStore
import com.vasworks.slakpi.data.remote.attachmentUrl
import com.vasworks.slakpi.data.repo.CatalogRepository
import com.vasworks.slakpi.data.repo.FieldRepository
import com.vasworks.slakpi.data.repo.MeasurementDraft
import com.vasworks.slakpi.data.repo.SaveResult
import com.vasworks.slakpi.data.toTargetOrNull
import com.vasworks.slakpi.data.toWindowOrNull
import com.vasworks.slakpi.media.Evidence
import com.vasworks.slakpi.media.LocationProvider
import com.vasworks.slakpi.ui.Fmt
import com.vasworks.slakpi.ui.components.*
import com.vasworks.slakpi.ui.theme.Amber
import com.vasworks.slakpi.ui.theme.Red
import com.vasworks.slakpi.ui.theme.color
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import javax.inject.Inject

// ---------------------------------------------------------------------------------------------------- editor
@HiltViewModel
class MeasurementEditorViewModel @Inject constructor(
    handle: SavedStateHandle, @ApplicationContext private val ctx: Context, private val catalogDao: CatalogDao, catalog: CatalogRepository,
    private val repo: FieldRepository, private val loc: LocationProvider, private val settings: SettingsStore
) : ViewModel() {
    val code: String = checkNotNull(handle["code"])
    val kpis: StateFlow<List<KpiEntity>> = catalog.kpisForLocation(code).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    var kpiId by mutableStateOf<Long?>((handle.get<Long>("kpi") ?: -1L).takeIf { it > 0 })
    var valueText by mutableStateOf("")
    var notes by mutableStateOf("")
    var external by mutableStateOf("")
    var photo by mutableStateOf<File?>(null)
    var fix by mutableStateOf<GeoFix?>(null); private set
    var locating by mutableStateOf(false); private set
    var errors by mutableStateOf<Map<Field, String>>(emptyMap()); private set
    var saving by mutableStateOf(false); private set
    var failure by mutableStateOf<String?>(null); private set
    var result by mutableStateOf<SaveResult.Saved?>(null); private set
    var siteLat by mutableStateOf<Double?>(null); private set
    var siteLon by mutableStateOf<Double?>(null); private set
    var radius by mutableStateOf(200); private set
    var outsideWindow by mutableStateOf(false); private set
    private var window: ScheduleWindow? = null

    init {
        viewModelScope.launch {
            val l = catalogDao.getLocation(code)
            val site = l?.let { catalogDao.getSite(it.siteId) }
            siteLat = site?.lat; siteLon = site?.lon
            radius = site?.geofenceRadiusM ?: settings.settings.first().radiusM
        }
        refreshLocation()
    }

    fun selected(): KpiEntity? = kpis.value.firstOrNull { it.id == kpiId }
    private fun parsed(): Double? = valueText.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

    /** Live feedback while typing. */
    fun preview(): Pair<KpiStatus, String>? {
        val k = selected() ?: return null; val v = parsed() ?: return null; val t = k.toTargetOrNull() ?: return null
        val s = KpiEvaluator.evaluate(v, t)
        val h = KpiEvaluator.headroom(v, t)
        return s to (if (h >= 0) "${Fmt.num(h)} ${k.unit} inside the limit" else "${Fmt.num(-h)} ${k.unit} outside the limit")
    }

    fun verification(): SiteVerification = SiteVerifier.verify(fix, siteLat, siteLon, radius.toDouble())

    fun selectKpi(id: Long) {
        kpiId = id
        viewModelScope.launch {
            window = catalogDao.getKpi(id)?.let { catalogDao.getSpec(it.specId) }?.toWindowOrNull()
            outsideWindow = window?.contains(Instant.now(), settings.settings.first().zone)?.not() ?: false
        }
    }

    fun refreshLocation() {
        if (!loc.hasPermission()) return
        viewModelScope.launch { locating = true; fix = loc.currentFix() ?: fix; locating = false }
    }

    fun save(sig: SignatureState) {
        if (saving) return
        val v = parsed(); val k = selected(); val t = k?.toTargetOrNull()
        val status = if (v != null && t != null) KpiEvaluator.evaluate(v, t) else null
        val sigOk = MeasurementValidator.isSignatureSufficient(sig.strokePointCounts)
        val check = MeasurementValidator.validate(MeasurementInput(kpiId, v, notes, photo != null, sig.strokePointCounts, external, status))
        errors = check.errors
        if (!check.isValid) return
        if (t == null) { failure = "This KPI's target is misconfigured. Contact an administrator."; return }
        saving = true; failure = null
        viewModelScope.launch {
            val sigFile = if (sigOk) sig.toBitmap()?.let { Evidence.savePng(ctx, it) } else null
            when (val r = repo.saveMeasurement(MeasurementDraft(kpiId!!, v!!, notes, external, photo, sigFile, fix))) {
                is SaveResult.Saved -> result = r
                is SaveResult.Denied -> failure = r.reason
            }
            saving = false
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasurementEditorScreen(onBack: () -> Unit, onSaved: () -> Unit, vm: MeasurementEditorViewModel = hiltViewModel()) {
    val kpis by vm.kpis.collectAsStateWithLifecycle()
    val sig = remember { SignatureState() }
    val takePhoto = rememberPhotoCapture { vm.photo = it ?: vm.photo }
    val askLocation = rememberLocationPermission { if (it) vm.refreshLocation() }
    LaunchedEffect(kpis) { if (vm.kpiId != null && kpis.isNotEmpty()) vm.selectKpi(vm.kpiId!!) }

    vm.result?.let { r ->
        AlertDialog(
            onDismissRequest = onSaved, confirmButton = { TextButton(onSaved) { Text("Done") } },
            title = { Text(if (r.status == KpiStatus.FAIL) "Saved – target missed" else "Measurement saved") },
            text = { Text("Result: ${r.status.name}. It's stored on this device and will upload automatically when you're online." +
                (if (r.outsideWindow) "\n\nNote: recorded outside the scheduled inspection window." else "")) }
        )
    }

    ScreenScaffold("Record measurement", onBack) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // --- KPI
            var open by remember { mutableStateOf(false) }
            ExposedDropdownMenuBox(open, { open = it }) {
                OutlinedTextField(vm.selected()?.description ?: "", {}, readOnly = true, label = { Text("KPI") }, isError = vm.errors.containsKey(Field.KPI),
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(open) }, modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth())
                ExposedDropdownMenu(open, { open = false }) {
                    kpis.forEach { k -> DropdownMenuItem({ Text(k.description) }, { vm.selectKpi(k.id); open = false }) }
                }
            }
            ErrorText(vm.errors[Field.KPI])
            vm.selected()?.let { k -> k.toTargetOrNull()?.let { Text("Target ${KpiEvaluator.describe(it, k.unit)}", color = MaterialTheme.colorScheme.onSurfaceVariant) } }

            // --- value + live status
            OutlinedTextField(vm.valueText, { vm.valueText = it }, label = { Text("Measured value${vm.selected()?.unit?.takeIf { it.isNotBlank() }?.let { " ($it)" } ?: ""}") },
                singleLine = true, isError = vm.errors.containsKey(Field.VALUE), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
            ErrorText(vm.errors[Field.VALUE])
            vm.preview()?.let { (s, detail) -> Row(verticalAlignment = Alignment.CenterVertically) { StatusChip(s); Spacer(Modifier.width(8.dp)); Text(detail, style = MaterialTheme.typography.bodySmall) } }

            OutlinedTextField(vm.notes, { vm.notes = it }, label = { Text("Notes") }, minLines = 3, isError = vm.errors.containsKey(Field.NOTES), modifier = Modifier.fillMaxWidth())
            ErrorText(vm.errors[Field.NOTES])

            // --- presence
            when (val v = vm.verification()) {
                is SiteVerification.Within -> Banner("On site (${Fmt.distance(v.distanceM)} from the site point).", com.vasworks.slakpi.ui.theme.Green)
                is SiteVerification.Outside -> Banner("You appear to be ${Fmt.distance(v.distanceM)} from the site. The measurement will be flagged as recorded off-site.", Red)
                is SiteVerification.LowAccuracy -> Banner("GPS accuracy is only ±${v.accuracyM.toInt()} m, so your presence can't be confirmed.", Amber)
                SiteVerification.NoFix -> Banner("Location not available – the measurement will have no on-site proof.", Amber)
                SiteVerification.NoSiteCoordinates -> {}
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { askLocation() }, enabled = !vm.locating) {
                    if (vm.locating) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp) else Icon(Icons.Default.MyLocation, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp)); Text(if (vm.fix == null) "Get location" else "Refresh location")
                }
            }
            if (vm.outsideWindow) Banner("Outside the scheduled inspection window. It will be recorded but flagged.", Amber)

            // --- evidence
            SectionTitle("Evidence")
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = takePhoto) { Icon(Icons.Default.PhotoCamera, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(if (vm.photo == null) "Take photo" else "Retake") }
                vm.photo?.let { AsyncImage(it, "Captured photo", Modifier.size(72.dp), contentScale = ContentScale.Crop) }
            }
            ErrorText(vm.errors[Field.PHOTO])

            OutlinedTextField(vm.external, { vm.external = it }, label = { Text("External supervisor (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            Text("Field inspector signature", style = MaterialTheme.typography.titleSmall)
            SignaturePad(sig)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton({ sig.clear() }) { Text("Clear signature") }
            }
            ErrorText(vm.errors[Field.SIGNATURE]); ErrorText(vm.failure)

            Button(onClick = { vm.save(sig) }, enabled = !vm.saving, modifier = Modifier.fillMaxWidth()) {
                if (vm.saving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("Save measurement")
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------------- detail
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class MeasurementDetailViewModel @Inject constructor(
    handle: SavedStateHandle, private val repo: FieldRepository, catalogDao: CatalogDao, sessions: SessionStore, settings: SettingsStore
) : ViewModel() {
    val id: String = checkNotNull(handle["id"])
    val role = sessions.current()?.role
    val measurement = repo.measurement(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val kpi = measurement.mapLatest { m -> m?.let { catalogDao.getKpi(it.kpiId) } }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val comments = repo.comments(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val pending = repo.pendingIds().map { id in it }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)
    val zone = settings.settings.map { it.zone }.stateIn(viewModelScope, SharingStarted.Eagerly, java.time.ZoneId.systemDefault())
    fun comment(text: String) = viewModelScope.launch { repo.addComment(id, text) }
    fun void(reason: String) = viewModelScope.launch { repo.voidMeasurement(id, reason) }
}

@Composable
fun MeasurementDetailScreen(onBack: () -> Unit, vm: MeasurementDetailViewModel = hiltViewModel()) {
    val m by vm.measurement.collectAsStateWithLifecycle()
    val k by vm.kpi.collectAsStateWithLifecycle()
    val comments by vm.comments.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val zone by vm.zone.collectAsStateWithLifecycle()
    var voiding by remember { mutableStateOf(false) }
    var reason by remember { mutableStateOf("") }
    var text by remember { mutableStateOf("") }

    if (voiding) AlertDialog(
        onDismissRequest = { voiding = false }, title = { Text("Void this measurement?") },
        text = { Column { Text("Measurements are never deleted. A voided one is excluded from compliance figures and keeps its audit trail."); OutlinedTextField(reason, { reason = it }, label = { Text("Reason (required)") }) } },
        confirmButton = { TextButton({ vm.void(reason); voiding = false }, enabled = reason.trim().length >= 3) { Text("Void") } },
        dismissButton = { TextButton({ voiding = false }) { Text("Cancel") } }
    )

    ScreenScaffold("Measurement", onBack) { pad ->
        val meas = m ?: return@ScreenScaffold
        LazyColumn(Modifier.padding(pad).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                if (meas.voided) Banner("VOIDED: ${meas.voidReason ?: ""}", Red)
                if (pending) Banner("Waiting to upload. It will sync automatically.", Amber)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(k?.description ?: "KPI ${meas.kpiId}", style = MaterialTheme.typography.titleLarge)
                        Text("${Fmt.num(meas.value)} ${k?.unit.orEmpty()}", style = MaterialTheme.typography.headlineSmall)
                    }
                    StatusChip(runCatching { KpiStatus.valueOf(meas.status) }.getOrDefault(KpiStatus.FAIL))
                }
                k?.toTargetOrNull()?.let { InfoRow("Target", KpiEvaluator.describe(it, k?.unit.orEmpty())) }
                InfoRow("Location", meas.locationCode)
                InfoRow("Recorded", Fmt.dateTime(meas.measuredAt, zone))
                InfoRow("By", meas.measurerName ?: "—")
                if (!meas.externalMeasurerName.isNullOrBlank()) InfoRow("External supervisor", meas.externalMeasurerName)
                InfoRow("On site", when (meas.onSite) { true -> "Yes"; false -> "No"; null -> "Not verified" })
                if (meas.outsideWindow) InfoRow("Schedule", "Outside inspection window")
                SectionTitle("Notes"); Text(meas.notes)
                EvidenceImage("Photo", meas.photoPath, meas.photoId)
                EvidenceImage("Signature", meas.signaturePath, meas.signatureId)
                SectionTitle("Supervisor comments")
                if (comments.isEmpty()) Text("No comments.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(comments, key = { it.id }) { c ->
                Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp)) {
                    Text(c.text); Text("${c.authorName ?: "Supervisor"} · ${Fmt.dateTime(c.notedAt, zone)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } }
            }
            if (vm.role?.can(Permission.COMMENT) == true) item {
                OutlinedTextField(text, { text = it }, label = { Text("Add comment") }, modifier = Modifier.fillMaxWidth(),
                    trailingIcon = { IconButton({ vm.comment(text); text = "" }, enabled = text.isNotBlank()) { Icon(Icons.AutoMirrored.Filled.Send, "Send") } })
            }
            if (vm.role?.can(Permission.VOID_MEASUREMENT) == true && !meas.voided) item {
                TextButton({ voiding = true }) { Text("Void measurement", color = Red) }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun EvidenceImage(label: String, localPath: String?, remoteId: Long?) {
    val model: Any? = localPath?.let(::File)?.takeIf { it.exists() } ?: remoteId?.let(::attachmentUrl)
    if (model == null) return
    SectionTitle(label)
    AsyncImage(model, label, Modifier.fillMaxWidth().heightIn(max = 280.dp), contentScale = ContentScale.Fit)
}
