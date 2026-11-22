package com.makefit

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class DateNavigationTest {
    @Test fun weekEndsOnCurrentDateAndCrossesYearBoundary() {
        val dates = weekDates(LocalDate.of(2026, 1, 1))
        assertEquals(LocalDate.of(2025, 12, 26), dates.first())
        assertEquals(LocalDate.of(2026, 1, 1), dates.last())
        assertEquals(DayOfWeek.FRIDAY, dates.first().dayOfWeek)
        assertEquals(7, dates.distinct().size)
    }

    @Test fun sundayIsRightmostDay() {
        val sunday = LocalDate.of(2026, 1, 4)
        assertEquals(sunday, weekDates(sunday).last())
    }

    @Test fun pickerDatesRoundTripAcrossLeapDayAndEpoch() {
        listOf("2024-02-29", "1969-12-31", "2026-01-01").forEach {
            val date = LocalDate.parse(it)
            assertEquals(date, pickerDate(date.pickerMillis()))
        }
    }
}
