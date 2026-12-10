package com.vasworks.slakpi.ui.components

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import com.vasworks.slakpi.core.KpiStatus
import com.vasworks.slakpi.core.Rag
import com.vasworks.slakpi.ui.Fmt
import com.vasworks.slakpi.ui.theme.color

@Composable
fun StatusChip(status: KpiStatus, modifier: Modifier = Modifier) {
    val c = status.color()
    Surface(modifier, shape = RoundedCornerShape(50), color = c.copy(alpha = 0.15f)) {
        Text(status.name, Modifier.padding(horizontal = 10.dp, vertical = 3.dp), color = c, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun TagChip(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(50), color = color.copy(alpha = 0.15f)) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 3.dp), color = color, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
fun RagDot(rag: Rag, size: Int = 14) {
    Box(Modifier.size(size.dp).background(rag.color(), CircleShape).semantics { contentDescription = "Status ${rag.name.lowercase()}" })
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier.padding(top = 16.dp, bottom = 6.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)

@Composable
fun InfoRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.End, modifier = Modifier.weight(1f, fill = false))
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, body: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, Modifier.size(48.dp), tint = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
        if (body != null) Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

@Composable
fun Banner(text: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.14f)) {
        Text(text, Modifier.padding(12.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ErrorText(text: String?) { if (text != null) Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }

/** Semicircle gauge: 0–100 %. A null value draws an empty track ("no data"). */
@Composable
fun Gauge(pct: Double?, rag: Rag, modifier: Modifier = Modifier, label: String = Fmt.pct(pct)) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val fg = rag.color()
    val textColor = MaterialTheme.colorScheme.onSurface
    Box(modifier.height(110.dp).semantics { contentDescription = "Compliance $label" }, contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 16.dp.toPx()
            val d = minOf(size.width, (size.height * 2)) - stroke
            val tl = Offset((size.width - d) / 2, stroke / 2)
            drawArc(track, 180f, 180f, false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
            if (pct != null) drawArc(fg, 180f, (pct.coerceIn(0.0, 100.0) * 1.8).toFloat(), false, tl, Size(d, d), style = Stroke(stroke, cap = StrokeCap.Round))
        }
        Text(label, style = MaterialTheme.typography.headlineMedium, color = textColor)
    }
}

/**
 * Compliance trend 0–100 %. [values] may contain nulls (gaps). [targetPct] draws the SLA target line.
 */
@Composable
fun LineChart(values: List<Float?>, labels: List<String>, modifier: Modifier = Modifier, targetPct: Float? = null, line: Color = MaterialTheme.colorScheme.primary) {
    val grid = MaterialTheme.colorScheme.outlineVariant
    val txt = MaterialTheme.colorScheme.onSurfaceVariant
    val targetColor = Color(0xFF2E7D32)
    val density = LocalDensity.current
    Canvas(modifier.fillMaxWidth().height(150.dp).semantics { contentDescription = "Compliance trend chart" }) {
        val left = 34.dp.toPx(); val bottom = 18.dp.toPx(); val top = 6.dp.toPx()
        val w = size.width - left - 6.dp.toPx(); val h = size.height - bottom - top
        val paint = Paint().apply { color = txt.toArgb(); textSize = with(density) { 10.sp.toPx() }; isAntiAlias = true }
        fun y(v: Float) = top + h * (1 - v.coerceIn(0f, 100f) / 100f)
        drawIntoCanvas { c ->
            listOf(0f, 50f, 100f).forEach { g ->
                drawLine(grid, Offset(left, y(g)), Offset(left + w, y(g)))
                c.nativeCanvas.drawText("${g.toInt()}%", 0f, y(g) + 4.dp.toPx(), paint)
            }
            if (values.isNotEmpty()) {
                listOf(0, values.lastIndex / 2, values.lastIndex).distinct().forEach { i ->
                    val x = left + if (values.size == 1) w / 2 else w * i / values.lastIndex
                    labels.getOrNull(i)?.let { c.nativeCanvas.drawText(it, (x - 14.dp.toPx()).coerceAtLeast(left - 10.dp.toPx()), size.height - 2.dp.toPx(), paint) }
                }
            }
        }
        targetPct?.let { drawLine(targetColor.copy(alpha = 0.6f), Offset(left, y(it)), Offset(left + w, y(it)), strokeWidth = 1.5.dp.toPx(), pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 10f))) }
        val path = Path(); var pen = false
        values.forEachIndexed { i, v ->
            val x = left + if (values.size == 1) w / 2 else w * i / values.lastIndex
            if (v == null) { pen = false } else {
                if (!pen) { path.moveTo(x, y(v)); pen = true } else path.lineTo(x, y(v))
                drawCircle(line, 3.dp.toPx(), Offset(x, y(v)))
            }
        }
        drawPath(path, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}
