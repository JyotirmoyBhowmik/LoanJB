package com.jyotirmoyb.loan.util

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Test

class EmiReminderSchedulerTest {

    @Test
    fun dueDay31In31DayMonthUsesActual31st() {
        val cal = EmiReminderScheduler.computeTriggerCalendar(
            dueYear = 2026,
            dueMonthOneBased = 3,
            dueDay = 31,
            daysBefore = 3
        )
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.MARCH, cal.get(Calendar.MONTH))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, cal.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun dueDay31In30DayMonthClampsTo30th() {
        val cal = EmiReminderScheduler.computeTriggerCalendar(
            dueYear = 2026,
            dueMonthOneBased = 4,
            dueDay = 31,
            daysBefore = 3
        )
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.APRIL, cal.get(Calendar.MONTH))
        assertEquals(27, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun dueDay31InNonLeapFebruaryClampsTo28th() {
        val cal = EmiReminderScheduler.computeTriggerCalendar(
            dueYear = 2026,
            dueMonthOneBased = 2,
            dueDay = 31,
            daysBefore = 3
        )
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(25, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun dueDay31InLeapFebruaryClampsTo29th() {
        val cal = EmiReminderScheduler.computeTriggerCalendar(
            dueYear = 2028,
            dueMonthOneBased = 2,
            dueDay = 31,
            daysBefore = 3
        )
        assertEquals(2028, cal.get(Calendar.YEAR))
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(26, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun dueDay30InNonLeapFebruaryZeroDaysBeforeClampsTo28th() {
        val cal = EmiReminderScheduler.computeTriggerCalendar(
            dueYear = 2026,
            dueMonthOneBased = 2,
            dueDay = 30,
            daysBefore = 0
        )
        assertEquals(2026, cal.get(Calendar.YEAR))
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(28, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun dueDay29InLeapFebruaryZeroDaysBeforeKeeps29th() {
        val cal = EmiReminderScheduler.computeTriggerCalendar(
            dueYear = 2028,
            dueMonthOneBased = 2,
            dueDay = 29,
            daysBefore = 0
        )
        assertEquals(2028, cal.get(Calendar.YEAR))
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(29, cal.get(Calendar.DAY_OF_MONTH))
    }
}
