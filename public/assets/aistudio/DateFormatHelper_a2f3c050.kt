package com.example.domain.engine

import com.example.domain.model.AppDateFormat

/**
 * Parses, normalizes, and formats birth, anniversary, death, and event dates
 * according to the user's selected [AppDateFormat] (defaulting to DD/MM/YYYY).
 *
 * Dates are stored internally in canonical ISO order (YYYY-MM-DD, YYYY-MM, YYYY, or MM-DD)
 * whenever possible so chronological sorting, duplicate detection, and format switching stay reliable.
 */
object DateFormatHelper {

    data class DateParts(
        val year: Int?,
        val month: Int?,
        val day: Int?,
    )

    private val isoFullRegex = Regex("""^(\d{4})[-/](\d{1,2})[-/](\d{1,2})$""")
    private val dmyOrMdyFullRegex = Regex("""^(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{4})$""")
    private val isoYearMonthRegex = Regex("""^(\d{4})[-/](\d{1,2})$""")
    private val monthYearRegex = Regex("""^(\d{1,2})[/.\-](\d{4})$""")
    private val twoPartDayMonthRegex = Regex("""^(\d{1,2})([/.\-])(\d{1,2})$""")
    private val yearOnlyRegex = Regex("""^(\d{4})$""")

    fun parseDateParts(
        raw: String,
        inputFormatHint: AppDateFormat = AppDateFormat.DD_MM_YYYY,
    ): DateParts? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null

        isoFullRegex.find(trimmed)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            val d = m.groupValues[3].toIntOrNull() ?: return null
            if (mo in 1..12 && d in 1..31) return DateParts(y, mo, d)
        }

        dmyOrMdyFullRegex.find(trimmed)?.let { m ->
            val first = m.groupValues[1].toIntOrNull() ?: return null
            val second = m.groupValues[2].toIntOrNull() ?: return null
            val y = m.groupValues[3].toIntOrNull() ?: return null
            val (day, month) = if (inputFormatHint == AppDateFormat.MM_DD_YYYY) {
                if (first in 1..12 && second in 1..31) second to first
                else if (second in 1..12 && first in 1..31) first to second
                else return null
            } else {
                if (second in 1..12 && first in 1..31) first to second
                else if (first in 1..12 && second in 1..31) second to first
                else return null
            }
            return DateParts(y, month, day)
        }

        isoYearMonthRegex.find(trimmed)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return null
            val mo = m.groupValues[2].toIntOrNull() ?: return null
            if (mo in 1..12) return DateParts(y, mo, null)
        }

        monthYearRegex.find(trimmed)?.let { m ->
            val mo = m.groupValues[1].toIntOrNull() ?: return null
            val y = m.groupValues[2].toIntOrNull() ?: return null
            if (mo in 1..12) return DateParts(y, mo, null)
        }

        twoPartDayMonthRegex.find(trimmed)?.let { m ->
            val first = m.groupValues[1].toIntOrNull() ?: return null
            val sep = m.groupValues[2]
            val second = m.groupValues[3].toIntOrNull() ?: return null
            val preferMonthFirst = sep == "-" || inputFormatHint == AppDateFormat.MM_DD_YYYY
            val (day, month) = if (preferMonthFirst) {
                if (first in 1..12 && second in 1..31) second to first
                else if (second in 1..12 && first in 1..31) first to second
                else return null
            } else {
                if (second in 1..12 && first in 1..31) first to second
                else if (first in 1..12 && second in 1..31) second to first
                else return null
            }
            return DateParts(null, month, day)
        }

        yearOnlyRegex.find(trimmed)?.let { m ->
            val y = m.groupValues[1].toIntOrNull() ?: return null
            return DateParts(y, null, null)
        }

        return null
    }

    fun formatDate(
        raw: String,
        targetFormat: AppDateFormat = AppDateFormat.DD_MM_YYYY,
        inputFormatHint: AppDateFormat = targetFormat,
    ): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val parts = parseDateParts(trimmed, inputFormatHint) ?: return trimmed
        val y = parts.year
        val m = parts.month
        val d = parts.day

        return when {
            y != null && m != null && d != null -> {
                val yyyy = y.toString().padStart(4, '0')
                val mm = m.toString().padStart(2, '0')
                val dd = d.toString().padStart(2, '0')
                when (targetFormat) {
                    AppDateFormat.DD_MM_YYYY -> "$dd/$mm/$yyyy"
                    AppDateFormat.MM_DD_YYYY -> "$mm/$dd/$yyyy"
                    AppDateFormat.YYYY_MM_DD -> "$yyyy-$mm-$dd"
                }
            }
            y != null && m != null -> {
                val yyyy = y.toString().padStart(4, '0')
                val mm = m.toString().padStart(2, '0')
                when (targetFormat) {
                    AppDateFormat.DD_MM_YYYY, AppDateFormat.MM_DD_YYYY -> "$mm/$yyyy"
                    AppDateFormat.YYYY_MM_DD -> "$yyyy-$mm"
                }
            }
            m != null && d != null -> {
                val mm = m.toString().padStart(2, '0')
                val dd = d.toString().padStart(2, '0')
                when (targetFormat) {
                    AppDateFormat.DD_MM_YYYY -> "$dd/$mm"
                    AppDateFormat.MM_DD_YYYY -> "$mm/$dd"
                    AppDateFormat.YYYY_MM_DD -> "$mm-$dd"
                }
            }
            y != null -> y.toString().padStart(4, '0')
            else -> trimmed
        }
    }

    fun normalizeForStorage(
        input: String,
        inputFormat: AppDateFormat = AppDateFormat.DD_MM_YYYY,
    ): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return ""
        val parts = parseDateParts(trimmed, inputFormat) ?: return trimmed
        val y = parts.year
        val m = parts.month
        val d = parts.day
        return when {
            y != null && m != null && d != null ->
                "${y.toString().padStart(4, '0')}-${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
            y != null && m != null ->
                "${y.toString().padStart(4, '0')}-${m.toString().padStart(2, '0')}"
            m != null && d != null ->
                "${m.toString().padStart(2, '0')}-${d.toString().padStart(2, '0')}"
            y != null -> y.toString().padStart(4, '0')
            else -> trimmed
        }
    }

    fun extractYear(raw: String): Int? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return null
        parseDateParts(trimmed)?.year?.let { return it }
        val fourDigit = Regex("""\b(\d{4})\b""").find(trimmed)?.groupValues?.get(1)?.toIntOrNull()
        return fourDigit
    }

    fun chronologicalSortKey(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "9999-99-99"
        val parts = parseDateParts(trimmed) ?: return "9999-99-99-$trimmed"
        val y = (parts.year ?: 9999).toString().padStart(4, '0')
        val m = (parts.month ?: 99).toString().padStart(2, '0')
        val d = (parts.day ?: 99).toString().padStart(2, '0')
        return "$y-$m-$d"
    }
}
