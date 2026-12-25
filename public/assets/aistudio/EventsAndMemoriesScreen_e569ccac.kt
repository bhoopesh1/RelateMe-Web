package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.SecuritySanitizer
import com.example.domain.engine.DateFormatHelper
import com.example.domain.engine.LendingFilter
import com.example.domain.engine.LendingTrackerHelper
import com.example.domain.engine.MilestoneDisplayItem
import com.example.domain.engine.MilestoneEventsHelper
import com.example.domain.engine.MilestoneFilter
import com.example.domain.engine.PersonMemoriesHelper
import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.model.EventType
import com.example.domain.model.FamilyEvent
import com.example.domain.model.FamilyMemory
import com.example.domain.model.Gender
import com.example.domain.model.LendingDirection
import com.example.domain.model.LendingRecord
import com.example.domain.model.MemoryEmotionColor
import com.example.domain.model.MemoryType
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.ui.components.ActiveSpaceSwitcherChip
import com.example.ui.components.AddOrEditEventDialog
import com.example.ui.components.AddOrEditMemoryDialog
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.LendingDetailDialog
import com.example.ui.components.MemoryDetailDialog
import com.example.ui.components.MemoryEmotionBadge
import com.example.ui.components.MemoryTypePill
import com.example.ui.components.MilestoneDetailDialog
import com.example.ui.theme.DeceasedAccent
import com.example.ui.theme.DeceasedContainer
import com.example.ui.theme.LocalAppDateFormat
import com.example.ui.theme.RoseCoral
import com.example.ui.theme.RoseCoralSoft
import com.example.ui.theme.SageTeal
import com.example.ui.theme.SageTealSoft
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldSoft
import com.example.ui.viewmodel.WorkspaceData

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun EventsAndMemoriesScreen(
    data: WorkspaceData,
    onSaveEvent: (String, String, EventType, String, String, String, Boolean) -> Unit,
    onUpdateEvent: (FamilyEvent, String, String, EventType, String, String, String, Boolean) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteEvent: (String) -> Unit,
    onSaveMemory: (String, String, MemoryType, String, String, List<String>) -> Unit,
    onSaveMemoryWithEmotion: (String, String, MemoryType, String, String, List<String>, MemoryEmotionColor) -> Unit = { t, d, mt, ed, uri, ids, _ ->
        onSaveMemory(t, d, mt, ed, uri, ids)
    },
    onUpdateMemory: (FamilyMemory, String, String, MemoryType, String, String, MemoryEmotionColor, List<String>) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onDeleteMemory: (String) -> Unit = {},
    onSaveLendingRecord: (LendingRecord) -> Unit = {},
    onToggleLendingReturned: (LendingRecord) -> Unit = {},
    onDeleteLendingRecord: (String) -> Unit = {},
    onQuickAddPersonForLending: (
        fullName: String,
        nickname: String,
        gender: Gender,
        city: String,
        relationTag: String,
        onCreated: (Person) -> Unit,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onOpenPerson: (String) -> Unit,
    onEditPerson: (Person) -> Unit = {},
    onEditRelationship: (Relationship) -> Unit = {},
    onOpenSpacesManager: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Events, 1 = Memories
    var memoriesSubTab by remember { mutableIntStateOf(0) } // 0 = Stories & Photos, 1 = Lent & Borrowed
    var selectedMilestoneFilter by remember { mutableStateOf(MilestoneFilter.ALL) }
    var lendingFilter by remember { mutableStateOf(LendingFilter.ALL) }
    var lendingSearchQuery by remember { mutableStateOf("") }

    var showAddEventDialog by remember { mutableStateOf(false) }
    var editingEvent by remember { mutableStateOf<FamilyEvent?>(null) }
    var showAddMemoryDialog by remember { mutableStateOf(false) }
    var editingMemory by remember { mutableStateOf<FamilyMemory?>(null) }
    var showAddLendingDialog by remember { mutableStateOf(false) }
    var editingLendingRecord by remember { mutableStateOf<LendingRecord?>(null) }
    var lendingPrefillQuery by remember { mutableStateOf("") }
    var lendingStartInAddPerson by remember { mutableStateOf(false) }

    var inspectingMilestone by remember { mutableStateOf<MilestoneDisplayItem?>(null) }
    var inspectingMemory by remember { mutableStateOf<FamilyMemory?>(null) }
    var inspectingLending by remember { mutableStateOf<LendingRecord?>(null) }

    var pendingDeleteEvent by remember { mutableStateOf<FamilyEvent?>(null) }
    var pendingDeleteMemory by remember { mutableStateOf<FamilyMemory?>(null) }
    var pendingDeleteLending by remember { mutableStateOf<LendingRecord?>(null) }

    val eventsListState = rememberLazyListState()
    val memoriesListState = rememberLazyListState()
    val lendingListState = rememberLazyListState()
    val activeListState = when {
        selectedTab == 0 -> eventsListState
        memoriesSubTab == 0 -> memoriesListState
        else -> lendingListState
    }

    val dateFormat = LocalAppDateFormat.current
    val personMap = remember(data.persons) { data.persons.associateBy { it.id } }
    val relationshipMap = remember(data.relationships) { data.relationships.associateBy { it.id } }

    val sortedMemories = remember(data.memories) {
        PersonMemoriesHelper.sortNewestFirst(data.memories)
    }

    val filteredLendingRecords = remember(
        data.lendingRecords,
        lendingFilter,
        lendingSearchQuery,
        personMap,
        data.displayNameByPersonId,
        dateFormat
    ) {
        LendingTrackerHelper.filterRecords(
            records = data.lendingRecords,
            filter = lendingFilter,
            query = lendingSearchQuery,
            personMap = personMap,
            displayNameByPersonId = data.displayNameByPersonId,
            dateFormat = dateFormat
        )
    }
    val lendingFilterCounts = remember(data.lendingRecords) {
        var active = 0
        var lent = 0
        var borrowed = 0
        var returned = 0
        data.lendingRecords.forEach { rec ->
            if (rec.returned) returned++ else active++
            if (rec.directionEnum == LendingDirection.LENT) lent++ else borrowed++
        }
        mapOf(
            LendingFilter.ALL to data.lendingRecords.size,
            LendingFilter.ACTIVE to active,
            LendingFilter.LENT to lent,
            LendingFilter.BORROWED to borrowed,
            LendingFilter.RETURNED to returned
        )
    }

    val allMilestones = remember(data.persons, data.relationships, data.events, data.displayNameByPersonId, dateFormat) {
        MilestoneEventsHelper.buildMilestones(
            persons = data.persons,
            relationships = data.relationships,
            events = data.events,
            displayNameByPersonId = data.displayNameByPersonId,
            dateFormat = dateFormat
        )
    }
    val filteredMilestones = remember(allMilestones, selectedMilestoneFilter) {
        MilestoneEventsHelper.filterMilestones(allMilestones, selectedMilestoneFilter)
    }
    val filterCounts = remember(allMilestones) {
        var birthdays = 0
        var anniversaries = 0
        var remembrance = 0
        var scheduled = 0
        allMilestones.forEach { m ->
            when (m.eventType) {
                EventType.BIRTHDAY -> birthdays++
                EventType.WEDDING_ANNIVERSARY -> anniversaries++
                EventType.DEATH_ANNIVERSARY -> remembrance++
                EventType.FAMILY_FUNCTION, EventType.CUSTOM -> Unit
            }
            if (!m.isAutoDerived) scheduled++
        }
        mapOf(
            MilestoneFilter.ALL to allMilestones.size,
            MilestoneFilter.BIRTHDAYS to birthdays,
            MilestoneFilter.ANNIVERSARIES to anniversaries,
            MilestoneFilter.REMEMBRANCE to remembrance,
            MilestoneFilter.SCHEDULED to scheduled
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = activeListState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "events_header", contentType = "header") {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Milestones & Memories",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                when {
                                    selectedTab == 0 -> {
                                        editingEvent = null
                                        showAddEventDialog = true
                                    }
                                    memoriesSubTab == 0 -> {
                                        editingMemory = null
                                        showAddMemoryDialog = true
                                    }
                                    else -> {
                                        editingLendingRecord = null
                                        lendingPrefillQuery = ""
                                        lendingStartInAddPerson = false
                                        showAddLendingDialog = true
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier.testTag("add_event_or_memory_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = when {
                                    selectedTab == 0 -> "Add Event"
                                    memoriesSubTab == 0 -> "Add Memory"
                                    else -> "Add Item"
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    ActiveSpaceSwitcherChip(
                        spaceName = data.space.spaceName,
                        spaceCount = data.spaces.size.coerceAtLeast(1),
                        onClick = onOpenSpacesManager,
                        modifier = Modifier.testTag("events_switch_space_button")
                    )
                }
            }

            item(key = "events_mode_tabs", contentType = "tabs") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("Events & Calendar", "Family Memories").forEachIndexed { idx, label ->
                        SegmentedButton(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            shape = SegmentedButtonDefaults.itemShape(idx, 2)
                        ) {
                            Text(label, maxLines = 1)
                        }
                    }
                }
            }

            if (selectedTab == 0) {
                item(key = "events_filter_row", contentType = "filters") {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MilestoneFilter.entries.forEach { filter ->
                            val count = filterCounts[filter] ?: 0
                            FilterChip(
                                selected = selectedMilestoneFilter == filter,
                                onClick = { selectedMilestoneFilter = filter },
                                label = { Text("${filter.displayLabel} ($count)") },
                                modifier = Modifier.testTag("events_filter_${filter.name}")
                            )
                        }
                    }
                }

                if (filteredMilestones.isEmpty()) {
                    item(key = "events_empty_state", contentType = "empty") {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (allMilestones.isEmpty()) {
                                        "No birthdays, anniversaries, or death days yet."
                                    } else {
                                        "No ${selectedMilestoneFilter.displayLabel.lowercase()} added yet."
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Birth dates, married dates, and death dates added on profiles or links appear here automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    item(key = "events_double_tap_hint", contentType = "hint") {
                        Text(
                            text = "Double-tap any milestone for details, edit & delete",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("events_double_tap_hint")
                        )
                    }

                    items(filteredMilestones, key = { it.id }, contentType = { "milestone_card" }) { item ->
                        val primaryPerson = personMap[item.primaryPersonId]
                        val secondaryPerson = item.secondaryPersonId?.let { personMap[it] }
                        val rel = item.relationshipId?.let { relationshipMap[it] }
                        val manualEvt = item.manualEvent
                        val formattedDate = remember(item.dateText, dateFormat) {
                            DateFormatHelper.formatDate(item.dateText, dateFormat)
                        }
                        val primaryName = remember(primaryPerson?.id, primaryPerson?.fullName, data.displayNameByPersonId) {
                            primaryPerson?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) }
                        }
                        val secondaryName = remember(secondaryPerson?.id, secondaryPerson?.fullName, data.displayNameByPersonId) {
                            secondaryPerson?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) }
                        }

                        val (badgeBg, iconTint, iconVector) = when (item.eventType) {
                            EventType.BIRTHDAY -> Triple(WarmGoldSoft, WarmGold, Icons.Filled.Cake)
                            EventType.WEDDING_ANNIVERSARY -> Triple(RoseCoralSoft, RoseCoral, Icons.Filled.Favorite)
                            EventType.DEATH_ANNIVERSARY -> Triple(DeceasedContainer, DeceasedAccent, Icons.Filled.AutoAwesome)
                            EventType.FAMILY_FUNCTION, EventType.CUSTOM -> Triple(SageTealSoft, SageTeal, Icons.Filled.Event)
                        }

                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .combinedClickable(
                                    onClick = {
                                        if (primaryPerson != null) {
                                            onOpenPerson(primaryPerson.id)
                                        } else {
                                            inspectingMilestone = item
                                        }
                                    },
                                    onDoubleClick = { inspectingMilestone = item }
                                )
                                .testTag("milestone_card_${item.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    color = badgeBg,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(iconVector, contentDescription = item.eventType.displayLabel, tint = iconTint)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Surface(
                                            color = if (item.isAutoDerived) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            },
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = if (item.isAutoDerived) item.eventType.displayLabel else "Scheduled",
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = formattedDate,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        val daysUntil = item.daysUntilNext
                                        if (daysUntil != null && daysUntil in 0..30) {
                                            val upcomingLabel = when (daysUntil) {
                                                0 -> "Today"
                                                1 -> "Tomorrow"
                                                else -> "In ${daysUntil}d"
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = upcomingLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (item.subtitle.isNotBlank()) {
                                        Text(
                                            text = item.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (primaryPerson != null || secondaryPerson != null) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (primaryPerson != null && primaryName != null) {
                                                Text(
                                                    text = primaryName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.clickable { onOpenPerson(primaryPerson.id) }
                                                )
                                            }
                                            if (secondaryPerson != null && secondaryName != null) {
                                                Text(
                                                    text = "& $secondaryName",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.clickable { onOpenPerson(secondaryPerson.id) }
                                                )
                                            }
                                        }
                                    }
                                }
                                if (manualEvt != null) {
                                    if (manualEvt.reminderEnabled) {
                                        Icon(
                                            Icons.Filled.NotificationsActive,
                                            contentDescription = "Reminder enabled",
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDeleteEvent = manualEvt },
                                        modifier = Modifier.testTag("delete_event_${manualEvt.id}")
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete event", tint = MaterialTheme.colorScheme.error)
                                    }
                                } else if (rel != null) {
                                    IconButton(
                                        onClick = { onEditRelationship(rel) },
                                        modifier = Modifier.testTag("milestone_edit_relation_${rel.id}")
                                    ) {
                                        Icon(
                                            Icons.Filled.Edit,
                                            contentDescription = "Edit married date",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                item(key = "memories_sub_tabs", contentType = "tabs") {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = memoriesSubTab == 0,
                            onClick = { memoriesSubTab = 0 },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("memories_subtab_stories")
                        ) {
                            Text("Stories & Photos (${sortedMemories.size})", maxLines = 1)
                        }
                        SegmentedButton(
                            selected = memoriesSubTab == 1,
                            onClick = { memoriesSubTab = 1 },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("memories_subtab_lending")
                        ) {
                            Text("Lent & Borrowed (${data.lendingRecords.size})", maxLines = 1)
                        }
                    }
                }

                if (memoriesSubTab == 0) {
                    if (sortedMemories.isEmpty()) {
                        item(key = "memories_empty_state", contentType = "empty") {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("No family memories yet.", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text("Preserve family stories, traditions, and photos with the Android Photo Picker.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    } else {
                        item(key = "memories_double_tap_hint", contentType = "hint") {
                            Text(
                                text = "Double-tap any memory for details, edit & delete",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.testTag("memories_double_tap_hint")
                            )
                        }

                        items(sortedMemories, key = { it.id }, contentType = { "memory_card" }) { mem ->
                            val safeMediaUri = remember(mem.id, mem.mediaUri) {
                                SecuritySanitizer.sanitizeMediaUri(mem.mediaUri)
                            }
                            val emotion = remember(mem.id, mem.voiceNoteUri) {
                                PersonMemoriesHelper.emotionColorOf(mem)
                            }
                            val memType = remember(mem.id, mem.memoryType) {
                                MemoryType.safeValueOf(mem.memoryType)
                            }
                            val formattedDate = remember(mem.id, mem.eventDate, dateFormat) {
                                if (mem.eventDate.isBlank()) "" else DateFormatHelper.formatDate(mem.eventDate, dateFormat)
                            }
                            val taggedNames = remember(mem.id, mem.linkedPersonIds, personMap, data.displayNameByPersonId) {
                                mem.linkedPersonIds.mapNotNull { id ->
                                    personMap[id]?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) }
                                }
                            }

                            Card(
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .combinedClickable(
                                        onClick = {},
                                        onDoubleClick = { inspectingMemory = mem }
                                    )
                                    .testTag("memory_card_${mem.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (safeMediaUri.isNotBlank()) {
                                        AsyncImage(
                                            model = safeMediaUri,
                                            contentDescription = mem.title,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(190.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = mem.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        MemoryEmotionBadge(emotion = emotion)
                                        MemoryTypePill(type = memType)
                                    }
                                    if (formattedDate.isNotBlank()) {
                                        Text(
                                            text = formattedDate,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    if (mem.description.isNotBlank()) {
                                        Text(
                                            text = mem.description,
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 4,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (taggedNames.isNotEmpty()) {
                                        Text(
                                            text = "Featuring: ${taggedNames.joinToString(", ")}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    if (filteredLendingRecords.isNotEmpty()) {
                        item(key = "lending_double_tap_hint", contentType = "hint") {
                            Text(
                                text = "Double-tap any item for details, edit & delete",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    lendingMemoriesSectionItems(
                        data = data,
                        personMap = personMap,
                        dateFormat = dateFormat,
                        searchQuery = lendingSearchQuery,
                        onSearchQueryChange = { lendingSearchQuery = it },
                        selectedFilter = lendingFilter,
                        onFilterChange = { lendingFilter = it },
                        filteredRecords = filteredLendingRecords,
                        filterCounts = lendingFilterCounts,
                        onAddClick = { prefillQuery, startInAddPerson ->
                            editingLendingRecord = null
                            lendingPrefillQuery = prefillQuery.orEmpty()
                            lendingStartInAddPerson = startInAddPerson
                            showAddLendingDialog = true
                        },
                        onEditRecord = { rec ->
                            editingLendingRecord = rec
                            lendingPrefillQuery = ""
                            lendingStartInAddPerson = false
                            showAddLendingDialog = true
                        },
                        onDoubleClickRecord = { rec -> inspectingLending = rec },
                        onToggleReturned = onToggleLendingReturned,
                        onRequestDeleteRecord = { rec -> pendingDeleteLending = rec },
                        onOpenPerson = onOpenPerson
                    )
                }
            }
        }
    }

    // --- Detailed View Dialogs (opened via Double-Tap) ---

    inspectingMilestone?.let { item ->
        MilestoneDetailDialog(
            item = item,
            primaryPerson = personMap[item.primaryPersonId],
            secondaryPerson = item.secondaryPersonId?.let { personMap[it] },
            relationship = item.relationshipId?.let { relationshipMap[it] },
            displayNameByPersonId = data.displayNameByPersonId,
            onDismiss = { inspectingMilestone = null },
            onOpenPerson = onOpenPerson,
            onEditEvent = { evt ->
                editingEvent = evt
                showAddEventDialog = true
            },
            onDeleteEvent = { evt -> pendingDeleteEvent = evt },
            onEditRelationship = onEditRelationship,
            onEditPerson = onEditPerson
        )
    }

    inspectingMemory?.let { mem ->
        MemoryDetailDialog(
            memory = mem,
            personMap = personMap,
            displayNameByPersonId = data.displayNameByPersonId,
            onDismiss = { inspectingMemory = null },
            onOpenPerson = onOpenPerson,
            onEditMemory = { target ->
                editingMemory = target
                showAddMemoryDialog = true
            },
            onDeleteMemory = { target -> pendingDeleteMemory = target }
        )
    }

    inspectingLending?.let { rec ->
        LendingDetailDialog(
            record = rec,
            personMap = personMap,
            displayNameByPersonId = data.displayNameByPersonId,
            onDismiss = { inspectingLending = null },
            onOpenPerson = onOpenPerson,
            onToggleReturned = onToggleLendingReturned,
            onEditRecord = { target ->
                editingLendingRecord = target
                lendingPrefillQuery = ""
                lendingStartInAddPerson = false
                showAddLendingDialog = true
            },
            onDeleteRecord = { target -> pendingDeleteLending = target }
        )
    }

    // --- Create / Edit Dialogs ---

    if (showAddEventDialog) {
        AddOrEditEventDialog(
            data = data,
            personMap = personMap,
            editingEvent = editingEvent,
            onDismiss = {
                showAddEventDialog = false
                editingEvent = null
            },
            onSave = { personId, title, eventType, normalizedDate, timezoneId, desc, reminder ->
                val target = editingEvent
                if (target != null) {
                    onUpdateEvent(target, personId, title, eventType, normalizedDate, timezoneId, desc, reminder)
                } else {
                    onSaveEvent(personId, title, eventType, normalizedDate, timezoneId, desc, reminder)
                }
            }
        )
    }

    if (showAddMemoryDialog) {
        AddOrEditMemoryDialog(
            data = data,
            editingMemory = editingMemory,
            onDismiss = {
                showAddMemoryDialog = false
                editingMemory = null
            },
            onSave = { title, desc, memoryType, normalizedDate, mediaUri, emotionColor, linkedIds ->
                val target = editingMemory
                if (target != null) {
                    onUpdateMemory(target, title, desc, memoryType, normalizedDate, mediaUri, emotionColor, linkedIds)
                } else {
                    onSaveMemoryWithEmotion(title, desc, memoryType, normalizedDate, mediaUri, linkedIds, emotionColor)
                }
            }
        )
    }

    if (showAddLendingDialog) {
        AddOrEditLendingDialog(
            data = data,
            editingRecord = editingLendingRecord,
            initialPersonQuery = lendingPrefillQuery,
            startWithAddPersonExpanded = lendingStartInAddPerson,
            onDismiss = {
                showAddLendingDialog = false
                editingLendingRecord = null
            },
            onSave = onSaveLendingRecord,
            onQuickAddPerson = onQuickAddPersonForLending
        )
    }

    // --- Delete Confirmations ---

    pendingDeleteEvent?.let { evt ->
        ConfirmDeleteDialog(
            title = "Delete Event?",
            message = "Delete \"${evt.title}\"? This event and its reminder will be permanently removed.",
            confirmLabel = "Delete Event",
            confirmTestTag = "confirm_delete_event_button",
            onConfirm = { onDeleteEvent(evt.id) },
            onDismiss = { pendingDeleteEvent = null }
        )
    }

    pendingDeleteMemory?.let { mem ->
        ConfirmDeleteDialog(
            title = "Delete Memory?",
            message = "Delete \"${mem.title.ifBlank { "this memory" }}\"? It will be permanently removed.",
            confirmLabel = "Delete Memory",
            confirmTestTag = "confirm_delete_memory_button",
            onConfirm = { onDeleteMemory(mem.id) },
            onDismiss = { pendingDeleteMemory = null }
        )
    }

    pendingDeleteLending?.let { rec ->
        ConfirmDeleteDialog(
            title = "Delete Record?",
            message = "Remove \"${rec.itemName}\" (${rec.directionEnum.displayLabel}) from Lent & Borrowed?",
            confirmLabel = "Delete",
            confirmTestTag = "confirm_delete_lending_button",
            onConfirm = { onDeleteLendingRecord(rec.id) },
            onDismiss = { pendingDeleteLending = null }
        )
    }
}
