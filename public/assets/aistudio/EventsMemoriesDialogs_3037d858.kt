package com.example.ui.components

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.core.SecuritySanitizer
import com.example.domain.engine.DateFormatHelper
import com.example.domain.engine.LendingTrackerHelper
import com.example.domain.engine.MilestoneDisplayItem
import com.example.domain.engine.PersonMemoriesHelper
import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.model.EventType
import com.example.domain.model.FamilyEvent
import com.example.domain.model.FamilyMemory
import com.example.domain.model.LendingDirection
import com.example.domain.model.LendingRecord
import com.example.domain.model.MemoryEmotionColor
import com.example.domain.model.MemoryType
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.ui.theme.DeceasedAccent
import com.example.ui.theme.DeceasedContainer
import com.example.ui.theme.LocalAdaptiveScreenMetrics
import com.example.ui.theme.LocalAppDateFormat
import com.example.ui.theme.RoseCoral
import com.example.ui.theme.RoseCoralSoft
import com.example.ui.theme.SageTeal
import com.example.ui.theme.SageTealSoft
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldSoft
import com.example.ui.theme.responsiveDialogModifier
import com.example.ui.viewmodel.WorkspaceData
import java.util.TimeZone

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MilestoneDetailDialog(
    item: MilestoneDisplayItem,
    primaryPerson: Person?,
    secondaryPerson: Person?,
    relationship: Relationship?,
    displayNameByPersonId: Map<String, String>,
    onDismiss: () -> Unit,
    onOpenPerson: (String) -> Unit,
    onEditEvent: (FamilyEvent) -> Unit,
    onDeleteEvent: (FamilyEvent) -> Unit,
    onEditRelationship: (Relationship) -> Unit,
    onEditPerson: (Person) -> Unit,
) {
    val dateFormat = LocalAppDateFormat.current
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    val formattedDate = remember(item.dateText, dateFormat) {
        DateFormatHelper.formatDate(item.dateText, dateFormat)
    }
    val (badgeBg, iconTint, iconVector) = when (item.eventType) {
        EventType.BIRTHDAY -> Triple(WarmGoldSoft, WarmGold, Icons.Filled.Cake)
        EventType.WEDDING_ANNIVERSARY -> Triple(RoseCoralSoft, RoseCoral, Icons.Filled.Favorite)
        EventType.DEATH_ANNIVERSARY -> Triple(DeceasedContainer, DeceasedAccent, Icons.Filled.AutoAwesome)
        EventType.FAMILY_FUNCTION, EventType.CUSTOM -> Triple(SageTealSoft, SageTeal, Icons.Filled.Event)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier().testTag("milestone_detail_dialog"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(iconVector, contentDescription = item.eventType.displayLabel, tint = iconTint)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (item.isAutoDerived) {
                            "${item.eventType.displayLabel} • Profile / Link"
                        } else {
                            "${item.eventType.displayLabel} • Scheduled"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = formattedDate.ifBlank { "No date set" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val days = item.daysUntilNext
                            if (days != null) {
                                val label = when (days) {
                                    0 -> "Today"
                                    1 -> "Tomorrow"
                                    else -> "In $days days"
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        val manualEvt = item.manualEvent
                        if (manualEvt != null) {
                            if (manualEvt.timezoneId.isNotBlank()) {
                                Text(
                                    text = "Timezone: ${manualEvt.timezoneId}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = if (manualEvt.reminderEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (manualEvt.reminderEnabled) "Reminder enabled" else "Reminder muted",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (manualEvt.description.isNotBlank()) {
                                Text(
                                    text = manualEvt.description,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        } else if (item.subtitle.isNotBlank()) {
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }

                if (primaryPerson != null || secondaryPerson != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Connected People",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            primaryPerson?.let { person ->
                                AssistChip(
                                    onClick = {
                                        onDismiss()
                                        onOpenPerson(person.id)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = {
                                        Text(PersonNameDisambiguator.displayName(person, displayNameByPersonId))
                                    },
                                    modifier = Modifier.testTag("milestone_detail_person_${person.id}")
                                )
                            }
                            secondaryPerson?.let { person ->
                                AssistChip(
                                    onClick = {
                                        onDismiss()
                                        onOpenPerson(person.id)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = {
                                        Text(PersonNameDisambiguator.displayName(person, displayNameByPersonId))
                                    },
                                    modifier = Modifier.testTag("milestone_detail_person_${person.id}")
                                )
                            }
                        }
                    }
                }

                if (item.isAutoDerived) {
                    Text(
                        text = if (relationship != null) {
                            "This anniversary comes from the married link date. Edit the married date or open either spouse's profile below."
                        } else {
                            "This milestone comes from the person's saved birth or death date. Edit the person's details to update or clear it."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val manualEvt = item.manualEvent
                when {
                    manualEvt != null -> {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onDeleteEvent(manualEvt)
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("delete_milestone_detail_button")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Delete")
                        }
                        Button(
                            onClick = {
                                onDismiss()
                                onEditEvent(manualEvt)
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("edit_milestone_detail_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                    }
                    relationship != null -> {
                        Button(
                            onClick = {
                                onDismiss()
                                onEditRelationship(relationship)
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("edit_milestone_detail_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit Married Date")
                        }
                    }
                    primaryPerson != null -> {
                        Button(
                            onClick = {
                                onDismiss()
                                onEditPerson(primaryPerson)
                            },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("edit_milestone_detail_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit Person")
                        }
                    }
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Close")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryDetailDialog(
    memory: FamilyMemory,
    personMap: Map<String, Person>,
    displayNameByPersonId: Map<String, String>,
    onDismiss: () -> Unit,
    onOpenPerson: (String) -> Unit,
    onEditMemory: (FamilyMemory) -> Unit,
    onDeleteMemory: (FamilyMemory) -> Unit,
) {
    val dateFormat = LocalAppDateFormat.current
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    val emotion = remember(memory.id, memory.voiceNoteUri) {
        PersonMemoriesHelper.emotionColorOf(memory)
    }
    val memType = remember(memory.memoryType) { MemoryType.safeValueOf(memory.memoryType) }
    val safeMediaUri = remember(memory.mediaUri) { SecuritySanitizer.sanitizeMediaUri(memory.mediaUri) }
    val formattedDate = remember(memory.eventDate, dateFormat) {
        if (memory.eventDate.isBlank()) "" else DateFormatHelper.formatDate(memory.eventDate, dateFormat)
    }
    val taggedPersons = remember(memory.linkedPersonIds, personMap) {
        memory.linkedPersonIds.mapNotNull { personMap[it] }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier().testTag("memory_detail_dialog"),
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MemoryTypePill(type = memType)
                    MemoryEmotionBadge(emotion = emotion)
                }
                Text(
                    text = memory.title.ifBlank { "Family Memory" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (formattedDate.isNotBlank()) {
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (safeMediaUri.isNotBlank()) {
                    AsyncImage(
                        model = safeMediaUri,
                        contentDescription = memory.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
                if (memory.description.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = memory.description,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                if (taggedPersons.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Tagged Relatives",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            taggedPersons.forEach { p ->
                                AssistChip(
                                    onClick = {
                                        onDismiss()
                                        onOpenPerson(p.id)
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                    },
                                    label = {
                                        Text(PersonNameDisambiguator.displayName(p, displayNameByPersonId))
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onDeleteMemory(memory)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("delete_memory_detail_button")
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete")
                }
                Button(
                    onClick = {
                        onDismiss()
                        onEditMemory(memory)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("edit_memory_detail_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
fun LendingDetailDialog(
    record: LendingRecord,
    personMap: Map<String, Person>,
    displayNameByPersonId: Map<String, String>,
    onDismiss: () -> Unit,
    onOpenPerson: (String) -> Unit,
    onToggleReturned: (LendingRecord) -> Unit,
    onEditRecord: (LendingRecord) -> Unit,
    onDeleteRecord: (LendingRecord) -> Unit,
) {
    val dateFormat = LocalAppDateFormat.current
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    val dir = record.directionEnum
    val linkedPerson = personMap[record.personId]
    val personDisplay = remember(record.personId, record.personNameSnapshot, linkedPerson, displayNameByPersonId) {
        LendingTrackerHelper.resolvePersonName(
            record = record,
            personMap = personMap,
            displayNameByPersonId = displayNameByPersonId
        )
    }
    val badge = remember(record.id, record.returnDate, record.returned) {
        LendingTrackerHelper.computeReturnBadge(record)
    }
    val (badgeBg, iconTint, iconVector) = if (dir == LendingDirection.LENT) {
        Triple(WarmGoldSoft, WarmGold, Icons.AutoMirrored.Filled.CallMade)
    } else {
        Triple(SageTealSoft, SageTeal, Icons.AutoMirrored.Filled.CallReceived)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier().testTag("lending_detail_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = badgeBg,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(iconVector, contentDescription = dir.displayLabel, tint = iconTint)
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.itemName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${dir.displayLabel} • ${badge.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (badge.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = linkedPerson != null) {
                            linkedPerson?.let {
                                onDismiss()
                                onOpenPerson(it.id)
                            }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.Person, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "${dir.personPreposition}: $personDisplay",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f)
                        )
                        if (linkedPerson != null) {
                            Text("Open Profile", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(dir.dateActionLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = record.givenOrTakenDate.takeIf { it.isNotBlank() }
                                    ?.let { DateFormatHelper.formatDate(it, dateFormat) } ?: "Not set",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Returning Date", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = record.returnDate.takeIf { it.isNotBlank() }
                                    ?.let { DateFormatHelper.formatDate(it, dateFormat) } ?: "Not set",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = if (badge.isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (record.notes.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = record.notes,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = {
                        onToggleReturned(record)
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("lending_detail_toggle_returned_button")
                ) {
                    Icon(
                        imageVector = if (record.returned) Icons.Filled.RadioButtonUnchecked else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (record.returned) "Mark as Still Pending" else "Mark as Returned")
                }
            }
        },
        confirmButton = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onDeleteRecord(record)
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("delete_lending_detail_button")
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete")
                }
                Button(
                    onClick = {
                        onDismiss()
                        onEditRecord(record)
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("edit_lending_detail_button")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Close")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOrEditEventDialog(
    data: WorkspaceData,
    personMap: Map<String, Person>,
    editingEvent: FamilyEvent?,
    onDismiss: () -> Unit,
    onSave: (
        personId: String,
        title: String,
        eventType: EventType,
        normalizedDate: String,
        timezoneId: String,
        description: String,
        reminderEnabled: Boolean,
    ) -> Unit,
) {
    val dateFormat = LocalAppDateFormat.current
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    var title by remember(editingEvent?.id) { mutableStateOf(editingEvent?.title.orEmpty()) }
    var eventDate by remember(editingEvent?.id, dateFormat) {
        val raw = editingEvent?.eventDate?.takeIf { it.isNotBlank() } ?: LendingTrackerHelper.todayIso()
        mutableStateOf(DateFormatHelper.formatDate(raw, dateFormat))
    }
    var timezoneId by remember(editingEvent?.id) {
        mutableStateOf(editingEvent?.timezoneId?.ifBlank { TimeZone.getDefault().id } ?: TimeZone.getDefault().id)
    }
    var desc by remember(editingEvent?.id) { mutableStateOf(editingEvent?.description.orEmpty()) }
    var reminder by remember(editingEvent?.id) { mutableStateOf(editingEvent?.reminderEnabled ?: true) }
    var eventType by remember(editingEvent?.id) {
        mutableStateOf(editingEvent?.let { EventType.safeValueOf(it.eventType) } ?: EventType.BIRTHDAY)
    }
    var selectedPersonId by remember(editingEvent?.id) {
        mutableStateOf(editingEvent?.personId ?: data.persons.firstOrNull()?.id.orEmpty())
    }
    var expPerson by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier().testTag("add_or_edit_event_dialog"),
        title = { Text(if (editingEvent == null) "New Family Event" else "Edit Family Event") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Event Title") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_title_input")
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        EventType.BIRTHDAY,
                        EventType.WEDDING_ANNIVERSARY,
                        EventType.DEATH_ANNIVERSARY,
                        EventType.FAMILY_FUNCTION,
                        EventType.CUSTOM
                    ).forEach { et ->
                        FilterChip(
                            selected = eventType == et,
                            onClick = { eventType = et },
                            label = {
                                Text(
                                    when (et) {
                                        EventType.WEDDING_ANNIVERSARY -> "Anniversary"
                                        EventType.DEATH_ANNIVERSARY -> "Death Day"
                                        else -> et.displayLabel.substringBefore(" ")
                                    }
                                )
                            },
                            modifier = Modifier.testTag("add_event_type_${et.name}")
                        )
                    }
                }
                OutlinedTextField(
                    value = eventDate,
                    onValueChange = { eventDate = it },
                    label = { Text("Date (${dateFormat.patternLabel})") },
                    placeholder = { Text("e.g. ${dateFormat.example}") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_date_input")
                )
                OutlinedTextField(
                    value = timezoneId,
                    onValueChange = { timezoneId = it },
                    label = { Text("Timezone ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(expanded = expPerson, onExpandedChange = { expPerson = it }) {
                    OutlinedTextField(
                        value = personMap[selectedPersonId]?.let {
                            PersonNameDisambiguator.displayName(it, data.displayNameByPersonId)
                        } ?: "General Family",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Person") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expPerson) },
                        modifier = Modifier
                            .menuAnchor()
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expPerson, onDismissRequest = { expPerson = false }) {
                        DropdownMenuItem(
                            text = { Text("General Family") },
                            onClick = { selectedPersonId = ""; expPerson = false }
                        )
                        data.persons.forEach { p ->
                            DropdownMenuItem(
                                text = { Text(PersonNameDisambiguator.displayName(p, data.displayNameByPersonId)) },
                                onClick = { selectedPersonId = p.id; expPerson = false }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Notes") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("event_notes_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Enable Reminder")
                    Switch(
                        checked = reminder,
                        onCheckedChange = { enabled ->
                            reminder = enabled
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = title.isNotBlank() && eventDate.isNotBlank(),
                onClick = {
                    onSave(
                        selectedPersonId,
                        title.trim(),
                        eventType,
                        DateFormatHelper.normalizeForStorage(eventDate, dateFormat),
                        timezoneId.trim(),
                        desc.trim(),
                        reminder
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_event_button")
            ) { Text(if (editingEvent == null) "Save Event" else "Update Event") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Cancel") }
        }
    )
}

@Composable
fun AddOrEditMemoryDialog(
    data: WorkspaceData,
    editingMemory: FamilyMemory?,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        memoryType: MemoryType,
        normalizedDate: String,
        mediaUri: String,
        emotionColor: MemoryEmotionColor,
        linkedPersonIds: List<String>,
    ) -> Unit,
) {
    val context = LocalContext.current
    val dateFormat = LocalAppDateFormat.current
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    val initialEmotion = remember(editingMemory?.id, editingMemory?.voiceNoteUri) {
        editingMemory?.let { PersonMemoriesHelper.emotionColorOf(it) } ?: MemoryEmotionColor.NONE
    }

    var title by remember(editingMemory?.id) { mutableStateOf(editingMemory?.title.orEmpty()) }
    var desc by remember(editingMemory?.id) { mutableStateOf(editingMemory?.description.orEmpty()) }
    var eventDate by remember(editingMemory?.id, dateFormat) {
        val raw = editingMemory?.eventDate?.takeIf { it.isNotBlank() }
            ?: if (editingMemory == null) LendingTrackerHelper.todayIso() else ""
        mutableStateOf(if (raw.isBlank()) "" else DateFormatHelper.formatDate(raw, dateFormat))
    }
    var memoryType by remember(editingMemory?.id) {
        mutableStateOf(editingMemory?.let { MemoryType.safeValueOf(it.memoryType) } ?: MemoryType.PHOTO)
    }
    var mediaUri by remember(editingMemory?.id) { mutableStateOf(editingMemory?.mediaUri.orEmpty()) }
    var emotionColor by remember(editingMemory?.id, initialEmotion) { mutableStateOf(initialEmotion) }
    val linkedIds = remember(editingMemory?.id) {
        mutableStateListOf<String>().apply {
            addAll(editingMemory?.linkedPersonIds.orEmpty())
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) { }
            mediaUri = uri.toString()
        }
    }

    val targetPalette = rememberEmotionColors(emotionColor)
    val animatedAccent by animateColorAsState(
        targetValue = targetPalette.accent,
        animationSpec = tween(180),
        label = "events_memory_accent"
    )
    val animatedHeadBg by animateColorAsState(
        targetValue = targetPalette.headSurface,
        animationSpec = tween(180),
        label = "events_memory_bg"
    )

    val canSave = title.isNotBlank() || desc.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier().testTag("add_or_edit_memory_dialog"),
        title = { Text(if (editingMemory == null) "Add Family Memory" else "Edit Family Memory") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp, max = adaptiveMetrics.dialogMaxBodyHeight)
                    .imePadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "memory_emotion_picker") {
                    Surface(
                        color = animatedHeadBg.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, animatedAccent.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Emotion / Folder Color",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = animatedAccent
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                (listOf(MemoryEmotionColor.NONE) + MemoryEmotionColor.selectableColors).forEach { opt ->
                                    val c = rememberEmotionColors(opt)
                                    val selected = emotionColor == opt
                                    Surface(
                                        color = if (selected) c.headSurface else MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(
                                            width = if (selected) 1.6.dp else 1.dp,
                                            color = if (selected) c.accent else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .clickable { emotionColor = opt }
                                            .testTag("events_memory_emotion_${opt.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(10.dp)
                                                    .background(c.accent, CircleShape)
                                            )
                                            Text(
                                                text = if (opt == MemoryEmotionColor.NONE) "No Color" else opt.displayLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) c.accent else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            if (selected) {
                                                Icon(
                                                    imageVector = Icons.Filled.Check,
                                                    contentDescription = null,
                                                    tint = c.accent,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                item(key = "memory_title_field") {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Memory Title") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_title_input")
                    )
                }
                item(key = "memory_type_row") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            MemoryType.PHOTO,
                            MemoryType.STORY,
                            MemoryType.TRADITION,
                            MemoryType.EVENT
                        ).forEach { mt ->
                            FilterChip(
                                selected = memoryType == mt,
                                onClick = { memoryType = mt },
                                label = { Text(mt.displayLabel, maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }
                item(key = "memory_photo_picker") {
                    val safeUri = SecuritySanitizer.sanitizeMediaUri(mediaUri)
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (safeUri.isNotBlank()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AsyncImage(
                                    model = safeUri,
                                    contentDescription = "Memory photo preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Text(
                                    text = "Photo attached",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { mediaUri = "" }) {
                                    Text("Remove")
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (mediaUri.isBlank()) "Pick Photo (Android Photo Picker)" else "Change Photo")
                        }
                    }
                }
                item(key = "memory_date_field") {
                    OutlinedTextField(
                        value = eventDate,
                        onValueChange = { eventDate = it },
                        label = { Text("Date (${dateFormat.patternLabel})") },
                        placeholder = { Text("e.g. ${dateFormat.example}") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_date_input")
                    )
                }
                item(key = "memory_desc_field") {
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Story / Tradition Description") },
                        minLines = 3,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("memory_story_input")
                    )
                }
                if (data.persons.isNotEmpty()) {
                    item(key = "memory_tag_header") {
                        Text(
                            text = "Tag Relatives:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(data.persons, key = { "tag_${it.id}" }) { p ->
                        val checked = p.id in linkedIds
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { if (checked) linkedIds.remove(p.id) else linkedIds.add(p.id) }
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { if (it) linkedIds.add(p.id) else linkedIds.remove(p.id) }
                            )
                            Text(PersonNameDisambiguator.displayName(p, data.displayNameByPersonId))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    val resolvedTitle = PersonMemoriesHelper.resolveMemoryTitle(title, desc)
                    val normalizedDate = if (eventDate.isBlank()) {
                        ""
                    } else {
                        DateFormatHelper.normalizeForStorage(eventDate, dateFormat)
                    }
                    onSave(
                        resolvedTitle,
                        desc.trim(),
                        memoryType,
                        normalizedDate,
                        mediaUri,
                        emotionColor,
                        linkedIds.toList()
                    )
                    onDismiss()
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_memory_button")
            ) { Text(if (editingMemory == null) "Save Memory" else "Save Changes") }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Cancel") }
        }
    )
}
