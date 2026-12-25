package com.example.domain.engine

import com.example.domain.model.AppDateFormat
import java.util.Calendar

/**
 * Computes exact chronological age from a parsed birth date (up to death date when deceased,
 * or today otherwise) and formats manual approximate ages as an inclusive ±1 range (e.g. 53 -> 52-54).
 */
object AgeCalculationHelper {

    private val rangeRegex = Regex("""^(\d{1,3})\s*[-–]\s*(\d{1,3})$""")

    fun calculateAccurateAge(
        birthDate: String,
        deathDate: String = "",
        living: Boolean = true,
        inputFormatHint: AppDateFormat = AppDateFormat.DD_MM_YYYY,
        todayMillis: Long = System.currentTimeMillis(),
    ): Int? {
        val birth = DateFormatHelper.parseDateParts(birthDate, inputFormatHint) ?: return null
        val birthYear = birth.year ?: return null

        val deathParts = if (!living && deathDate.isNotBlank()) {
            DateFormatHelper.parseDateParts(deathDate, inputFormatHint)
        } else {
            null
        }

        val (refYear, refMonth, refDay) = if (deathParts?.year != null) {
            Triple(deathParts.year, deathParts.month, deathParts.day)
        } else {
            val cal = Calendar.getInstance().apply { timeInMillis = todayMillis }
            Triple(
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH)
            )
        }

        var age = refYear - birthYear
        val birthMonth = birth.month
        val birthDay = birth.day
        if (birthMonth != null && refMonth != null) {
            if (birthDay != null && refDay != null) {
                if (refMonth < birthMonth || (refMonth == birthMonth && refDay < birthDay)) {
                    age -= 1
                }
            } else if (refMonth < birthMonth) {
                age -= 1
            }
        }
        return age.takeIf { it in 0..150 }
    }

    fun formatManualAgeRange(rawAge: String): String {
        val trimmed = rawAge.trim()
        if (trimmed.isEmpty()) return ""
        val singleInt = trimmed.toIntOrNull()
        if (singleInt != null && singleInt in 0..150) {
            val low = (singleInt - 1).coerceAtLeast(0)
            val high = singleInt + 1
            return "$low-$high"
        }
        val rangeMatch = rangeRegex.find(trimmed)
        if (rangeMatch != null) {
            val low = rangeMatch.groupValues[1].toIntOrNull()
            val high = rangeMatch.groupValues[2].toIntOrNull()
            if (low != null && high != null && low in 0..150 && high in low..152) {
                return "$low-$high"
            }
        }
        return ""
    }

    fun displayAgeValue(
        birthDate: String,
        deathDate: String = "",
        living: Boolean = true,
        manualAge: String = "",
        dateFormat: AppDateFormat = AppDateFormat.DD_MM_YYYY,
        todayMillis: Long = System.currentTimeMillis(),
    ): String {
        val exactAge = calculateAccurateAge(
            birthDate = birthDate,
            deathDate = deathDate,
            living = living,
            inputFormatHint = dateFormat,
            todayMillis = todayMillis
        )
        if (exactAge != null) {
            return exactAge.toString()
        }
        return formatManualAgeRange(manualAge)
    }

    fun formatPersonAgeLabel(
        birthDate: String,
        deathDate: String = "",
        living: Boolean = true,
        manualAge: String = "",
        dateFormat: AppDateFormat = AppDateFormat.DD_MM_YYYY,
        todayMillis: Long = System.currentTimeMillis(),
    ): String {
        val exactAge = calculateAccurateAge(
            birthDate = birthDate,
            deathDate = deathDate,
            living = living,
            inputFormatHint = dateFormat,
            todayMillis = todayMillis
        )
        if (exactAge != null) {
            return if (living) "$exactAge yrs" else "$exactAge yrs (at passing)"
        }
        val range = formatManualAgeRange(manualAge)
        return if (range.isNotEmpty()) range else ""
    }

    fun sanitizeStoredAgeInput(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val num = trimmed.toIntOrNull()
        if (num != null) return num.coerceIn(0, 150).toString()
        val match = rangeRegex.find(trimmed)
        if (match != null) {
            val low = match.groupValues[1].toIntOrNull()
            val high = match.groupValues[2].toIntOrNull()
            if (low != null && high != null && low in 0..150 && high in low..152) {
                return "$low-$high"
            }
        }
        return trimmed.filter { it.isDigit() }.take(3)
    }
}
