package com.speedreader.app.domain.statistics

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class CalendarDayRangeTest {
    @Test
    fun sevenCalendarDayRangeIncludesTodayAndSixPreviousMidnights() {
        val timeZone = TimeZone.getTimeZone("Europe/Istanbul")
        val today = Calendar.getInstance(timeZone).apply {
            set(2026, Calendar.OCTOBER, 21, 15, 30, 12)
            set(Calendar.MILLISECOND, 765)
        }
        val start = (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        val end = (today.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)
        }

        val days = ((end.timeInMillis - start.timeInMillis) / 86_400_000L).toInt()
        assertEquals(7, days)
    }
}
