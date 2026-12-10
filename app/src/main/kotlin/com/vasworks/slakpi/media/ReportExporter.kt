package com.vasworks.slakpi.media

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import com.vasworks.slakpi.core.*
import com.vasworks.slakpi.data.local.AppDatabase
import com.vasworks.slakpi.data.toPoint
import com.vasworks.slakpi.domain.buildSpecInfos
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReportExporter @Inject constructor(@ApplicationContext private val ctx: Context, private val db: AppDatabase) {
    private val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")

    private data class Row(val cells: List<Any?>, val status: KpiStatus)

    private data class Data(val rows: List<Row>, val siteLines: List<String>, val title: String)

    private fun dir() = File(ctx.cacheDir, "reports").apply { mkdirs() }

    private suspend fun load(from: LocalDate, to: LocalDate, siteId: Long?, zone: ZoneId): Data {
        val cat = db.catalog()
        val sites = cat.observeSites().first().filter { siteId == null || it.id == siteId }.associateBy { it.id }
        val locs = cat.observeAllLocations().first().filter { it.siteId in sites }.associateBy { it.locationCode }
        val specs = cat.observeSpecs().first().filter { it.locationCode in locs }
        val kpis = cat.observeKpis().first().filter { k -> specs.any { it.id == k.specId } }.associateBy { it.id }
        val specOf = specs.associateBy { it.id }
        val ms = db.field().measurementsBetween(
            from.atStartOfDay(zone).toInstant().toEpochMilli(), to.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        ).filter { it.locationCode in locs && it.kpiId in kpis }

        val rows = ms.map { m ->
            val k = kpis.getValue(m.kpiId); val loc = locs.getValue(m.locationCode)
            val st = runCatching { KpiStatus.valueOf(m.status) }.getOrDefault(KpiStatus.FAIL)
            Row(listOf(fmt.format(Instant.ofEpochMilli(m.measuredAt).atZone(zone)), sites[loc.siteId]?.siteName, loc.locationName, k.description,
                m.value, k.unit, m.targetOnDay, st.name, m.measurerName, m.notes,
                when (m.onSite) { true -> "yes"; false -> "NO"; null -> "n/a" }, if (m.outsideWindow) "yes" else "", if (m.voided) "VOID: ${m.voidReason ?: ""}" else ""), st)
        }
        val infos = buildSpecInfos(specs, kpis.values.toList(), locs.values.toList(), cat.observeSlas().first())
        val pts = ms.map { it.toPoint() }
        val result = DashboardCalculator.compute(infos, pts, from..to, zone)
        val lines = result.sites.map { h ->
            "${sites[h.siteId]?.siteName}: ${h.summary.compliancePct?.let { "%.1f%%".format(it) } ?: "no data"} compliance " +
                "(${h.summary.met}/${h.summary.total}), coverage ${h.summary.coveragePct?.let { "%.0f%%".format(it) } ?: "n/a"}, target ${"%.0f".format(h.targetPct)}% – ${h.rag}"
        }
        return Data(rows, lines, "SLA KPI report $from – $to")
    }

    private val header = listOf("Date", "Site", "Location", "KPI", "Value", "Unit", "Target", "Status", "Measured by", "Notes", "On site", "Outside window", "Voided")

    suspend fun csv(from: LocalDate, to: LocalDate, siteId: Long?, zone: ZoneId): File = withContext(Dispatchers.IO) {
        val d = load(from, to, siteId, zone)
        File(dir(), "sla-kpi_${from}_$to.csv").also { it.writeText("\uFEFF" + Csv.document(header, d.rows.map { r -> r.cells }), Charsets.UTF_8) }   // BOM: Excel opens UTF-8 correctly
    }

    suspend fun pdf(from: LocalDate, to: LocalDate, siteId: Long?, zone: ZoneId): File = withContext(Dispatchers.IO) {
        val d = load(from, to, siteId, zone)
        val doc = PdfDocument()
        val w = 842; val h = 595; val margin = 36f
        val title = Paint().apply { textSize = 16f; typeface = Typeface.DEFAULT_BOLD }
        val body = Paint().apply { textSize = 9f }
        val bold = Paint(body).apply { typeface = Typeface.DEFAULT_BOLD }
        val cols = listOf(0, 85, 175, 255, 350, 385, 420, 460, 530, 620, 700, 735)       // x offsets for the 11 printed columns
        val printed = listOf(0, 1, 2, 3, 4, 5, 7, 8, 10, 11, 12)                          // skip Target & Notes to fit the page

        var page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, 1).create()); var c = page.canvas; var y = margin + 14; var n = 1
        fun newPage() { doc.finishPage(page); n++; page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, n).create()); c = page.canvas; y = margin + 10 }
        c.drawText(d.title, margin, y, title); y += 22
        d.siteLines.forEach { c.drawText(it, margin, y, body); y += 13 }
        y += 8
        fun headerRow() { printed.forEachIndexed { i, ci -> c.drawText(header[ci], margin + cols[i], y, bold) }; y += 13 }
        headerRow()
        for (r in d.rows) {
            if (y > h - margin) { newPage(); headerRow() }
            val p = if (r.status == KpiStatus.FAIL) bold else body
            printed.forEachIndexed { i, ci -> c.drawText((r.cells[ci]?.toString() ?: "").take(if (ci == 3) 18 else 14), margin + cols[i], y, p) }
            y += 12
        }
        if (d.rows.isEmpty()) c.drawText("No measurements in this period.", margin, y, body)
        doc.finishPage(page)
        File(dir(), "sla-kpi_${from}_$to.pdf").also { f -> f.outputStream().use { doc.writeTo(it) }; doc.close() }
    }
}
