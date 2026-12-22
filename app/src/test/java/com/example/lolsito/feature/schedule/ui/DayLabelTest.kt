package com.example.lolsito.feature.schedule.ui

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class DayLabelTest {

    private val today = LocalDate.of(2026, 12, 21)

    private fun label(date: LocalDate) = dayLabel(date, today) { withYear ->
        DateTimeFormatter.ofPattern(if (withYear) "EEEE, MMMM d, yyyy" else "EEEE, MMMM d", Locale.ENGLISH)
    }

    @Test
    fun `yesterday, today and tomorrow are named`() {
        assertEquals(DayLabel("Yesterday", "Sunday, December 20"), label(today.minusDays(1)))
        assertEquals(DayLabel("Today", "Monday, December 21"), label(today))
        assertEquals(DayLabel("Tomorrow", "Tuesday, December 22"), label(today.plusDays(1)))
    }

    @Test
    fun `another day of the year is only its date`() {
        assertEquals(DayLabel(null, "Saturday, December 19"), label(today.minusDays(2)))
        assertEquals(DayLabel(null, "Wednesday, December 23"), label(today.plusDays(2)))
    }

    @Test
    fun `the year shows when it is not the current one`() {
        assertEquals(DayLabel(null, "Saturday, January 9, 2027"), label(LocalDate.of(2027, 1, 9)))
        assertEquals(DayLabel(null, "Wednesday, December 31, 2025"), label(LocalDate.of(2025, 12, 31)))
    }
}
