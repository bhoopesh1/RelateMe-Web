package com.example.data.repository

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AppDateFormat
import com.example.domain.model.AppThemePalette
import com.example.domain.model.ConnectionStyleConfig
import com.example.domain.model.ThemeMode
import com.example.domain.model.VisualMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.relateYouPrefs by preferencesDataStore(name = "relate_you_prefs")

data class LocalAppPreferences(
    val primaryLanguage: String = "en",
    val secondaryLanguage: String = "ta",
    val comparisonLanguages: List<String> = listOf("hi", "te", "ml", "kn"),
    val regionCode: String = "IN-TN",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val themePalette: AppThemePalette = AppThemePalette.HERITAGE_NAVY,
    val defaultVisualMode: VisualMode = VisualMode.TRADITIONAL_TREE,
    val connectionStylesRaw: String = "",
    val rtlPreviewEnabled: Boolean = false,
    val activeSpaceId: String = "",
    val activeTreeId: String = "",
    val referencePersonId: String = "",
    val includeHiddenForSelf: Boolean = true,
    val guestModeEnabled: Boolean = false,
    val dateFormat: AppDateFormat = AppDateFormat.DD_MM_YYYY,
    val screenPrivacyEnabled: Boolean = false,
    val appPinHash: String = "",
    val lanSyncHostEnabled: Boolean = false,
    val lanPairingKey: String = "",
    val lanPeerUrl: String = "",
    val lanDeviceId: String = "",
    val lanLastSyncMillis: Long = 0L,
    val lanLastBackupId: String = "",
) {
    val isAppLockEnabled: Boolean
        get() = appPinHash.isNotBlank()

    val connectionStyleConfig: ConnectionStyleConfig
        get() = ConnectionStyleConfig.deserialize(connectionStylesRaw)
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val PRIMARY_LANG = stringPreferencesKey("primary_language")
        val SECONDARY_LANG = stringPreferencesKey("secondary_language")
        val COMPARISON_LANGS = stringPreferencesKey("comparison_languages")
        val REGION_CODE = stringPreferencesKey("region_code")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_PALETTE = stringPreferencesKey("theme_palette")
        val DEFAULT_VISUAL_MODE = stringPreferencesKey("default_visual_mode")
        val CONNECTION_STYLES = stringPreferencesKey("connection_styles")
        val RTL_PREVIEW = booleanPreferencesKey("rtl_preview")
        val ACTIVE_SPACE_ID = stringPreferencesKey("active_space_id")
        val ACTIVE_TREE_ID = stringPreferencesKey("active_tree_id")
        val REF_PERSON_ID = stringPreferencesKey("reference_person_id")
        val INCLUDE_HIDDEN = booleanPreferencesKey("include_hidden")
        val GUEST_MODE = booleanPreferencesKey("guest_mode_enabled")
        val DATE_FORMAT = stringPreferencesKey("date_format")
        val SCREEN_PRIVACY = booleanPreferencesKey("screen_privacy_enabled")
        val APP_PIN_HASH = stringPreferencesKey("app_pin_hash")
        val LAN_HOST_ENABLED = booleanPreferencesKey("lan_sync_host_enabled")
        val LAN_PAIRING_KEY = stringPreferencesKey("lan_pairing_key")
        val LAN_PEER_URL = stringPreferencesKey("lan_peer_url")
        val LAN_DEVICE_ID = stringPreferencesKey("lan_device_id")
        val LAN_LAST_SYNC_MILLIS = longPreferencesKey("lan_last_sync_millis")
        val LAN_LAST_BACKUP_ID = stringPreferencesKey("lan_last_backup_id")
    }

    val preferencesFlow: Flow<LocalAppPreferences> = context.relateYouPrefs.data.map { prefs ->
        LocalAppPreferences(
            primaryLanguage = prefs[Keys.PRIMARY_LANG] ?: "en",
            secondaryLanguage = prefs[Keys.SECONDARY_LANG] ?: "ta",
            comparisonLanguages = (prefs[Keys.COMPARISON_LANGS] ?: "hi,te,ml,kn")
                .split(",").filter { it.isNotBlank() },
            regionCode = prefs[Keys.REGION_CODE] ?: "IN-TN",
            themeMode = ThemeMode.safeValueOf(prefs[Keys.THEME_MODE]),
            themePalette = AppThemePalette.safeValueOf(prefs[Keys.THEME_PALETTE]),
            defaultVisualMode = VisualMode.safeValueOf(prefs[Keys.DEFAULT_VISUAL_MODE]),
            connectionStylesRaw = prefs[Keys.CONNECTION_STYLES] ?: "",
            rtlPreviewEnabled = prefs[Keys.RTL_PREVIEW] ?: false,
            activeSpaceId = prefs[Keys.ACTIVE_SPACE_ID] ?: "",
            activeTreeId = prefs[Keys.ACTIVE_TREE_ID] ?: "",
            referencePersonId = prefs[Keys.REF_PERSON_ID] ?: "",
            includeHiddenForSelf = prefs[Keys.INCLUDE_HIDDEN] ?: true,
            guestModeEnabled = prefs[Keys.GUEST_MODE] ?: false,
            dateFormat = AppDateFormat.safeValueOf(prefs[Keys.DATE_FORMAT]),
            screenPrivacyEnabled = prefs[Keys.SCREEN_PRIVACY] ?: false,
            appPinHash = prefs[Keys.APP_PIN_HASH] ?: "",
            lanSyncHostEnabled = prefs[Keys.LAN_HOST_ENABLED] ?: false,
            lanPairingKey = prefs[Keys.LAN_PAIRING_KEY] ?: "",
            lanPeerUrl = prefs[Keys.LAN_PEER_URL] ?: "",
            lanDeviceId = prefs[Keys.LAN_DEVICE_ID] ?: "",
            lanLastSyncMillis = prefs[Keys.LAN_LAST_SYNC_MILLIS] ?: 0L,
            lanLastBackupId = prefs[Keys.LAN_LAST_BACKUP_ID] ?: ""
        )
    }

    suspend fun updateLanguages(primary: String, secondary: String, comparison: List<String>, regionCode: String) {
        context.relateYouPrefs.edit {
            it[Keys.PRIMARY_LANG] = primary
            it[Keys.SECONDARY_LANG] = secondary
            it[Keys.COMPARISON_LANGS] = comparison.distinct().joinToString(",")
            it[Keys.REGION_CODE] = regionCode
        }
    }

    suspend fun updateTheme(themeMode: ThemeMode, themePalette: AppThemePalette, rtlPreview: Boolean) {
        context.relateYouPrefs.edit {
            it[Keys.THEME_MODE] = themeMode.name
            it[Keys.THEME_PALETTE] = themePalette.name
            it[Keys.RTL_PREVIEW] = rtlPreview
        }
    }

    suspend fun updateConnectionStyles(config: ConnectionStyleConfig) {
        context.relateYouPrefs.edit {
            it[Keys.CONNECTION_STYLES] = config.serialize()
        }
    }

    suspend fun updateDefaultVisualMode(mode: VisualMode) {
        context.relateYouPrefs.edit {
            it[Keys.DEFAULT_VISUAL_MODE] = mode.name
        }
    }

    suspend fun setActiveSpaceId(spaceId: String) {
        context.relateYouPrefs.edit { it[Keys.ACTIVE_SPACE_ID] = spaceId }
    }

    suspend fun switchActiveSpacePrefs(spaceId: String, referencePersonId: String) {
        context.relateYouPrefs.edit {
            it[Keys.ACTIVE_SPACE_ID] = spaceId
            it[Keys.ACTIVE_TREE_ID] = ""
            it[Keys.REF_PERSON_ID] = referencePersonId
        }
    }

    suspend fun setActiveTreeId(treeId: String) {
        context.relateYouPrefs.edit { it[Keys.ACTIVE_TREE_ID] = treeId }
    }

    suspend fun setReferencePersonId(personId: String) {
        context.relateYouPrefs.edit { it[Keys.REF_PERSON_ID] = personId }
    }

    suspend fun setIncludeHidden(includeHidden: Boolean) {
        context.relateYouPrefs.edit { it[Keys.INCLUDE_HIDDEN] = includeHidden }
    }

    suspend fun setGuestModeEnabled(enabled: Boolean) {
        context.relateYouPrefs.edit { it[Keys.GUEST_MODE] = enabled }
    }

    suspend fun updateDateFormat(format: AppDateFormat) {
        context.relateYouPrefs.edit { it[Keys.DATE_FORMAT] = format.name }
    }

    suspend fun updateScreenPrivacy(enabled: Boolean) {
        context.relateYouPrefs.edit { it[Keys.SCREEN_PRIVACY] = enabled }
    }

    suspend fun updateAppPinHash(hash: String) {
        context.relateYouPrefs.edit { it[Keys.APP_PIN_HASH] = hash }
    }

    suspend fun updateLanHostEnabled(enabled: Boolean) {
        context.relateYouPrefs.edit { it[Keys.LAN_HOST_ENABLED] = enabled }
    }

    suspend fun updateLanPairingKey(key: String) {
        context.relateYouPrefs.edit { it[Keys.LAN_PAIRING_KEY] = key }
    }

    suspend fun updateLanPeerUrl(url: String) {
        context.relateYouPrefs.edit { it[Keys.LAN_PEER_URL] = url }
    }

    suspend fun updateLanDeviceId(deviceId: String) {
        context.relateYouPrefs.edit { it[Keys.LAN_DEVICE_ID] = deviceId }
    }

    suspend fun recordLanSyncSuccess(timestampMillis: Long, backupId: String) {
        context.relateYouPrefs.edit {
            it[Keys.LAN_LAST_SYNC_MILLIS] = timestampMillis
            it[Keys.LAN_LAST_BACKUP_ID] = backupId
        }
    }
}
