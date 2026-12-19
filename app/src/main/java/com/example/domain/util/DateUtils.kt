package com.example.domain.util

import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Pure proleptic Gregorian ISO date helpers (YYYY-MM-DD) compatible with API 24+
 * and plain JVM unit tests without requiring java.time desugaring.
 */
object DateUtils {

    private val ISO_DATE_REGEX = Regex("""^(\d{4})-(\d{2})-(\d{2})$""")

    private val INDONESIAN_MONTHS_SHORT = arrayOf(
        "Jan", "Feb", "Mar", "Apr", "Mei", "Jun",
        "Jul", "Agu", "Sep", "Okt", "Nov", "Des"
    )

    private val INDONESIAN_MONTHS_LONG = arrayOf(
        "Januari", "Februari", "Maret", "April", "Mei", "Juni",
        "Juli", "Agustus", "September", "Oktober", "November", "Desember"
    )

    private val INDONESIAN_DAYS_LONG = arrayOf(
        "Minggu", "Senin", "Selasa", "Rabu", "Kamis", "Jumat", "Sabtu"
    )

    data class Ymd(val year: Int, val month: Int, val day: Int)

    fun parseIso(date: String): Ymd? {
        val match = ISO_DATE_REGEX.matchEntire(date.trim()) ?: return null
        val y = match.groupValues[1].toIntOrNull() ?: return null
        val m = match.groupValues[2].toIntOrNull() ?: return null
        val d = match.groupValues[3].toIntOrNull() ?: return null
        if (m !in 1..12) return null
        val maxDay = daysInMonth(y, m)
        if (d !in 1..maxDay) return null
        return Ymd(y, m, d)
    }

    fun isValidIsoDate(date: String): Boolean = parseIso(date) != null

    fun formatIso(year: Int, month: Int, day: Int): String =
        String.format(Locale.ROOT, "%04d-%02d-%02d", year, month, day)

    fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeapYear(year)) 29 else 28
        else -> 30
    }

    fun daysInMonthForIso(isoDate: String): Int {
        val ymd = parseIso(isoDate) ?: return 30
        return daysInMonth(ymd.year, ymd.month)
    }

    /**
     * Converts a calendar date to days since 1970-01-01 (Howard Hinnant's algorithm).
     */
    fun toEpochDay(year: Int, month: Int, day: Int): Long {
        val y = year.toLong() - if (month <= 2) 1L else 0L
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val mp = month + if (month > 2) -3 else 9
        val doy = (153 * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun toEpochDay(isoDate: String): Long? {
        val ymd = parseIso(isoDate) ?: return null
        return toEpochDay(ymd.year, ymd.month, ymd.day)
    }

    fun fromEpochDay(epochDay: Long): Ymd {
        val z = epochDay + 719468
        val era = (if (z >= 0) z else z - 146096) / 146097
        val doe = z - era * 146097
        val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = mp + if (mp < 10) 3 else -9
        val year = y + if (m <= 2) 1 else 0
        return Ymd(year.toInt(), m.toInt(), d.toInt())
    }

    fun isoFromEpochDay(epochDay: Long): String {
        val ymd = fromEpochDay(epochDay)
        return formatIso(ymd.year, ymd.month, ymd.day)
    }

    fun addDays(isoDate: String, days: Long): String {
        val ep = toEpochDay(isoDate) ?: return isoDate
        return isoFromEpochDay(ep + days)
    }

    fun daysBetween(startIso: String, endIso: String): Long {
        val s = toEpochDay(startIso) ?: return 0L
        val e = toEpochDay(endIso) ?: return 0L
        return e - s
    }

    /**
     * Returns 0 = Sunday, 1 = Monday, ..., 6 = Saturday.
     */
    fun dayOfWeekIndex(isoDate: String): Int {
        val ep = toEpochDay(isoDate) ?: return 0
        val raw = (ep + 4) % 7
        return if (raw < 0) (raw + 7).toInt() else raw.toInt()
    }

    /**
     * Start of week (Monday) for the given ISO date.
     */
    fun weekStartIso(isoDate: String): String {
        val dow = dayOfWeekIndex(isoDate) // 0=Sun..6=Sat
        val offsetFromMonday = if (dow == 0) 6 else dow - 1
        return addDays(isoDate, -offsetFromMonday.toLong())
    }

    fun weekEndIso(isoDate: String): String = addDays(weekStartIso(isoDate), 6)

    fun monthStartIso(isoDate: String): String {
        val ymd = parseIso(isoDate) ?: return isoDate
        return formatIso(ymd.year, ymd.month, 1)
    }

    fun monthEndIso(isoDate: String): String {
        val ymd = parseIso(isoDate) ?: return isoDate
        return formatIso(ymd.year, ymd.month, daysInMonth(ymd.year, ymd.month))
    }

    fun addMonths(isoDate: String, deltaMonths: Int): String {
        val ymd = parseIso(isoDate) ?: return isoDate
        val total = ymd.year * 12 + (ymd.month - 1) + deltaMonths
        val newYear = Math.floorDiv(total, 12)
        val newMonth = Math.floorMod(total, 12) + 1
        val newDay = ymd.day.coerceAtMost(daysInMonth(newYear, newMonth))
        return formatIso(newYear, newMonth, newDay)
    }

    fun todayIso(): String {
        val cal = Calendar.getInstance()
        return formatIso(
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun nowUtcIso(): String {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        return String.format(
            Locale.ROOT,
            "%04d-%02d-%02dT%02d:%02d:%02dZ",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE),
            cal.get(Calendar.SECOND)
        )
    }

    fun formatDateRange(startIso: String, endIso: String): String {
        if (startIso == endIso) return formatShortDate(startIso)
        return "${formatShortDate(startIso)} – ${formatShortDate(endIso)}"
    }

    fun formatShortDate(isoDate: String): String {
        val ymd = parseIso(isoDate) ?: return isoDate
        return "${ymd.day} ${INDONESIAN_MONTHS_SHORT[ymd.month - 1]} ${ymd.year}"
    }

    fun formatDayHeader(isoDate: String, todayIso: String): String {
        val ymd = parseIso(isoDate) ?: return isoDate
        val dayName = INDONESIAN_DAYS_LONG[dayOfWeekIndex(isoDate)]
        val dateText = "${ymd.day} ${INDONESIAN_MONTHS_SHORT[ymd.month - 1]} ${ymd.year}"
        return when (isoDate) {
            todayIso -> "Hari ini · $dateText"
            addDays(todayIso, -1) -> "Kemarin · $dateText"
            else -> "$dayName · $dateText"
        }
    }

    fun formatMonthYear(isoDate: String): String {
        val ymd = parseIso(isoDate) ?: return isoDate
        return "${INDONESIAN_MONTHS_LONG[ymd.month - 1]} ${ymd.year}"
    }

    fun formatTinyDay(isoDate: String): String {
        val ymd = parseIso(isoDate) ?: return isoDate
        return "${ymd.day}/${ymd.month}"
    }
}
