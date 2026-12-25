package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import com.example.core.SecuritySanitizer
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed as staggeredItemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.engine.DateFormatHelper
import com.example.domain.engine.MemoryListSection
import com.example.domain.engine.PersonMemoriesHelper
import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.model.AppDateFormat
import com.example.domain.model.FamilyMemory
import com.example.domain.model.MemoryEmotionColor
import com.example.domain.model.MemoryGroupBy
import com.example.domain.model.MemoryType
import com.example.domain.model.Person
import com.example.ui.theme.LocalAppDateFormat

@Composable
internal fun FolderEmptyStateCard(
    displayName: String,
    accent: Color,
    isComposerExpanded: Boolean,
    onAddClick: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.FolderOpen,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(42.dp)
            )
            Text(
                text = "$displayName's Memory Folder is empty",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Save stories, trips, family traditions, and photos here. Edit any memory anytime to tag it with Green, Blue, or Red emotion colors.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!isComposerExpanded) {
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = onAddClick,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add First Special Memory")
                }
            }
        }
    }
}

@Composable
internal fun FolderFilterEmptyCard(
    totalCount: Int,
    accent: Color,
    border: Color,
    onClearFilters: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Search,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = "No matching memories in this view",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Try another keyword or reset the folder head color filter.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onClearFilters,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Show All ($totalCount)")
            }
        }
    }
}

/**
 * Hero featured spotlight card for the newest memory with diagonal gradient, colored accent rail,
 * photo preview, inline expand/collapse story, and Edit/Delete controls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DynamicSpotlightMemoryCard(
    memory: FamilyMemory,
    personId: String,
    personMap: Map<String, Person>,
    displayNameByPersonId: Map<String, String>,
    folderAccent: Color,
    folderBorder: Color,
    onEdit: (FamilyMemory) -> Unit,
    onDelete: (FamilyMemory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateFormat = LocalAppDateFormat.current
    val memType = MemoryType.safeValueOf(memory.memoryType)
    val memEmotion = PersonMemoriesHelper.emotionColorOf(memory)
    val memColor = rememberEmotionColors(memEmotion)
    val accent = if (memEmotion != MemoryEmotionColor.NONE) memColor.accent else folderAccent
    val border = if (memEmotion != MemoryEmotionColor.NONE) memColor.border else folderBorder
    var expanded by rememberSaveable(memory.id) { mutableStateOf(true) }

    val otherLinkedNames = remember(memory.linkedPersonIds, personId, personMap, displayNameByPersonId) {
        memory.linkedPersonIds
            .filter { it != personId }
            .mapNotNull { pid ->
                personMap[pid]?.let { PersonNameDisambiguator.displayName(it, displayNameByPersonId) }
            }
    }

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.5.dp, border),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .clickable { expanded = !expanded }
            .testTag("folder_memory_card_${memory.id}")
    ) {
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(accent, accent.copy(alpha = 0.45f))
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                memColor.headSurface.copy(alpha = 0.42f),
                                MaterialTheme.colorScheme.surface
                            )
                        )
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = accent.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Latest Spotlight",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                            }
                        }
                        MemoryTypePill(memType)
                        MemoryEmotionBadge(memEmotion)
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onEdit(memory) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("folder_edit_memory_${memory.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Edit,
                                contentDescription = "Edit memory ${memory.title}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = { onDelete(memory) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("folder_delete_memory_${memory.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "Delete memory ${memory.title}",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                val safeMemUri = SecuritySanitizer.sanitizeMediaUri(memory.mediaUri)
                if (safeMemUri.isNotBlank()) {
                    AsyncImage(
                        model = safeMemUri,
                        contentDescription = memory.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 150.dp, max = 230.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = memory.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (memory.eventDate.isNotBlank()) {
                        Text(
                            text = DateFormatHelper.formatDate(memory.eventDate, dateFormat),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = accent
                        )
                    }
                }

                if (memory.description.isNotBlank()) {
                    Text(
                        text = memory.description,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 22.sp,
                        maxLines = if (expanded) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (otherLinkedNames.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        otherLinkedNames.forEach { otherName ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "With $otherName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dynamic View 1: "Listing of Lists" — Top Latest Spotlight + Collapsible grouped sub-lists
 * organized dynamically by Emotion Color, Memory Category Type, or Date Period.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SmartListsMemoryFeed(
    listState: LazyListState,
    personMemories: List<FamilyMemory>,
    filteredMemories: List<FamilyMemory>,
    personId: String,
    displayName: String,
    personMap: Map<String, Person>,
    displayNameByPersonId: Map<String, String>,
    groupBy: MemoryGroupBy,
    onGroupByChange: (MemoryGroupBy) -> Unit,
    accent: Color,
    border: Color,
    headSurface: Color,
    isComposerExpanded: Boolean,
    onExpandComposer: () -> Unit,
    onClearFilters: () -> Unit,
    onEditMemory: (FamilyMemory) -> Unit,
    onDeleteMemory: (FamilyMemory) -> Unit,
    composerContent: @Composable () -> Unit,
) {
    val dateFormat = LocalAppDateFormat.current
    val sections = remember(filteredMemories, groupBy) {
        PersonMemoriesHelper.groupMemories(filteredMemories, groupBy)
    }
    val collapsedSectionKeys = remember(groupBy) { mutableStateMapOf<String, Boolean>() }
    val expandedMemoryIds = remember { mutableStateMapOf<String, Boolean>() }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("folder_memories_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "memory_composer_panel") {
            composerContent()
        }

        if (filteredMemories.isNotEmpty()) {
            item(key = "smart_lists_groupby_bar") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MemoryGroupBy.entries.forEach { mode ->
                            val selected = groupBy == mode
                            val icon = when (mode) {
                                MemoryGroupBy.EMOTION -> Icons.Filled.Palette
                                MemoryGroupBy.TYPE -> Icons.Filled.Category
                                MemoryGroupBy.PERIOD -> Icons.Filled.CalendarMonth
                            }
                            Surface(
                                color = if (selected) headSurface else MaterialTheme.colorScheme.surface,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.3.dp else 1.dp,
                                    color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant
                                ),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .testTag("folder_groupby_${mode.name.lowercase()}")
                                    .clickable { onGroupByChange(mode) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = mode.displayLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                    if (sections.size > 1) {
                        val allCollapsed = sections.all { collapsedSectionKeys[it.key] == true }
                        TextButton(
                            onClick = {
                                val nextCollapsed = !allCollapsed
                                sections.forEach { collapsedSectionKeys[it.key] = nextCollapsed }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (allCollapsed) "Expand All" else "Collapse All",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        when {
            personMemories.isEmpty() -> {
                item(key = "empty_folder_card") {
                    FolderEmptyStateCard(
                        displayName = displayName,
                        accent = accent,
                        isComposerExpanded = isComposerExpanded,
                        onAddClick = onExpandComposer
                    )
                }
            }

            filteredMemories.isEmpty() -> {
                item(key = "empty_filter_card") {
                    FolderFilterEmptyCard(
                        totalCount = personMemories.size,
                        accent = accent,
                        border = border,
                        onClearFilters = onClearFilters
                    )
                }
            }

            else -> {
                val spotlight = filteredMemories.first()
                item(key = "spotlight_${spotlight.id}") {
                    DynamicSpotlightMemoryCard(
                        memory = spotlight,
                        personId = personId,
                        personMap = personMap,
                        displayNameByPersonId = displayNameByPersonId,
                        folderAccent = accent,
                        folderBorder = border,
                        onEdit = onEditMemory,
                        onDelete = onDeleteMemory,
                        modifier = Modifier.animateItem(
                            fadeInSpec = tween(220),
                            fadeOutSpec = tween(150),
                            placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                        )
                    )
                }

                // Dynamic Grouped Sub-Lists ("Listing of Lists")
                itemsIndexed(
                    items = sections,
                    key = { _, section -> "section_${section.key}" }
                ) { _, section ->
                    val sectionPalette = rememberEmotionColors(section.emotionAccent)
                    val isCollapsed = collapsedSectionKeys[section.key] == true
                    val headerAccent = if (section.emotionAccent != MemoryEmotionColor.NONE) {
                        sectionPalette.accent
                    } else {
                        accent
                    }
                    val headerSurface = if (section.emotionAccent != MemoryEmotionColor.NONE) {
                        sectionPalette.headSurface
                    } else {
                        headSurface
                    }
                    val sectionBorder = if (section.emotionAccent != MemoryEmotionColor.NONE) {
                        sectionPalette.border
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(20.dp),
                        tonalElevation = 1.dp,
                        border = BorderStroke(1.1.dp, sectionBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = tween(220),
                                fadeOutSpec = tween(150),
                                placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                            )
                            .testTag("folder_list_section_${section.key}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Interactive Colored Collection Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                headerSurface.copy(alpha = 0.9f),
                                                headerSurface.copy(alpha = 0.35f)
                                            )
                                        )
                                    )
                                    .clickable { collapsedSectionKeys[section.key] = !isCollapsed }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(headerAccent, CircleShape)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = section.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = headerAccent,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = section.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, sectionBorder)
                                ) {
                                    Text(
                                        text = "${section.memories.size}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = headerAccent,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                                Icon(
                                    imageVector = if (isCollapsed) Icons.Filled.ExpandMore else Icons.Filled.ExpandLess,
                                    contentDescription = if (isCollapsed) "Expand ${section.title}" else "Collapse ${section.title}",
                                    tint = headerAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            AnimatedVisibility(
                                visible = !isCollapsed,
                                enter = fadeIn(tween(180)) + expandVertically(),
                                exit = fadeOut(tween(130)) + shrinkVertically()
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    section.memories.forEachIndexed { rowIndex, mem ->
                                        if (rowIndex > 0) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                                modifier = Modifier.padding(horizontal = 14.dp)
                                            )
                                        }
                                        val memEmotion = PersonMemoriesHelper.emotionColorOf(mem)
                                        val memColors = rememberEmotionColors(memEmotion)
                                        val memType = MemoryType.safeValueOf(mem.memoryType)
                                        val rowAccent = if (memEmotion != MemoryEmotionColor.NONE) memColors.accent else headerAccent
                                        val isRowExpanded = expandedMemoryIds[mem.id] == true || section.memories.size <= 3
                                        val otherLinked = mem.linkedPersonIds
                                            .filter { it != personId }
                                            .mapNotNull { pid ->
                                                personMap[pid]?.let { PersonNameDisambiguator.displayName(it, displayNameByPersonId) }
                                            }

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(IntrinsicSize.Min)
                                                .animateContentSize()
                                                .clickable {
                                                    expandedMemoryIds[mem.id] = !(expandedMemoryIds[mem.id] == true)
                                                }
                                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                                .testTag("folder_list_row_${mem.id}"),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            // Thin colored vertical accent marker
                                            Box(
                                                modifier = Modifier
                                                    .padding(top = 4.dp)
                                                    .width(3.5.dp)
                                                    .fillMaxHeight()
                                                    .clip(CircleShape)
                                                    .background(rowAccent)
                                            )

                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    MemoryTypePill(memType)
                                                    MemoryEmotionBadge(memEmotion)
                                                    if (mem.eventDate.isNotBlank()) {
                                                        Text(
                                                            text = DateFormatHelper.formatDate(mem.eventDate, dateFormat),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Medium,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.align(Alignment.CenterVertically)
                                                        )
                                                    }
                                                }

                                                Text(
                                                    text = mem.title,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold
                                                )

                                                val safeRowUri = SecuritySanitizer.sanitizeMediaUri(mem.mediaUri)
                                                if (safeRowUri.isNotBlank() && isRowExpanded) {
                                                    AsyncImage(
                                                        model = safeRowUri,
                                                        contentDescription = mem.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .heightIn(min = 120.dp, max = 200.dp)
                                                            .clip(RoundedCornerShape(12.dp))
                                                    )
                                                }

                                                if (mem.description.isNotBlank()) {
                                                    Text(
                                                        text = mem.description,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        lineHeight = 20.sp,
                                                        maxLines = if (isRowExpanded) Int.MAX_VALUE else 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }

                                                if (otherLinked.isNotEmpty() && isRowExpanded) {
                                                    FlowRow(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        otherLinked.forEach { name ->
                                                            Surface(
                                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                                shape = RoundedCornerShape(8.dp)
                                                            ) {
                                                                Text(
                                                                    text = "With $name",
                                                                    style = MaterialTheme.typography.labelSmall,
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                                )
                                                            }
                                                        }
                                                    }
                                                }
                                            }

                                            Column(
                                                verticalArrangement = Arrangement.Top,
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                IconButton(
                                                    onClick = { onEditMemory(mem) },
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("folder_row_edit_${mem.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Edit,
                                                        contentDescription = "Edit memory ${mem.title}",
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { onDeleteMemory(mem) },
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .testTag("folder_row_delete_${mem.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.DeleteOutline,
                                                        contentDescription = "Delete memory ${mem.title}",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dynamic View 2: Editorial Story Timeline with a continuous colored spine drawn on Canvas
 * behind each milestone node and expandable asymmetrical memory cards.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TimelineMemoryFeed(
    listState: LazyListState,
    personMemories: List<FamilyMemory>,
    filteredMemories: List<FamilyMemory>,
    personId: String,
    displayName: String,
    personMap: Map<String, Person>,
    displayNameByPersonId: Map<String, String>,
    accent: Color,
    border: Color,
    headSurface: Color,
    isComposerExpanded: Boolean,
    onExpandComposer: () -> Unit,
    onClearFilters: () -> Unit,
    onEditMemory: (FamilyMemory) -> Unit,
    onDeleteMemory: (FamilyMemory) -> Unit,
    composerContent: @Composable () -> Unit,
) {
    val dateFormat = LocalAppDateFormat.current
    val lineTrackColor = MaterialTheme.colorScheme.outlineVariant

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .testTag("folder_timeline_list"),
        contentPadding = PaddingValues(start = 14.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        item(key = "memory_composer_panel") {
            Box(modifier = Modifier.padding(bottom = 14.dp)) {
                composerContent()
            }
        }

        when {
            personMemories.isEmpty() -> {
                item(key = "empty_folder_card") {
                    FolderEmptyStateCard(
                        displayName = displayName,
                        accent = accent,
                        isComposerExpanded = isComposerExpanded,
                        onAddClick = onExpandComposer
                    )
                }
            }

            filteredMemories.isEmpty() -> {
                item(key = "empty_filter_card") {
                    FolderFilterEmptyCard(
                        totalCount = personMemories.size,
                        accent = accent,
                        border = border,
                        onClearFilters = onClearFilters
                    )
                }
            }

            else -> {
                itemsIndexed(
                    items = filteredMemories,
                    key = { _, mem -> "tl_${mem.id}" }
                ) { index, mem ->
                    val memEmotion = PersonMemoriesHelper.emotionColorOf(mem)
                    val memColor = rememberEmotionColors(memEmotion)
                    val memType = MemoryType.safeValueOf(mem.memoryType)
                    val nodeAccent = if (memEmotion != MemoryEmotionColor.NONE) memColor.accent else accent
                    val isFirst = index == 0
                    val isLast = index == filteredMemories.lastIndex
                    var expanded by rememberSaveable(mem.id) { mutableStateOf(isFirst) }

                    val otherLinkedNames = mem.linkedPersonIds
                        .filter { it != personId }
                        .mapNotNull { pid ->
                            personMap[pid]?.let { PersonNameDisambiguator.displayName(it, displayNameByPersonId) }
                        }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .animateItem(
                                fadeInSpec = tween(220),
                                fadeOutSpec = tween(150),
                                placementSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)
                            )
                            .testTag("folder_timeline_card_${mem.id}"),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Continuous Timeline Spine + Glowing Node
                        Box(
                            modifier = Modifier
                                .width(28.dp)
                                .fillMaxHeight()
                                .drawBehind {
                                    val x = size.width / 2f
                                    val nodeY = 26.dp.toPx()
                                    val strokeW = 2.5.dp.toPx()
                                    if (!isFirst) {
                                        drawLine(
                                            color = lineTrackColor,
                                            start = Offset(x, 0f),
                                            end = Offset(x, nodeY - 8.dp.toPx()),
                                            strokeWidth = strokeW,
                                            cap = StrokeCap.Round
                                        )
                                    }
                                    if (!isLast) {
                                        drawLine(
                                            brush = Brush.verticalGradient(
                                                colors = listOf(nodeAccent.copy(alpha = 0.55f), lineTrackColor)
                                            ),
                                            start = Offset(x, nodeY + 8.dp.toPx()),
                                            end = Offset(x, size.height),
                                            strokeWidth = strokeW,
                                            cap = StrokeCap.Round
                                        )
                                    }
                                    // Halo + Solid Center Dot
                                    drawCircle(
                                        color = nodeAccent.copy(alpha = if (isFirst) 0.24f else 0.16f),
                                        radius = if (isFirst) 11.dp.toPx() else 9.dp.toPx(),
                                        center = Offset(x, nodeY)
                                    )
                                    drawCircle(
                                        color = nodeAccent,
                                        radius = if (isFirst) 5.5.dp.toPx() else 4.5.dp.toPx(),
                                        center = Offset(x, nodeY)
                                    )
                                }
                        )

                        Spacer(Modifier.width(8.dp))

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(
                                width = if (isFirst || memEmotion != MemoryEmotionColor.NONE) 1.4.dp else 1.dp,
                                color = if (memEmotion != MemoryEmotionColor.NONE) memColor.border else if (isFirst) border else MaterialTheme.colorScheme.outlineVariant
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = if (isFirst) 3.dp else 1.dp),
                            modifier = Modifier
                                .weight(1f)
                                .padding(bottom = 14.dp)
                                .animateContentSize()
                                .clickable { expanded = !expanded }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (isFirst) {
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    headSurface.copy(alpha = 0.45f),
                                                    MaterialTheme.colorScheme.surface
                                                )
                                            )
                                        } else {
                                            Brush.linearGradient(
                                                colors = listOf(
                                                    MaterialTheme.colorScheme.surface,
                                                    MaterialTheme.colorScheme.surface
                                                )
                                            )
                                        }
                                    )
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (mem.eventDate.isNotBlank()) {
                                            Surface(
                                                color = nodeAccent.copy(alpha = 0.12f),
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = DateFormatHelper.formatDate(mem.eventDate, dateFormat),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = nodeAccent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        if (isFirst && filteredMemories.size > 1) {
                                            Surface(
                                                color = headSurface,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "Newest",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accent,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        MemoryTypePill(memType)
                                        MemoryEmotionBadge(memEmotion)
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(
                                            onClick = { onEditMemory(mem) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("folder_edit_memory_${mem.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Edit memory ${mem.title}",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteMemory(mem) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("folder_delete_memory_${mem.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete memory ${mem.title}",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }

                                val safeCardUri = SecuritySanitizer.sanitizeMediaUri(mem.mediaUri)
                                if (safeCardUri.isNotBlank()) {
                                    AsyncImage(
                                        model = safeCardUri,
                                        contentDescription = mem.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 140.dp, max = 230.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    )
                                }

                                Text(
                                    text = mem.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                if (mem.description.isNotBlank()) {
                                    Text(
                                        text = mem.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        lineHeight = 21.sp,
                                        maxLines = if (expanded) Int.MAX_VALUE else 3,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                if (otherLinkedNames.isNotEmpty() && expanded) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        otherLinkedNames.forEach { otherName ->
                                            Surface(
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                shape = RoundedCornerShape(8.dp)
                                            ) {
                                                Text(
                                                    text = "With $otherName",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Dynamic View 3: Responsive Staggered Bento / Mosaic Grid (`StaggeredGridCells.Adaptive(158.dp)`),
 * spanning 2 columns on phones and expanding smoothly on foldables/tablets.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MosaicMemoryGrid(
    gridState: LazyStaggeredGridState,
    personMemories: List<FamilyMemory>,
    filteredMemories: List<FamilyMemory>,
    personId: String,
    displayName: String,
    personMap: Map<String, Person>,
    displayNameByPersonId: Map<String, String>,
    accent: Color,
    border: Color,
    isComposerExpanded: Boolean,
    onExpandComposer: () -> Unit,
    onClearFilters: () -> Unit,
    onEditMemory: (FamilyMemory) -> Unit,
    onDeleteMemory: (FamilyMemory) -> Unit,
    composerContent: @Composable () -> Unit,
) {
    val dateFormat = LocalAppDateFormat.current

    LazyVerticalStaggeredGrid(
        state = gridState,
        columns = StaggeredGridCells.Adaptive(minSize = 158.dp),
        modifier = Modifier
            .fillMaxSize()
            .testTag("folder_mosaic_grid"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 28.dp),
        verticalItemSpacing = 12.dp,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(
            key = "memory_composer_panel",
            span = StaggeredGridItemSpan.FullLine
        ) {
            composerContent()
        }

        when {
            personMemories.isEmpty() -> {
                item(
                    key = "empty_folder_card",
                    span = StaggeredGridItemSpan.FullLine
                ) {
                    FolderEmptyStateCard(
                        displayName = displayName,
                        accent = accent,
                        isComposerExpanded = isComposerExpanded,
                        onAddClick = onExpandComposer
                    )
                }
            }

            filteredMemories.isEmpty() -> {
                item(
                    key = "empty_filter_card",
                    span = StaggeredGridItemSpan.FullLine
                ) {
                    FolderFilterEmptyCard(
                        totalCount = personMemories.size,
                        accent = accent,
                        border = border,
                        onClearFilters = onClearFilters
                    )
                }
            }

            else -> {
                val spotlight = filteredMemories.first()
                item(
                    key = "mosaic_spotlight_${spotlight.id}",
                    span = StaggeredGridItemSpan.FullLine
                ) {
                    DynamicSpotlightMemoryCard(
                        memory = spotlight,
                        personId = personId,
                        personMap = personMap,
                        displayNameByPersonId = displayNameByPersonId,
                        folderAccent = accent,
                        folderBorder = border,
                        onEdit = onEditMemory,
                        onDelete = onDeleteMemory
                    )
                }

                val remaining = filteredMemories.drop(1)
                staggeredItemsIndexed(
                    items = remaining,
                    key = { _, mem -> "mosaic_${mem.id}" }
                ) { _, mem ->
                    val memEmotion = PersonMemoriesHelper.emotionColorOf(mem)
                    val memColor = rememberEmotionColors(memEmotion)
                    val memType = MemoryType.safeValueOf(mem.memoryType)
                    val tileAccent = if (memEmotion != MemoryEmotionColor.NONE) memColor.accent else accent
                    var expanded by rememberSaveable(mem.id) { mutableStateOf(false) }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            width = if (memEmotion != MemoryEmotionColor.NONE) 1.4.dp else 1.dp,
                            color = if (memEmotion != MemoryEmotionColor.NONE) memColor.border else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize()
                            .clickable { expanded = !expanded }
                            .testTag("folder_mosaic_card_${mem.id}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(tileAccent, tileAccent.copy(alpha = 0.35f))
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    MemoryTypePill(memType)
                                    Row {
                                        IconButton(
                                            onClick = { onEditMemory(mem) },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("folder_edit_memory_${mem.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Edit,
                                                contentDescription = "Edit memory ${mem.title}",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteMemory(mem) },
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("folder_delete_memory_${mem.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete memory ${mem.title}",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }

                                val safeGridUri = SecuritySanitizer.sanitizeMediaUri(mem.mediaUri)
                                if (safeGridUri.isNotBlank()) {
                                    AsyncImage(
                                        model = safeGridUri,
                                        contentDescription = mem.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(110.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                }

                                Text(
                                    text = mem.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = if (expanded) 5 else 2,
                                    overflow = TextOverflow.Ellipsis
                                )

                                if (mem.description.isNotBlank()) {
                                    Text(
                                        text = mem.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        lineHeight = 18.sp,
                                        maxLines = if (expanded) Int.MAX_VALUE else 4,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    MemoryEmotionBadge(memEmotion)
                                    if (mem.eventDate.isNotBlank()) {
                                        Text(
                                            text = DateFormatHelper.formatDate(mem.eventDate, dateFormat),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium,
                                            color = tileAccent,
                                            modifier = Modifier.align(Alignment.CenterVertically)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
