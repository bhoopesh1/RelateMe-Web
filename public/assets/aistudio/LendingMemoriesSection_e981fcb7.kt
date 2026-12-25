package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.domain.engine.DateFormatHelper
import com.example.domain.engine.LendingFilter
import com.example.domain.engine.LendingTrackerHelper
import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.model.AppDateFormat
import com.example.domain.model.Gender
import com.example.domain.model.LendingDirection
import com.example.domain.model.LendingRecord
import com.example.domain.model.Person
import com.example.ui.theme.LocalAdaptiveScreenMetrics
import com.example.ui.theme.LocalAppDateFormat
import com.example.ui.theme.SageTeal
import com.example.ui.theme.SageTealSoft
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldSoft
import com.example.ui.theme.responsiveDialogModifier
import com.example.ui.viewmodel.WorkspaceData

@OptIn(ExperimentalFoundationApi::class)
fun LazyListScope.lendingMemoriesSectionItems(
    data: WorkspaceData,
    personMap: Map<String, Person>,
    dateFormat: AppDateFormat,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    selectedFilter: LendingFilter,
    onFilterChange: (LendingFilter) -> Unit,
    filteredRecords: List<LendingRecord>,
    filterCounts: Map<LendingFilter, Int>,
    onAddClick: (prefillQuery: String?, startInAddPerson: Boolean) -> Unit,
    onEditRecord: (LendingRecord) -> Unit,
    onDoubleClickRecord: (LendingRecord) -> Unit = onEditRecord,
    onToggleReturned: (LendingRecord) -> Unit,
    onRequestDeleteRecord: (LendingRecord) -> Unit,
    onOpenPerson: (String) -> Unit,
) {
    item(key = "lending_search_and_actions") {
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search person or thing (pen, money, bag, car...)") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("lending_search_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onAddClick(searchQuery.takeIf { it.isNotBlank() }, true) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lending_quick_add_person_cta")
                    ) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Add Person", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = { onAddClick(null, false) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lending_add_item_inline_cta")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Add Item", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Filled.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Ordered by returning date (soonest first)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    item(key = "lending_filter_chips") {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LendingFilter.entries.forEach { filter ->
                val count = filterCounts[filter] ?: 0
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text("${filter.displayLabel} ($count)") },
                    modifier = Modifier.testTag("lending_filter_${filter.name}")
                )
            }
        }
    }

    if (filteredRecords.isEmpty()) {
        item(key = "lending_empty_state") {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = if (data.lendingRecords.isEmpty()) {
                            "No lent or borrowed items yet."
                        } else {
                            "No matching items found."
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Note anything you lent or borrowed (pen, money, bag, car, solder, etc.) with given/taken dates, returning dates, and linked people.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    } else {
        items(filteredRecords, key = { it.id }, contentType = { "lending_card" }) { record ->
            val dir = record.directionEnum
            val linkedPerson = personMap[record.personId]
            val personDisplay = remember(record.personId, record.personNameSnapshot, linkedPerson, data.displayNameByPersonId) {
                LendingTrackerHelper.resolvePersonName(
                    record = record,
                    personMap = personMap,
                    displayNameByPersonId = data.displayNameByPersonId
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

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (record.returned) {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                ),
                border = BorderStroke(
                    width = 1.dp,
                    color = when {
                        badge.isOverdue -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                        else -> MaterialTheme.colorScheme.outline
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        onClick = {},
                        onDoubleClick = { onDoubleClickRecord(record) }
                    )
                    .testTag("lending_card_${record.id}")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            color = badgeBg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(iconVector, contentDescription = dir.displayLabel, tint = iconTint)
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = record.itemName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textDecoration = if (record.returned) TextDecoration.LineThrough else TextDecoration.None,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    color = badgeBg,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = dir.shortLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = iconTint,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Surface(
                                color = when {
                                    badge.isReturned -> MaterialTheme.colorScheme.secondaryContainer
                                    badge.isOverdue -> MaterialTheme.colorScheme.errorContainer
                                    badge.isDueSoon -> MaterialTheme.colorScheme.tertiaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceVariant
                                },
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = badge.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = when {
                                        badge.isReturned -> MaterialTheme.colorScheme.onSecondaryContainer
                                        badge.isOverdue -> MaterialTheme.colorScheme.onErrorContainer
                                        badge.isDueSoon -> MaterialTheme.colorScheme.onTertiaryContainer
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = { onEditRecord(record) },
                            modifier = Modifier.testTag("lending_edit_${record.id}")
                        ) {
                            Icon(
                                Icons.Filled.Edit,
                                contentDescription = "Edit item",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { onRequestDeleteRecord(record) },
                            modifier = Modifier.testTag("lending_delete_${record.id}")
                        ) {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = "Delete item",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }

                    // Person row (tappable to open profile if linked)
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = linkedPerson != null) {
                                linkedPerson?.let { onOpenPerson(it.id) }
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${dir.personPreposition}: $personDisplay",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            if (linkedPerson != null) {
                                Text(
                                    text = "View Profile",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    // Given/Taken Date & Returning Date strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = dir.dateActionLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = record.givenOrTakenDate.takeIf { it.isNotBlank() }
                                    ?.let { DateFormatHelper.formatDate(it, dateFormat) }
                                    ?: "Not set",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Returning Date",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = record.returnDate.takeIf { it.isNotBlank() }
                                    ?.let { DateFormatHelper.formatDate(it, dateFormat) }
                                    ?: "Not set",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    badge.isOverdue -> MaterialTheme.colorScheme.error
                                    record.returnDate.isNotBlank() -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        OutlinedButton(
                            onClick = { onToggleReturned(record) },
                            modifier = Modifier.testTag("lending_toggle_returned_${record.id}")
                        ) {
                            Icon(
                                imageVector = if (record.returned) {
                                    Icons.Filled.CheckCircle
                                } else {
                                    Icons.Filled.RadioButtonUnchecked
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (record.returned) "Returned" else "Mark Done", maxLines = 1)
                        }
                    }

                    if (record.notes.isNotBlank()) {
                        Text(
                            text = record.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOrEditLendingDialog(
    data: WorkspaceData,
    editingRecord: LendingRecord?,
    initialPersonQuery: String = "",
    startWithAddPersonExpanded: Boolean = false,
    onDismiss: () -> Unit,
    onSave: (LendingRecord) -> Unit,
    onQuickAddPerson: (
        fullName: String,
        nickname: String,
        gender: Gender,
        city: String,
        relationTag: String,
        onCreated: (Person) -> Unit,
    ) -> Unit,
) {
    val dateFormat = LocalAppDateFormat.current
    val personMap = remember(data.persons) { data.persons.associateBy { it.id } }

    var direction by remember(editingRecord?.id) {
        mutableStateOf(editingRecord?.directionEnum ?: LendingDirection.LENT)
    }
    var itemName by remember(editingRecord?.id) {
        mutableStateOf(editingRecord?.itemName.orEmpty())
    }
    var notes by remember(editingRecord?.id) {
        mutableStateOf(editingRecord?.notes.orEmpty())
    }
    var givenOrTakenDate by remember(editingRecord?.id, dateFormat) {
        mutableStateOf(
            DateFormatHelper.formatDate(
                editingRecord?.givenOrTakenDate?.ifBlank { LendingTrackerHelper.todayIso() }
                    ?: LendingTrackerHelper.todayIso(),
                dateFormat
            )
        )
    }
    var returnDate by remember(editingRecord?.id, dateFormat) {
        mutableStateOf(
            DateFormatHelper.formatDate(
                editingRecord?.returnDate.orEmpty(),
                dateFormat
            )
        )
    }

    var selectedPersonId by remember(editingRecord?.id) {
        mutableStateOf(editingRecord?.personId.orEmpty())
    }
    var selectedPersonName by remember(editingRecord?.id) {
        mutableStateOf(
            editingRecord?.let { rec ->
                personMap[rec.personId]?.let {
                    PersonNameDisambiguator.displayName(it, data.displayNameByPersonId)
                } ?: rec.personNameSnapshot
            }.orEmpty()
        )
    }
    var personSearchQuery by remember(editingRecord?.id, initialPersonQuery) {
        mutableStateOf(initialPersonQuery)
    }
    var showAddNewPersonPanel by remember(editingRecord?.id, startWithAddPersonExpanded) {
        mutableStateOf(startWithAddPersonExpanded)
    }

    // Inline quick-add person state
    var newFullName by remember(initialPersonQuery) { mutableStateOf(initialPersonQuery) }
    var newNickname by remember { mutableStateOf("") }
    var newGender by remember { mutableStateOf(Gender.UNKNOWN) }
    var newCity by remember { mutableStateOf("") }
    var newRelationTag by remember { mutableStateOf("Friend") }

    val matchingCandidates = remember(data.persons, personSearchQuery, data.displayNameByPersonId) {
        LendingTrackerHelper.searchPersons(
            persons = data.persons,
            query = personSearchQuery,
            displayNameByPersonId = data.displayNameByPersonId,
            requireQuery = true
        ).map { p ->
            val label = PersonNameDisambiguator.displayName(p, data.displayNameByPersonId)
            val sub = listOfNotNull(
                p.nickname.takeIf { it.isNotBlank() },
                p.city.takeIf { it.isNotBlank() },
                p.district.takeIf { it.isNotBlank() && !it.equals(p.city, ignoreCase = true) }
            ).joinToString(" • ")
            Triple(p, label, sub)
        }
    }
    val visibleCandidates = remember(matchingCandidates) { matchingCandidates.take(25) }

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    if (editingRecord == null) "Log Lent / Borrowed Item" else "Edit Lent / Borrowed Item",
                    maxLines = 2
                )
            }
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = adaptiveMetrics.dialogMaxBodyHeight),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        LendingDirection.entries.forEachIndexed { idx, dir ->
                            SegmentedButton(
                                selected = direction == dir,
                                onClick = { direction = dir },
                                shape = SegmentedButtonDefaults.itemShape(idx, LendingDirection.entries.size),
                                modifier = Modifier.testTag("lending_direction_${dir.name}")
                            ) {
                                Text(dir.displayLabel, maxLines = 1)
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = itemName,
                        onValueChange = { itemName = it },
                        label = { Text("Item / Thing * (Pen, Money, Bag, Car, Solder...)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lending_item_input")
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        LendingTrackerHelper.suggestedThings.forEach { thing ->
                            AssistChip(
                                onClick = { itemName = thing },
                                label = { Text(thing) },
                                modifier = Modifier.testTag("lending_quick_thing_${thing.lowercase()}")
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = givenOrTakenDate,
                        onValueChange = { givenOrTakenDate = it },
                        label = { Text("${direction.dateActionLabel} (${dateFormat.patternLabel})") },
                        placeholder = { Text("e.g. ${dateFormat.example}") },
                        trailingIcon = {
                            TextButton(
                                onClick = {
                                    givenOrTakenDate = DateFormatHelper.formatDate(
                                        LendingTrackerHelper.todayIso(),
                                        dateFormat
                                    )
                                }
                            ) { Text("Today") }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lending_given_date_input")
                    )
                }

                item {
                    OutlinedTextField(
                        value = returnDate,
                        onValueChange = { returnDate = it },
                        label = { Text("Date of Returning (${dateFormat.patternLabel})") },
                        placeholder = { Text("e.g. ${dateFormat.example}") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lending_return_date_input")
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("Today" to 0, "+3 days" to 3, "+7 days" to 7, "+14 days" to 14, "+30 days" to 30).forEach { (label, days) ->
                            AssistChip(
                                onClick = {
                                    returnDate = DateFormatHelper.formatDate(
                                        LendingTrackerHelper.offsetDaysFromTodayIso(days),
                                        dateFormat
                                    )
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Person (${direction.personPreposition}) *",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = {
                                        showAddNewPersonPanel = !showAddNewPersonPanel
                                        if (showAddNewPersonPanel && newFullName.isBlank() && personSearchQuery.isNotBlank()) {
                                            newFullName = personSearchQuery
                                        }
                                    },
                                    modifier = Modifier.testTag("lending_dialog_add_person_btn")
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (showAddNewPersonPanel) "Search Existing" else "Add New Person")
                                }
                            }

                            val activePerson = personMap[selectedPersonId]
                            val activeLabel = activePerson?.let {
                                PersonNameDisambiguator.displayName(it, data.displayNameByPersonId)
                            } ?: selectedPersonName

                            if (activeLabel.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = activeLabel.take(1).uppercase(),
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = activeLabel,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = {
                                                selectedPersonId = ""
                                                selectedPersonName = ""
                                            }
                                        ) {
                                            Text("Change")
                                        }
                                    }
                                }
                            }

                            if (showAddNewPersonPanel) {
                                OutlinedTextField(
                                    value = newFullName,
                                    onValueChange = { newFullName = it },
                                    label = { Text("New Person Full Name *") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("lending_new_person_name_input")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = newNickname,
                                        onValueChange = { newNickname = it },
                                        label = { Text("Nickname") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = newCity,
                                        onValueChange = { newCity = it },
                                        label = { Text("City") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(Gender.MALE, Gender.FEMALE, Gender.OTHER).forEach { g ->
                                        FilterChip(
                                            selected = newGender == g,
                                            onClick = { newGender = g },
                                            label = { Text(g.displayLabel) }
                                        )
                                    }
                                }
                                Text(
                                    text = "Relation (optional):",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf("Friend", "Best Friend", "Known Person", "Known Relative", "").forEach { tag ->
                                        FilterChip(
                                            selected = newRelationTag == tag,
                                            onClick = { newRelationTag = tag },
                                            label = { Text(tag.ifBlank { "No Link" }) }
                                        )
                                    }
                                }
                                Button(
                                    enabled = newFullName.isNotBlank(),
                                    onClick = {
                                        onQuickAddPerson(
                                            newFullName,
                                            newNickname,
                                            newGender,
                                            newCity,
                                            newRelationTag
                                        ) { created ->
                                            selectedPersonId = created.id
                                            selectedPersonName = created.fullName
                                            personSearchQuery = ""
                                            newFullName = ""
                                            newNickname = ""
                                            newCity = ""
                                            showAddNewPersonPanel = false
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("lending_confirm_quick_add_person")
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Save & Select Person")
                                }
                            } else {
                                OutlinedTextField(
                                    value = personSearchQuery,
                                    onValueChange = { personSearchQuery = it },
                                    label = { Text("Search Existing Person") },
                                    placeholder = { Text("Start typing a name, nickname, or city...") },
                                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                    trailingIcon = {
                                        if (personSearchQuery.isNotBlank()) {
                                            IconButton(onClick = { personSearchQuery = "" }) {
                                                Icon(Icons.Filled.Close, contentDescription = "Clear person search")
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("lending_dialog_person_search")
                                )
                                if (personSearchQuery.isBlank() && activeLabel.isBlank()) {
                                    Text(
                                        text = if (data.persons.isEmpty()) {
                                            "No people yet. Tap Add New Person above."
                                        } else {
                                            "Type a letter above to compare and show matching names."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.testTag("lending_person_type_hint")
                                    )
                                }
                            }
                        }
                    }
                }

                if (!showAddNewPersonPanel && personSearchQuery.isNotBlank()) {
                    if (visibleCandidates.isEmpty()) {
                        item(key = "lending_person_no_match") {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "No match for \"$personSearchQuery\"",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.weight(1f)
                                    )
                                    TextButton(
                                        onClick = {
                                            newFullName = personSearchQuery.trim()
                                            showAddNewPersonPanel = true
                                        }
                                    ) {
                                        Text("+ Create")
                                    }
                                }
                            }
                        }
                    } else {
                        items(visibleCandidates, key = { "pick_${it.first.id}" }) { (person, label, sub) ->
                            val isSelected = person.id == selectedPersonId
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedPersonId = person.id
                                        selectedPersonName = label
                                        personSearchQuery = ""
                                    }
                                    .testTag("lending_pick_person_${person.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        if (matchingCandidates.size > visibleCandidates.size) {
                            item(key = "lending_person_more_hint") {
                                Text(
                                    text = "Showing top ${visibleCandidates.size} of ${matchingCandidates.size} matches — keep typing to narrow",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Details / Amount / Notes (optional)") },
                        placeholder = { Text("e.g. ₹500 cash, 60W soldering iron, return after trip") },
                        minLines = 2,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lending_notes_input")
                    )
                }
            }
        },
        confirmButton = {
            val resolvedName = personMap[selectedPersonId]?.let {
                PersonNameDisambiguator.displayName(it, data.displayNameByPersonId)
            } ?: selectedPersonName
            Button(
                enabled = itemName.isNotBlank() && (selectedPersonId.isNotBlank() || resolvedName.isNotBlank()),
                onClick = {
                    val base = editingRecord ?: LendingRecord()
                    onSave(
                        base.copy(
                            personId = selectedPersonId,
                            personNameSnapshot = resolvedName,
                            direction = direction.name,
                            itemName = itemName.trim(),
                            notes = notes.trim(),
                            givenOrTakenDate = DateFormatHelper.normalizeForStorage(givenOrTakenDate, dateFormat),
                            returnDate = DateFormatHelper.normalizeForStorage(returnDate, dateFormat)
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("lending_save_button")
            ) {
                Text(if (editingRecord == null) "Save Item" else "Update Item")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
