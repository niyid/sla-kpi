package com.vasworks.slakpi.ui

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Fmt {
    private val dt = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.getDefault())
    private val d = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())
    private val t = DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault())

    fun dateTime(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String = dt.format(Instant.ofEpochMilli(ms).atZone(zone))
    fun date(ms: Long, zone: ZoneId = ZoneId.systemDefault()): String = d.format(Instant.ofEpochMilli(ms).atZone(zone))
    fun time(i: Instant, zone: ZoneId = ZoneId.systemDefault()): String = t.format(i.atZone(zone))
    fun pct(v: Double?): String = v?.let { String.format(Locale.getDefault(), "%.1f%%", it) } ?: "—"
    fun num(v: Double): String = if (v == Math.rint(v) && Math.abs(v) < 1e9) v.toLong().toString() else String.format(Locale.getDefault(), "%.2f", v)
    fun distance(m: Double): String = if (m < 1000) "${m.toInt()} m" else String.format(Locale.getDefault(), "%.1f km", m / 1000)
}
