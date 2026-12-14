package com.recall.app.ui

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Fmt {
    private val short = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
    private val withYear = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val long = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)
    private val full = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH)
    private val month = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

    fun date(epochDay: Long, today: Long = LocalDate.now().toEpochDay()): String {
        val d = LocalDate.ofEpochDay(epochDay)
        return if (d.year == LocalDate.ofEpochDay(today).year) d.format(short) else d.format(withYear)
    }

    fun fullDate(epochDay: Long): String = LocalDate.ofEpochDay(epochDay).format(full)
    fun longDate(d: LocalDate): String = d.format(long)
    fun month(d: LocalDate): String = d.format(month)

    /** "Today", "Tomorrow", "in 5 days", "3 days overdue". */
    fun relative(epochDay: Long, today: Long): String {
        val diff = epochDay - today
        return when {
            diff == 0L -> "Today"
            diff == 1L -> "Tomorrow"
            diff == -1L -> "1 day overdue"
            diff < 0 -> "${-diff} days overdue"
            diff < 7 -> "in $diff days"
            else -> date(epochDay, today)
        }
    }

    /** For sentences: "today", "tomorrow", "in 3 days", "on Mon, 4 Jan". */
    fun phrase(epochDay: Long, today: Long): String {
        val diff = epochDay - today
        return when {
            diff == 0L -> "today"
            diff == 1L -> "tomorrow"
            diff in 2..6 -> "in $diff days"
            else -> "on " + date(epochDay, today)
        }
    }

    fun plural(n: Int, one: String, many: String = one + "s"): String = "$n ${if (n == 1) one else many}"

    fun time(hour: Int, minute: Int): String {
        val h12 = if (hour % 12 == 0) 12 else hour % 12
        return "%d:%02d %s".format(Locale.ENGLISH, h12, minute, if (hour < 12) "AM" else "PM")
    }
}
