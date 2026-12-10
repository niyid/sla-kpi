package com.vasworks.slakpi.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.vasworks.slakpi.core.KpiStatus
import com.vasworks.slakpi.core.Rag

val Green = Color(0xFF2E7D32)
val Amber = Color(0xFFF9A825)
val Red = Color(0xFFC62828)
val Grey = Color(0xFF757575)

fun Rag.color(): Color = when (this) { Rag.GREEN -> Green; Rag.AMBER -> Amber; Rag.RED -> Red; Rag.GREY -> Grey }
fun KpiStatus.color(): Color = when (this) { KpiStatus.PASS -> Green; KpiStatus.WARN -> Amber; KpiStatus.FAIL -> Red }

private val Light = lightColorScheme(primary = Color(0xFF0B5CAD), secondary = Color(0xFF455A64), tertiary = Color(0xFF00796B))
private val Dark = darkColorScheme(primary = Color(0xFF9ECAFF), secondary = Color(0xFFB0BEC5), tertiary = Color(0xFF80CBC4))

@Composable
fun SlaKpiTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
