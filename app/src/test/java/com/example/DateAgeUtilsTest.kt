package com.example

import com.example.domain.DateAgeUtils
import com.example.domain.DeclarationFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DateAgeUtilsTest {

    @Test
    fun `sample 95 groom and bride ages match specification`() {
        val marriageDate = LocalDate.of(2026, 7, 6)
        val groomDob = LocalDate.of(1994, 4, 2)
        val brideDob = LocalDate.of(2007, 2, 5)

        assertEquals(32, DateAgeUtils.calculateCompletedYears(groomDob, marriageDate))
        assertEquals(19, DateAgeUtils.calculateCompletedYears(brideDob, marriageDate))

        assertEquals(
            "Aged on Date of Marriage - 32 yrs (02.04.1994)",
            DateAgeUtils.formatAgeOnMarriageDisplay(groomDob, marriageDate)
        )
        assertEquals(
            "Aged on Date of Marriage - 19 yrs (05.02.2007)",
            DateAgeUtils.formatAgeOnMarriageDisplay(brideDob, marriageDate)
        )
    }

    @Test
    fun `leap year birthday calculation handles Feb 29 accurately`() {
        val leapDob = LocalDate.of(2000, 2, 29)
        assertEquals(25, DateAgeUtils.calculateCompletedYears(leapDob, LocalDate.of(2026, 2, 28)))
        assertEquals(26, DateAgeUtils.calculateCompletedYears(leapDob, LocalDate.of(2026, 3, 1)))
        assertEquals(24, DateAgeUtils.calculateCompletedYears(leapDob, LocalDate.of(2024, 2, 29)))
    }

    @Test
    fun `ordinal date formatting handles suffixes correctly`() {
        assertEquals("06th July 2026", DateAgeUtils.formatOrdinalDate(LocalDate.of(2026, 7, 6)))
        assertEquals("01st January 2026", DateAgeUtils.formatOrdinalDate(LocalDate.of(2026, 1, 1)))
        assertEquals("02nd February 2026", DateAgeUtils.formatOrdinalDate(LocalDate.of(2026, 2, 2)))
        assertEquals("03rd March 2026", DateAgeUtils.formatOrdinalDate(LocalDate.of(2026, 3, 3)))
        assertEquals("11th November 2026", DateAgeUtils.formatOrdinalDate(LocalDate.of(2026, 11, 11)))
        assertEquals("21st December 2026", DateAgeUtils.formatOrdinalDate(LocalDate.of(2026, 12, 21)))
    }

    @Test
    fun `future date of birth is rejected`() {
        val today = LocalDate.of(2026, 9, 1)
        val result = DateAgeUtils.validateRegistrationDates(
            regDate = today,
            marriageDate = LocalDate.of(2026, 7, 6),
            groomDob = LocalDate.of(2027, 1, 1),
            brideDob = LocalDate.of(2005, 5, 10),
            today = today
        )
        assertFalse(result.isValid)
        assertTrue(result.fieldErrors.containsKey("groomDob"))
        assertNull(DateAgeUtils.calculateCompletedYears(LocalDate.of(2027, 1, 1), LocalDate.of(2026, 7, 6)))
    }

    @Test
    fun `declaration wording preserves exact statutory text`() {
        val text = DeclarationFormatter.buildDeclarationText(
            groomName = "SRI BIKASH PRUSTI",
            brideDeclarationName = "PUJA SAHU",
            marriageDateOrdinal = "06th July 2026",
            registrationNumber = "95/2026",
            registrationDateDot = "01.09.2026"
        )
        assertEquals(
            "Certified that, Sri. BIKASH PRUSTI has duly been married with all rites, rituals, " +
                "custom & usages under Hindu Marriage system to Smt. PUJA SAHU on dt.06th July 2026 " +
                "provision/s- 8 of Hindu Marriage Act- 1955/ Orissa Hindu Marriage registration Rules 1960& " +
                "registered in this Office vide Regd. No.95/2026 on dt.01.09.2026",
            text
        )
    }
}
