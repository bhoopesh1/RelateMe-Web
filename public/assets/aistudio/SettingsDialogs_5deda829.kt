package com.example.ui.components

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SyncProblem
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.example.core.LocalCryptoHelper
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.BackupImportPreview
import com.example.data.local.SyncConflictEntity
import com.example.domain.i18n.KinshipTerminologyCatalog
import com.example.domain.i18n.LanguageRegistry
import com.example.domain.model.AppDateFormat
import com.example.domain.model.AppThemePalette
import com.example.domain.model.ConnectionStyleConfig
import com.example.domain.model.ConnectionStyleSpec
import com.example.domain.model.CustomRelationTemplate
import com.example.domain.model.EdgeColorToken
import com.example.domain.model.EdgeLineStyle
import com.example.domain.model.FamilySpace
import com.example.domain.model.Invitation
import com.example.domain.model.RelationshipType
import com.example.domain.model.SpaceHelper
import com.example.domain.model.ThemeMode
import com.example.domain.model.VisualMode
import com.example.ui.theme.LocalAdaptiveScreenMetrics
import com.example.ui.theme.responsiveDialogModifier

internal data class ConnectionPresetSeed(
    val templateName: String,
    val forwardLabel: String,
    val inverseLabel: String,
    val symmetric: Boolean,
    val category: String,
    val color: EdgeColorToken,
    val style: EdgeLineStyle,
)

internal val BUILTIN_CONNECTION_PRESETS = listOf(
    ConnectionPresetSeed("Best Friend", "Best Friend", "Best Friend", true, "Friends", EdgeColorToken.TEAL, EdgeLineStyle.GLOW),
    ConnectionPresetSeed("Godparent & Godchild", "Godparent", "Godchild", false, "Ceremonial", EdgeColorToken.GOLD, EdgeLineStyle.DOUBLE),
    ConnectionPresetSeed("Chosen Sibling", "Chosen Sibling", "Chosen Sibling", true, "Chosen Family", EdgeColorToken.CORAL, EdgeLineStyle.WAVE),
    ConnectionPresetSeed("Mentor / Guide", "Mentor", "Mentee", false, "Community", EdgeColorToken.PURPLE, EdgeLineStyle.ARROW),
    ConnectionPresetSeed("Distant Relative", "Distant Relative", "Distant Relative", true, "Distant Kin", EdgeColorToken.SLATE, EdgeLineStyle.DASH_DOT),
    ConnectionPresetSeed("Business Partner", "Business Partner", "Business Partner", true, "Work", EdgeColorToken.NAVY, EdgeLineStyle.DOUBLE),
    ConnectionPresetSeed("Neighbor", "Neighbor", "Neighbor", true, "Community", EdgeColorToken.EMERALD, EdgeLineStyle.DOTTED),
    ConnectionPresetSeed("Caretaker / Support", "Caretaker", "In Care Of", false, "Support", EdgeColorToken.ROSE, EdgeLineStyle.ARROW)
)

@Composable
fun SpacesSettingsDialog(
    spaces: List<FamilySpace>,
    activeSpaceId: String,
    onCreateAlternateSpace: () -> Unit,
    onSwitchSpace: (String) -> Unit,
    onDeleteSpaceRequest: (FamilySpace) -> Unit,
    onOpenSpacesManager: () -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Spaces & Alternate Boards",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onCreateAlternateSpace()
                    },
                    modifier = Modifier.testTag("settings_create_alternate_space_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New Space")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Keep friends and distant relatives in separate spaces. Unconnected people appear as standalone blocks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                spaces.forEach { sp ->
                    val isActive = sp.id == activeSpaceId
                    val isAlt = SpaceHelper.isAlternateSpace(sp)
                    Surface(
                        color = if (isActive) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSwitchSpace(sp.id)
                                onDismiss()
                            }
                            .testTag("settings_space_${sp.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = sp.spaceName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isAlt) "Alternate Space • Friends & Custom Blocks" else "Primary Family Space",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isActive) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primary,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = "Active",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            } else {
                                TextButton(onClick = {
                                    onSwitchSpace(sp.id)
                                    onDismiss()
                                }) { Text("Switch") }
                            }
                            if (isAlt) {
                                IconButton(
                                    onClick = { onDeleteSpaceRequest(sp) },
                                    modifier = Modifier.testTag("settings_delete_space_${sp.id}")
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete ${sp.spaceName}",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
                if (spaces.size > 1) {
                    TextButton(
                        onClick = {
                            onDismiss()
                            onOpenSpacesManager()
                        },
                        modifier = Modifier.testTag("settings_open_spaces_manager_button")
                    ) {
                        Text("Open Full Spaces Manager")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun SyncSettingsDialog(
    pendingCount: Int,
    conflicts: List<SyncConflictEntity>,
    invitations: List<Invitation>,
    lastInviteSecret: String?,
    onRevokeInvite: (String) -> Unit,
    onDismissConflict: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = if (conflicts.isNotEmpty()) Icons.Filled.SyncProblem else Icons.Filled.CloudDone,
                    contentDescription = null,
                    tint = if (conflicts.isNotEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                )
                Text("Sync & Collaboration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Status Overview", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = "Pending offline edits: $pendingCount\nVersion conflicts: ${conflicts.size}\nActive invitations: ${invitations.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!lastInviteSecret.isNullOrBlank()) {
                    var revealInvite by remember(lastInviteSecret) { mutableStateOf(false) }
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Private Invite Code",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.78f)
                                )
                                Text(
                                    text = if (revealInvite) lastInviteSecret else "••••-••••-••••-••••-${lastInviteSecret.takeLast(4)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            IconButton(
                                onClick = { revealInvite = !revealInvite },
                                modifier = Modifier.testTag("toggle_reveal_invite_code")
                            ) {
                                Icon(
                                    imageVector = if (revealInvite) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (revealInvite) "Hide code" else "Reveal code"
                                )
                            }
                        }
                    }
                }
                if (invitations.isNotEmpty()) {
                    Text("Invitations", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    invitations.forEach { inv ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("${inv.role} invite (${inv.status})", style = MaterialTheme.typography.bodySmall)
                                if (inv.status == "PENDING") {
                                    TextButton(onClick = { onRevokeInvite(inv.id) }) { Text("Revoke") }
                                }
                            }
                        }
                    }
                }
                conflicts.forEach { conflict ->
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("${conflict.entityTitle}: ${conflict.remoteSummary}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            Text(conflict.localSummary, style = MaterialTheme.typography.labelSmall)
                            TextButton(onClick = { onDismissConflict(conflict.id) }) { Text("Acknowledge Remote Version") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun LanguagePickerDialog(
    title: String,
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    var filterText by remember { mutableStateOf("") }
    val filtered = remember(filterText) {
        val q = filterText.trim().lowercase()
        if (q.isEmpty()) LanguageRegistry.allLanguages
        else LanguageRegistry.allLanguages.filter {
            it.englishName.lowercase().contains(q) ||
                it.nativeName.lowercase().contains(q) ||
                it.code.lowercase().contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier().imePadding(),
        title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = filterText,
                    onValueChange = { filterText = it },
                    placeholder = { Text("Search 25 languages...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = if (filterText.isNotEmpty()) {
                        {
                            IconButton(onClick = { filterText = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(filtered, key = { it.code }) { lang ->
                        val isSelected = lang.code == selectedCode
                        val pct = KinshipTerminologyCatalog.completenessPercentForLanguage(lang.code)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    onSelect(lang.code)
                                    onDismiss()
                                }
                                .padding(horizontal = 6.dp, vertical = 6.dp)
                        ) {
                            RadioButton(selected = isSelected, onClick = {
                                onSelect(lang.code)
                                onDismiss()
                            })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${lang.englishName} (${lang.nativeName})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                                Text(
                                    text = "$pct% kinship coverage",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun RegionPickerDialog(
    selectedRegionCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Regional Cultural Tradition", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LanguageRegistry.regionalProfiles.forEach { profile ->
                    val isSelected = profile.code == selectedRegionCode
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelect(profile.code)
                                onDismiss()
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)
                        ) {
                            RadioButton(selected = isSelected, onClick = {
                                onSelect(profile.code)
                                onDismiss()
                            })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                )
                                Text(
                                    text = profile.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun ThemeModePickerDialog(
    selectedMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Theme Brightness", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ThemeMode.entries.forEach { mode ->
                    val isSelected = selectedMode == mode
                    Surface(
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else Color.Transparent,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelect(mode)
                                onDismiss()
                            }
                            .testTag("settings_theme_mode_${mode.name}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            RadioButton(selected = isSelected, onClick = {
                                onSelect(mode)
                                onDismiss()
                            })
                            Text(
                                text = mode.displayLabel,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun ColorPalettePickerDialog(
    selectedPalette: AppThemePalette,
    onSelect: (AppThemePalette) -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Choose Color Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AppThemePalette.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { palette ->
                            val isSelected = selectedPalette == palette
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        onSelect(palette)
                                        onDismiss()
                                    }
                                    .testTag("settings_theme_palette_${palette.name}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            listOf(
                                                palette.previewPrimaryHex,
                                                palette.previewSecondaryHex,
                                                palette.previewTertiaryHex
                                            ).forEach { hex ->
                                                Box(
                                                    modifier = Modifier
                                                        .size(14.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(hex))
                                                )
                                            }
                                        }
                                        if (isSelected) {
                                            Icon(
                                                Icons.Filled.CheckCircle,
                                                contentDescription = "Selected theme",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = palette.displayLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = palette.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun DateFormatPickerDialog(
    selectedFormat: AppDateFormat,
    onSelect: (AppDateFormat) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Date Format", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Used for birthdays, anniversaries, death dates, and memories across the app.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppDateFormat.entries.forEach { fmt ->
                    val selected = selectedFormat == fmt
                    Surface(
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                        },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelect(fmt)
                                onDismiss()
                            }
                            .testTag("settings_date_format_${fmt.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = fmt.patternLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = fmt.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = fmt.example,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            if (selected) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = "Selected date format",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun VisualStylePickerDialog(
    selectedMode: VisualMode,
    onSelect: (VisualMode) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Tree & Star Visualization Style", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Switch between Classic Tree, Network Ring, and Star Orbit.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                VisualMode.entries.forEach { mode ->
                    val selected = selectedMode == mode
                    val modeIcon = when (mode) {
                        VisualMode.TRADITIONAL_TREE -> Icons.Filled.AccountTree
                        VisualMode.NETWORK_GRAPH -> Icons.Filled.Hub
                        VisualMode.STAR_ORBIT -> Icons.Filled.AutoAwesome
                    }
                    Surface(
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                onSelect(mode)
                                onDismiss()
                            }
                            .testTag("settings_visual_mode_${mode.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                shape = CircleShape,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = modeIcon,
                                        contentDescription = null,
                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mode.displayLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = mode.description,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = "Selected tree style",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun ConnectionFormsSheetDialog(
    connectionStyleConfig: ConnectionStyleConfig,
    customTemplates: List<CustomRelationTemplate>,
    onResetStyles: () -> Unit,
    onEditBuiltInType: (RelationshipType) -> Unit,
    onEditNonBioStyle: () -> Unit,
    onQuickAddPreset: (
        templateName: String,
        forwardLabel: String,
        inverseLabel: String,
        symmetric: Boolean,
        categoryTag: String,
        colorToken: EdgeColorToken,
        lineStyle: EdgeLineStyle,
    ) -> Unit,
    onNewFormClick: () -> Unit,
    onEditFormClick: (CustomRelationTemplate) -> Unit,
    onDeleteFormClick: (CustomRelationTemplate) -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    val availablePresets = remember(customTemplates) {
        val existingNames = customTemplates.map { it.forwardLabel.lowercase() }.toSet()
        BUILTIN_CONNECTION_PRESETS.filter { it.forwardLabel.lowercase() !in existingNames }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Connection Forms & Lines",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = onResetStyles,
                    modifier = Modifier.testTag("settings_reset_connection_styles_button")
                ) { Text("Reset") }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                RelationshipType.entries.forEach { rType ->
                    val spec = connectionStyleConfig.specFor(rType)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onEditBuiltInType(rType) }
                            .testTag("settings_connection_type_${rType.name}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ConnectionStylePreviewLine(
                                color = Color(spec.colorToken.hex),
                                lineStyle = spec.lineStyle
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rType.displayLabel, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = "${spec.lineStyle.displayLabel} • ${spec.colorToken.displayLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onEditBuiltInType(rType) },
                                modifier = Modifier.testTag("settings_edit_connection_style_${rType.name}")
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit ${rType.displayLabel} style", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onEditNonBioStyle() }
                        .testTag("settings_connection_non_bio_style")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ConnectionStylePreviewLine(
                            color = MaterialTheme.colorScheme.secondary,
                            lineStyle = connectionStyleConfig.nonBioOverrideStyle
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Step / Adoptive / Divorced", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "Line form: ${connectionStyleConfig.nonBioOverrideStyle.displayLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = onEditNonBioStyle,
                            modifier = Modifier.testTag("settings_edit_non_bio_style_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit non-biological line form", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Custom Forms (${customTemplates.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = onNewFormClick,
                        modifier = Modifier.testTag("settings_add_connection_form_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Form")
                    }
                }

                if (availablePresets.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        availablePresets.forEach { preset ->
                            AssistChip(
                                onClick = {
                                    onQuickAddPreset(
                                        preset.templateName,
                                        preset.forwardLabel,
                                        preset.inverseLabel,
                                        preset.symmetric,
                                        preset.category,
                                        preset.color,
                                        preset.style
                                    )
                                },
                                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                label = { Text("${preset.forwardLabel} (${preset.style.displayLabel})") }
                            )
                        }
                    }
                }

                if (customTemplates.isEmpty()) {
                    Text(
                        text = "No saved connection forms in this space yet. Tap a preset above or New Form.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    customTemplates.forEach { tpl ->
                        val tplColor = EdgeColorToken.safeValueOf(tpl.colorToken)
                        val tplStyle = EdgeLineStyle.safeValueOf(tpl.lineStyle)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_template_${tpl.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ConnectionStylePreviewLine(
                                    color = Color(tplColor.hex),
                                    lineStyle = tplStyle
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tpl.templateName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    val pairText = if (tpl.symmetric) tpl.forwardLabel else "${tpl.forwardLabel} ↔ ${tpl.inverseLabel}"
                                    Text(
                                        text = "$pairText • ${tpl.categoryTag} • ${tplStyle.displayLabel}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { onEditFormClick(tpl) },
                                    modifier = Modifier.testTag("settings_edit_template_${tpl.id}")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit ${tpl.templateName}", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(
                                    onClick = { onDeleteFormClick(tpl) },
                                    modifier = Modifier.testTag("settings_delete_template_${tpl.id}")
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${tpl.templateName}", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun ComparisonLanguagesDialog(
    comparisonLangs: List<String>,
    onApply: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    val selected = remember { mutableStateListOf<String>().apply { addAll(comparisonLangs) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Comparison Languages", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)) {
                items(LanguageRegistry.allLanguages, key = { it.code }) { lang ->
                    val checked = lang.code in selected
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { if (checked) selected.remove(lang.code) else selected.add(lang.code) }
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { if (it) selected.add(lang.code) else selected.remove(lang.code) })
                        Text("${lang.englishName} (${lang.nativeName}) — ${KinshipTerminologyCatalog.completenessPercentForLanguage(lang.code)}%")
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onApply(selected.toList())
                onDismiss()
            }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ExportBackupDialog(
    exportJsonOutput: String,
    onRegenerateWithPassphrase: (String) -> Unit = {},
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    var passphrase by remember { mutableStateOf("") }
    val isCurrentlyEncrypted = remember(exportJsonOutput) {
        LocalCryptoHelper.isEncryptedBackupEnvelope(exportJsonOutput)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier().imePadding(),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    imageVector = Icons.Filled.Lock,
                    contentDescription = null,
                    tint = if (isCurrentlyEncrypted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isCurrentlyEncrypted) "Encrypted Backup Ready" else "Export Family Backup",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Backup Passphrase (6+ chars, recommended)") },
                    placeholder = { Text("Protect export with AES-256 encryption") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("backup_export_passphrase_input"),
                    trailingIcon = {
                        if (passphrase.trim().length >= 6) {
                            TextButton(
                                onClick = { onRegenerateWithPassphrase(passphrase.trim()) },
                                modifier = Modifier.testTag("encrypt_backup_button")
                            ) {
                                Text("Encrypt")
                            }
                        }
                    }
                )
                if (isCurrentlyEncrypted) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "AES-256-GCM sealed. Cannot be opened without your passphrase.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = exportJsonOutput,
                    onValueChange = {},
                    readOnly = true,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp, max = 210.dp)
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(
                        Intent.EXTRA_SUBJECT,
                        if (isCurrentlyEncrypted) "Relate-Me Encrypted Backup" else "Relate-Me Family Backup"
                    )
                    putExtra(Intent.EXTRA_TEXT, exportJsonOutput)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Share Relate-Me Backup"))
            }) { Text(if (isCurrentlyEncrypted) "Share Sealed" else "Share JSON") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun ImportBackupDialog(
    importPreview: BackupImportPreview?,
    onPreviewImportJson: (String, String) -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    var rawJson by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }
    val needsPassphrase = remember(rawJson) { LocalCryptoHelper.isEncryptedBackupEnvelope(rawJson) }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier().imePadding(),
        title = { Text("Import Family Backup", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = rawJson,
                    onValueChange = { rawJson = it },
                    label = { Text("Paste Relate-Me Backup JSON") },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 110.dp, max = 180.dp)
                )
                if (needsPassphrase) {
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text("Backup Passphrase *") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("backup_import_passphrase_input")
                    )
                }
                if (importPreview != null) {
                    Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(10.dp)) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Validated: ${importPreview.newTreeCount} tree(s), ${importPreview.newPersonCount} people, ${importPreview.newRelationshipCount} links",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (importPreview.duplicatePersonNames.isNotEmpty()) {
                                Text(
                                    text = "Duplicate check: matches existing ${importPreview.duplicatePersonNames.joinToString()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (importPreview == null) {
                Button(
                    enabled = rawJson.isNotBlank() && (!needsPassphrase || passphrase.isNotBlank()),
                    onClick = { onPreviewImportJson(rawJson, passphrase) }
                ) {
                    Text(if (needsPassphrase) "Decrypt & Check" else "Validate & Check")
                }
            } else {
                Button(onClick = onConfirmImport) { Text("Import Now") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditBuiltInConnectionStyleDialog(
    targetType: RelationshipType,
    currentSpec: ConnectionStyleSpec,
    onApply: (ConnectionStyleSpec) -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    var pickedStyle by remember(targetType) { mutableStateOf(currentSpec.lineStyle) }
    var pickedColor by remember(targetType) { mutableStateOf(currentSpec.colorToken) }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Edit ${targetType.displayLabel} Style") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Preview:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    ConnectionStylePreviewLine(color = Color(pickedColor.hex), lineStyle = pickedStyle)
                }
                Text("Line Color:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    EdgeColorToken.entries.forEach { ct ->
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(ct.hex))
                                .border(
                                    width = if (pickedColor == ct) 2.5.dp else 1.dp,
                                    color = if (pickedColor == ct) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { pickedColor = ct }
                        )
                    }
                }
                Text("Connection Form:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EdgeLineStyle.entries.forEach { ls ->
                        FilterChip(
                            selected = pickedStyle == ls,
                            onClick = { pickedStyle = ls },
                            label = { Text(ls.displayLabel) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApply(ConnectionStyleSpec(pickedStyle, pickedColor)) }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditNonBioConnectionStyleDialog(
    currentStyle: EdgeLineStyle,
    onApply: (EdgeLineStyle) -> Unit,
    onDismiss: () -> Unit,
) {
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    var pickedStyle by remember { mutableStateOf(currentStyle) }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Step / Adoptive / Divorced Form") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Preview:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    ConnectionStylePreviewLine(
                        color = MaterialTheme.colorScheme.secondary,
                        lineStyle = pickedStyle
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    EdgeLineStyle.entries.forEach { ls ->
                        FilterChip(
                            selected = pickedStyle == ls,
                            onClick = { pickedStyle = ls },
                            label = { Text(ls.displayLabel) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onApply(pickedStyle) }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConnectionFormTemplateEditorDialog(
    existing: CustomRelationTemplate?,
    onSave: (
        templateName: String,
        forwardLabel: String,
        inverseLabel: String,
        symmetric: Boolean,
        categoryTag: String,
        colorToken: EdgeColorToken,
        lineStyle: EdgeLineStyle,
    ) -> Unit,
    onDismiss: () -> Unit,
) {
    var tplName by remember(existing?.id) { mutableStateOf(existing?.templateName.orEmpty()) }
    var fwdLabel by remember(existing?.id) { mutableStateOf(existing?.forwardLabel.orEmpty()) }
    var invLabel by remember(existing?.id) { mutableStateOf(existing?.inverseLabel.orEmpty()) }
    var symmetric by remember(existing?.id) { mutableStateOf(existing?.symmetric ?: true) }
    var categoryTag by remember(existing?.id) { mutableStateOf(existing?.categoryTag ?: "Custom") }
    var colorToken by remember(existing?.id) { mutableStateOf(EdgeColorToken.safeValueOf(existing?.colorToken)) }
    var lineStyle by remember(existing?.id) { mutableStateOf(EdgeLineStyle.safeValueOf(existing?.lineStyle)) }

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier().imePadding(),
        title = { Text(if (existing == null) "New Connection Form" else "Edit Connection Form") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = adaptiveMetrics.dialogMaxBodyHeight),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = tplName,
                        onValueChange = { tplName = it },
                        label = { Text("Form Name *") },
                        placeholder = { Text("e.g. Childhood Friend, Godparent") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth().testTag("settings_template_name_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = fwdLabel,
                        onValueChange = { fwdLabel = it },
                        label = { Text("Forward Label (A → B) *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth().testTag("settings_template_forward_input")
                    )
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Same label both directions")
                        Switch(checked = symmetric, onCheckedChange = { symmetric = it })
                    }
                    if (!symmetric) {
                        OutlinedTextField(
                            value = invLabel,
                            onValueChange = { invLabel = it },
                            label = { Text("Reverse Label (B → A)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier.fillMaxWidth().testTag("settings_template_inverse_input")
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = categoryTag,
                        onValueChange = { categoryTag = it },
                        label = { Text("Category") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Line Preview:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        ConnectionStylePreviewLine(color = Color(colorToken.hex), lineStyle = lineStyle)
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        EdgeColorToken.entries.forEach { ct ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(ct.hex))
                                    .border(
                                        width = if (colorToken == ct) 2.5.dp else 1.dp,
                                        color = if (colorToken == ct) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { colorToken = ct }
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        EdgeLineStyle.entries.forEach { ls ->
                            FilterChip(
                                selected = lineStyle == ls,
                                onClick = { lineStyle = ls },
                                label = { Text(ls.displayLabel) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = tplName.isNotBlank() && fwdLabel.isNotBlank(),
                onClick = {
                    onSave(
                        tplName.trim(),
                        fwdLabel.trim(),
                        if (symmetric) fwdLabel.trim() else invLabel.trim().ifBlank { fwdLabel.trim() },
                        symmetric,
                        categoryTag.trim().ifBlank { "Custom" },
                        colorToken,
                        lineStyle
                    )
                },
                modifier = Modifier.testTag("settings_save_template_button")
            ) { Text("Save Form") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SetAppPinDialog(
    isUpdatingExisting: Boolean,
    onSavePin: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    val digitsOnlyPin = pin.filter { it.isDigit() }.take(8)
    val digitsOnlyConfirm = confirmPin.filter { it.isDigit() }.take(8)
    val isValid = digitsOnlyPin.length in 4..8 && digitsOnlyPin == digitsOnlyConfirm

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier().imePadding(),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (isUpdatingExisting) "Change App PIN" else "Set App Security PIN",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Locks Relate-Me whenever you leave or reopen the app. Verified with salted PBKDF2-HMAC-SHA256.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = digitsOnlyPin,
                    onValueChange = { pin = it.filter { c -> c.isDigit() }.take(8) },
                    label = { Text("Enter 4-8 digit PIN *") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("app_pin_input")
                )
                OutlinedTextField(
                    value = digitsOnlyConfirm,
                    onValueChange = { confirmPin = it.filter { c -> c.isDigit() }.take(8) },
                    label = { Text("Confirm PIN *") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("app_pin_confirm_input")
                )
                if (digitsOnlyConfirm.isNotEmpty() && digitsOnlyPin != digitsOnlyConfirm) {
                    Text(
                        text = "PINs do not match yet.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = isValid,
                onClick = {
                    onSavePin(digitsOnlyPin)
                    onDismiss()
                },
                modifier = Modifier.testTag("save_app_pin_button")
            ) { Text("Save PIN") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SecurityOverviewDialog(
    appLockEnabled: Boolean,
    screenPrivacyEnabled: Boolean,
    isGuestMode: Boolean,
    onDismiss: () -> Unit,
) {
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    val items = listOf(
        "Hardware Keystore AES-256-GCM" to "Private phone numbers, emails, notes, memories & lending notes are encrypted on-device before SQLite storage.",
        "Cloud Space Isolation & App Check" to "Every cloud document requires verified parent space membership, owner-only member management, and Firebase App Check verification.",
        "HTTPS-Only & Signed-Out Wipe" to "Cleartext HTTP traffic is blocked system-wide, Android backups are disabled, and cached cloud records wipe automatically on sign-out.",
        "App PIN & Screen Shield" to "App PIN Lock: ${if (appLockEnabled) "ON" else "OFF (enable above)"} • Screen Privacy Shield: ${if (screenPrivacyEnabled) "ON" else "OFF"} • Mode: ${if (isGuestMode) "Offline Vault" else "Cloud + Encrypted Cache"}"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("Security Protections", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items.forEach { (title, desc) ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

