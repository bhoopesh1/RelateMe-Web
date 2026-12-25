package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.lansync.LanConnectionState
import com.example.data.lansync.LanSyncUiState
import com.example.data.lansync.PreSyncBackupMeta
import com.example.data.lansync.SyncDiffItem
import com.example.data.lansync.SyncDiffKind
import com.example.data.lansync.SyncEntityCategory
import com.example.data.lansync.SyncResolutionChoice
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LanSyncDashboardDialog(
    state: LanSyncUiState,
    onDismiss: () -> Unit,
    onToggleHost: (Boolean) -> Unit,
    onToggleKeyVisibility: () -> Unit,
    onRotateKey: () -> Unit,
    onPeerUrlChange: (String) -> Unit,
    onApplyHotspotPreset: () -> Unit,
    onPeerKeyChange: (String) -> Unit,
    onToggleDiscovery: () -> Unit,
    onSelectPeer: (String) -> Unit,
    onTestAndConnect: () -> Unit,
    onStartSyncReview: () -> Unit,
    onRequestRestoreBackup: (PreSyncBackupMeta) -> Unit,
    onCancelRestoreBackup: () -> Unit,
    onConfirmRestoreBackup: () -> Unit,
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current
    var showBackups by remember { mutableStateOf(false) }
    var showTroubleshooting by remember { mutableStateOf(false) }
    var localCopiedHint by remember { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp)
                .widthIn(max = 580.dp)
                .heightIn(max = 760.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Wifi,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LAN / Wi-Fi Sync",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Direct port ${state.hostPort} peer sync with desktop",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("lan_sync_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close LAN Sync")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Status / Live Channel Pill
                    LanStatusBanner(state = state, copiedHint = localCopiedHint)

                    // Trust Notice for Private Contacts & Lending
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Syncs all spaces including private contacts and lending records over your local Wi-Fi or Hotspot. Use only on trusted networks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }

                    // Section 1: This Phone as Host
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.PhoneAndroid,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Phone Host Server",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (state.hostRunning) "Listening on port ${state.hostPort}" else "Off — runs only while enabled",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = state.hostEnabled,
                                    onCheckedChange = onToggleHost,
                                    modifier = Modifier.testTag("lan_host_toggle")
                                )
                            }

                            if (state.hostUrl.isNotBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.surface)
                                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = state.hostUrl,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    IconButton(
                                        onClick = {
                                            clipboard.setText(AnnotatedString(state.hostUrl))
                                            localCopiedHint = "Copied Phone URL"
                                        },
                                        modifier = Modifier.testTag("lan_copy_phone_url")
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Phone URL", modifier = Modifier.size(18.dp))
                                    }
                                }
                            } else if (state.hostEnabled) {
                                Text(
                                    text = "Connect to Wi-Fi or turn on a Mobile Hotspot to see your Phone LAN IP.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }

                            // 6-Character Pairing Key
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Key,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Pairing Key",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = if (state.pairingKeyRevealed) state.pairingKey else "••••••",
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        modifier = Modifier.testTag("lan_pairing_key_text")
                                    )
                                }
                                IconButton(
                                    onClick = onToggleKeyVisibility,
                                    modifier = Modifier.testTag("lan_toggle_key_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (state.pairingKeyRevealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (state.pairingKeyRevealed) "Hide Pairing Key" else "Reveal Pairing Key",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        clipboard.setText(AnnotatedString(state.pairingKey))
                                        localCopiedHint = "Copied Pairing Key"
                                    },
                                    modifier = Modifier.testTag("lan_copy_key")
                                ) {
                                    Icon(Icons.Filled.ContentCopy, contentDescription = "Copy Pairing Key", modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = onRotateKey,
                                    modifier = Modifier.testTag("lan_rotate_key")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Generate new Pairing Key", modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }

                    // Section 2: Connect to Desktop Host
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Filled.Computer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Desktop Peer Connection",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                if (state.wsConnected) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = "Live",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = state.peerUrlInput,
                                onValueChange = onPeerUrlChange,
                                label = { Text("Desktop LAN URL") },
                                placeholder = { Text("http://192.168.137.1:8765") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("lan_desktop_url_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = state.peerUrlInput.contains("192.168.137.1"),
                                    onClick = onApplyHotspotPreset,
                                    label = { Text("Windows Hotspot (192.168.137.1)") },
                                    modifier = Modifier.testTag("lan_hotspot_preset_chip")
                                )
                                FilterChip(
                                    selected = state.discovering,
                                    onClick = onToggleDiscovery,
                                    leadingIcon = {
                                        Icon(Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = { Text(if (state.discovering) "Stop Scan" else "Discover Desktop") },
                                    modifier = Modifier.testTag("lan_discover_button")
                                )
                            }

                            if (state.discoveredPeers.isNotEmpty()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    state.discoveredPeers.forEach { peer ->
                                        FilterChip(
                                            selected = state.peerUrlInput == peer.baseUrl,
                                            onClick = { onSelectPeer(peer.baseUrl) },
                                            label = { Text("${peer.serviceName} (${peer.host})") }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = state.peerPairingKeyInput,
                                onValueChange = onPeerKeyChange,
                                label = { Text("Desktop 6-Char Pairing Key") },
                                placeholder = { Text("e.g. K7M4PX") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("lan_peer_key_input"),
                                shape = RoundedCornerShape(12.dp)
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onTestAndConnect,
                                    enabled = !state.isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("lan_test_connect_button")
                                ) {
                                    Text("Test & Connect", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = onStartSyncReview,
                                    enabled = !state.isBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("lan_sync_now_button")
                                ) {
                                    if (state.isBusy) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(16.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sync Now", maxLines = 1)
                                    }
                                }
                            }

                            if (state.lastSyncMillis > 0L) {
                                Text(
                                    text = "Last LAN sync: ${formatSyncTimestamp(state.lastSyncMillis)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Section 3: Collapsible Automatic Pre-Sync Backups
                    CollapsibleLanSection(
                        title = "Automatic Pre-Sync Backups (${state.backups.size}/10)",
                        icon = Icons.Filled.Backup,
                        expanded = showBackups,
                        onToggle = { showBackups = !showBackups },
                        testTag = "lan_backups_toggle"
                    ) {
                        if (state.backups.isEmpty()) {
                            Text(
                                text = "A rolling encrypted backup is created automatically before every LAN sync commit.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                state.backups.forEach { backup ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = formatSyncTimestamp(backup.createdAtMillis),
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Medium
                                                )
                                                Text(
                                                    text = "${backup.reason} · ${backup.recordCount} records",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            TextButton(
                                                onClick = { onRequestRestoreBackup(backup) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Restore")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Section 4: Collapsible Troubleshooting Guide
                    CollapsibleLanSection(
                        title = "Connection Troubleshooting",
                        icon = Icons.Filled.HelpOutline,
                        expanded = showTroubleshooting,
                        onToggle = { showTroubleshooting = !showTroubleshooting },
                        testTag = "lan_troubleshooting_toggle"
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TroubleshootingBullet("Windows Firewall: allow port 8765 TCP on both Private and Public profiles for your desktop app.")
                            TroubleshootingBullet("Router AP / Client Isolation: if devices cannot see each other on Wi-Fi, turn on Windows Mobile Hotspot and tap the 192.168.137.1 preset.")
                            TroubleshootingBullet("HTTP 401 Unauthorized: verify the 6-character Pairing Key matches exactly on phone and desktop (case-insensitive).")
                            TroubleshootingBullet("Port 8765 busy: close other running instances of your desktop sync server and toggle Phone Host off and on.")
                        }
                    }
                }
            }
        }
    }

    state.showRestoreConfirmFor?.let { backup ->
        AlertDialog(
            onDismissRequest = onCancelRestoreBackup,
            title = { Text("Restore Pre-Sync Backup?") },
            text = {
                Text(
                    "This restores ${backup.recordCount} records saved on ${formatSyncTimestamp(backup.createdAtMillis)}. A fresh safety backup of your current data will be saved first."
                )
            },
            confirmButton = {
                Button(onClick = onConfirmRestoreBackup) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelRestoreBackup) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun LanStatusBanner(
    state: LanSyncUiState,
    copiedHint: String,
) {
    val isError = state.errorMessage.isNotBlank()
    val container = when {
        isError -> MaterialTheme.colorScheme.errorContainer
        state.connectionState == LanConnectionState.CONNECTED || state.hostRunning ->
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when {
        isError -> MaterialTheme.colorScheme.onErrorContainer
        state.connectionState == LanConnectionState.CONNECTED || state.hostRunning ->
            MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val message = when {
        isError -> state.errorMessage
        copiedHint.isNotBlank() -> copiedHint
        state.statusMessage.isNotBlank() -> state.statusMessage
        state.hostRunning -> "Ready on port ${state.hostPort}. Share your Phone URL & Pairing Key with desktop."
        else -> "Turn on Phone Host or enter your desktop LAN URL to pair."
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = container,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (isError) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CollapsibleLanSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    expanded: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Surface(
                onClick = onToggle,
                color = androidx.compose.ui.graphics.Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(testTag)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse" else "Expand"
                    )
                }
            }
            AnimatedVisibility(visible = expanded) {
                Column(modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
                    content()
                }
            }
        }
    }
}

@Composable
private fun TroubleshootingBullet(text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("•", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun MasterReviewDialog(
    state: LanSyncUiState,
    onSelectResolution: (String, SyncResolutionChoice) -> Unit,
    onKeepAllPhone: () -> Unit,
    onKeepAllDesktop: () -> Unit,
    onCancel: () -> Unit,
    onCommit: () -> Unit,
) {
    var selectedCategory by remember { mutableStateOf<SyncEntityCategory?>(null) }
    val filteredItems = remember(state.pendingDiffItems, selectedCategory) {
        if (selectedCategory == null) state.pendingDiffItems
        else state.pendingDiffItems.filter { it.category == selectedCategory }
    }
    val presentCategories = remember(state.pendingDiffItems) {
        state.pendingDiffItems.map { it.category }.distinct().sortedBy { it.ordinal }
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 16.dp)
                .widthIn(max = 640.dp)
                .heightIn(max = 820.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Master Review",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${state.pendingDiffItems.size} difference(s) between phone and desktop",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Filled.Close, contentDescription = "Close Master Review")
                    }
                }

                // Category Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All (${state.pendingDiffItems.size})") }
                    )
                    presentCategories.forEach { cat ->
                        val count = state.pendingDiffItems.count { it.category == cat }
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text("${cat.label} ($count)") }
                        )
                    }
                }

                // Bulk Actions
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onKeepAllPhone,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("master_review_keep_all_phone")
                    ) {
                        Text("Keep All Phone", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onKeepAllDesktop,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("master_review_keep_all_desktop")
                    ) {
                        Text("Keep All Desktop", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                if (state.integrityWarnings.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            state.integrityWarnings.forEach { warn ->
                                Text(
                                    text = "⚠ $warn",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(top = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )

                // Diff List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredItems, key = { it.key }) { item ->
                        DiffReviewCard(
                            item = item,
                            selected = state.resolutions[item.key] ?: item.defaultChoice,
                            onSelect = { choice -> onSelectResolution(item.key, choice) }
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                // Commit Footer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = onCommit,
                        enabled = !state.isBusy,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("master_review_commit_button")
                    ) {
                        if (state.isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Text("Backup & Commit Sync")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiffReviewCard(
    item: SyncDiffItem,
    selected: SyncResolutionChoice,
    onSelect: (SyncResolutionChoice) -> Unit,
) {
    val badgeColor = when (item.kind) {
        SyncDiffKind.ONLY_ON_PHONE -> MaterialTheme.colorScheme.primaryContainer
        SyncDiffKind.ONLY_ON_DESKTOP -> MaterialTheme.colorScheme.secondaryContainer
        SyncDiffKind.MODIFIED -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val badgeText = when (item.kind) {
        SyncDiffKind.ONLY_ON_PHONE -> MaterialTheme.colorScheme.onPrimaryContainer
        SyncDiffKind.ONLY_ON_DESKTOP -> MaterialTheme.colorScheme.onSecondaryContainer
        SyncDiffKind.MODIFIED -> MaterialTheme.colorScheme.onTertiaryContainer
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(shape = RoundedCornerShape(50), color = badgeColor) {
                    Text(
                        text = "${item.category.label} · ${item.kind.badge}",
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Side-by-side Phone vs Desktop
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SideSummaryBox(
                    label = "Phone",
                    summary = item.phoneSummary,
                    highlighted = selected == SyncResolutionChoice.KEEP_PHONE,
                    modifier = Modifier.weight(1f)
                )
                SideSummaryBox(
                    label = "Desktop",
                    summary = item.desktopSummary,
                    highlighted = selected == SyncResolutionChoice.KEEP_DESKTOP,
                    modifier = Modifier.weight(1f)
                )
            }

            // 48.dp touch-target resolution pills
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SyncResolutionChoice.entries.forEach { choice ->
                    FilterChip(
                        selected = selected == choice,
                        onClick = { onSelect(choice) },
                        label = {
                            Text(
                                text = choice.label,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SideSummaryBox(
    label: String,
    summary: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(8.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (highlighted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatSyncTimestamp(millis: Long): String {
    if (millis <= 0L) return "Never"
    return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(millis))
}
