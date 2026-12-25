package com.example

import com.example.domain.engine.AgeCalculationHelper
import com.example.domain.i18n.CallingNameResolver
import com.example.domain.model.AppDateFormat
import com.example.domain.model.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class AgeCalculationHelperTest {

    private fun utcMillis(year: Int, month: Int, day: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getDefault()).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    @Test
    fun `accurate age accounts for birthday before, on, and after today and handles deceased passing date`() {
        val refToday = utcMillis(2026, 6, 15)

        // Birthday later in year -> not yet 30
        assertEquals(
            29,
            AgeCalculationHelper.calculateAccurateAge(
                birthDate = "1996-08-20",
                living = true,
                todayMillis = refToday
            )
        )
        // Exact birthday today -> turns 30
        assertEquals(
            30,
            AgeCalculationHelper.calculateAccurateAge(
                birthDate = "15/06/1996",
                living = true,
                inputFormatHint = AppDateFormat.DD_MM_YYYY,
                todayMillis = refToday
            )
        )
        // Birthday already passed earlier in year -> 30
        assertEquals(
            30,
            AgeCalculationHelper.calculateAccurateAge(
                birthDate = "1996-02-01",
                living = true,
                todayMillis = refToday
            )
        )
        // Deceased person stops aging at passing date
        assertEquals(
            75,
            AgeCalculationHelper.calculateAccurateAge(
                birthDate = "1940-04-10",
                deathDate = "2015-08-22",
                living = false,
                todayMillis = refToday
            )
        )
        // Month-less / day-only / missing year returns null
        assertNull(AgeCalculationHelper.calculateAccurateAge(birthDate = "06-15", living = true, todayMillis = refToday))
    }

    @Test
    fun `manual age integer displays as plus or minus 1 range`() {
        assertEquals("52-54", AgeCalculationHelper.formatManualAgeRange("53"))
        assertEquals("0-1", AgeCalculationHelper.formatManualAgeRange("0"))
        assertEquals("52-54", AgeCalculationHelper.formatManualAgeRange("52-54"))
        assertEquals("", AgeCalculationHelper.formatManualAgeRange(""))
        assertEquals("", AgeCalculationHelper.formatManualAgeRange("abc"))

        assertEquals(
            "52-54",
            AgeCalculationHelper.formatPersonAgeLabel(
                birthDate = "",
                living = true,
                manualAge = "53"
            )
        )
        assertEquals(
            "30 yrs",
            AgeCalculationHelper.formatPersonAgeLabel(
                birthDate = "1996-02-01",
                living = true,
                manualAge = "53",
                todayMillis = utcMillis(2026, 6, 15)
            )
        )
    }

    @Test
    fun `multilingual search finds persons by place and formatted age range`() {
        val elder = Person(
            id = "p_elder",
            fullName = "Ramaswamy",
            age = "53",
            place = "Sivakasi Market"
        )
        val younger = Person(
            id = "p_young",
            fullName = "Kavin",
            birthDate = "1999-06-24",
            place = "Pollachi"
        )

        val byPlace = CallingNameResolver.searchPersonsMultilingual(
            query = "Sivakasi",
            persons = listOf(elder, younger),
            trees = emptyList(),
            customNames = emptyList(),
            relationsByPersonId = emptyMap(),
            activeLanguages = listOf("en"),
            regionCode = "IN"
        )
        assertEquals(listOf("p_elder"), byPlace.map { it.id })

        val byAgeRange = CallingNameResolver.searchPersonsMultilingual(
            query = "52-54",
            persons = listOf(elder, younger),
            trees = emptyList(),
            customNames = emptyList(),
            relationsByPersonId = emptyMap(),
            activeLanguages = listOf("en"),
            regionCode = "IN"
        )
        assertEquals(listOf("p_elder"), byAgeRange.map { it.id })
    }
}
