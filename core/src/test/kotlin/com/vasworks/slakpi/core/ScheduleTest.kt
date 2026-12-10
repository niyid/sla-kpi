package com.vasworks.slakpi.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ScheduleTest {
    private val lagos = ZoneId.of("Africa/Lagos")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int = 0): Instant =
        LocalDateTime.of(y, m, d, h, min).atZone(lagos).toInstant()

    // 2026-12-07 is a Monday
    private val weekdays = setOf(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)
    private val office = ScheduleWindow(LocalTime.of(8, 0), LocalTime.of(17, 0), weekdays)

    @Test fun daytime_window() {
        assertTrue(office.contains(at(2026, 12, 7, 8), lagos))
        assertTrue(office.contains(at(2026, 12, 7, 17), lagos))
        assertFalse(office.contains(at(2026, 12, 7, 7, 59), lagos))
        assertFalse(office.contains(at(2026, 12, 7, 17, 1), lagos))
    }

    @Test fun inactive_day_is_outside() {
        assertFalse(office.contains(at(2026, 12, 12, 10), lagos)) // Saturday
    }

    @Test fun overnight_window_belongs_to_the_day_it_started() {
        val night = ScheduleWindow(LocalTime.of(22, 0), LocalTime.of(6, 0), setOf(DayOfWeek.MONDAY))
        assertEquals(LocalDate.of(2026, 12, 7), night.windowDate(at(2026, 12, 7, 23), lagos))
        assertEquals(LocalDate.of(2026, 12, 7), night.windowDate(at(2026, 12, 8, 2), lagos)) // Tue 02:00 → Monday's shift
        assertNull(night.windowDate(at(2026, 12, 7, 2), lagos))                                // Mon 02:00 would be Sunday's shift
        assertNull(night.windowDate(at(2026, 12, 7, 12), lagos))
    }

    @Test fun start_equals_end_means_all_day() {
        val w = ScheduleWindow(LocalTime.MIDNIGHT, LocalTime.MIDNIGHT, setOf(DayOfWeek.MONDAY))
        assertTrue(w.contains(at(2026, 12, 7, 3), lagos))
        assertFalse(w.contains(at(2026, 12, 8, 3), lagos))
    }

    @Test fun empty_days_means_every_day() {
        val w = ScheduleWindow(LocalTime.of(8, 0), LocalTime.of(9, 0))
        assertTrue(w.contains(at(2026, 12, 12, 8, 30), lagos))
        assertEquals(7, w.expectedDates(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 13)).size)
    }

    @Test fun expected_dates_skip_inactive_days() {
        val d = office.expectedDates(LocalDate.of(2026, 12, 7), LocalDate.of(2026, 12, 13))
        assertEquals(5, d.size)
        assertTrue(office.expectedDates(LocalDate.of(2026, 12, 13), LocalDate.of(2026, 12, 7)).isEmpty())
    }

    @Test fun window_end_for_overnight_is_next_morning() {
        val night = ScheduleWindow(LocalTime.of(22, 0), LocalTime.of(6, 0))
        assertEquals(at(2026, 12, 8, 6), night.windowEnd(LocalDate.of(2026, 12, 7), lagos))
        assertEquals(at(2026, 12, 7, 17), office.windowEnd(LocalDate.of(2026, 12, 7), lagos))
    }

    @Test fun next_window_start() {
        assertEquals(at(2026, 12, 8, 8), office.nextWindowStart(at(2026, 12, 7, 17, 30), lagos))
        assertEquals(at(2026, 12, 7, 8), office.nextWindowStart(at(2026, 12, 7, 6), lagos))
        assertEquals(at(2026, 12, 14, 8), office.nextWindowStart(at(2026, 12, 12, 9), lagos)) // Saturday → Monday
    }
}
