package com.example.domain.i18n

data class LanguageInfo(
    val code: String,
    val englishName: String,
    val nativeName: String,
    val group: String, // "Indian" or "International"
    val rtl: Boolean = false,
    val priorityCore: Boolean = false,
)

data class RegionalProfile(
    val code: String,
    val countryCode: String,
    val displayName: String,
    val primaryLanguageHint: String,
    val description: String,
)

object LanguageRegistry {

    val allLanguages: List<LanguageInfo> = listOf(
        // 13 Indian languages
        LanguageInfo("en", "English", "English", "Indian & Global", rtl = false, priorityCore = true),
        LanguageInfo("ta", "Tamil", "தமிழ்", "Indian", rtl = false, priorityCore = true),
        LanguageInfo("hi", "Hindi", "हिन्दी", "Indian", rtl = false, priorityCore = true),
        LanguageInfo("te", "Telugu", "తెలుగు", "Indian", rtl = false, priorityCore = true),
        LanguageInfo("ml", "Malayalam", "മലയാളം", "Indian", rtl = false, priorityCore = true),
        LanguageInfo("kn", "Kannada", "ಕನ್ನಡ", "Indian", rtl = false, priorityCore = true),
        LanguageInfo("bn", "Bengali", "বাংলা", "Indian"),
        LanguageInfo("mr", "Marathi", "मराठी", "Indian"),
        LanguageInfo("gu", "Gujarati", "ગુજરાતી", "Indian"),
        LanguageInfo("pa", "Punjabi", "ਪੰਜਾਬੀ", "Indian"),
        LanguageInfo("or", "Odia", "ଓଡ଼ିଆ", "Indian"),
        LanguageInfo("as", "Assamese", "অসমীয়া", "Indian"),
        LanguageInfo("ur", "Urdu", "اردو", "Indian", rtl = true),

        // 12 International languages
        LanguageInfo("es", "Spanish", "Español", "International"),
        LanguageInfo("fr", "French", "Français", "International"),
        LanguageInfo("de", "German", "Deutsch", "International"),
        LanguageInfo("pt", "Portuguese", "Português", "International"),
        LanguageInfo("ar", "Arabic", "العربية", "International", rtl = true),
        LanguageInfo("zh", "Chinese", "中文", "International"),
        LanguageInfo("ja", "Japanese", "日本語", "International"),
        LanguageInfo("ko", "Korean", "한국어", "International"),
        LanguageInfo("id", "Indonesian", "Bahasa Indonesia", "International"),
        LanguageInfo("ms", "Malay", "Bahasa Melayu", "International"),
        LanguageInfo("ru", "Russian", "Русский", "International"),
        LanguageInfo("it", "Italian", "Italiano", "International"),
    )

    val regionalProfiles: List<RegionalProfile> = listOf(
        RegionalProfile("IN-TN", "IN", "Tamil Nadu (General)", "ta", "Standard Tamil kinship conventions (Periyappa / Chithappa / Mama)"),
        RegionalProfile("IN-TN-KONGU", "IN", "Tamil Nadu (Kongu / Western)", "ta", "Regional Kongu Tamil calling terms (Chinnappa / Appachi)"),
        RegionalProfile("LK-TA", "LK", "Sri Lankan Tamil (Jaffna)", "ta", "Jaffna Tamil kinship forms (Periyappah / Chinnappah / Ammamma)"),
        RegionalProfile("IN-NORTH", "IN", "North India (Hindi Belt)", "hi", "Tauji / Chachaji / Mamaji / Mausiji conventions"),
        RegionalProfile("IN-AP-TS", "IN", "Andhra & Telangana", "te", "Pedananna / Babai / Mamayya / Pinnamma conventions"),
        RegionalProfile("IN-KL", "IN", "Kerala (Malayalam)", "ml", "Valyachan / Ilayachan / Ammavan / Kochamma conventions"),
        RegionalProfile("IN-KA", "IN", "Karnataka (Kannada)", "kn", "Doddappa / Chikkappa / Mava / Chikkamma conventions"),
        RegionalProfile("GLOBAL", "US", "Global / Diaspora Neutral", "en", "Standard international kinship terms"),
        RegionalProfile("MENA", "AE", "Middle East / Gulf (Arabic)", "ar", "Paternal vs maternal Arabic kinship terms (Amm / Khal)"),
    )

    fun byCode(code: String): LanguageInfo =
        allLanguages.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: allLanguages.first()

    fun isRtlLanguage(code: String): Boolean =
        byCode(code).rtl
}
