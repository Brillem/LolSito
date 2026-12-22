package com.example.lolsito.feature.schedule.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/** The heading of a day: [relative] ("Today") when it is next to today, and the [date] itself. */
data class DayLabel(val relative: String?, val date: String)

/** The year is left out of a date of the current one. [formatter] gives the date format with or without the year. */
fun dayLabel(date: LocalDate, today: LocalDate, formatter: (withYear: Boolean) -> DateTimeFormatter): DayLabel = DayLabel(
    relative = when (ChronoUnit.DAYS.between(today, date)) {
        -1L -> "Yesterday"
        0L -> "Today"
        1L -> "Tomorrow"
        else -> null
    },
    date = date.format(formatter(date.year != today.year)),
)
