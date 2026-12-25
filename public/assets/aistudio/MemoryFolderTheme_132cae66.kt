package com.example.ui.components

import android.content.Intent
import com.example.core.SecuritySanitizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.engine.DateFormatHelper
import com.example.domain.engine.PersonMemoriesHelper
import com.example.domain.model.AppDateFormat
import com.example.domain.model.FamilyMemory
import com.example.domain.model.MemoryEmotionColor
import com.example.domain.model.MemoryType
import com.example.ui.theme.LocalAdaptiveScreenMetrics
import com.example.ui.theme.LocalAppDateFormat
import com.example.ui.theme.responsiveDialogModifier

internal data class ResolvedEmotionColors(
    val accent: Color,
    val headSurface: Color,
    val shellSurface: Color,
    val border: Color,
)

@Composable
internal fun rememberEmotionColors(emotionColor: MemoryEmotionColor): ResolvedEmotionColors {
    val surface = MaterialTheme.colorScheme.surface
    val tertiaryContainer = MaterialTheme.colorScheme.tertiaryContainer
    val isDark = surface.luminance() < 0.5f

    return remember(emotionColor, isDark, surface, tertiaryContainer) {
        if (emotionColor == MemoryEmotionColor.NONE) {
            val accent = Color(if (isDark) emotionColor.darkAccentHex else emotionColor.accentHex)
            ResolvedEmotionColors(
                accent = accent,
                headSurface = lerp(tertiaryContainer, surface, 0.22f),
                shellSurface = lerp(surface, tertiaryContainer, 0.10f),
                border = accent.copy(alpha = 0.42f)
            )
        } else {
            val accent = Color(if (isDark) emotionColor.darkAccentHex else emotionColor.accentHex)
            val tinted = Color(if (isDark) emotionColor.darkBgHex else emotionColor.lightBgHex)
            ResolvedEmotionColors(
                accent = accent,
                headSurface = lerp(tinted, surface, 0.14f),
                shellSurface = lerp(surface, tinted, 0.24f),
                border = accent.copy(alpha = 0.55f)
            )
        }
    }
}

internal fun memoryTypeIcon(type: MemoryType): ImageVector = when (type) {
    MemoryType.PHOTO -> Icons.Filled.PhotoLibrary
    MemoryType.TRADITION -> Icons.Filled.Bookmark
    MemoryType.EVENT -> Icons.Filled.Celebration
    MemoryType.VOICE_NOTE -> Icons.Filled.GraphicEq
    MemoryType.STORY -> Icons.Filled.MenuBook
}

@Composable
internal fun EmotionHeadPill(
    label: String,
    count: Int,
    emotionColor: MemoryEmotionColor,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resolved = rememberEmotionColors(emotionColor)
    val dotColor = if (emotionColor == MemoryEmotionColor.NONE) {
        MaterialTheme.colorScheme.primary
    } else {
        resolved.accent
    }
    val containerColor = if (selected) {
        if (emotionColor == MemoryEmotionColor.NONE) MaterialTheme.colorScheme.primaryContainer
        else resolved.headSurface
    } else {
        MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
    }
    val borderColor = if (selected) dotColor else MaterialTheme.colorScheme.outlineVariant
    val textColor = if (selected) {
        if (emotionColor == MemoryEmotionColor.NONE) MaterialTheme.colorScheme.onPrimaryContainer else dotColor
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .heightIn(min = 38.dp)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .background(dotColor, CircleShape)
            )
            Text(
                text = "$label ($count)",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = textColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun MemoryTypePill(
    type: MemoryType,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = memoryTypeIcon(type),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = type.displayLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun MemoryEmotionBadge(
    emotion: MemoryEmotionColor,
    modifier: Modifier = Modifier,
) {
    if (emotion == MemoryEmotionColor.NONE) return
    val memColor = rememberEmotionColors(emotion)
    Surface(
        color = memColor.headSurface,
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, memColor.border),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .background(memColor.accent, CircleShape)
            )
            Text(
                text = emotion.displayLabel,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = memColor.accent,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
internal fun MemoryComposerPanel(
    visible: Boolean,
    displayName: String,
    dateFormat: AppDateFormat,
    animatedAccent: Color,
    title: String,
    onTitleChange: (String) -> Unit,
    memoryDate: String,
    onDateChange: (String) -> Unit,
    composerEmotionColor: MemoryEmotionColor,
    onEmotionChange: (MemoryEmotionColor) -> Unit,
    memoryType: MemoryType,
    onTypeChange: (MemoryType) -> Unit,
    story: String,
    onStoryChange: (String) -> Unit,
    mediaUri: String,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    canSave: Boolean,
    onSaveClick: () -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) +
            expandVertically(
                animationSpec = spring(
                    dampingRatio = 0.88f,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
        exit = fadeOut(tween(130)) +
            shrinkVertically(animationSpec = tween(160))
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, animatedAccent.copy(alpha = 0.42f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = animatedAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Add Special Memory for $displayName",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = onTitleChange,
                        label = { Text("Headline / Memory Title") },
                        placeholder = { Text("e.g. Temple festival evening") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .weight(1.45f)
                            .testTag("folder_memory_title_input")
                    )
                    OutlinedTextField(
                        value = memoryDate,
                        onValueChange = onDateChange,
                        label = { Text("Date") },
                        placeholder = { Text(dateFormat.example) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Emotion:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    MemoryEmotionColor.selectableColors.forEach { emotion ->
                        val c = rememberEmotionColors(emotion)
                        val selected = composerEmotionColor == emotion
                        Surface(
                            color = if (selected) c.headSurface else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(
                                width = if (selected) 1.6.dp else 1.dp,
                                color = if (selected) c.accent else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .heightIn(min = 38.dp)
                                .testTag("composer_emotion_${emotion.name.lowercase()}")
                                .clickable {
                                    onEmotionChange(if (selected) MemoryEmotionColor.NONE else emotion)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .background(c.accent, CircleShape)
                                )
                                Text(
                                    text = emotion.displayLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) c.accent else MaterialTheme.colorScheme.onSurface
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

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        MemoryType.STORY,
                        MemoryType.PHOTO,
                        MemoryType.TRADITION,
                        MemoryType.EVENT
                    ).forEach { mt ->
                        FilterChip(
                            selected = memoryType == mt,
                            onClick = { onTypeChange(mt) },
                            label = { Text(mt.displayLabel, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                OutlinedTextField(
                    value = story,
                    onValueChange = onStoryChange,
                    label = { Text("Special Memory Details & Story") },
                    placeholder = {
                        Text("Write as much as you want about this moment, trip, gift, or cherished story...")
                    },
                    minLines = 3,
                    maxLines = 7,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("folder_memory_story_input")
                )

                val safeMediaUri = SecuritySanitizer.sanitizeMediaUri(mediaUri)
                if (safeMediaUri.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AsyncImage(
                            model = safeMediaUri,
                            contentDescription = "Selected memory photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Text(
                            text = "Photo attached to this memory",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onRemovePhoto) {
                            Text("Remove")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onPickPhoto,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (mediaUri.isBlank()) "Attach Photo" else "Change Photo",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Button(
                        enabled = canSave,
                        onClick = onSaveClick,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("folder_save_memory_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Save to Folder", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
internal fun EditPersonMemoryDialog(
    memory: FamilyMemory,
    personDisplayName: String,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        description: String,
        memoryType: MemoryType,
        eventDate: String,
        mediaUri: String,
        emotionColor: MemoryEmotionColor,
    ) -> Unit,
) {
    val context = LocalContext.current
    val dateFormat = LocalAppDateFormat.current
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
    val initialEmotion = remember(memory.id, memory.voiceNoteUri) {
        PersonMemoriesHelper.emotionColorOf(memory)
    }

    var editTitle by remember(memory.id) { mutableStateOf(memory.title) }
    var editStory by remember(memory.id) { mutableStateOf(memory.description) }
    var editType by remember(memory.id) { mutableStateOf(MemoryType.safeValueOf(memory.memoryType)) }
    var editDate by remember(memory.id, dateFormat) {
        mutableStateOf(
            if (memory.eventDate.isBlank()) ""
            else DateFormatHelper.formatDate(memory.eventDate, dateFormat)
        )
    }
    var editMediaUri by remember(memory.id) { mutableStateOf(memory.mediaUri) }
    var editEmotionColor by remember(memory.id, initialEmotion) { mutableStateOf(initialEmotion) }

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
            editMediaUri = uri.toString()
        }
    }

    val targetEmotionPalette = rememberEmotionColors(editEmotionColor)
    val animatedAccent by animateColorAsState(
        targetValue = targetEmotionPalette.accent,
        animationSpec = tween(200),
        label = "edit_memory_accent"
    )
    val animatedHeadBg by animateColorAsState(
        targetValue = targetEmotionPalette.headSurface,
        animationSpec = tween(200),
        label = "edit_memory_head_bg"
    )
    val animatedBorder by animateColorAsState(
        targetValue = targetEmotionPalette.border,
        animationSpec = tween(200),
        label = "edit_memory_border"
    )

    val canSave = editTitle.isNotBlank() || editStory.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier().testTag("edit_memory_dialog"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Edit,
                    contentDescription = null,
                    tint = animatedAccent,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Edit Special Memory",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = personDisplayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .imePadding()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = animatedHeadBg.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, animatedBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(MemoryEmotionColor.NONE)
                                .plus(MemoryEmotionColor.selectableColors)
                                .forEach { emotionOption ->
                                    val c = rememberEmotionColors(emotionOption)
                                    val selected = editEmotionColor == emotionOption
                                    Surface(
                                        color = if (selected) {
                                            if (emotionOption == MemoryEmotionColor.NONE) MaterialTheme.colorScheme.primaryContainer
                                            else c.headSurface
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        shape = RoundedCornerShape(18.dp),
                                        border = BorderStroke(
                                            width = if (selected) 1.6.dp else 1.dp,
                                            color = if (selected) c.accent else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .testTag("edit_memory_emotion_${emotionOption.name.lowercase()}")
                                            .clickable { editEmotionColor = emotionOption }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(11.dp)
                                                    .background(c.accent, CircleShape)
                                            )
                                            Text(
                                                text = if (emotionOption == MemoryEmotionColor.NONE) "No Color" else emotionOption.displayLabel,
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

                OutlinedTextField(
                    value = editTitle,
                    onValueChange = { editTitle = it },
                    label = { Text("Headline / Memory Title") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_memory_title_input")
                )

                OutlinedTextField(
                    value = editDate,
                    onValueChange = { editDate = it },
                    label = { Text("Date") },
                    placeholder = { Text(dateFormat.example) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_memory_date_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(
                        MemoryType.STORY,
                        MemoryType.PHOTO,
                        MemoryType.TRADITION,
                        MemoryType.EVENT
                    ).forEach { mt ->
                        FilterChip(
                            selected = editType == mt,
                            onClick = { editType = mt },
                            label = { Text(mt.displayLabel, maxLines = 1, softWrap = false) }
                        )
                    }
                }

                OutlinedTextField(
                    value = editStory,
                    onValueChange = { editStory = it },
                    label = { Text("Special Memory Details & Story") },
                    minLines = 3,
                    maxLines = 7,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_memory_story_input")
                )

                val safeEditUri = SecuritySanitizer.sanitizeMediaUri(editMediaUri)
                if (safeEditUri.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AsyncImage(
                            model = safeEditUri,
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
                        TextButton(onClick = { editMediaUri = "" }) {
                            Text("Remove")
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (editMediaUri.isBlank()) "Attach Photo" else "Change Photo",
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    val resolvedTitle = PersonMemoriesHelper.resolveMemoryTitle(editTitle, editStory)
                    val normalizedDate = if (editDate.isBlank()) {
                        ""
                    } else {
                        DateFormatHelper.normalizeForStorage(editDate, dateFormat)
                    }
                    onSave(
                        resolvedTitle,
                        editStory.trim(),
                        editType,
                        normalizedDate,
                        editMediaUri,
                        editEmotionColor
                    )
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("edit_memory_save_button")
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
