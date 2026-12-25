package com.example.domain.model

enum class Gender(val displayLabel: String) {
    MALE("Male"),
    FEMALE("Female"),
    NON_BINARY("Non-binary"),
    OTHER("Other"),
    UNKNOWN("Unknown");

    companion object {
        fun safeValueOf(raw: String?): Gender =
            entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class BirthOrder(val displayLabel: String) {
    ELDER("Elder"),
    YOUNGER("Younger"),
    UNKNOWN("Unknown");

    companion object {
        fun safeValueOf(raw: String?): BirthOrder =
            entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class RelationshipType(val displayLabel: String) {
    PARENT_CHILD("Parent → Child"),
    PARTNERSHIP("Spouse / Partner"),
    GUARDIANSHIP("Guardian → Ward"),
    SIBLING_FALLBACK("Sibling (Parents Unknown)"),
    CUSTOM("Custom Relationship");

    companion object {
        fun safeValueOf(raw: String?): RelationshipType =
            entries.firstOrNull { it.name == raw } ?: CUSTOM
    }
}

enum class BiologicalStatus(val displayLabel: String) {
    BIOLOGICAL("Biological"),
    ADOPTIVE("Adoptive"),
    STEP("Step"),
    FOSTER("Foster"),
    LEGAL("Legal"),
    CEREMONIAL("Ceremonial"),
    SOCIAL("Social / Chosen"),
    UNKNOWN("Unknown");

    companion object {
        fun safeValueOf(raw: String?): BiologicalStatus =
            entries.firstOrNull { it.name == raw } ?: UNKNOWN
    }
}

enum class PartnershipStatus(val displayLabel: String) {
    NONE("N/A"),
    MARRIED("Married"),
    DIVORCED("Divorced"),
    SEPARATED("Separated"),
    WIDOWED("Widowed");

    companion object {
        fun safeValueOf(raw: String?): PartnershipStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class CallingNameTargetType {
    PERSON,
    KINSHIP_KEY,
    RELATIONSHIP;

    companion object {
        fun safeValueOf(raw: String?): CallingNameTargetType =
            entries.firstOrNull { it.name == raw } ?: PERSON
    }
}

enum class EventType(val displayLabel: String) {
    BIRTHDAY("Birthday"),
    WEDDING_ANNIVERSARY("Wedding Anniversary"),
    DEATH_ANNIVERSARY("Remembrance Day"),
    FAMILY_FUNCTION("Family Function"),
    CUSTOM("Custom Event");

    companion object {
        fun safeValueOf(raw: String?): EventType =
            entries.firstOrNull { it.name == raw } ?: CUSTOM
    }
}

enum class MemoryType(val displayLabel: String) {
    PHOTO("Photo"),
    STORY("Story"),
    TRADITION("Family Tradition"),
    EVENT("Family Event"),
    VOICE_NOTE("Voice Note");

    companion object {
        fun safeValueOf(raw: String?): MemoryType =
            entries.firstOrNull { it.name == raw } ?: STORY
    }
}

enum class LendingDirection(
    val displayLabel: String,
    val shortLabel: String,
    val dateActionLabel: String,
    val personPreposition: String,
) {
    LENT("Lent (Given)", "Lent", "Date Given", "Given to"),
    BORROWED("Borrowed (Taken)", "Borrowed", "Date Taken", "Taken from");

    companion object {
        fun safeValueOf(raw: String?): LendingDirection =
            entries.firstOrNull { it.name == raw } ?: LENT
    }
}

enum class ThemeMode(val displayLabel: String) {
    SYSTEM("System Default"),
    LIGHT("Light Mode"),
    DARK("Dark Mode");

    companion object {
        fun safeValueOf(raw: String?): ThemeMode =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class TreeViewMode(val displayLabel: String) {
    SINGLE_BRANCH("This Branch"),
    FULL_NETWORK("Full Family Network"),
    ANCESTOR_TREE("Ancestors"),
    DESCENDANT_TREE("Descendants")
}

enum class VisualMode(
    val displayLabel: String,
    val description: String,
) {
    TRADITIONAL_TREE("Classic Tree", "Archival pedigree cards in generational layers"),
    NETWORK_GRAPH("Network Ring", "Rounded hub capsules arranged in relation rings"),
    STAR_ORBIT("Star Orbit", "Central Sun & orbiting planets — tap a planet to view its own system");

    companion object {
        fun safeValueOf(raw: String?): VisualMode =
            entries.firstOrNull { it.name == raw } ?: TRADITIONAL_TREE
    }
}

enum class EdgeColorToken(val displayLabel: String, val hex: Long) {
    NAVY("Heritage Navy", 0xFF1E3A8A),
    TEAL("Sage Teal", 0xFF0D9488),
    CORAL("Rose Coral", 0xFFE11D48),
    GOLD("Warm Gold", 0xFFD97706),
    PURPLE("Royal Plum", 0xFF7C3AED),
    SLATE("Soft Slate", 0xFF64748B),
    EMERALD("Forest Emerald", 0xFF059669),
    ROSE("Berry Rose", 0xFFBE185D);

    companion object {
        fun safeValueOf(raw: String?): EdgeColorToken =
            entries.firstOrNull { it.name == raw } ?: GOLD
    }
}

enum class EdgeLineStyle(val displayLabel: String) {
    SOLID("Solid"),
    DASHED("Dashed"),
    DOTTED("Dotted"),
    DOUBLE("Double"),
    DASH_DOT("Dash-Dot"),
    WAVE("Wave"),
    ARROW("Arrow"),
    GLOW("Bold Glow");

    companion object {
        fun safeValueOf(raw: String?): EdgeLineStyle =
            entries.firstOrNull { it.name == raw } ?: SOLID
    }
}

enum class AppThemePalette(
    val displayLabel: String,
    val description: String,
    val previewPrimaryHex: Long,
    val previewSecondaryHex: Long,
    val previewTertiaryHex: Long,
) {
    HERITAGE_NAVY("Heritage Navy", "Navy, sage teal & warm gold", 0xFF0F2547, 0xFF0D9488, 0xFFD97706),
    BOTANICAL_SAGE("Botanical Sage", "Forest emerald, moss & amber", 0xFF1B4332, 0xFF2D6A4F, 0xFFD97706),
    ROYAL_ORCHID("Royal Orchid", "Deep plum, rose & champagne", 0xFF5B21B6, 0xFFDB2777, 0xFFD97706),
    SUNSET_TERRACOTTA("Terracotta Sun", "Warm clay, coral & olive", 0xFFB45309, 0xFFBE123C, 0xFF0F766E),
    OCEAN_HORIZON("Ocean Horizon", "Cerulean blue, seafoam & sand", 0xFF0369A1, 0xFF0D9488, 0xFFE11D48),
    CLASSIC_ESPRESSO("Classic Gold", "Charcoal espresso & antique gold", 0xFF44403C, 0xFFB45309, 0xFF0F766E);

    companion object {
        fun safeValueOf(raw: String?): AppThemePalette =
            entries.firstOrNull { it.name == raw } ?: HERITAGE_NAVY
    }
}

data class ConnectionStyleSpec(
    val lineStyle: EdgeLineStyle,
    val colorToken: EdgeColorToken,
)

data class ConnectionStyleConfig(
    val parentChild: ConnectionStyleSpec = ConnectionStyleSpec(EdgeLineStyle.SOLID, EdgeColorToken.NAVY),
    val partnership: ConnectionStyleSpec = ConnectionStyleSpec(EdgeLineStyle.SOLID, EdgeColorToken.CORAL),
    val guardianship: ConnectionStyleSpec = ConnectionStyleSpec(EdgeLineStyle.SOLID, EdgeColorToken.TEAL),
    val siblingFallback: ConnectionStyleSpec = ConnectionStyleSpec(EdgeLineStyle.SOLID, EdgeColorToken.GOLD),
    val customDefault: ConnectionStyleSpec = ConnectionStyleSpec(EdgeLineStyle.DASHED, EdgeColorToken.PURPLE),
    val nonBioOverrideStyle: EdgeLineStyle = EdgeLineStyle.DASHED,
) {
    fun specFor(type: RelationshipType): ConnectionStyleSpec = when (type) {
        RelationshipType.PARENT_CHILD -> parentChild
        RelationshipType.PARTNERSHIP -> partnership
        RelationshipType.GUARDIANSHIP -> guardianship
        RelationshipType.SIBLING_FALLBACK -> siblingFallback
        RelationshipType.CUSTOM -> customDefault
    }

    fun withSpec(type: RelationshipType, spec: ConnectionStyleSpec): ConnectionStyleConfig = when (type) {
        RelationshipType.PARENT_CHILD -> copy(parentChild = spec)
        RelationshipType.PARTNERSHIP -> copy(partnership = spec)
        RelationshipType.GUARDIANSHIP -> copy(guardianship = spec)
        RelationshipType.SIBLING_FALLBACK -> copy(siblingFallback = spec)
        RelationshipType.CUSTOM -> copy(customDefault = spec)
    }

    fun serialize(): String = listOf(
        "PARENT_CHILD:${parentChild.lineStyle.name}:${parentChild.colorToken.name}",
        "PARTNERSHIP:${partnership.lineStyle.name}:${partnership.colorToken.name}",
        "GUARDIANSHIP:${guardianship.lineStyle.name}:${guardianship.colorToken.name}",
        "SIBLING_FALLBACK:${siblingFallback.lineStyle.name}:${siblingFallback.colorToken.name}",
        "CUSTOM:${customDefault.lineStyle.name}:${customDefault.colorToken.name}",
        "NON_BIO:${nonBioOverrideStyle.name}"
    ).joinToString(";")

    companion object {
        fun deserialize(raw: String?): ConnectionStyleConfig {
            if (raw.isNullOrBlank()) return ConnectionStyleConfig()
            var cfg = ConnectionStyleConfig()
            raw.split(";").forEach { token ->
                val parts = token.split(":")
                when (parts.firstOrNull()) {
                    "PARENT_CHILD" -> if (parts.size >= 3) {
                        cfg = cfg.copy(
                            parentChild = ConnectionStyleSpec(
                                EdgeLineStyle.safeValueOf(parts[1]),
                                EdgeColorToken.safeValueOf(parts[2])
                            )
                        )
                    }
                    "PARTNERSHIP" -> if (parts.size >= 3) {
                        cfg = cfg.copy(
                            partnership = ConnectionStyleSpec(
                                EdgeLineStyle.safeValueOf(parts[1]),
                                EdgeColorToken.safeValueOf(parts[2])
                            )
                        )
                    }
                    "GUARDIANSHIP" -> if (parts.size >= 3) {
                        cfg = cfg.copy(
                            guardianship = ConnectionStyleSpec(
                                EdgeLineStyle.safeValueOf(parts[1]),
                                EdgeColorToken.safeValueOf(parts[2])
                            )
                        )
                    }
                    "SIBLING_FALLBACK" -> if (parts.size >= 3) {
                        cfg = cfg.copy(
                            siblingFallback = ConnectionStyleSpec(
                                EdgeLineStyle.safeValueOf(parts[1]),
                                EdgeColorToken.safeValueOf(parts[2])
                            )
                        )
                    }
                    "CUSTOM" -> if (parts.size >= 3) {
                        cfg = cfg.copy(
                            customDefault = ConnectionStyleSpec(
                                EdgeLineStyle.safeValueOf(parts[1]),
                                EdgeColorToken.safeValueOf(parts[2])
                            )
                        )
                    }
                    "NON_BIO" -> if (parts.size >= 2) {
                        cfg = cfg.copy(nonBioOverrideStyle = EdgeLineStyle.safeValueOf(parts[1]))
                    }
                }
            }
            return cfg
        }
    }
}

enum class VerificationStatus(val displayLabel: String) {
    VERIFIED("Verified"),
    COMMUNITY_REVIEW("Needs Native Review"),
    UNVERIFIED("Unverified Seed")
}

enum class SpaceKind(val displayLabel: String) {
    FAMILY("Family Space"),
    ALTERNATE("Alternate Space • Friends & Custom")
}

enum class AppDateFormat(
    val displayLabel: String,
    val patternLabel: String,
    val example: String,
    val description: String,
) {
    DD_MM_YYYY(
        displayLabel = "DD/MM/YYYY",
        patternLabel = "DD/MM/YYYY",
        example = "12/04/1985",
        description = "Day first (e.g. 12/04/1985)"
    ),
    MM_DD_YYYY(
        displayLabel = "MM/DD/YYYY",
        patternLabel = "MM/DD/YYYY",
        example = "04/12/1985",
        description = "Month first (e.g. 04/12/1985)"
    ),
    YYYY_MM_DD(
        displayLabel = "YYYY-MM-DD",
        patternLabel = "YYYY-MM-DD",
        example = "1985-04-12",
        description = "Year first / ISO (e.g. 1985-04-12)"
    );

    companion object {
        fun safeValueOf(raw: String?): AppDateFormat =
            entries.firstOrNull { it.name == raw } ?: DD_MM_YYYY
    }
}

enum class MemoryEmotionColor(
    val displayLabel: String,
    val emotionLabel: String,
    val accentHex: Long,
    val darkAccentHex: Long,
    val lightBgHex: Long,
    val darkBgHex: Long,
) {
    NONE(
        displayLabel = "Default",
        emotionLabel = "All / Neutral",
        accentHex = 0xFFB45309,
        darkAccentHex = 0xFFF59E0B,
        lightBgHex = 0xFFFEF3C7,
        darkBgHex = 0xFF3A280A
    ),
    GREEN(
        displayLabel = "Green",
        emotionLabel = "Green Emotion",
        accentHex = 0xFF15803D,
        darkAccentHex = 0xFF4ADE80,
        lightBgHex = 0xFFDCFCE7,
        darkBgHex = 0xFF123320
    ),
    BLUE(
        displayLabel = "Blue",
        emotionLabel = "Blue Emotion",
        accentHex = 0xFF1D4ED8,
        darkAccentHex = 0xFF60A5FA,
        lightBgHex = 0xFFDBEAFE,
        darkBgHex = 0xFF13294B
    ),
    RED(
        displayLabel = "Red",
        emotionLabel = "Red Emotion",
        accentHex = 0xFFDC2626,
        darkAccentHex = 0xFFF87171,
        lightBgHex = 0xFFFEE2E2,
        darkBgHex = 0xFF42161B
    );

    companion object {
        val selectableColors: List<MemoryEmotionColor> = listOf(GREEN, BLUE, RED)

        fun safeValueOf(raw: String?): MemoryEmotionColor =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: NONE
    }
}

enum class MemoryFolderViewMode(val displayLabel: String) {
    SMART_LISTS("Lists"),
    TIMELINE("Timeline"),
    MOSAIC("Board");

    companion object {
        fun safeValueOf(raw: String?): MemoryFolderViewMode =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: SMART_LISTS
    }
}

enum class MemoryGroupBy(val displayLabel: String) {
    EMOTION("By Color"),
    TYPE("By Type"),
    PERIOD("By Date");

    companion object {
        fun safeValueOf(raw: String?): MemoryGroupBy =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: EMOTION
    }
}


