package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import com.example.core.SecuritySanitizer
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.domain.engine.DateFormatHelper
import com.example.domain.engine.PersonMemoriesHelper
import com.example.domain.model.FamilyMemory
import com.example.domain.model.MemoryEmotionColor
import com.example.domain.model.MemoryType
import com.example.ui.theme.LocalAppDateFormat

/**
 * Dynamic, atmospheric folder-styled card embedded directly inside [com.example.ui.screens.PersonProfileScreen].
 * Features a color-switchable Folder Head (Green / Blue / Red / All), proportional emotion distribution
 * bar, and an interactive horizontal deck of memory cards instead of a flat static list.
 */
@Composable
fun PersonProfileMemoryFolderCard(
    personShortName: String,
    personMemories: List<FamilyMemory>,
    onOpenFolder: (initialEmotionFilter: MemoryEmotionColor) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateFormat = LocalAppDateFormat.current
    var selectedHeadEmotion by rememberSaveable { mutableStateOf(MemoryEmotionColor.NONE) }
    val emotionCounts = remember(personMemories) { PersonMemoriesHelper.emotionCounts(personMemories) }
    val previewMemories = remember(personMemories, selectedHeadEmotion) {
        PersonMemoriesHelper.filterPersonMemories(
            personMemories = personMemories,
            query = "",
            emotionFilter = selectedHeadEmotion
        )
    }

    val targetColors = rememberEmotionColors(selectedHeadEmotion)
    val animatedHeadSurface by animateColorAsState(
        targetValue = targetColors.headSurface,
        animationSpec = tween(220),
        label = "profile_folder_head_surface"
    )
    val animatedShellSurface by animateColorAsState(
        targetValue = targetColors.shellSurface,
        animationSpec = tween(220),
        label = "profile_folder_shell_surface"
    )
    val animatedBorder by animateColorAsState(
        targetValue = targetColors.border,
        animationSpec = tween(220),
        label = "profile_folder_border"
    )
    val animatedAccent by animateColorAsState(
        targetValue = targetColors.accent,
        animationSpec = tween(220),
        label = "profile_folder_accent"
    )

    val greenColors = rememberEmotionColors(MemoryEmotionColor.GREEN)
    val blueColors = rememberEmotionColors(MemoryEmotionColor.BLUE)
    val redColors = rememberEmotionColors(MemoryEmotionColor.RED)
    val neutralColors = rememberEmotionColors(MemoryEmotionColor.NONE)

    val greenCount = emotionCounts[MemoryEmotionColor.GREEN] ?: 0
    val blueCount = emotionCounts[MemoryEmotionColor.BLUE] ?: 0
    val redCount = emotionCounts[MemoryEmotionColor.RED] ?: 0
    val neutralCount = (personMemories.size - greenCount - blueCount - redCount).coerceAtLeast(0)

    Column(modifier = modifier.fillMaxWidth()) {
        // Protruding Folder Tab Ear along top-left edge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Surface(
                color = animatedHeadSurface,
                shape = RoundedCornerShape(topStart = 14.dp, topEnd = 18.dp),
                border = BorderStroke(1.2.dp, animatedBorder),
                modifier = Modifier
                    .padding(start = 6.dp)
                    .clickable { onOpenFolder(selectedHeadEmotion) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        tint = animatedAccent,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (selectedHeadEmotion == MemoryEmotionColor.NONE) {
                            "Special Memories Folder (${personMemories.size})"
                        } else {
                            "${selectedHeadEmotion.displayLabel} Folder (${previewMemories.size})"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = animatedAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (personMemories.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .padding(end = 6.dp, bottom = 4.dp)
                        .clickable { onOpenFolder(selectedHeadEmotion) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "View All",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = animatedAccent
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = animatedAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
        }

        // Folder Card Body with subtle gradient atmosphere
        Surface(
            color = animatedShellSurface,
            shape = RoundedCornerShape(
                topStart = 4.dp,
                topEnd = 20.dp,
                bottomStart = 20.dp,
                bottomEnd = 20.dp
            ),
            border = BorderStroke(1.2.dp, animatedBorder),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("profile_memory_folder_card")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                animatedHeadSurface.copy(alpha = 0.55f),
                                animatedShellSurface
                            )
                        )
                    )
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Folder Head Emotion Search",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (personMemories.isNotEmpty()) {
                                // Compact proportional color balance strip
                                Row(
                                    modifier = Modifier
                                        .width(84.dp)
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                                ) {
                                    if (greenCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .weight(greenCount.toFloat())
                                                .fillMaxHeight()
                                                .background(greenColors.accent)
                                        )
                                    }
                                    if (blueCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .weight(blueCount.toFloat())
                                                .fillMaxHeight()
                                                .background(blueColors.accent)
                                        )
                                    }
                                    if (redCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .weight(redCount.toFloat())
                                                .fillMaxHeight()
                                                .background(redColors.accent)
                                        )
                                    }
                                    if (neutralCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .weight(neutralCount.toFloat())
                                                .fillMaxHeight()
                                                .background(neutralColors.accent.copy(alpha = 0.45f))
                                        )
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
                            EmotionHeadPill(
                                label = "All",
                                count = personMemories.size,
                                emotionColor = MemoryEmotionColor.NONE,
                                selected = selectedHeadEmotion == MemoryEmotionColor.NONE,
                                onClick = { selectedHeadEmotion = MemoryEmotionColor.NONE },
                                modifier = Modifier.testTag("profile_folder_color_all")
                            )
                            MemoryEmotionColor.selectableColors.forEach { emotion ->
                                EmotionHeadPill(
                                    label = emotion.displayLabel,
                                    count = emotionCounts[emotion] ?: 0,
                                    emotionColor = emotion,
                                    selected = selectedHeadEmotion == emotion,
                                    onClick = {
                                        selectedHeadEmotion = if (selectedHeadEmotion == emotion) {
                                            MemoryEmotionColor.NONE
                                        } else {
                                            emotion
                                        }
                                    },
                                    modifier = Modifier.testTag("profile_folder_color_${emotion.name.lowercase()}")
                                )
                            }
                        }
                    }

                    AnimatedContent(
                        targetState = previewMemories,
                        transitionSpec = {
                            fadeIn(tween(180)) togetherWith fadeOut(tween(120))
                        },
                        label = "profile_folder_deck_transition"
                    ) { deckItems ->
                        if (deckItems.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp)
                                    .clickable { onOpenFolder(selectedHeadEmotion) }
                            ) {
                                Text(
                                    text = if (personMemories.isEmpty()) {
                                        "No special memories saved for $personShortName yet. Open folder to write stories, add photos, and tag Green, Blue, or Red emotion colors."
                                    } else {
                                        "No ${selectedHeadEmotion.displayLabel.lowercase()} memories yet. Tap below to search all memories or add one."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        } else {
                            // Dynamic Horizontal Story Deck
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                itemsIndexed(
                                    items = deckItems.take(6),
                                    key = { _, mem -> mem.id }
                                ) { idx, mem ->
                                    val memEmotion = PersonMemoriesHelper.emotionColorOf(mem)
                                    val memPalette = rememberEmotionColors(memEmotion)
                                    val memType = MemoryType.safeValueOf(mem.memoryType)
                                    val accentBarColor = if (memEmotion != MemoryEmotionColor.NONE) {
                                        memPalette.accent
                                    } else {
                                        animatedAccent
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = RoundedCornerShape(16.dp),
                                        tonalElevation = if (idx == 0) 2.dp else 0.dp,
                                        border = BorderStroke(
                                            width = if (idx == 0 || memEmotion != MemoryEmotionColor.NONE) 1.3.dp else 1.dp,
                                            color = if (memEmotion != MemoryEmotionColor.NONE) memPalette.border else MaterialTheme.colorScheme.outlineVariant
                                        ),
                                        modifier = Modifier
                                            .width(226.dp)
                                            .heightIn(min = 114.dp)
                                            .clickable { onOpenFolder(selectedHeadEmotion) }
                                    ) {
                                        Column {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(4.dp)
                                                    .background(
                                                        Brush.horizontalGradient(
                                                            colors = listOf(accentBarColor, accentBarColor.copy(alpha = 0.35f))
                                                        )
                                                    )
                                            )
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = memoryTypeIcon(memType),
                                                            contentDescription = null,
                                                            tint = accentBarColor,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                        Text(
                                                            text = if (idx == 0) "Latest" else memType.displayLabel,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = accentBarColor
                                                        )
                                                    }
                                                    if (mem.eventDate.isNotBlank()) {
                                                        Text(
                                                            text = DateFormatHelper.formatDate(mem.eventDate, dateFormat),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    val safeThumbUri = SecuritySanitizer.sanitizeMediaUri(mem.mediaUri)
                                                    if (safeThumbUri.isNotBlank()) {
                                                        AsyncImage(
                                                            model = safeThumbUri,
                                                            contentDescription = mem.title,
                                                            contentScale = ContentScale.Crop,
                                                            modifier = Modifier
                                                                .size(44.dp)
                                                                .clip(RoundedCornerShape(8.dp))
                                                        )
                                                    }
                                                    Column(
                                                        modifier = Modifier.weight(1f),
                                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Text(
                                                            text = mem.title,
                                                            style = MaterialTheme.typography.bodyMedium,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        if (mem.description.isNotBlank()) {
                                                            Text(
                                                                text = mem.description,
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                item(key = "deck_open_more_card") {
                                    Surface(
                                        color = animatedHeadSurface.copy(alpha = 0.72f),
                                        shape = RoundedCornerShape(16.dp),
                                        border = BorderStroke(1.dp, animatedBorder),
                                        modifier = Modifier
                                            .width(126.dp)
                                            .height(118.dp)
                                            .clickable { onOpenFolder(selectedHeadEmotion) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.Center,
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Add,
                                                contentDescription = null,
                                                tint = animatedAccent,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = if (deckItems.size > 6) "+${deckItems.size - 6} More" else "Add / Explore",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = animatedAccent,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onOpenFolder(selectedHeadEmotion) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .heightIn(min = 48.dp)
                            .testTag("profile_open_memory_folder_button")
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open Dynamic Folder", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}
