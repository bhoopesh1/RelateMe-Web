package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatTextdirectionRToL
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CompareArrows
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.BackupImportPreview
import com.example.domain.i18n.KinshipTerminologyCatalog
import com.example.domain.i18n.LanguageRegistry
import com.example.domain.model.AppDateFormat
import com.example.domain.model.AppThemePalette
import com.example.domain.model.ConnectionStyleConfig
import com.example.domain.model.CustomRelationTemplate
import com.example.domain.model.EdgeColorToken
import com.example.domain.model.EdgeLineStyle
import com.example.domain.model.FamilySpace
import com.example.domain.model.RelationshipType
import com.example.domain.model.ThemeMode
import com.example.domain.model.VisualMode
import com.example.ui.components.ColorPalettePickerDialog
import com.example.ui.components.ComparisonLanguagesDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.ConnectionFormTemplateEditorDialog
import com.example.ui.components.ConnectionFormsSheetDialog
import com.example.ui.components.DateFormatPickerDialog
import com.example.ui.components.EditBuiltInConnectionStyleDialog
import com.example.ui.components.EditNonBioConnectionStyleDialog
import com.example.ui.components.ExportBackupDialog
import com.example.ui.components.ImportBackupDialog
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.RegionPickerDialog
import com.example.ui.components.SecurityOverviewDialog
import com.example.ui.components.SetAppPinDialog
import com.example.ui.components.SpacesSettingsDialog
import com.example.ui.components.SyncSettingsDialog
import com.example.data.lansync.LanSyncUiState
import com.example.ui.components.ThemeModePickerDialog
import com.example.ui.components.VisualStylePickerDialog
import com.example.ui.viewmodel.WorkspaceData

@Composable
fun ProfileAndSettingsScreen(
    data: WorkspaceData,
    primaryLang: String,
    secondaryLang: String,
    comparisonLangs: List<String>,
    regionCode: String,
    themeMode: ThemeMode,
    themePalette: AppThemePalette = AppThemePalette.HERITAGE_NAVY,
    dateFormat: AppDateFormat = AppDateFormat.DD_MM_YYYY,
    visualMode: VisualMode = VisualMode.TRADITIONAL_TREE,
    connectionStyleConfig: ConnectionStyleConfig = ConnectionStyleConfig(),
    rtlPreviewEnabled: Boolean,
    screenPrivacyEnabled: Boolean = false,
    appLockEnabled: Boolean = false,
    exportJsonOutput: String?,
    importPreview: BackupImportPreview?,
    lastInviteSecret: String?,
    onUpdateLanguages: (String, String, List<String>, String) -> Unit,
    onUpdateTheme: (ThemeMode, AppThemePalette, Boolean) -> Unit,
    onUpdateDateFormat: (AppDateFormat) -> Unit = {},
    onToggleScreenPrivacy: (Boolean) -> Unit = {},
    onSetAppPin: (String) -> Unit = {},
    onDisableAppPin: () -> Unit = {},
    onLockAppNow: () -> Unit = {},
    onVisualModeChange: (VisualMode) -> Unit = {},
    onUpdateConnectionStyles: (ConnectionStyleConfig) -> Unit = {},
    onSaveOrUpdateCustomTemplate: (
        existing: CustomRelationTemplate?,
        templateName: String,
        forwardLabel: String,
        inverseLabel: String,
        symmetric: Boolean,
        categoryTag: String,
        colorToken: EdgeColorToken,
        lineStyle: EdgeLineStyle,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteCustomTemplate: (String) -> Unit = {},
    onExportJson: (String) -> Unit,
    onClearExportJson: () -> Unit,
    onPreviewImportJson: (String, String) -> Unit,
    onConfirmImport: () -> Unit,
    onCancelImport: () -> Unit,
    onRevokeInvite: (String) -> Unit,
    onDismissConflict: (String) -> Unit,
    onSignOut: () -> Unit,
    onSignInToSync: () -> Unit = {},
    onOpenSpacesManager: () -> Unit = {},
    onCreateAlternateSpace: () -> Unit = {},
    onSwitchSpace: (String) -> Unit = {},
    onDeleteAlternateSpace: (String) -> Unit = {},
    lanSyncState: LanSyncUiState = LanSyncUiState(),
    onOpenLanSync: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var settingsQuery by remember { mutableStateOf("") }

    var showSpacesDialog by remember { mutableStateOf(false) }
    var showSyncDialog by remember { mutableStateOf(false) }
    var showPrimaryLangDialog by remember { mutableStateOf(false) }
    var showSecondaryLangDialog by remember { mutableStateOf(false) }
    var showRegionDialog by remember { mutableStateOf(false) }
    var showComparisonDialog by remember { mutableStateOf(false) }
    var showThemeModeDialog by remember { mutableStateOf(false) }
    var showPaletteDialog by remember { mutableStateOf(false) }
    var showDateFormatDialog by remember { mutableStateOf(false) }
    var showVisualModeDialog by remember { mutableStateOf(false) }
    var showConnectionFormsDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var showSetPinDialog by remember { mutableStateOf(false) }
    var showSecurityOverviewDialog by remember { mutableStateOf(false) }

    var editingBuiltInType by remember { mutableStateOf<RelationshipType?>(null) }
    var editingNonBioStyle by remember { mutableStateOf(false) }
    var showTemplateEditorDialog by remember { mutableStateOf(false) }
    var editingTemplate by remember { mutableStateOf<CustomRelationTemplate?>(null) }
    var pendingDeleteSpace by remember { mutableStateOf<FamilySpace?>(null) }
    var pendingDeleteTemplate by remember { mutableStateOf<CustomRelationTemplate?>(null) }

    val primaryInfo = remember(primaryLang) { LanguageRegistry.byCode(primaryLang) }
    val secondaryInfo = remember(secondaryLang) { LanguageRegistry.byCode(secondaryLang) }
    val regionProfile = remember(regionCode) {
        LanguageRegistry.regionalProfiles.firstOrNull { it.code == regionCode }
            ?: LanguageRegistry.regionalProfiles.first()
    }
    val q = settingsQuery.trim().lowercase()
    fun matches(vararg keywords: String): Boolean =
        q.isEmpty() || keywords.any { it.lowercase().contains(q) }

    val showWorkspaceGroup = matches("space", "spaces", "board", "alternate", "sync", "offline", "invite", "collaboration", "cloud", "lan", "wifi", "desktop", "hotspot", "8765")
    val showLanguageGroup = matches("language", "languages", "primary", "secondary", "region", "tradition", "culture", "tamil", "english", "comparison")
    val showAppearanceGroup = matches("theme", "appearance", "dark", "light", "system", "brightness", "color", "palette", "date", "format", "rtl", "arabic", "urdu")
    val showTreeGroup = matches("tree", "star", "orbit", "network", "visual", "connection", "line", "style", "custom", "form", "link")
    val showSecurityGroup = matches("security", "privacy", "screenshot", "screen", "shield", "encrypt", "encryption", "lock", "pin", "passcode", "protection")
    val showBackupGroup = matches("backup", "json", "export", "import", "restore", "save", "share")

    val listState = rememberLazyListState()
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val activeTreeCount = remember(data.trees) { data.trees.count { !it.archived } }
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "settings_top_header", contentType = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = settingsQuery,
                        onValueChange = { settingsQuery = it },
                        placeholder = { Text("Search settings (theme, language, date, backup...)") },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        trailingIcon = if (settingsQuery.isNotEmpty()) {
                            {
                                IconButton(onClick = { settingsQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                }
                            }
                        } else null,
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_search_input")
                    )
                }
            }

            // Compact Profile / Account Card
            if (q.isEmpty() || matches("account", "profile", "guest", "google", "sign", "space")) {
                item(key = "settings_account_card", contentType = "account_card") {
                    val displayName = if (data.isGuestMode) "Guest Mode" else data.userProfile.displayName.ifBlank { "Family Member" }
                    val initials = remember(displayName) {
                        displayName.split(" ")
                            .filter { it.isNotBlank() }
                            .take(2)
                            .joinToString("") { it.first().uppercase() }
                            .ifBlank { "U" }
                    }
                    val cardPrimary = MaterialTheme.colorScheme.primaryContainer
                    val cardSurface = MaterialTheme.colorScheme.surface
                    val accountGradient = remember(cardPrimary, cardSurface) {
                        Brush.linearGradient(
                            colors = listOf(
                                lerp(cardSurface, cardPrimary, 0.45f),
                                cardSurface
                            )
                        )
                    }
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.5.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.78f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(accountGradient)
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (data.isGuestMode) {
                                            Icon(
                                                Icons.Filled.Person,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        } else {
                                            Text(
                                                text = initials,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (data.isGuestMode) {
                                            "Saved privately on this device"
                                        } else {
                                            "Active space: ${data.space.spaceName}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (!data.isGuestMode) {
                                    OutlinedButton(
                                        onClick = onSignOut,
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("sign_out_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Sign Out", maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SettingsStatBadge(value = "$activeTreeCount", label = "Trees", modifier = Modifier.weight(1f))
                                SettingsStatBadge(value = "${data.persons.size}", label = "Members", modifier = Modifier.weight(1f))
                                SettingsStatBadge(value = "${data.events.size}", label = "Events", modifier = Modifier.weight(1f))
                                SettingsStatBadge(value = "${data.memories.size}", label = "Memories", modifier = Modifier.weight(1f))
                            }
                            if (data.isGuestMode) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onSignInToSync,
                                        modifier = Modifier.weight(1f).testTag("guest_upgrade_signin_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sign In to Sync")
                                    }
                                    OutlinedButton(
                                        onClick = onSignOut,
                                        modifier = Modifier.testTag("sign_out_button")
                                    ) {
                                        Text("Exit Guest")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Group 1: Workspace & Sync
            if (showWorkspaceGroup) {
                item(key = "settings_group_workspace") {
                    SettingsSectionGroup(title = "Workspace & Sync") {
                        val showSpaces = matches("space", "spaces", "board", "alternate")
                        val showSync = matches("sync", "offline", "invite", "collaboration", "cloud", "conflict")
                        val showLanSync = matches("lan", "wifi", "desktop", "hotspot", "sync", "8765", "pairing")
                        if (showSpaces) {
                            SettingsRowItem(
                                icon = Icons.Filled.Diversity3,
                                iconTint = MaterialTheme.colorScheme.primary,
                                iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                title = "Spaces & Alternate Boards",
                                subtitle = "${data.space.spaceName} • ${data.spaces.size.coerceAtLeast(1)} space(s)",
                                onClick = { showSpacesDialog = true },
                                testTag = "settings_row_spaces"
                            )
                        }
                        if (showSpaces && showSync) SettingsRowDivider()
                        if (showSync) {
                            val hasIssues = data.conflicts.isNotEmpty()
                            val syncStatus = when {
                                hasIssues -> "${data.conflicts.size} conflict(s) to review"
                                data.pendingMutations.isNotEmpty() -> "${data.pendingMutations.size} pending offline edits"
                                data.invitations.isNotEmpty() -> "Up to date • ${data.invitations.size} invitation(s)"
                                else -> "Up to date • All saved"
                            }
                            SettingsRowItem(
                                icon = if (hasIssues) Icons.Filled.SyncProblem else Icons.Filled.CloudDone,
                                iconTint = if (hasIssues) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                iconBg = if (hasIssues) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                                },
                                title = "Sync & Invitations",
                                subtitle = syncStatus,
                                onClick = { showSyncDialog = true },
                                testTag = "settings_row_sync"
                            )
                        }
                        if ((showSpaces || showSync) && showLanSync) SettingsRowDivider()
                        if (showLanSync) {
                            val lanSubtitle = when {
                                lanSyncState.wsConnected -> "Live channel active • Port ${lanSyncState.hostPort}"
                                lanSyncState.hostRunning && lanSyncState.hostUrl.isNotBlank() -> "Host ready • ${lanSyncState.hostUrl}"
                                lanSyncState.hostRunning -> "Host ready • Port ${lanSyncState.hostPort}"
                                else -> "Sync directly with desktop over Wi-Fi or Hotspot"
                            }
                            SettingsRowItem(
                                icon = Icons.Filled.Wifi,
                                iconTint = if (lanSyncState.hostRunning || lanSyncState.wsConnected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.tertiary
                                },
                                iconBg = if (lanSyncState.hostRunning || lanSyncState.wsConnected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                                } else {
                                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
                                },
                                title = "LAN / Wi-Fi Sync",
                                subtitle = lanSubtitle,
                                onClick = onOpenLanSync,
                                testTag = "settings_row_lan_sync"
                            )
                        }
                    }
                }
            }

            // Group 2: Language & Region
            if (showLanguageGroup) {
                item(key = "settings_group_language") {
                    SettingsSectionGroup(title = "Language & Region") {
                        val rows = listOfNotNull(
                            if (matches("primary", "language", "languages", "english", "tamil")) {
                                @Composable {
                                    SettingsRowItem(
                                        icon = Icons.Filled.Language,
                                        iconTint = MaterialTheme.colorScheme.primary,
                                        iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                        title = "Primary Language",
                                        subtitle = "${primaryInfo.englishName} (${primaryInfo.nativeName}) • ${KinshipTerminologyCatalog.completenessPercentForLanguage(primaryLang)}%",
                                        onClick = { showPrimaryLangDialog = true },
                                        testTag = "settings_row_primary_lang"
                                    )
                                }
                            } else null,
                            if (matches("secondary", "calling", "language", "languages", "english", "tamil")) {
                                @Composable {
                                    SettingsRowItem(
                                        icon = Icons.Filled.Translate,
                                        iconTint = MaterialTheme.colorScheme.secondary,
                                        iconBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                                        title = "Secondary Calling Language",
                                        subtitle = "${secondaryInfo.englishName} (${secondaryInfo.nativeName}) • ${KinshipTerminologyCatalog.completenessPercentForLanguage(secondaryLang)}%",
                                        onClick = { showSecondaryLangDialog = true },
                                        testTag = "settings_row_secondary_lang"
                                    )
                                }
                            } else null,
                            if (matches("region", "tradition", "culture", "cultural")) {
                                @Composable {
                                    SettingsRowItem(
                                        icon = Icons.Filled.Public,
                                        iconTint = MaterialTheme.colorScheme.tertiary,
                                        iconBg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                                        title = "Regional Cultural Tradition",
                                        subtitle = regionProfile.displayName,
                                        onClick = { showRegionDialog = true },
                                        testTag = "settings_row_region"
                                    )
                                }
                            } else null,
                            if (matches("comparison", "compare", "language", "languages")) {
                                @Composable {
                                    SettingsRowItem(
                                        icon = Icons.Filled.CompareArrows,
                                        iconTint = MaterialTheme.colorScheme.primary,
                                        iconBg = MaterialTheme.colorScheme.surfaceVariant,
                                        title = "Comparison Languages",
                                        subtitle = "${comparisonLangs.size} selected",
                                        onClick = { showComparisonDialog = true },
                                        testTag = "settings_row_comparison"
                                    )
                                }
                            } else null
                        )
                        rows.forEachIndexed { idx, rowContent ->
                            if (idx > 0) SettingsRowDivider()
                            rowContent()
                        }
                    }
                }
            }

            // Group 3: Appearance & Display
            if (showAppearanceGroup) {
                item(key = "settings_group_appearance") {
                    SettingsSectionGroup(title = "Appearance & Display") {
                        val rows = listOfNotNull(
                            if (matches("brightness", "theme", "mode", "dark", "light", "system", "appearance")) {
                                @Composable {
                                    SettingsRowItem(
                                        icon = Icons.Filled.Brightness6,
                                        iconTint = MaterialTheme.colorScheme.primary,
                                        iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                        title = "Theme Brightness",
                                        subtitle = themeMode.displayLabel,
                                        onClick = { showThemeModeDialog = true },
                                        testTag = "settings_row_theme_mode"
                                    )
                                }
                            } else null,
                            if (matches("color", "palette", "theme", "appearance")) {
                                @Composable {
                                    SettingsRowItem(
                                        icon = Icons.Filled.Palette,
                                        iconTint = MaterialTheme.colorScheme.secondary,
                                        iconBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                                        title = "Color Theme Palette",
                                        subtitle = themePalette.displayLabel,
                                        trailingContent = {
                                            Row(
                                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(end = 4.dp)
                                            ) {
                                                listOf(
                                                    themePalette.previewPrimaryHex,
                                                    themePalette.previewSecondaryHex,
                                                    themePalette.previewTertiaryHex
                                                ).forEach { hex ->
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(hex))
                                                    )
                                                }
                                            }
                                            Icon(
                                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        onClick = { showPaletteDialog = true },
                                        testTag = "settings_row_palette"
                                    )
                                }
                            } else null,
                            if (matches("date", "format", "dd/mm", "mm/dd", "yyyy")) {
                                @Composable {
                                    SettingsRowItem(
                                        icon = Icons.Filled.CalendarToday,
                                        iconTint = MaterialTheme.colorScheme.tertiary,
                                        iconBg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                                        title = "Date Format",
                                        subtitle = "${dateFormat.patternLabel} (e.g. ${dateFormat.example})",
                                        onClick = { showDateFormatDialog = true },
                                        testTag = "settings_date_format_card"
                                    )
                                }
                            } else null,
                            if (matches("rtl", "arabic", "urdu", "layout", "direction")) {
                                @Composable {
                                    SettingsRowItem(
                                        icon = Icons.AutoMirrored.Filled.FormatTextdirectionRToL,
                                        iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        iconBg = MaterialTheme.colorScheme.surfaceVariant,
                                        title = "RTL Layout Mode",
                                        subtitle = "Right-to-left for Arabic & Urdu",
                                        onClick = { onUpdateTheme(themeMode, themePalette, !rtlPreviewEnabled) },
                                        trailingContent = {
                                            Switch(
                                                checked = rtlPreviewEnabled,
                                                onCheckedChange = { onUpdateTheme(themeMode, themePalette, it) },
                                                modifier = Modifier.testTag("rtl_preview_switch")
                                            )
                                        }
                                    )
                                }
                            } else null
                        )
                        rows.forEachIndexed { idx, rowContent ->
                            if (idx > 0) SettingsRowDivider()
                            rowContent()
                        }
                    }
                }
            }

            // Group 4: Tree & Connections
            if (showTreeGroup) {
                item(key = "settings_group_trees") {
                    SettingsSectionGroup(title = "Family Tree & Connections") {
                        val showStyle = matches("tree", "star", "orbit", "network", "visual", "style")
                        val showForms = matches("connection", "line", "form", "style", "custom", "link")
                        if (showStyle) {
                            SettingsRowItem(
                                icon = Icons.Filled.AutoAwesome,
                                iconTint = MaterialTheme.colorScheme.primary,
                                iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                title = "Tree & Star Visualization",
                                subtitle = visualMode.displayLabel,
                                onClick = { showVisualModeDialog = true },
                                testTag = "settings_tree_styles_card"
                            )
                        }
                        if (showStyle && showForms) SettingsRowDivider()
                        if (showForms) {
                            SettingsRowItem(
                                icon = Icons.Filled.AccountTree,
                                iconTint = MaterialTheme.colorScheme.secondary,
                                iconBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                                title = "Connection Forms & Line Styles",
                                subtitle = "${data.customTemplates.size} custom form(s) • Customize link lines",
                                onClick = { showConnectionFormsDialog = true },
                                testTag = "settings_connection_forms_card"
                            )
                        }
                    }
                }
            }

            // Group 5: Security & Privacy
            if (showSecurityGroup) {
                item(key = "settings_group_security") {
                    SettingsSectionGroup(title = "Security & Privacy") {
                        SettingsRowItem(
                            icon = Icons.Filled.Lock,
                            iconTint = MaterialTheme.colorScheme.primary,
                            iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            title = "App PIN Lock",
                            subtitle = if (appLockEnabled) {
                                "Active • Protected with PBKDF2 PIN"
                            } else {
                                "Require a 4–8 digit PIN to open"
                            },
                            onClick = { showSetPinDialog = true },
                            testTag = "settings_row_app_pin",
                            trailingContent = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (appLockEnabled) {
                                        TextButton(
                                            onClick = { showSetPinDialog = true },
                                            modifier = Modifier.testTag("change_app_pin_button")
                                        ) {
                                            Text("Change")
                                        }
                                    }
                                    Switch(
                                        checked = appLockEnabled,
                                        onCheckedChange = { enabled ->
                                            if (enabled) showSetPinDialog = true else onDisableAppPin()
                                        },
                                        modifier = Modifier.testTag("app_pin_lock_switch")
                                    )
                                }
                            }
                        )
                        if (appLockEnabled) {
                            SettingsRowDivider()
                            SettingsRowItem(
                                icon = Icons.Filled.Lock,
                                iconTint = MaterialTheme.colorScheme.tertiary,
                                iconBg = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                                title = "Lock App Now",
                                subtitle = "Require your PIN immediately",
                                onClick = onLockAppNow,
                                testTag = "lock_app_now_row"
                            )
                        }
                        SettingsRowDivider()
                        SettingsRowItem(
                            icon = Icons.Filled.Security,
                            iconTint = MaterialTheme.colorScheme.primary,
                            iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            title = "Screen Privacy Shield",
                            subtitle = if (screenPrivacyEnabled) {
                                "Blocking screenshots & switcher previews"
                            } else {
                                "Block screenshots & screen recording"
                            },
                            onClick = { onToggleScreenPrivacy(!screenPrivacyEnabled) },
                            trailingContent = {
                                Switch(
                                    checked = screenPrivacyEnabled,
                                    onCheckedChange = onToggleScreenPrivacy,
                                    modifier = Modifier.testTag("screen_privacy_switch")
                                )
                            }
                        )
                        SettingsRowDivider()
                        SettingsRowItem(
                            icon = Icons.Filled.VerifiedUser,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            iconBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                            title = "Security Protections Active",
                            subtitle = "AES-256 vault • App Check • Cloud isolation",
                            onClick = { showSecurityOverviewDialog = true },
                            testTag = "security_overview_row"
                        )
                    }
                }
            }

            // Group 6: Backup & Restore
            if (showBackupGroup) {
                item(key = "settings_group_backup") {
                    SettingsSectionGroup(title = "Backup & Data") {
                        val showExport = matches("export", "backup", "json", "save", "share")
                        val showImport = matches("import", "restore", "backup", "json")
                        if (showExport) {
                            SettingsRowItem(
                                icon = Icons.Filled.Download,
                                iconTint = MaterialTheme.colorScheme.primary,
                                iconBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                title = "Export Encrypted Backup",
                                subtitle = "Save or share trees, profiles & memories",
                                onClick = { onExportJson("") },
                                testTag = "export_backup_button"
                            )
                        }
                        if (showExport && showImport) SettingsRowDivider()
                        if (showImport) {
                            SettingsRowItem(
                                icon = Icons.Filled.Upload,
                                iconTint = MaterialTheme.colorScheme.secondary,
                                iconBg = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                                title = "Restore from Backup",
                                subtitle = "Decrypt & validate a saved backup",
                                onClick = { showImportDialog = true },
                                testTag = "import_backup_button"
                            )
                        }
                    }
                }
            }
        }
    }

    // Focused, Clean Settings Dialogs
    if (showSpacesDialog) {
        SpacesSettingsDialog(
            spaces = data.spaces,
            activeSpaceId = data.space.id,
            onCreateAlternateSpace = onCreateAlternateSpace,
            onSwitchSpace = onSwitchSpace,
            onDeleteSpaceRequest = { pendingDeleteSpace = it },
            onOpenSpacesManager = onOpenSpacesManager,
            onDismiss = { showSpacesDialog = false }
        )
    }

    if (showSyncDialog) {
        SyncSettingsDialog(
            pendingCount = data.pendingMutations.size,
            conflicts = data.conflicts,
            invitations = data.invitations,
            lastInviteSecret = lastInviteSecret,
            onRevokeInvite = onRevokeInvite,
            onDismissConflict = onDismissConflict,
            onDismiss = { showSyncDialog = false }
        )
    }

    if (showPrimaryLangDialog) {
        LanguagePickerDialog(
            title = "Primary Language",
            selectedCode = primaryLang,
            onSelect = { code -> onUpdateLanguages(code, secondaryLang, comparisonLangs, regionCode) },
            onDismiss = { showPrimaryLangDialog = false }
        )
    }

    if (showSecondaryLangDialog) {
        LanguagePickerDialog(
            title = "Secondary Calling Language",
            selectedCode = secondaryLang,
            onSelect = { code -> onUpdateLanguages(primaryLang, code, comparisonLangs, regionCode) },
            onDismiss = { showSecondaryLangDialog = false }
        )
    }

    if (showRegionDialog) {
        RegionPickerDialog(
            selectedRegionCode = regionCode,
            onSelect = { code -> onUpdateLanguages(primaryLang, secondaryLang, comparisonLangs, code) },
            onDismiss = { showRegionDialog = false }
        )
    }

    if (showComparisonDialog) {
        ComparisonLanguagesDialog(
            comparisonLangs = comparisonLangs,
            onApply = { updated -> onUpdateLanguages(primaryLang, secondaryLang, updated, regionCode) },
            onDismiss = { showComparisonDialog = false }
        )
    }

    if (showThemeModeDialog) {
        ThemeModePickerDialog(
            selectedMode = themeMode,
            onSelect = { mode -> onUpdateTheme(mode, themePalette, rtlPreviewEnabled) },
            onDismiss = { showThemeModeDialog = false }
        )
    }

    if (showPaletteDialog) {
        ColorPalettePickerDialog(
            selectedPalette = themePalette,
            onSelect = { palette -> onUpdateTheme(themeMode, palette, rtlPreviewEnabled) },
            onDismiss = { showPaletteDialog = false }
        )
    }

    if (showDateFormatDialog) {
        DateFormatPickerDialog(
            selectedFormat = dateFormat,
            onSelect = onUpdateDateFormat,
            onDismiss = { showDateFormatDialog = false }
        )
    }

    if (showVisualModeDialog) {
        VisualStylePickerDialog(
            selectedMode = visualMode,
            onSelect = onVisualModeChange,
            onDismiss = { showVisualModeDialog = false }
        )
    }

    if (showConnectionFormsDialog) {
        ConnectionFormsSheetDialog(
            connectionStyleConfig = connectionStyleConfig,
            customTemplates = data.customTemplates,
            onResetStyles = { onUpdateConnectionStyles(ConnectionStyleConfig()) },
            onEditBuiltInType = { editingBuiltInType = it },
            onEditNonBioStyle = { editingNonBioStyle = true },
            onQuickAddPreset = { name, fwd, inv, sym, cat, col, style ->
                onSaveOrUpdateCustomTemplate(null, name, fwd, inv, sym, cat, col, style)
            },
            onNewFormClick = {
                editingTemplate = null
                showTemplateEditorDialog = true
            },
            onEditFormClick = { tpl ->
                editingTemplate = tpl
                showTemplateEditorDialog = true
            },
            onDeleteFormClick = { pendingDeleteTemplate = it },
            onDismiss = { showConnectionFormsDialog = false }
        )
    }

    if (!exportJsonOutput.isNullOrBlank()) {
        ExportBackupDialog(
            exportJsonOutput = exportJsonOutput,
            onRegenerateWithPassphrase = { passphrase -> onExportJson(passphrase) },
            onDismiss = onClearExportJson
        )
    }

    if (showSetPinDialog) {
        SetAppPinDialog(
            isUpdatingExisting = appLockEnabled,
            onSavePin = onSetAppPin,
            onDismiss = { showSetPinDialog = false }
        )
    }

    if (showSecurityOverviewDialog) {
        SecurityOverviewDialog(
            appLockEnabled = appLockEnabled,
            screenPrivacyEnabled = screenPrivacyEnabled,
            isGuestMode = data.isGuestMode,
            onDismiss = { showSecurityOverviewDialog = false }
        )
    }

    if (showImportDialog) {
        ImportBackupDialog(
            importPreview = importPreview,
            onPreviewImportJson = onPreviewImportJson,
            onConfirmImport = {
                onConfirmImport()
                showImportDialog = false
            },
            onDismiss = {
                onCancelImport()
                showImportDialog = false
            }
        )
    }

    editingBuiltInType?.let { targetType ->
        EditBuiltInConnectionStyleDialog(
            targetType = targetType,
            currentSpec = connectionStyleConfig.specFor(targetType),
            onApply = { newSpec ->
                onUpdateConnectionStyles(connectionStyleConfig.withSpec(targetType, newSpec))
                editingBuiltInType = null
            },
            onDismiss = { editingBuiltInType = null }
        )
    }

    if (editingNonBioStyle) {
        EditNonBioConnectionStyleDialog(
            currentStyle = connectionStyleConfig.nonBioOverrideStyle,
            onApply = { newStyle ->
                onUpdateConnectionStyles(connectionStyleConfig.copy(nonBioOverrideStyle = newStyle))
                editingNonBioStyle = false
            },
            onDismiss = { editingNonBioStyle = false }
        )
    }

    if (showTemplateEditorDialog) {
        val existing = editingTemplate
        ConnectionFormTemplateEditorDialog(
            existing = existing,
            onSave = { name, fwd, inv, sym, cat, col, style ->
                onSaveOrUpdateCustomTemplate(existing, name, fwd, inv, sym, cat, col, style)
                showTemplateEditorDialog = false
            },
            onDismiss = { showTemplateEditorDialog = false }
        )
    }

    pendingDeleteSpace?.let { sp ->
        ConfirmDeleteDialog(
            title = "Delete \"${sp.spaceName}\"?",
            message = "This removes this alternate space and its people, blocks, and custom links. Your primary family space stays safe.",
            confirmLabel = "Delete Space",
            confirmTestTag = "confirm_settings_delete_space_button",
            onConfirm = { onDeleteAlternateSpace(sp.id) },
            onDismiss = { pendingDeleteSpace = null }
        )
    }

    pendingDeleteTemplate?.let { tpl ->
        ConfirmDeleteDialog(
            title = "Delete \"${tpl.templateName}\"?",
            message = "This removes this custom connection form template from your presets. Existing links already on the tree are kept.",
            confirmLabel = "Delete Form",
            confirmTestTag = "confirm_settings_delete_template_button",
            onConfirm = { onDeleteCustomTemplate(tpl.id) },
            onDismiss = { pendingDeleteTemplate = null }
        )
    }
}

@Composable
private fun SettingsSectionGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            elevation = CardDefaults.cardElevation(defaultElevation = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) 0.dp else 1.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
private fun SettingsStatBadge(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 6.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 62.dp, end = 14.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
    )
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String? = null,
    trailingContent: (@Composable () -> Unit)? = null,
) {
    val rowMod = Modifier
        .fillMaxWidth()
        .defaultMinSize(minHeight = 58.dp)
        .clickable(onClick = onClick)
        .let { if (testTag != null) it.testTag(testTag) else it }
    Row(
        modifier = rowMod.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = iconBg,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (trailingContent != null) {
            trailingContent()
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
