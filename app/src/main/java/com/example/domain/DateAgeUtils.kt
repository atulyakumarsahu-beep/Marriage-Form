package com.example.domain

import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object DateAgeUtils {

    private val dotFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.ENGLISH)

    private val isoFormatter: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    fun parseIsoDate(iso: String): LocalDate? {
        if (iso.isBlank()) return null
        return runCatching { LocalDate.parse(iso.trim(), isoFormatter) }.getOrNull()
    }

    fun formatIsoDate(date: LocalDate): String = date.format(isoFormatter)

    fun formatDotDate(date: LocalDate): String = date.format(dotFormatter)

    fun formatDotDateFromIso(iso: String): String {
        return parseIsoDate(iso)?.let(::formatDotDate) ?: iso
    }

    fun formatOrdinalDate(date: LocalDate): String {
        val day = date.dayOfMonth
        val suffix = when {
            day in 11..13 -> "th"
            day % 10 == 1 -> "st"
            day % 10 == 2 -> "nd"
            day % 10 == 3 -> "rd"
            else -> "th"
        }
        val dayPadded = String.format(Locale.ENGLISH, "%02d", day)
        val monthName = date.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)
        return "$dayPadded$suffix $monthName ${date.year}"
    }

    fun formatOrdinalDateFromIso(iso: String): String {
        return parseIsoDate(iso)?.let(::formatOrdinalDate) ?: iso
    }

    fun utcMillisToLocalDate(millis: Long): LocalDate {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.of("UTC")).toLocalDate()
    }

    fun localDateToUtcMillis(date: LocalDate): Long {
        return date.atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
    }

    /**
     * Computes completed years on [marriageDate] using java.time.Period (handles leap years accurately).
     * Returns null if [dob] is on or after [marriageDate].
     */
    fun calculateCompletedYears(dob: LocalDate, marriageDate: LocalDate): Int? {
        if (!dob.isBefore(marriageDate)) return null
        return Period.between(dob, marriageDate).years
    }

    fun formatAgeOnMarriageDisplay(dob: LocalDate, marriageDate: LocalDate): String? {
        val years = calculateCompletedYears(dob, marriageDate) ?: return null
        return "Aged on Date of Marriage - $years yrs (${formatDotDate(dob)})"
    }

    fun formatAgeOnMarriageDisplayFromIso(dobIso: String, marriageIso: String): String {
        val dob = parseIsoDate(dobIso) ?: return ""
        val marriage = parseIsoDate(marriageIso) ?: return ""
        return formatAgeOnMarriageDisplay(dob, marriage) ?: ""
    }

    fun validateRegistrationDates(
        regDate: LocalDate?,
        marriageDate: LocalDate?,
        groomDob: LocalDate?,
        brideDob: LocalDate?,
        today: LocalDate = LocalDate.now()
    ): DateValidationResult {
        val errors = mutableMapOf<String, String>()
        val warnings = mutableListOf<String>()

        if (regDate == null) {
            errors["registrationDate"] = "Registration date is required."
        } else if (regDate.isAfter(today.plusYears(1))) {
            errors["registrationDate"] = "Registration date cannot be far in the future."
        }

        if (marriageDate == null) {
            errors["marriageDate"] = "Date of marriage is required."
        } else if (marriageDate.isAfter(today)) {
            errors["marriageDate"] = "Date of marriage cannot be in the future."
        }

        if (regDate != null && marriageDate != null && regDate.isBefore(marriageDate)) {
            warnings.add("Note: Registration date is earlier than the date of marriage.")
        }

        if (groomDob == null) {
            errors["groomDob"] = "Groom's date of birth is required."
        } else {
            if (groomDob.isAfter(today)) {
                errors["groomDob"] = "Groom's date of birth cannot be in the future."
            } else if (marriageDate != null && !groomDob.isBefore(marriageDate)) {
                errors["groomDob"] = "Groom's date of birth must be before the date of marriage."
            } else if (marriageDate != null) {
                val age = calculateCompletedYears(groomDob, marriageDate) ?: 0
                if (age < 21) {
                    warnings.add("Advisory: Groom's age on marriage date is $age yrs (below 21 yrs under HMA 1955).")
                }
            }
        }

        if (brideDob == null) {
            errors["brideDob"] = "Bride's date of birth is required."
        } else {
            if (brideDob.isAfter(today)) {
                errors["brideDob"] = "Bride's date of birth cannot be in the future."
            } else if (marriageDate != null && !brideDob.isBefore(marriageDate)) {
                errors["brideDob"] = "Bride's date of birth must be before the date of marriage."
            } else if (marriageDate != null) {
                val age = calculateCompletedYears(brideDob, marriageDate) ?: 0
                if (age < 18) {
                    warnings.add("Advisory: Bride's age on marriage date is $age yrs (below 18 yrs under HMA 1955).")
                }
            }
        }

        return DateValidationResult(
            fieldErrors = errors,
            warnings = warnings
        )
    }
}

data class DateValidationResult(
    val fieldErrors: Map<String, String>,
    val warnings: List<String>
) {
    val isValid: Boolean get() = fieldErrors.isEmpty()
}
