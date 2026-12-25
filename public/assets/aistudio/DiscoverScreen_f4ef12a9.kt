package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.example.domain.engine.CoupleGroupingHelper
import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.engine.RelationshipGraphEngine
import com.example.domain.engine.TreeConnectivityHelper
import com.example.domain.i18n.CallingNameResolver
import com.example.domain.i18n.TerminologyLayer
import com.example.domain.model.CallingNameTargetType
import com.example.domain.model.KinshipKey
import com.example.domain.model.Relationship
import com.example.domain.model.ResolvedRelation
import com.example.ui.components.ActiveSpaceSwitcherChip
import com.example.ui.components.CustomizePairRelationDialog
import com.example.ui.components.PersonSummaryCard
import com.example.ui.components.RelationNameStackBlock
import com.example.ui.components.VerificationBadge
import com.example.ui.viewmodel.WorkspaceData

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiscoverScreen(
    data: WorkspaceData,
    primaryLang: String,
    secondaryLang: String,
    comparisonLangs: List<String>,
    regionCode: String,
    includeHiddenForSelf: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onOpenPerson: (String) -> Unit,
    onAddRelationBetween: (String, String) -> Unit,
    onSaveCustomCallingName: (CallingNameTargetType, String, String, String, String, String, String) -> Unit,
    onDeleteCustomCallingName: (String) -> Unit = {},
    onEditRelationship: (Relationship) -> Unit = {},
    onSetNoDirectConnection: (String, String) -> Unit = { _, _ -> },
    onOpenSpacesManager: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var personAId by remember(data.referencePerson?.id, data.persons) {
        mutableStateOf(data.referencePerson?.id ?: data.persons.firstOrNull()?.id.orEmpty())
    }
    var personBId by remember(data.persons) {
        mutableStateOf(data.persons.lastOrNull { it.id != personAId }?.id ?: data.persons.firstOrNull()?.id.orEmpty())
    }
    var expA by remember { mutableStateOf(false) }
    var expB by remember { mutableStateOf(false) }

    var showMyRelationsExpanded by remember(data.space.id, data.referencePerson?.id) { mutableStateOf(false) }
    var selectedMyRelationTitle by remember(data.space.id, data.referencePerson?.id) { mutableStateOf<String?>(null) }
    var customizingRelation by remember { mutableStateOf<ResolvedRelation?>(null) }
    var pendingDeleteCustomCalling by remember { mutableStateOf<Pair<String, String>?>(null) }

    val activeLanguages = remember(primaryLang, secondaryLang, comparisonLangs) {
        (listOf(primaryLang, secondaryLang) + comparisonLangs).distinct()
    }
    val legacyScopeOwnerId = remember(data.space.selfPersonId, data.referencePerson?.id) {
        data.space.selfPersonId.ifBlank { data.referencePerson?.id }
    }

    val personA = data.persons.firstOrNull { it.id == personAId }
    val personB = data.persons.firstOrNull { it.id == personBId }
    val personAName = personA?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) }.orEmpty()
    val personBName = personB?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) }.orEmpty()

    val resolvedRelationsAB = remember(
        personAId,
        personBId,
        data.persons,
        data.relationships,
        data.callingNames,
        includeHiddenForSelf
    ) {
        if (personAId.isBlank() || personBId.isBlank()) emptyList()
        else {
            val raw = RelationshipGraphEngine.findAllRelationships(
                fromPersonId = personAId,
                toPersonId = personBId,
                allPersons = data.persons,
                allRelationships = data.relationships,
                includeHidden = includeHiddenForSelf
            )
            CallingNameResolver.applyCustomRelationshipTitles(
                fromPersonId = personAId,
                targetPersonId = personBId,
                relations = raw,
                customNames = data.callingNames
            )
        }
    }

    val callingMatrixAB = remember(
        resolvedRelationsAB,
        personAId,
        personBId,
        activeLanguages,
        regionCode,
        data.callingNames,
        legacyScopeOwnerId
    ) {
        CallingNameResolver.resolveAllCallingNamesForPerson(
            relations = resolvedRelationsAB.filter { it.kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION },
            personId = personBId,
            languages = activeLanguages,
            regionCode = regionCode,
            customNames = data.callingNames,
            fromPersonId = personAId,
            legacyPersonScopeOwnerId = legacyScopeOwnerId
        )
    }

    var includeUnconnectedTreesInSearch by remember { mutableStateOf(false) }

    val connectivityScope = remember(data.activeTree, data.trees, data.relationships) {
        TreeConnectivityHelper.computeScope(
            activeTree = data.activeTree,
            allTrees = data.trees,
            allRelationships = data.relationships,
            includeArchived = false
        )
    }

    val connectedPersonsForSearch = remember(data.persons, data.trees, connectivityScope) {
        if (connectivityScope.connectedPersonIds.isEmpty()) data.persons
        else data.persons.filter { it.id in connectivityScope.connectedPersonIds }
    }

    val connectedPersonIdsForSearch = remember(connectedPersonsForSearch) {
        connectedPersonsForSearch.map { it.id }.toSet()
    }

    val searchIndexByPersonId by produceState(
        initialValue = emptyMap(),
        data.persons,
        data.trees,
        data.callingNames,
        data.relationsByPersonId,
        data.callingNamesByPersonId,
        activeLanguages,
        regionCode,
        data.displayNameByPersonId,
        data.referencePerson?.id,
        legacyScopeOwnerId
    ) {
        value = withContext(Dispatchers.Default) {
            CallingNameResolver.buildSearchIndex(
                persons = data.persons,
                trees = data.trees,
                customNames = data.callingNames,
                relationsByPersonId = data.relationsByPersonId,
                callingNamesByPersonId = data.callingNamesByPersonId,
                activeLanguages = activeLanguages,
                regionCode = regionCode,
                displayNameByPersonId = data.displayNameByPersonId,
                referencePersonId = data.referencePerson?.id,
                legacyPersonScopeOwnerId = legacyScopeOwnerId
            )
        }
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

    val allSearchResults = remember(searchQuery, data.persons, searchIndexByPersonId, data.displayNameByPersonId) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) {
            emptyList()
        } else {
            val matched = data.persons.filter { p ->
                val idxText = searchIndexByPersonId[p.id]
                if (idxText != null) {
                    idxText.contains(q)
                } else {
                    p.fullName.lowercase().contains(q) ||
                        p.nickname.lowercase().contains(q) ||
                        p.city.lowercase().contains(q) ||
                        p.district.lowercase().contains(q)
                }
            }
            val ordered = CoupleGroupingHelper.sortSiblingsByBirthOrder(matched)
            ordered.sortedBy { p ->
                val dispLow = PersonNameDisambiguator.displayName(p, data.displayNameByPersonId).lowercase()
                val fullLow = p.fullName.lowercase()
                when {
                    dispLow.startsWith(q) || fullLow.startsWith(q) -> 0
                    dispLow.contains(q) || fullLow.contains(q) -> 1
                    else -> 2
                }
            }
        }
    }

    val connectedSearchResults = remember(allSearchResults, connectedPersonIdsForSearch) {
        if (connectedPersonIdsForSearch.size == allSearchResults.size) allSearchResults
        else allSearchResults.filter { it.id in connectedPersonIdsForSearch }
    }

    val searchResults = if (includeUnconnectedTreesInSearch) allSearchResults else connectedSearchResults
    val excludedUnconnectedCount = (allSearchResults.size - connectedSearchResults.size).coerceAtLeast(0)

    val myRelationshipGroups = remember(
        data.referencePerson?.id,
        data.persons,
        data.relationsByPersonId
    ) {
        RelationshipGraphEngine.summarizeRelationshipsByTitleDescending(
            referencePersonId = data.referencePerson?.id,
            persons = data.persons,
            relationsByPersonId = data.relationsByPersonId
        )
    }
    val selectedMyRelationGroup = remember(myRelationshipGroups, selectedMyRelationTitle) {
        val target = selectedMyRelationTitle ?: return@remember null
        myRelationshipGroups.firstOrNull { it.title.equals(target, ignoreCase = true) }
    }

    val listState = rememberLazyListState()
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "discover_header", contentType = "header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Discover Relationships & Calling Names",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    ActiveSpaceSwitcherChip(
                        spaceName = data.space.spaceName,
                        spaceCount = data.spaces.size.coerceAtLeast(1),
                        onClick = onOpenSpacesManager,
                        modifier = Modifier.testTag("discover_switch_space_button")
                    )
                }
            }

            // Multilingual Connected-Trees Search Bar + Immediate Results directly under the Search Box itself
            item(key = "discover_search_bar_item", contentType = "search_bar") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = if (searchQuery.isNotEmpty()) {
                            {
                                IconButton(
                                    onClick = { onSearchQueryChange("") },
                                    modifier = Modifier.testTag("discover_clear_search_button")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        } else null,
                        label = { Text("Search across connected trees (name, city, district, relation)") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.75f)
                        ),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("multilingual_search_input")
                    )

                    if (searchQuery.isNotBlank()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.testTag("discover_search_results_header")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Search Results (${searchResults.size})",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                if (connectivityScope.unconnectedTreeIds.isNotEmpty()) {
                                    FilterChip(
                                        selected = includeUnconnectedTreesInSearch,
                                        onClick = { includeUnconnectedTreesInSearch = !includeUnconnectedTreesInSearch },
                                        label = {
                                            Text(
                                                if (includeUnconnectedTreesInSearch) {
                                                    "All Trees"
                                                } else if (excludedUnconnectedCount > 0) {
                                                    "+$excludedUnconnectedCount Unconnected"
                                                } else {
                                                    "Connected (${connectivityScope.connectedTreeIds.size})"
                                                }
                                            )
                                        },
                                        modifier = Modifier.testTag("search_scope_all_chip")
                                    )
                                }
                            }
                            if (!includeUnconnectedTreesInSearch && excludedUnconnectedCount > 0) {
                                Text(
                                    text = "$excludedUnconnectedCount match(es) in unconnected trees hidden (tap chip to include).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (searchResults.isEmpty()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No profiles matched \"$searchQuery\".",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    } else if (connectivityScope.connectedTreeIds.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            FilterChip(
                                selected = !includeUnconnectedTreesInSearch,
                                onClick = { includeUnconnectedTreesInSearch = false },
                                label = {
                                    Text(
                                        if (connectivityScope.unconnectedTreeIds.isEmpty()) {
                                            "Connected Trees (${connectivityScope.connectedTreeIds.size})"
                                        } else {
                                            "Connected Trees (${connectivityScope.connectedTreeIds.size}) • ${connectivityScope.unconnectedTreeIds.size} unconnected hidden"
                                        }
                                    )
                                },
                                modifier = Modifier.testTag("search_scope_connected_chip")
                            )
                            if (connectivityScope.unconnectedTreeIds.isNotEmpty()) {
                                FilterChip(
                                    selected = includeUnconnectedTreesInSearch,
                                    onClick = { includeUnconnectedTreesInSearch = !includeUnconnectedTreesInSearch },
                                    label = {
                                        Text(
                                            if (includeUnconnectedTreesInSearch) "All Trees"
                                            else "Include Unconnected"
                                        )
                                    },
                                    modifier = Modifier.testTag("search_scope_all_chip")
                                )
                            }
                        }
                    }
                }
            }

            // Immediate Search Results directly below the Search Bar item
            if (searchQuery.isNotBlank()) {
                items(
                    items = searchResults,
                    key = { "search_${it.id}" },
                    contentType = { "person_card" }
                ) { person ->
                    PersonSummaryCard(
                        person = person,
                        relations = data.relationsByPersonId[person.id].orEmpty(),
                        callingPairs = data.callingNamesByPersonId[person.id].orEmpty(),
                        branchNames = branchNamesByPersonId[person.id].orEmpty(),
                        displayNameByPersonId = data.displayNameByPersonId,
                        onClick = { onOpenPerson(person.id) }
                    )
                }

                item(key = "discover_search_results_divider", contentType = "divider") {
                    HorizontalDivider()
                }
            }

            // Dynamic "Show My" Relationships List (ordered highest count -> lowest, per created relationships)
            item(key = "discover_show_my_chip_row", contentType = "show_my") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = showMyRelationsExpanded || selectedMyRelationGroup != null,
                            onClick = { showMyRelationsExpanded = !showMyRelationsExpanded },
                            label = { Text("Show My", maxLines = 1, softWrap = false) },
                            trailingIcon = {
                                Icon(
                                    imageVector = if (showMyRelationsExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("discover_show_my_chip")
                        )
                        if (selectedMyRelationGroup != null) {
                            AssistChip(
                                onClick = { selectedMyRelationTitle = null },
                                label = {
                                    Text(
                                        text = "${selectedMyRelationGroup.title} (${selectedMyRelationGroup.matches.size})",
                                        maxLines = 1
                                    )
                                },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Clear relationship filter",
                                        modifier = Modifier.size(14.dp)
                                    )
                                },
                                modifier = Modifier.testTag("discover_show_my_active_filter")
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showMyRelationsExpanded,
                        enter = expandVertically(tween(140)) + fadeIn(tween(120)),
                        exit = shrinkVertically(tween(110)) + fadeOut(tween(90))
                    ) {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("discover_show_my_relationship_list")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Relationships (${myRelationshipGroups.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Highest count first",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (myRelationshipGroups.isEmpty()) {
                                    Text(
                                        text = "No relationships created yet in ${data.space.spaceName}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    myRelationshipGroups.forEach { group ->
                                        val isSelected = selectedMyRelationGroup?.title.equals(group.title, ignoreCase = true)
                                        val rowShape = RoundedCornerShape(12.dp)
                                        Surface(
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            },
                                            shape = rowShape,
                                            border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                                .clip(rowShape)
                                                .testTag("show_my_relation_item_${group.title.lowercase().replace(Regex("[^a-z0-9]+"), "_")}")
                                                .clickable {
                                                    selectedMyRelationTitle = group.title
                                                    showMyRelationsExpanded = false
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "${group.title} (${group.matches.size})",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.weight(1f)
                                                )
                                                Text(
                                                    text = "View →",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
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

            if (selectedMyRelationGroup != null) {
                item(key = "discover_show_my_results_card") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("discover_show_my_results_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${selectedMyRelationGroup.title} (${selectedMyRelationGroup.matches.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { showMyRelationsExpanded = true },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                ) {
                                    Text("All Relations", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            selectedMyRelationGroup.matches.forEach { (p, rel) ->
                                val displayName = PersonNameDisambiguator.displayName(p, data.displayNameByPersonId)
                                val branches = branchNamesByPersonId[p.id].orEmpty()
                                val locationLine = listOf(p.city, p.district, p.state, p.country)
                                    .filter { it.isNotBlank() }
                                    .joinToString(", ")
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("show_my_result_person_${p.id}")
                                        .clickable { onOpenPerson(p.id) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = displayName,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                            val sub = listOfNotNull(
                                                rel.chainDescription.takeIf { it.isNotBlank() },
                                                locationLine.takeIf { it.isNotBlank() },
                                                branches.takeIf { it.isNotEmpty() }?.joinToString(", ")
                                            ).firstOrNull()
                                            if (!sub.isNullOrBlank()) {
                                                Text(
                                                    text = sub,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Profile →",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // "How Am I Related?" Comparison Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "How Are Two People Related?",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                val temp = personAId
                                personAId = personBId
                                personBId = temp
                            }) {
                                Icon(Icons.Filled.SwapHoriz, contentDescription = "Swap Person A and Person B")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExposedDropdownMenuBox(
                                expanded = expA,
                                onExpandedChange = { expA = it },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = personA?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) } ?: "Select",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("From") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expA) },
                                    modifier = Modifier.menuAnchor().fillMaxWidth()
                                )
                                ExposedDropdownMenu(expanded = expA, onDismissRequest = { expA = false }) {
                                    data.persons.forEach { p ->
                                        DropdownMenuItem(
                                            text = { Text(PersonNameDisambiguator.displayName(p, data.displayNameByPersonId)) },
                                            onClick = { personAId = p.id; expA = false }
                                        )
                                    }
                                }
                            }

                            ExposedDropdownMenuBox(
                                expanded = expB,
                                onExpandedChange = { expB = it },
                                modifier = Modifier.weight(1f)
                            ) {
                                OutlinedTextField(
                                    value = personB?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) } ?: "Select",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("To") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expB) },
                                    modifier = Modifier.menuAnchor().fillMaxWidth()
                                )
                                ExposedDropdownMenu(expanded = expB, onDismissRequest = { expB = false }) {
                                    data.persons.forEach { p ->
                                        DropdownMenuItem(
                                            text = { Text(PersonNameDisambiguator.displayName(p, data.displayNameByPersonId)) },
                                            onClick = { personBId = p.id; expB = false }
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider()

                        Text(
                            text = "All Valid Relationship Names (${resolvedRelationsAB.count { it.kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION }})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (personAName.isNotBlank() && personBName.isNotBlank() && personAId != personBId) {
                            Text(
                                text = "How $personBName is related to $personAName",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        // Stack ALL relationship names & paths down below
                        RelationNameStackBlock(
                            relations = resolvedRelationsAB,
                            callingPairs = callingMatrixAB,
                            compact = false,
                            viewerName = personAName,
                            targetName = personBName,
                            onCustomizeRelation = if (personA != null && personB != null && personA.id != personB.id) {
                                { rel -> customizingRelation = rel }
                            } else null,
                            onEditDirectLink = { relId ->
                                data.relationships.firstOrNull { it.id == relId }?.let(onEditRelationship)
                            }
                        )

                        if (personAId.isNotBlank() && personBId.isNotBlank() && personAId != personBId) {
                            OutlinedButton(
                                onClick = { onAddRelationBetween(personAId, personBId) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("discover_add_another_relation")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Another / Custom Relation Between Them")
                            }
                            if (resolvedRelationsAB.any { it.kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION }) {
                                OutlinedButton(
                                    onClick = { onSetNoDirectConnection(personAId, personBId) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("discover_no_direct_connection_button")
                                ) {
                                    Icon(Icons.Filled.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Set No Direct Connection")
                                }
                            }
                        }
                    }
                }
            }

            // "How [From] Calls [To]" Multilingual Matrix Card
            if (callingMatrixAB.isNotEmpty() && personA != null && personB != null) {
                item {
                    val callingCardTitle = if (personA.id == data.referencePerson?.id) {
                        "How You Call $personBName"
                    } else {
                        "How $personAName Calls $personBName"
                    }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = callingCardTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            callingMatrixAB.forEachIndexed { relIdx, (rel, terms) ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "As ${relIdx + 1}. ${rel.displayTitle}",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.weight(1f)
                                            )
                                            AssistChip(
                                                onClick = { customizingRelation = rel },
                                                label = { Text("Customize") },
                                                leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                                modifier = Modifier.testTag("discover_customize_calling_${relIdx}")
                                            )
                                        }

                                        terms.forEach { resolved ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "${resolved.languageName}: ${resolved.displayTerm}",
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    val sub = listOfNotNull(
                                                        resolved.transliteration.takeIf { it.isNotBlank() && it != resolved.displayTerm },
                                                        resolved.pronunciation.takeIf { it.isNotBlank() }?.let { "/$it/" },
                                                        resolved.layer.label
                                                    ).joinToString(" • ")
                                                    if (sub.isNotBlank()) {
                                                        Text(
                                                            text = sub,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    if (resolved.layer == TerminologyLayer.CUSTOM && !resolved.customEntryId.isNullOrBlank()) {
                                                        IconButton(
                                                            onClick = {
                                                                pendingDeleteCustomCalling = resolved.customEntryId to resolved.displayTerm
                                                            },
                                                            modifier = Modifier.testTag("discover_reset_calling_${resolved.customEntryId}")
                                                        ) {
                                                            Icon(
                                                                Icons.Filled.DeleteOutline,
                                                                contentDescription = "Reset custom calling name",
                                                                tint = MaterialTheme.colorScheme.error
                                                            )
                                                        }
                                                    }
                                                    VerificationBadge(resolved.verificationStatus)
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

            // Full Profile Directory when search bar is empty
            if (searchQuery.isBlank()) {
                item(key = "discover_browse_header") {
                    Text(
                        text = if (includeUnconnectedTreesInSearch) "All Profiles (${searchResults.size})"
                        else "Connected Tree Profiles (${searchResults.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(searchResults, key = { "browse_${it.id}" }) { person ->
                    PersonSummaryCard(
                        person = person,
                        relations = data.relationsByPersonId[person.id].orEmpty(),
                        callingPairs = data.callingNamesByPersonId[person.id].orEmpty(),
                        branchNames = branchNamesByPersonId[person.id].orEmpty(),
                        displayNameByPersonId = data.displayNameByPersonId,
                        onClick = { onOpenPerson(person.id) }
                    )
                }
            }
        }
    }

    // Per-pair Relationship Title & Calling Name Customization Dialog
    val activeRelToCustomize = customizingRelation
    if (activeRelToCustomize != null && personA != null && personB != null) {
        val singleEdgeRel = if (activeRelToCustomize.steps.size == 1) {
            data.relationships.firstOrNull { it.id == activeRelToCustomize.steps.first().relationshipId }
        } else null
        CustomizePairRelationDialog(
            fromPerson = personA,
            toPerson = personB,
            relation = activeRelToCustomize,
            fromName = personAName,
            toName = personBName,
            initialLang = secondaryLang,
            customNames = data.callingNames,
            onDismiss = { customizingRelation = null },
            onSaveCustomLabel = onSaveCustomCallingName,
            onDeleteCustomLabel = onDeleteCustomCallingName,
            onEditDirectLink = singleEdgeRel?.let { edge ->
                {
                    customizingRelation = null
                    onEditRelationship(edge)
                }
            }
        )
    }

    pendingDeleteCustomCalling?.let { (entryId, label) ->
        com.example.ui.components.ConfirmDeleteDialog(
            title = "Remove Custom Calling Name?",
            message = "Remove \"$label\" and revert to the default calling name?",
            confirmLabel = "Remove",
            confirmTestTag = "confirm_discover_delete_calling_button",
            onConfirm = { onDeleteCustomCallingName(entryId) },
            onDismiss = { pendingDeleteCustomCalling = null }
        )
    }
}
