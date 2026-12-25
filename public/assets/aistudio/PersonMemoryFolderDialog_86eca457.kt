package com.example.ui.components

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.domain.engine.DateFormatHelper
import com.example.domain.engine.PersonMemoriesHelper
import com.example.domain.model.FamilyMemory
import com.example.domain.model.MemoryEmotionColor
import com.example.domain.model.MemoryFolderViewMode
import com.example.domain.model.MemoryGroupBy
import com.example.domain.model.MemoryType
import com.example.domain.model.Person
import com.example.ui.theme.LocalAppDateFormat
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dynamic, spacious folder-styled dialog opened from a person's Profile Screen.
 * Supports:
 * - Atmospheric Folder Head with Green / Blue / Red / All color filtering & keyword search
 * - Dynamic View Mode switcher: Lists (grouped "listing of lists"), Timeline (visual spine), and Board (adaptive mosaic)
 * - In-folder composer (newest memories always appear on top) and Edit Window with emotion color tagging
 */
@Composable
fun PersonMemoryFolderDialog(
    person: Person,
    displayName: String,
    primaryRelationTitle: String,
    personMemories: List<FamilyMemory>,
    allPersons: List<Person>,
    displayNameByPersonId: Map<String, String>,
    initialEmotionFilter: MemoryEmotionColor = MemoryEmotionColor.NONE,
    onSaveMemory: (
        title: String,
        description: String,
        memoryType: MemoryType,
        eventDate: String,
        mediaUri: String,
        linkedPersonIds: List<String>,
        emotionColor: MemoryEmotionColor,
    ) -> Unit,
    onUpdateMemory: (
        existing: FamilyMemory,
        title: String,
        description: String,
        memoryType: MemoryType,
        eventDate: String,
        mediaUri: String,
        emotionColor: MemoryEmotionColor,
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteMemory: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val dateFormat = LocalAppDateFormat.current
    val coroutineScope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val timelineState = rememberLazyListState()
    val mosaicState = rememberLazyStaggeredGridState()

    val todayIso = remember {
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }
    var headEmotionColor by remember(person.id, initialEmotionFilter) {
        mutableStateOf(initialEmotionFilter)
    }
    var searchQuery by remember(person.id) { mutableStateOf("") }
    var viewMode by rememberSaveable(person.id) { mutableStateOf(MemoryFolderViewMode.SMART_LISTS) }
    var groupBy by rememberSaveable(person.id) { mutableStateOf(MemoryGroupBy.EMOTION) }

    var title by remember(person.id) { mutableStateOf("") }
    var story by remember(person.id) { mutableStateOf("") }
    var memoryDate by remember(person.id, dateFormat) {
        mutableStateOf(DateFormatHelper.formatDate(todayIso, dateFormat))
    }
    var memoryType by remember(person.id) { mutableStateOf(MemoryType.STORY) }
    var composerEmotionColor by remember(person.id, initialEmotionFilter) {
        mutableStateOf(initialEmotionFilter)
    }
    var mediaUri by remember(person.id) { mutableStateOf("") }
    var isComposerExpanded by remember(person.id) {
        mutableStateOf(personMemories.isEmpty())
    }
    var editingMemory by remember { mutableStateOf<FamilyMemory?>(null) }
    var pendingDeleteMemory by remember { mutableStateOf<FamilyMemory?>(null) }

    val emotionCounts = remember(personMemories) {
        PersonMemoriesHelper.emotionCounts(personMemories)
    }
    val filteredMemories = remember(personMemories, searchQuery, headEmotionColor) {
        PersonMemoriesHelper.filterPersonMemories(
            personMemories = personMemories,
            query = searchQuery,
            emotionFilter = headEmotionColor
        )
    }

    val openProgress = remember(person.id) { Animatable(0f) }
    LaunchedEffect(person.id) {
        openProgress.snapTo(0f)
        openProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.86f,
                stiffness = Spring.StiffnessMediumLow
            )
        )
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

    val personMap = remember(allPersons) { allPersons.associateBy { it.id } }

    val targetHeadPalette = rememberEmotionColors(headEmotionColor)
    val animatedHeadBg by animateColorAsState(
        targetValue = targetHeadPalette.headSurface,
        animationSpec = tween(220),
        label = "dialog_folder_head_bg"
    )
    val animatedShellBg by animateColorAsState(
        targetValue = targetHeadPalette.shellSurface,
        animationSpec = tween(220),
        label = "dialog_folder_shell_bg"
    )
    val animatedBorder by animateColorAsState(
        targetValue = targetHeadPalette.border,
        animationSpec = tween(220),
        label = "dialog_folder_border"
    )
    val animatedAccent by animateColorAsState(
        targetValue = targetHeadPalette.accent,
        animationSpec = tween(220),
        label = "dialog_folder_accent"
    )

    val canSave = title.isNotBlank() || story.isNotBlank()

    val renderComposer: @Composable () -> Unit = {
        MemoryComposerPanel(
            visible = isComposerExpanded,
            displayName = displayName,
            dateFormat = dateFormat,
            animatedAccent = animatedAccent,
            title = title,
            onTitleChange = { title = it },
            memoryDate = memoryDate,
            onDateChange = { memoryDate = it },
            composerEmotionColor = composerEmotionColor,
            onEmotionChange = { composerEmotionColor = it },
            memoryType = memoryType,
            onTypeChange = { memoryType = it },
            story = story,
            onStoryChange = { story = it },
            mediaUri = mediaUri,
            onPickPhoto = {
                photoPicker.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onRemovePhoto = { mediaUri = "" },
            canSave = canSave,
            onSaveClick = {
                val resolvedTitle = PersonMemoriesHelper.resolveMemoryTitle(title, story)
                val normalizedDate = DateFormatHelper.normalizeForStorage(
                    memoryDate.ifBlank { DateFormatHelper.formatDate(todayIso, dateFormat) },
                    dateFormat
                )
                val chosenEmotion = composerEmotionColor
                onSaveMemory(
                    resolvedTitle,
                    story.trim(),
                    memoryType,
                    normalizedDate,
                    mediaUri,
                    listOf(person.id),
                    chosenEmotion
                )
                title = ""
                story = ""
                mediaUri = ""
                memoryType = MemoryType.STORY
                searchQuery = ""
                if (headEmotionColor != MemoryEmotionColor.NONE && chosenEmotion != headEmotionColor) {
                    headEmotionColor = chosenEmotion
                }
                isComposerExpanded = false
                coroutineScope.launch {
                    when (viewMode) {
                        MemoryFolderViewMode.SMART_LISTS -> listState.animateScrollToItem(0)
                        MemoryFolderViewMode.TIMELINE -> timelineState.animateScrollToItem(0)
                        MemoryFolderViewMode.MOSAIC -> mosaicState.animateScrollToItem(0)
                    }
                }
            }
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .imePadding()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.98f)
                    .widthIn(max = 860.dp)
                    .fillMaxHeight(0.94f)
                    .graphicsLayer {
                        val t = openProgress.value.coerceIn(0f, 1f)
                        val scale = 0.94f + 0.06f * t
                        scaleX = scale
                        scaleY = scale
                        alpha = t
                        translationY = (1f - t) * 24f
                    }
                    .testTag("person_memory_folder_dialog")
            ) {
                // Colored Protruding Folder Ear Tab along the top edge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Surface(
                        color = animatedHeadBg,
                        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 22.dp),
                        border = BorderStroke(1.4.dp, animatedBorder),
                        shadowElevation = 2.dp,
                        modifier = Modifier.padding(start = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.FolderOpen,
                                contentDescription = null,
                                tint = animatedAccent,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (headEmotionColor == MemoryEmotionColor.NONE) {
                                    "Special Memories Folder"
                                } else {
                                    "${headEmotionColor.displayLabel} Memories Folder"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = animatedAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = if (searchQuery.isBlank() && headEmotionColor == MemoryEmotionColor.NONE) {
                                "${personMemories.size} saved"
                            } else {
                                "${filteredMemories.size} of ${personMemories.size}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = animatedAccent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // Spacious Main Folder Body
                Surface(
                    color = animatedShellBg,
                    shape = RoundedCornerShape(
                        topStart = 4.dp,
                        topEnd = 24.dp,
                        bottomStart = 24.dp,
                        bottomEnd = 24.dp
                    ),
                    border = BorderStroke(1.4.dp, animatedBorder),
                    shadowElevation = 10.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Colored Atmospheric Folder Head: Identity, Search, Emotion Pills, & View Mode Switcher
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            animatedHeadBg,
                                            animatedHeadBg.copy(alpha = 0.72f)
                                        )
                                    )
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    AvatarBadge(person = person, size = 42.dp)
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "$primaryRelationTitle • Newest first",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val opening = !isComposerExpanded
                                            isComposerExpanded = opening
                                            if (opening && composerEmotionColor == MemoryEmotionColor.NONE && headEmotionColor != MemoryEmotionColor.NONE) {
                                                composerEmotionColor = headEmotionColor
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("folder_toggle_add_memory")
                                    ) {
                                        Icon(
                                            imageVector = if (isComposerExpanded) Icons.Filled.ExpandLess else Icons.Filled.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            text = if (isComposerExpanded) "Hide Form" else "New Memory",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    IconButton(
                                        onClick = onDismiss,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("folder_close_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Close folder"
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    placeholder = { Text("Search memories (word, story, date)...") },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Search, contentDescription = null)
                                    },
                                    trailingIcon = {
                                        if (searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { searchQuery = "" }) {
                                                Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("folder_head_search_input")
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    EmotionHeadPill(
                                        label = "All",
                                        count = personMemories.size,
                                        emotionColor = MemoryEmotionColor.NONE,
                                        selected = headEmotionColor == MemoryEmotionColor.NONE,
                                        onClick = { headEmotionColor = MemoryEmotionColor.NONE },
                                        modifier = Modifier.testTag("folder_head_color_all")
                                    )
                                    MemoryEmotionColor.selectableColors.forEach { emotion ->
                                        EmotionHeadPill(
                                            label = emotion.displayLabel,
                                            count = emotionCounts[emotion] ?: 0,
                                            emotionColor = emotion,
                                            selected = headEmotionColor == emotion,
                                            onClick = {
                                                headEmotionColor = if (headEmotionColor == emotion) {
                                                    MemoryEmotionColor.NONE
                                                } else {
                                                    emotion
                                                }
                                            },
                                            modifier = Modifier.testTag("folder_head_color_${emotion.name.lowercase()}")
                                        )
                                    }
                                }

                                // Dynamic Layout Mode Switcher (Lists | Timeline | Board)
                                Surface(
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        MemoryFolderViewMode.entries.forEach { mode ->
                                            val selected = viewMode == mode
                                            val modeIcon = when (mode) {
                                                MemoryFolderViewMode.SMART_LISTS -> Icons.Filled.ViewAgenda
                                                MemoryFolderViewMode.TIMELINE -> Icons.Filled.Timeline
                                                MemoryFolderViewMode.MOSAIC -> Icons.Filled.Dashboard
                                            }
                                            Surface(
                                                color = if (selected) MaterialTheme.colorScheme.surface else animatedHeadBg.copy(alpha = 0f),
                                                shape = RoundedCornerShape(10.dp),
                                                tonalElevation = if (selected) 2.dp else 0.dp,
                                                shadowElevation = if (selected) 1.dp else 0.dp,
                                                border = if (selected) BorderStroke(1.dp, animatedBorder) else null,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .heightIn(min = 38.dp)
                                                    .testTag("folder_view_mode_${mode.name.lowercase()}")
                                                    .clickable { viewMode = mode }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.Center
                                                ) {
                                                    Icon(
                                                        imageVector = modeIcon,
                                                        contentDescription = null,
                                                        tint = if (selected) animatedAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(5.dp))
                                                    Text(
                                                        text = mode.displayLabel,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (selected) animatedAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = animatedBorder.copy(alpha = 0.45f))

                        // Dynamic Animated View Body
                        AnimatedContent(
                            targetState = viewMode,
                            transitionSpec = {
                                fadeIn(tween(180)) togetherWith fadeOut(tween(130))
                            },
                            label = "folder_dynamic_view_mode",
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) { activeMode ->
                            when (activeMode) {
                                MemoryFolderViewMode.SMART_LISTS -> SmartListsMemoryFeed(
                                    listState = listState,
                                    personMemories = personMemories,
                                    filteredMemories = filteredMemories,
                                    personId = person.id,
                                    displayName = displayName,
                                    personMap = personMap,
                                    displayNameByPersonId = displayNameByPersonId,
                                    groupBy = groupBy,
                                    onGroupByChange = { groupBy = it },
                                    accent = animatedAccent,
                                    border = animatedBorder,
                                    headSurface = animatedHeadBg,
                                    isComposerExpanded = isComposerExpanded,
                                    onExpandComposer = { isComposerExpanded = true },
                                    onClearFilters = {
                                        searchQuery = ""
                                        headEmotionColor = MemoryEmotionColor.NONE
                                    },
                                    onEditMemory = { editingMemory = it },
                                    onDeleteMemory = { pendingDeleteMemory = it },
                                    composerContent = renderComposer
                                )

                                MemoryFolderViewMode.TIMELINE -> TimelineMemoryFeed(
                                    listState = timelineState,
                                    personMemories = personMemories,
                                    filteredMemories = filteredMemories,
                                    personId = person.id,
                                    displayName = displayName,
                                    personMap = personMap,
                                    displayNameByPersonId = displayNameByPersonId,
                                    accent = animatedAccent,
                                    border = animatedBorder,
                                    headSurface = animatedHeadBg,
                                    isComposerExpanded = isComposerExpanded,
                                    onExpandComposer = { isComposerExpanded = true },
                                    onClearFilters = {
                                        searchQuery = ""
                                        headEmotionColor = MemoryEmotionColor.NONE
                                    },
                                    onEditMemory = { editingMemory = it },
                                    onDeleteMemory = { pendingDeleteMemory = it },
                                    composerContent = renderComposer
                                )

                                MemoryFolderViewMode.MOSAIC -> MosaicMemoryGrid(
                                    gridState = mosaicState,
                                    personMemories = personMemories,
                                    filteredMemories = filteredMemories,
                                    personId = person.id,
                                    displayName = displayName,
                                    personMap = personMap,
                                    displayNameByPersonId = displayNameByPersonId,
                                    accent = animatedAccent,
                                    border = animatedBorder,
                                    isComposerExpanded = isComposerExpanded,
                                    onExpandComposer = { isComposerExpanded = true },
                                    onClearFilters = {
                                        searchQuery = ""
                                        headEmotionColor = MemoryEmotionColor.NONE
                                    },
                                    onEditMemory = { editingMemory = it },
                                    onDeleteMemory = { pendingDeleteMemory = it },
                                    composerContent = renderComposer
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    editingMemory?.let { targetMemory ->
        EditPersonMemoryDialog(
            memory = targetMemory,
            personDisplayName = displayName,
            onDismiss = { editingMemory = null },
            onSave = { updatedTitle, updatedStory, updatedType, updatedDate, updatedMediaUri, updatedEmotionColor ->
                onUpdateMemory(
                    targetMemory,
                    updatedTitle,
                    updatedStory,
                    updatedType,
                    updatedDate,
                    updatedMediaUri,
                    updatedEmotionColor
                )
                if (headEmotionColor != MemoryEmotionColor.NONE && updatedEmotionColor != headEmotionColor) {
                    headEmotionColor = updatedEmotionColor
                }
                editingMemory = null
            }
        )
    }

    pendingDeleteMemory?.let { toDelete ->
        ConfirmDeleteDialog(
            title = "Remove \"${toDelete.title}\"?",
            message = "This removes this special memory from $displayName's folder and your family memories timeline.",
            confirmLabel = "Remove Memory",
            confirmTestTag = "confirm_delete_folder_memory",
            onConfirm = { onDeleteMemory(toDelete.id) },
            onDismiss = { pendingDeleteMemory = null }
        )
    }
}
