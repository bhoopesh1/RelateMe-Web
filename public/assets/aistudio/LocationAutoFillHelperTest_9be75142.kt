package com.example

import com.example.domain.engine.LocationAutoFillHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocationAutoFillHelperTest {

    @Test
    fun `all 28 states and 8 union territories of India resolve to India`() {
        assertEquals(36, LocationAutoFillHelper.INDIAN_STATES_AND_UNION_TERRITORIES.size)
        LocationAutoFillHelper.INDIAN_STATES_AND_UNION_TERRITORIES.forEach { stateName ->
            assertEquals(
                "Expected '$stateName' to resolve to India",
                LocationAutoFillHelper.COUNTRY_INDIA,
                LocationAutoFillHelper.resolveCountryForState(stateName)
            )
            assertEquals(
                "Expected lowercase '$stateName' to resolve to India",
                LocationAutoFillHelper.COUNTRY_INDIA,
                LocationAutoFillHelper.resolveCountryForState("  ${stateName.lowercase()}  ")
            )
        }
    }

    @Test
    fun `handles common Indian state formatting variants and aliases`() {
        val variants = listOf(
            "tamil nadu",
            "Tamilnadu",
            "TAMIL-NADU",
            "Jammu & Kashmir",
            "Andaman & Nicobar Islands",
            "Andaman & Nicobar",
            "Orissa",
            "Pondicherry",
            "New Delhi",
            "NCT of Delhi",
            "Chattisgarh",
            "Uttaranchal",
            "Dadra & Nagar Haveli and Daman & Diu"
        )
        variants.forEach { variant ->
            assertTrue("Expected '$variant' to be recognized", LocationAutoFillHelper.isIndianState(variant))
            assertEquals(LocationAutoFillHelper.COUNTRY_INDIA, LocationAutoFillHelper.resolveCountryForState(variant))
        }
    }

    @Test
    fun `non-Indian states and ambiguous short codes do not auto-fill India`() {
        val nonIndian = listOf(
            "",
            "   ",
            "California",
            "Texas",
            "Ontario",
            "New South Wales",
            "Bavaria",
            "TN",
            "GA",
            "IN",
            "UP"
        )
        nonIndian.forEach { input ->
            assertFalse("Did not expect '$input' to match an Indian state", LocationAutoFillHelper.isIndianState(input))
            assertNull(LocationAutoFillHelper.resolveCountryForState(input))
        }
    }
}
