package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.domain.engine.DateFormatHelper
import com.example.domain.i18n.CloseOneRecord
import com.example.ui.theme.LocalAdaptiveScreenMetrics
import com.example.ui.theme.LocalAppDateFormat
import com.example.ui.theme.SageTeal
import com.example.ui.theme.SageTealSoft
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldSoft
import com.example.ui.theme.responsiveDialogModifier

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CloseOneAddEditDialog(
    personDisplayName: String,
    ownerShortName: String,
    existingEntry: CloseOneRecord?,
    onDismiss: () -> Unit,
    onSave: (
        relativeName: String,
        relationType: String,
        note: String,
        birthDate: String,
        phone: String,
        location: String,
        occupation: String,
    ) -> Unit,
) {
    val dateFormat = LocalAppDateFormat.current
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    var relativeName by remember(existingEntry?.id) {
        mutableStateOf(existingEntry?.relativeName ?: "")
    }
    var relationType by remember(existingEntry?.id) {
        mutableStateOf(existingEntry?.relationType ?: "")
    }
    var birthDateText by remember(existingEntry?.id, dateFormat) {
        mutableStateOf(
            existingEntry?.birthDate
                ?.takeIf { it.isNotBlank() }
                ?.let { DateFormatHelper.formatDate(it, dateFormat) }
                ?: ""
        )
    }
    var phoneText by remember(existingEntry?.id) {
        mutableStateOf(existingEntry?.phone ?: "")
    }
    var locationText by remember(existingEntry?.id) {
        mutableStateOf(existingEntry?.location ?: "")
    }
    var occupationText by remember(existingEntry?.id) {
        mutableStateOf(existingEntry?.occupation ?: "")
    }
    var noteText by remember(existingEntry?.id) {
        mutableStateOf(existingEntry?.note ?: "")
    }

    val commonRelationTypes = remember {
        listOf(
            "Father",
            "Mother",
            "Brother",
            "Sister",
            "Husband",
            "Wife",
            "Son",
            "Daughter",
            "Uncle",
            "Aunt",
            "Cousin",
            "Grandparent",
            "Friend",
            "Best Friend",
            "Known Person",
            "Known Relative"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier().imePadding(),
        title = {
            Text(
                text = if (existingEntry == null) {
                    "Add Close One for $ownerShortName"
                } else {
                    "Edit Close One"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Add a relative or close contact directly under $personDisplayName without creating a separate block in the family tree.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = relativeName,
                    onValueChange = { relativeName = it },
                    label = { Text("Name *") },
                    placeholder = { Text("e.g. Velusamy") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("close_one_name_input")
                )

                Text(
                    text = "Type of Relation to $ownerShortName",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    commonRelationTypes.forEach { preset ->
                        FilterChip(
                            selected = relationType.equals(preset, ignoreCase = true),
                            onClick = { relationType = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = relationType,
                    onValueChange = { relationType = it },
                    label = { Text("Relation Type * (e.g. Brother, Mother, Cousin)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("close_one_type_input")
                )

                HorizontalDivider(modifier = Modifier.padding(top = 4.dp, bottom = 2.dp))

                Text(
                    text = "Date of Birth & Important Details",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )

                OutlinedTextField(
                    value = birthDateText,
                    onValueChange = { birthDateText = it },
                    label = { Text("Date of Birth (optional)") },
                    placeholder = { Text("e.g. ${dateFormat.example} (${dateFormat.patternLabel})") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Cake,
                            contentDescription = null,
                            tint = WarmGold
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("close_one_dob_input")
                )

                OutlinedTextField(
                    value = phoneText,
                    onValueChange = { phoneText = it },
                    label = { Text("Phone Number (optional)") },
                    placeholder = { Text("e.g. +91 98765 43210") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Call,
                            contentDescription = null,
                            tint = SageTeal
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("close_one_phone_input")
                )

                OutlinedTextField(
                    value = locationText,
                    onValueChange = { locationText = it },
                    label = { Text("City / Village (optional)") },
                    placeholder = { Text("e.g. Madurai, Tamil Nadu") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("close_one_location_input")
                )

                OutlinedTextField(
                    value = occupationText,
                    onValueChange = { occupationText = it },
                    label = { Text("Occupation / Important Role (optional)") },
                    placeholder = { Text("e.g. Teacher, Civil Engineer") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Work,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("close_one_occupation_input")
                )

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Important Notes / Details (optional)") },
                    placeholder = { Text("e.g. Blood group, landmarks, family note...") },
                    leadingIcon = {
                        Icon(
                            Icons.AutoMirrored.Filled.Notes,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    minLines = 2,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("close_one_note_input")
                )
            }
        },
        confirmButton = {
            Button(
                enabled = relativeName.isNotBlank() && relationType.isNotBlank(),
                onClick = {
                    val normalizedDob = if (birthDateText.isBlank()) {
                        ""
                    } else {
                        DateFormatHelper.normalizeForStorage(birthDateText, dateFormat)
                    }
                    onSave(
                        relativeName,
                        relationType,
                        noteText,
                        normalizedDob,
                        phoneText,
                        locationText,
                        occupationText
                    )
                },
                modifier = Modifier.testTag("save_close_one_button")
            ) {
                Text(if (existingEntry == null) "Add" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun CloseOneDetailDialog(
    entry: CloseOneRecord,
    ownerShortName: String,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
) {
    val dateFormat = LocalAppDateFormat.current
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    val initials = remember(entry.relativeName) {
        entry.relativeName
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "?" }
    }
    val formattedDob = remember(entry.birthDate, dateFormat) {
        entry.birthDate.trim().takeIf { it.isNotBlank() }?.let {
            DateFormatHelper.formatDate(it, dateFormat)
        }.orEmpty()
    }
    val hasAnyDetails = formattedDob.isNotBlank() ||
        entry.phone.isNotBlank() ||
        entry.location.isNotBlank() ||
        entry.occupation.isNotBlank() ||
        entry.note.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = SageTealSoft,
                    shape = CircleShape,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SageTeal
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.relativeName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Surface(
                        color = SageTealSoft.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Text(
                            text = "$ownerShortName's ${entry.relationType}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = SageTeal,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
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
                if (!hasAnyDetails) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No Date of Birth or extra details recorded yet for ${entry.relativeName}. Tap Edit below to add Date of Birth, Phone, City, Occupation, or important notes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    if (formattedDob.isNotBlank()) {
                        CloseOneDetailRow(
                            icon = Icons.Filled.Cake,
                            iconTint = WarmGold,
                            badgeColor = WarmGoldSoft,
                            label = "Date of Birth",
                            value = formattedDob
                        )
                    }
                    if (entry.phone.isNotBlank()) {
                        CloseOneDetailRow(
                            icon = Icons.Filled.Call,
                            iconTint = SageTeal,
                            badgeColor = SageTealSoft,
                            label = "Phone Number",
                            value = entry.phone
                        )
                    }
                    if (entry.location.isNotBlank()) {
                        CloseOneDetailRow(
                            icon = Icons.Filled.LocationOn,
                            iconTint = MaterialTheme.colorScheme.primary,
                            badgeColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            label = "City / Village",
                            value = entry.location
                        )
                    }
                    if (entry.occupation.isNotBlank()) {
                        CloseOneDetailRow(
                            icon = Icons.Filled.Work,
                            iconTint = MaterialTheme.colorScheme.secondary,
                            badgeColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            label = "Occupation / Role",
                            value = entry.occupation
                        )
                    }
                    if (entry.note.isNotBlank()) {
                        CloseOneDetailRow(
                            icon = Icons.AutoMirrored.Filled.Notes,
                            iconTint = MaterialTheme.colorScheme.onSurfaceVariant,
                            badgeColor = MaterialTheme.colorScheme.surfaceVariant,
                            label = "Important Details / Notes",
                            value = entry.note
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onEdit,
                modifier = Modifier.testTag("close_one_detail_edit_button")
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Edit Details")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("close_one_detail_dismiss_button")
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun CloseOneDetailRow(
    icon: ImageVector,
    iconTint: androidx.compose.ui.graphics.Color,
    badgeColor: androidx.compose.ui.graphics.Color,
    label: String,
    value: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = badgeColor,
                shape = CircleShape,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}
