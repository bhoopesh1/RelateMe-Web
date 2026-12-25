package com.example.domain.engine

/**
 * Resolves country auto-fill suggestions from entered state/union territory names.
 */
object LocationAutoFillHelper {

    const val COUNTRY_INDIA = "India"

    /**
     * Canonical list of all 28 states and 8 union territories of India.
     */
    val INDIAN_STATES_AND_UNION_TERRITORIES: List<String> = listOf(
        // 28 States
        "Andhra Pradesh",
        "Arunachal Pradesh",
        "Assam",
        "Bihar",
        "Chhattisgarh",
        "Goa",
        "Gujarat",
        "Haryana",
        "Himachal Pradesh",
        "Jharkhand",
        "Karnataka",
        "Kerala",
        "Madhya Pradesh",
        "Maharashtra",
        "Manipur",
        "Meghalaya",
        "Mizoram",
        "Nagaland",
        "Odisha",
        "Punjab",
        "Rajasthan",
        "Sikkim",
        "Tamil Nadu",
        "Telangana",
        "Tripura",
        "Uttar Pradesh",
        "Uttarakhand",
        "West Bengal",
        // 8 Union Territories
        "Andaman and Nicobar Islands",
        "Chandigarh",
        "Dadra and Nagar Haveli and Daman and Diu",
        "Delhi",
        "Jammu and Kashmir",
        "Ladakh",
        "Lakshadweep",
        "Puducherry",
    )

    private val indianStateAliases: List<String> = listOf(
        "Chattisgarh",
        "Gujrat",
        "Orissa",
        "Tamilnadu",
        "Uttaranchal",
        "Andaman and Nicobar",
        "Dadra and Nagar Haveli",
        "Daman and Diu",
        "New Delhi",
        "NCT of Delhi",
        "National Capital Territory of Delhi",
        "Pondicherry",
    )

    private val normalizedSpacedKeys: Set<String> = (INDIAN_STATES_AND_UNION_TERRITORIES + indianStateAliases)
        .map { normalizeSpaced(it) }
        .toSet()

    private val normalizedCompactKeys: Set<String> = (INDIAN_STATES_AND_UNION_TERRITORIES + indianStateAliases)
        .map { normalizeCompact(it) }
        .toSet()

    /**
     * Returns [COUNTRY_INDIA] when [stateInput] matches any Indian state or union territory
     * (case-insensitive, tolerant of extra spaces, hyphens, or "&" vs "and"), or null otherwise.
     */
    fun resolveCountryForState(stateInput: String): String? {
        return if (isIndianState(stateInput)) COUNTRY_INDIA else null
    }

    fun isIndianState(stateInput: String): Boolean {
        val spaced = normalizeSpaced(stateInput)
        if (spaced.isBlank()) return false
        if (spaced in normalizedSpacedKeys) return true
        val compact = normalizeCompact(stateInput)
        return compact.length >= 3 && compact in normalizedCompactKeys
    }

    private fun normalizeSpaced(raw: String): String {
        return raw
            .trim()
            .lowercase()
            .replace("&", " and ")
            .replace(Regex("[._,\\-/]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun normalizeCompact(raw: String): String {
        return normalizeSpaced(raw).replace(" ", "")
    }
}
