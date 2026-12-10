package com.vasworks.slakpi.ui.nav

import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.vasworks.slakpi.ui.AppViewModel
import com.vasworks.slakpi.ui.screens.*

object Routes {
    const val LOGIN = "login"; const val DASH = "dashboard"; const val TODAY = "today"; const val SITES = "sites"
    const val INCIDENTS = "incidents"; const val MORE = "more"; const val REPORTS = "reports"; const val SYNC = "sync"
    const val SETTINGS = "settings"; const val ADMIN = "admin"
    const val SITE = "site/{id}"; const val LOCATION = "location/{code}"
    const val MEASURE = "measure/{code}?kpi={kpi}"; const val MEASUREMENT = "measurement/{id}"
    const val INCIDENT_NEW = "incident/new/{code}"; const val INCIDENT = "incident/{id}"; const val SLA = "sla/{id}"
    fun site(id: Long) = "site/$id"
    fun location(code: String) = "location/${Uri.encode(code)}"
    fun measure(code: String, kpi: Long? = null) = "measure/${Uri.encode(code)}" + (kpi?.let { "?kpi=$it" } ?: "")
    fun measurement(id: String) = "measurement/$id"
    fun incidentNew(code: String) = "incident/new/${Uri.encode(code)}"
    fun incident(id: String) = "incident/$id"
    fun sla(siteId: Long) = "sla/$siteId"
}

private data class Tab(val route: String, val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)
private val tabs = listOf(
    Tab(Routes.DASH, "Dashboard", Icons.Default.Dashboard), Tab(Routes.TODAY, "Today", Icons.Default.Checklist),
    Tab(Routes.SITES, "Sites", Icons.Default.Business), Tab(Routes.INCIDENTS, "Incidents", Icons.Default.Warning),
    Tab(Routes.MORE, "More", Icons.Default.Menu)
)

@Composable
fun AppNav(vm: AppViewModel = hiltViewModel()) {
    val session by vm.session.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val failed by vm.failed.collectAsStateWithLifecycle()
    val nav = rememberNavController()

    if (session == null) { LoginScreen(); return }

    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val showBar = route in tabs.map { it.route }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            if (showBar) NavigationBar {
                tabs.forEach { t ->
                    NavigationBarItem(
                        selected = route == t.route,
                        onClick = { nav.navigate(t.route) { popUpTo(nav.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true } },
                        icon = {
                            val badge = if (t.route == Routes.MORE) failed.takeIf { it > 0 } ?: pending.takeIf { it > 0 } else null
                            BadgedBox(badge = { if (badge != null) Badge { Text(badge.toString()) } }) { Icon(t.icon, t.label) }
                        },
                        label = { Text(t.label) }
                    )
                }
            }
        }
    ) { pad ->
        NavHost(nav, startDestination = Routes.DASH, modifier = Modifier.padding(bottom = pad.calculateBottomPadding())) {
            composable(Routes.DASH) { DashboardScreen(onSite = { nav.navigate(Routes.site(it)) }, onIncidents = { nav.navigate(Routes.INCIDENTS) }) }
            composable(Routes.TODAY) { TodayScreen(onSite = { nav.navigate(Routes.site(it)) }, onLocation = { nav.navigate(Routes.location(it)) }) }
            composable(Routes.SITES) { SitesScreen(onSite = { nav.navigate(Routes.site(it)) }) }
            composable(Routes.INCIDENTS) { IncidentListScreen(onOpen = { nav.navigate(Routes.incident(it)) }) }
            composable(Routes.MORE) { MoreScreen(nav = { nav.navigate(it) }) }
            composable(Routes.REPORTS) { ReportsScreen(onBack = nav::popBackStack) }
            composable(Routes.SYNC) { SyncScreen(onBack = nav::popBackStack) }
            composable(Routes.SETTINGS) { SettingsScreen(onBack = nav::popBackStack) }
            composable(Routes.ADMIN) { AdminScreen(onBack = nav::popBackStack) }
            composable(Routes.SITE, listOf(navArgument("id") { type = NavType.LongType })) {
                SiteDetailScreen(onBack = nav::popBackStack, onLocation = { nav.navigate(Routes.location(it)) }, onSla = { nav.navigate(Routes.sla(it)) })
            }
            composable(Routes.LOCATION, listOf(navArgument("code") { type = NavType.StringType })) {
                LocationDetailScreen(
                    onBack = nav::popBackStack, onMeasure = { c, k -> nav.navigate(Routes.measure(c, k)) },
                    onIncident = { nav.navigate(Routes.incidentNew(it)) }, onOpenMeasurement = { nav.navigate(Routes.measurement(it)) },
                    onOpenIncident = { nav.navigate(Routes.incident(it)) }
                )
            }
            composable(Routes.MEASURE, listOf(navArgument("code") { type = NavType.StringType }, navArgument("kpi") { type = NavType.LongType; defaultValue = -1L })) {
                MeasurementEditorScreen(onBack = nav::popBackStack, onSaved = { nav.popBackStack() })
            }
            composable(Routes.MEASUREMENT, listOf(navArgument("id") { type = NavType.StringType })) { MeasurementDetailScreen(onBack = nav::popBackStack) }
            composable(Routes.INCIDENT_NEW, listOf(navArgument("code") { type = NavType.StringType })) { IncidentEditorScreen(onBack = nav::popBackStack) }
            composable(Routes.INCIDENT, listOf(navArgument("id") { type = NavType.StringType })) { IncidentDetailScreen(onBack = nav::popBackStack) }
            composable(Routes.SLA, listOf(navArgument("id") { type = NavType.LongType })) { SlaScreen(onBack = nav::popBackStack) }
        }
    }
}
