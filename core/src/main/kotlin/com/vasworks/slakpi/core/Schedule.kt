package com.vasworks.slakpi.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * When a location is expected to be measured (legacy `SiteLocationSpec.periodStart/periodEnd/activeDays`).
 *
 * - start == end  → the whole day
 * - start  > end  → overnight window (e.g. 22:00–06:00); the post-midnight part belongs to the previous day
 * - empty [activeDays] → every day (a spec with no days configured is treated as daily rather than never due)
 */
data class ScheduleWindow(
    val start: LocalTime,
    val end: LocalTime,
    val activeDays: Set<DayOfWeek> = emptySet()
) {
    val allDay: Boolean get() = start == end
    val overnight: Boolean get() = end.isBefore(start)

    private fun active(d: LocalDate) = activeDays.isEmpty() || d.dayOfWeek in activeDays

    /** The date this window instance "belongs to" for [instant], or null if [instant] is outside every window. */
    fun windowDate(instant: Instant, zone: ZoneId): LocalDate? {
        val z = instant.atZone(zone)
        val d = z.toLocalDate()
        val t = z.toLocalTime()
        return when {
            allDay -> d.takeIf(::active)
            !overnight -> d.takeIf { active(it) && !t.isBefore(start) && !t.isAfter(end) }
            t >= start -> d.takeIf(::active)
            t <= end -> d.minusDays(1).takeIf(::active)
            else -> null
        }
    }

    fun contains(instant: Instant, zone: ZoneId): Boolean = windowDate(instant, zone) != null

    /** Dates in [from, to] (inclusive) on which a measurement is expected. */
    fun expectedDates(from: LocalDate, to: LocalDate): List<LocalDate> {
        if (to.isBefore(from)) return emptyList()
        val out = ArrayList<LocalDate>()
        var d = from
        while (!d.isAfter(to)) { if (active(d)) out.add(d); d = d.plusDays(1) }
        return out
    }

    /** The instant at which the window for [date] closes. */
    fun windowEnd(date: LocalDate, zone: ZoneId): Instant {
        val endDate = if (allDay) date.plusDays(1) else if (overnight) date.plusDays(1) else date
        val endTime = if (allDay) LocalTime.MIDNIGHT else end
        return endDate.atTime(endTime).atZone(zone).toInstant()
    }

    /** The next instant (>= [after]) when a window opens; null never happens in practice (daily fallback). */
    fun nextWindowStart(after: Instant, zone: ZoneId): Instant {
        var d = after.atZone(zone).toLocalDate()
        repeat(8) {
            if (active(d)) {
                val s = d.atTime(if (allDay) LocalTime.MIDNIGHT else start).atZone(zone).toInstant()
                if (!s.isBefore(after)) return s
            }
            d = d.plusDays(1)
        }
        return after
    }
}
