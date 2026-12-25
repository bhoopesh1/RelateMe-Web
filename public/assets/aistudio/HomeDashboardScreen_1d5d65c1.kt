package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.engine.CoupleGroupingHelper
import com.example.domain.engine.DateFormatHelper
import com.example.domain.engine.FamilyDisplayUnit
import com.example.domain.engine.FamilyGraphLayoutHelper
import com.example.domain.engine.MilestoneEventsHelper
import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.engine.TreeConnectivityHelper
import com.example.domain.i18n.LanguageRegistry
import com.example.domain.model.FamilySpace
import com.example.domain.model.FamilyTree
import com.example.domain.model.SpaceHelper
import com.example.ui.components.FamilyBlockSummaryCard
import com.example.ui.components.OtherFamiliesPickerDialog
import com.example.ui.components.PersonSummaryCard
import com.example.ui.theme.LocalAppDateFormat
import com.example.ui.viewmodel.WorkspaceData

@Composable
fun HomeDashboardScreen(
    data: WorkspaceData,
    primaryLang: String,
    secondaryLang: String,
    includeHiddenForSelf: Boolean,
    onSwitchTree: (String) -> Unit,
    onCreateTreeClick: () -> Unit,
    onEditFamilySpaceClick: () -> Unit = {},
    onEditTreeClick: (FamilyTree) -> Unit = {},
    onSwitchReferencePerson: (String) -> Unit,
    onToggleGuestPrivacy: (Boolean) -> Unit,
    onAddRelativeClick: () -> Unit,
    onDescribeRelativeClick: () -> Unit,
    onCustomRelationClick: () -> Unit,
    onOpenDiscoverClick: () -> Unit,
    onOpenTreesClick: () -> Unit,
    onOpenPersonClick: (String) -> Unit,
    onLoadSampleFamily: () -> Unit,
    onSignInToSyncClick: () -> Unit = {},
    onOpenSpacesManager: () -> Unit = {},
    onSwitchSpace: (String) -> Unit = {},
    onCreateAlternateSpaceClick: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val dateFormat = LocalAppDateFormat.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    var refMenuExpanded by remember { mutableStateOf(false) }
    var splitUnitIds by remember { mutableStateOf(setOf<String>()) }
    var showOtherFamiliesDialog by remember { mutableStateOf(false) }
    val activeTreeCount = remember(data.trees) { data.trees.count { !it.archived } }
    val partitionedTrees = remember(data.trees, data.space.selfPersonId) {
        TreeConnectivityHelper.partitionImmediateAndOtherTrees(
            trees = data.trees,
            includeArchived = false,
            spaceSelfPersonId = data.space.selfPersonId
        )
    }
    val displayUnits = remember(data.persons, data.relationships, data.referencePerson?.id) {
        val units = CoupleGroupingHelper.buildDisplayUnits(
            persons = data.persons,
            relationships = data.relationships,
            referencePersonId = data.referencePerson?.id
        )
        val levels = FamilyGraphLayoutHelper.computeGenerationLevels(
            persons = data.persons,
            relationships = data.relationships,
            referencePersonId = data.referencePerson?.id
        )
        FamilyGraphLayoutHelper.buildOrderedGenerationRows(
            displayUnits = units,
            relationships = data.relationships,
            levels = levels
        ).flatMap { it.second }
    }
    val branchNamesByPersonId = remember(data.trees) {
        buildMap<String, MutableList<String>> {
            data.trees.forEach { tree ->
                if (!tree.archived) {
                    tree.personIds.forEach { pid ->
                        getOrPut(pid) { mutableListOf() }.add(tree.treeName)
                    }
                }
            }
        }
    }
    val upcomingMilestones = remember(
        data.persons,
        data.relationships,
        data.events,
        data.displayNameByPersonId,
        dateFormat
    ) {
        MilestoneEventsHelper.buildMilestones(
            persons = data.persons,
            relationships = data.relationships,
            events = data.events,
            displayNameByPersonId = data.displayNameByPersonId,
            dateFormat = dateFormat
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Editorial Header & Perspective Switcher
            item(key = "home_hero_header", contentType = "hero") {
                val heroPrimary = MaterialTheme.colorScheme.primary
                val heroSecondary = MaterialTheme.colorScheme.secondary
                val heroOnPrimary = MaterialTheme.colorScheme.onPrimary
                val heroBrush = remember(heroPrimary, heroSecondary) {
                    Brush.linearGradient(
                        colors = listOf(
                            heroPrimary,
                            lerp(heroPrimary, heroSecondary, 0.38f)
                        )
                    )
                }
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 4.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .background(heroBrush)
                            .drawBehind {
                                // Subtle layered decorative arcs for Editorial Heritage warmth
                                drawCircle(
                                    color = heroOnPrimary.copy(alpha = 0.08f),
                                    radius = size.minDimension * 0.72f,
                                    center = Offset(size.width * 0.96f, size.height * 0.06f)
                                )
                                drawCircle(
                                    color = heroOnPrimary.copy(alpha = 0.05f),
                                    radius = size.minDimension * 0.48f,
                                    center = Offset(size.width * 0.08f, size.height * 1.05f)
                                )
                            }
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = data.space.spaceName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    IconButton(
                                        onClick = onEditFamilySpaceClick,
                                        modifier = Modifier.testTag("edit_family_space_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Edit family information",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = if (data.isAlternateSpace) "Alternate Circle Space" else "Family Heritage Archive",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = heroOnPrimary.copy(alpha = 0.82f)
                                )
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    color = heroOnPrimary.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .testTag("home_switch_space_button")
                                        .clickable(onClick = onOpenSpacesManager)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Diversity3,
                                            contentDescription = "Switch or create alternate space",
                                            tint = heroOnPrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Spaces (${data.spaces.size.coerceAtLeast(1)})",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = heroOnPrimary
                                        )
                                    }
                                }
                                Surface(
                                    color = heroOnPrimary.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .testTag("guest_privacy_toggle")
                                        .clickable { onToggleGuestPrivacy(!includeHiddenForSelf) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (includeHiddenForSelf) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                            contentDescription = "Toggle guest visibility preview",
                                            tint = heroOnPrimary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = if (includeHiddenForSelf) "Owner View" else "Guest View",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = heroOnPrimary
                                        )
                                    }
                                }
                            }
                        }

                        // Compact Live Archive Metrics Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroStatPill(
                                value = "$activeTreeCount",
                                label = if (data.isAlternateSpace) "Boards" else "Trees",
                                tint = heroOnPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatPill(
                                value = "${data.persons.size}",
                                label = if (data.isAlternateSpace) "Blocks" else "Members",
                                tint = heroOnPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatPill(
                                value = "${upcomingMilestones.size}",
                                label = "Events",
                                tint = heroOnPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatPill(
                                value = "${data.memories.size}",
                                label = "Memories",
                                tint = heroOnPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Reference Person Picker ("Viewing all relationships relative to:")
                        Box {
                            Surface(
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .testTag("reference_person_selector")
                                    .clickable { refMenuExpanded = true }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Viewing Relationships From Perspective Of",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
                                        )
                                        Text(
                                            text = data.referencePerson?.let {
                                                PersonNameDisambiguator.displayName(it, data.displayNameByPersonId)
                                            } ?: "Select Reference Person",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                    Text(
                                        text = "Switch",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.tertiaryContainer
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = refMenuExpanded,
                                onDismissRequest = { refMenuExpanded = false }
                            ) {
                                data.persons.forEach { person ->
                                    DropdownMenuItem(
                                        text = { Text(PersonNameDisambiguator.displayName(person, data.displayNameByPersonId)) },
                                        onClick = {
                                            refMenuExpanded = false
                                            onSwitchReferencePerson(person.id)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Compact Spaces Strip (Family + Friends/Alternate)
            item(key = "home_spaces_strip", contentType = "spaces_strip") {
                val alternateSpaces = remember(data.spaces) {
                    data.spaces.filter { SpaceHelper.isAlternateSpace(it) }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LazyRow(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(data.spaces, key = { it.id }, contentType = { "space_chip" }) { sp ->
                            val isSelected = sp.id == data.space.id
                            val isAlt = SpaceHelper.isAlternateSpace(sp)
                            val chipBg by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                animationSpec = tween(140),
                                label = "space_chip_bg"
                            )
                            val chipBorder by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                                animationSpec = tween(140),
                                label = "space_chip_border"
                            )
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = chipBg,
                                border = BorderStroke(width = if (isSelected) 1.5.dp else 1.dp, color = chipBorder),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .testTag("home_space_chip_${sp.id}")
                                    .clickable { onSwitchSpace(sp.id) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    if (isAlt) {
                                        Icon(
                                            Icons.Filled.Diversity3,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    }
                                    Text(
                                        text = sp.spaceName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (alternateSpaces.isEmpty()) {
                            item(key = "home_empty_alternate_space_card", contentType = "space_chip_add") {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(12.dp))
                                        .testTag("home_empty_alternate_space_card")
                                        .clickable(onClick = onCreateAlternateSpaceClick)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Add Friends Space",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onCreateAlternateSpaceClick,
                        modifier = Modifier.testTag("home_create_alternate_space_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Space", maxLines = 1, softWrap = false)
                    }
                }
            }

            // Guest Mode local banner
            if (data.isGuestMode) {
                item(key = "home_guest_banner", contentType = "banner") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f).padding(end = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Guest Mode (Saved On-Device)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "All trees & relations work offline. Sign in with Google anytime to sync & collaborate.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            FilledTonalButton(
                                onClick = onSignInToSyncClick,
                                modifier = Modifier.testTag("home_guest_signin_button")
                            ) {
                                Text("Sign In")
                            }
                        }
                    }
                }
            }

            // Sample Extended Family Onboarding Card if primary family workspace is new
            if (!data.isAlternateSpace && data.persons.size <= 2) {
                item(key = "home_sample_onboarding", contentType = "banner") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.38f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Try a Sample Family",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Load a ready-made 3-generation family with traditions, milestones, and memories to explore features right away.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Button(
                                onClick = onLoadSampleFamily,
                                modifier = Modifier.testTag("load_sample_family_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Load Sample Family")
                            }
                        }
                    }
                }
            }

            // Sleek 1-Row Quick Actions Strip with semantic icon accents
            item(key = "home_quick_actions", contentType = "quick_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CompactQuickTile(
                        icon = Icons.Filled.PersonAdd,
                        label = if (data.isAlternateSpace) "Add Block" else "Add",
                        tag = "quick_add_relative",
                        accent = MaterialTheme.colorScheme.primary,
                        accentBg = MaterialTheme.colorScheme.primaryContainer,
                        onClick = onAddRelativeClick,
                        modifier = Modifier.weight(1f)
                    )
                    CompactQuickTile(
                        icon = Icons.Filled.AutoAwesome,
                        label = "AI Ask",
                        tag = "quick_describe_relative",
                        accent = MaterialTheme.colorScheme.tertiary,
                        accentBg = MaterialTheme.colorScheme.tertiaryContainer,
                        onClick = onDescribeRelativeClick,
                        modifier = Modifier.weight(1f)
                    )
                    CompactQuickTile(
                        icon = Icons.Filled.Hub,
                        label = "Link",
                        tag = "quick_custom_relation",
                        accent = MaterialTheme.colorScheme.secondary,
                        accentBg = MaterialTheme.colorScheme.secondaryContainer,
                        onClick = onCustomRelationClick,
                        modifier = Modifier.weight(1f)
                    )
                    CompactQuickTile(
                        icon = Icons.Filled.Search,
                        label = "Related?",
                        tag = "quick_how_related",
                        accent = MaterialTheme.colorScheme.primary,
                        accentBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                        onClick = onOpenDiscoverClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Multiple Family Trees Switcher
            item(key = "home_trees_switcher", contentType = "trees_switcher") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Family Trees (${data.trees.count { !it.archived }})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = onCreateTreeClick,
                                modifier = Modifier.testTag("home_create_tree_button"),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("New Tree", maxLines = 1, softWrap = false)
                            }
                            FilledTonalButton(
                                onClick = onOpenTreesClick,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text("Explore", maxLines = 1, softWrap = false)
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val primaryTree = partitionedTrees.primaryImmediateTree
                        val otherTrees = partitionedTrees.otherTrees
                        val hasAnyOtherTrees = otherTrees.isNotEmpty() || data.trees.any { it.id != primaryTree?.id }
                        if (primaryTree != null) {
                            item(key = primaryTree.id) {
                                TreeSwitcherCard(
                                    tree = primaryTree,
                                    isSelected = primaryTree.id == data.activeTree?.id,
                                    onClick = { onSwitchTree(primaryTree.id) },
                                    onEditClick = { onEditTreeClick(primaryTree) }
                                )
                            }
                        }
                        if (hasAnyOtherTrees) {
                            item(key = "home_other_families") {
                                val activeOther = otherTrees.firstOrNull { it.id == data.activeTree?.id }
                                OtherFamiliesSummaryCard(
                                    otherCount = otherTrees.size,
                                    activeOtherTree = activeOther,
                                    previewNames = otherTrees.take(2).joinToString(", ") { it.treeName },
                                    onClick = { showOtherFamiliesDialog = true }
                                )
                            }
                        }
                    }
                }
            }

            // Upcoming Birthdays & Milestones snippet (sorted from today)
            if (upcomingMilestones.isNotEmpty()) {
                item(key = "home_upcoming_milestones", contentType = "milestones") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.5.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f))
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(30.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Cake,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Upcoming Birthdays & Milestones",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            upcomingMilestones.take(4).forEachIndexed { idx, milestone ->
                                if (idx > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                                }
                                val isBirthday = milestone.title.contains("birthday", ignoreCase = true)
                                val isAnniversary = milestone.title.contains("anniversary", ignoreCase = true)
                                val badgeIcon = when {
                                    isBirthday -> Icons.Filled.Cake
                                    isAnniversary -> Icons.Filled.Favorite
                                    else -> Icons.Filled.Event
                                }
                                val badgeTint = when {
                                    isBirthday -> MaterialTheme.colorScheme.tertiary
                                    isAnniversary -> MaterialTheme.colorScheme.error
                                    else -> MaterialTheme.colorScheme.secondary
                                }
                                val days = milestone.daysUntilNext
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenPersonClick(milestone.primaryPersonId) }
                                        .padding(vertical = 6.dp, horizontal = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = badgeTint.copy(alpha = 0.14f),
                                        shape = CircleShape,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = badgeIcon,
                                                contentDescription = null,
                                                tint = badgeTint,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = milestone.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = DateFormatHelper.formatDate(milestone.dateText, dateFormat),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    val pillLabel = when (days) {
                                        0 -> "Today"
                                        1 -> "Tomorrow"
                                        in 2..30 -> "In ${days}d"
                                        else -> null
                                    }
                                    if (pillLabel != null) {
                                        Surface(
                                            color = if (days == 0) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = pillLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (days == 0) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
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

            // Members / Blocks header
            item(key = "home_members_header", contentType = "section_header") {
                Text(
                    text = "${if (data.isAlternateSpace) "Blocks" else "Members"} (${data.persons.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (displayUnits.isEmpty()) {
                item(key = "home_members_empty", contentType = "empty") {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "No members added yet in ${data.space.spaceName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Tap Add Relative above to start building your family blocks.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(
                items = displayUnits,
                key = { it.unitId },
                contentType = { if (it is FamilyDisplayUnit.FamilyBlock) "family_block" else "person_card" }
            ) { unit ->
                when (unit) {
                    is FamilyDisplayUnit.Single -> {
                        val person = unit.person
                        val rels = data.relationsByPersonId[person.id].orEmpty()
                        val calling = data.callingNamesByPersonId[person.id].orEmpty()
                        val branches = branchNamesByPersonId[person.id].orEmpty()
                        PersonSummaryCard(
                            person = person,
                            relations = rels,
                            callingPairs = calling,
                            branchNames = branches,
                            displayNameByPersonId = data.displayNameByPersonId,
                            onClick = { onOpenPersonClick(person.id) }
                        )
                    }

                    is FamilyDisplayUnit.FamilyBlock -> {
                        val unitId = unit.unitId
                        FamilyBlockSummaryCard(
                            block = unit,
                            isSplit = unitId in splitUnitIds,
                            referencePersonId = data.referencePerson?.id,
                            relationsByPersonId = data.relationsByPersonId,
                            callingNamesByPersonId = data.callingNamesByPersonId,
                            branchNamesForPerson = { pid ->
                                branchNamesByPersonId[pid].orEmpty()
                            },
                            displayNameByPersonId = data.displayNameByPersonId,
                            onToggleSplit = {
                                splitUnitIds = if (unitId in splitUnitIds) {
                                    splitUnitIds - unitId
                                } else {
                                    splitUnitIds + unitId
                                }
                            },
                            onOpenPerson = onOpenPersonClick
                        )
                    }
                }
            }
        }
    }

    if (showOtherFamiliesDialog) {
        OtherFamiliesPickerDialog(
            allTrees = data.trees,
            primaryTree = partitionedTrees.primaryImmediateTree,
            activeTreeId = data.activeTree?.id,
            allPersons = data.persons,
            allRelationships = data.relationships,
            displayNameByPersonId = data.displayNameByPersonId,
            onSelectTree = onSwitchTree,
            onCreateNewTree = onCreateTreeClick,
            onEditTree = onEditTreeClick,
            onDismiss = { showOtherFamiliesDialog = false }
        )
    }
}

@Composable
private fun OtherFamiliesSummaryCard(
    otherCount: Int,
    activeOtherTree: FamilyTree?,
    previewNames: String,
    onClick: () -> Unit,
) {
    val isSelected = activeOtherTree != null
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardShape = RoundedCornerShape(18.dp)
    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.5.dp),
        border = BorderStroke(
            width = if (isSelected) 1.8.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)
        ),
        modifier = Modifier
            .widthIn(min = 178.dp, max = 236.dp)
            .clip(cardShape)
            .testTag("home_other_families_card")
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        Icons.Filled.Diversity3,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "OTHERS ($otherCount)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                }
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = "Open other families",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = activeOtherTree?.treeName ?: "Other Families",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (activeOtherTree != null) {
                    "Active (${activeOtherTree.personIds.size} members) • Tap to switch"
                } else if (previewNames.isNotBlank()) {
                    previewNames
                } else {
                    "Tap to select or search"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Tap to select or search",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun HeroStatPill(
    value: String,
    label: String,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = tint.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = tint,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint.copy(alpha = 0.82f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CompactQuickTile(
    icon: ImageVector,
    label: String,
    tag: String,
    accent: Color,
    accentBg: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val tileShape = RoundedCornerShape(18.dp)
    Card(
        shape = tileShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.5.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = modifier
            .defaultMinSize(minHeight = 76.dp)
            .clip(tileShape)
            .testTag(tag)
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                color = accentBg,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(36.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TreeSwitcherCard(
    tree: FamilyTree,
    isSelected: Boolean,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardBg by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        animationSpec = tween(140),
        label = "tree_card_bg"
    )
    val cardBorder by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
        animationSpec = tween(140),
        label = "tree_card_border"
    )
    val cardShape = RoundedCornerShape(18.dp)
    Card(
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = cardBg),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.5.dp),
        border = BorderStroke(width = if (isSelected) 1.8.dp else 1.dp, color = cardBorder),
        modifier = Modifier
            .widthIn(min = 178.dp, max = 236.dp)
            .clip(cardShape)
            .testTag("tree_card_${tree.id}")
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(start = 14.dp, top = 6.dp, end = 4.dp, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        Icons.Filled.AccountTree,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = tree.branchCategory,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.testTag("home_edit_tree_${tree.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Edit,
                        contentDescription = "Edit ${tree.treeName} details",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(
                modifier = Modifier.padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = tree.treeName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (tree.description.isNotBlank()) {
                    Text(
                        text = tree.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "${tree.personIds.size} linked members",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
