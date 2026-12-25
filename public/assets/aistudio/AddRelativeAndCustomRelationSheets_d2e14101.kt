package com.example.ui.screens

import android.content.Intent
import com.example.core.SecuritySanitizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.domain.engine.CoupleGroupingHelper
import com.example.domain.engine.DateFormatHelper
import com.example.domain.engine.LocationAutoFillHelper
import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.engine.RelationshipGraphEngine
import com.example.domain.i18n.LanguageRegistry
import com.example.domain.model.BiologicalStatus
import com.example.domain.model.BirthOrder
import com.example.domain.model.EdgeColorToken
import com.example.domain.model.EdgeLineStyle
import com.example.domain.model.FamilySpace
import com.example.domain.model.FamilyTree
import com.example.domain.model.Gender
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.PersonPrivateContact
import com.example.domain.model.ProposedGraphChanges
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import com.example.ui.components.ConnectionStylePreviewLine
import com.example.ui.theme.LocalAdaptiveScreenMetrics
import com.example.ui.theme.LocalAppDateFormat
import com.example.ui.theme.responsiveDialogModifier
import com.example.ui.viewmodel.WorkspaceData

private enum class InitialPersonLinkMode {
    NO_CONNECTION,
    CUSTOM_LINK,
    FAMILY_LINK
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateFamilyTreeDialog(
    data: WorkspaceData,
    initialReferencePersonId: String? = null,
    suggestedTreeName: String = "",
    initialSelectedPersonIds: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onCreate: (
        name: String,
        desc: String,
        category: String,
        refId: String,
        initialIds: List<String>,
        approvalRequired: Boolean,
        parentTreeId: String,
        anchorPersonId: String,
    ) -> Unit,
) {
    var name by remember(suggestedTreeName) { mutableStateOf(suggestedTreeName) }
    var desc by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("CUSTOM") }
    var approvalReq by remember { mutableStateOf(false) }
    val allParentTreeOptions = remember(data.trees, data.activeTree?.id) {
        com.example.domain.engine.TreeConnectivityHelper.validParentTreeOptions(
            targetTreeId = null,
            allTrees = data.trees,
            activeTreeId = data.activeTree?.id,
            includeArchived = false
        )
    }
    val selectedIds = remember(initialReferencePersonId, initialSelectedPersonIds) {
        mutableStateListOf<String>().apply {
            val seedIds = when {
                initialSelectedPersonIds.isNotEmpty() -> initialSelectedPersonIds
                initialReferencePersonId != null -> listOf(initialReferencePersonId)
                else -> emptyList()
            }
            seedIds.distinct().forEach { add(it) }
        }
    }
    val initialCandidateParents = remember(initialReferencePersonId, initialSelectedPersonIds, data.trees, data.activeTree?.id) {
        val seed = (listOfNotNull(initialReferencePersonId) + initialSelectedPersonIds).distinct()
        if (seed.isEmpty()) {
            emptyList()
        } else {
            com.example.domain.engine.TreeConnectivityHelper.candidateParentTreesForPersons(
                personIds = seed,
                existingTrees = data.trees,
                activeTreeId = data.activeTree?.id
            )
        }
    }
    var selectedParentTreeId by remember(initialReferencePersonId, initialSelectedPersonIds, data.activeTree?.id) {
        mutableStateOf(initialCandidateParents.firstOrNull()?.id.orEmpty())
    }
    var anchorPersonId by remember(initialReferencePersonId, initialSelectedPersonIds) {
        val initParent = allParentTreeOptions.firstOrNull { it.id == selectedParentTreeId }
        val defaultAnchor = when {
            initParent == null -> ""
            initialReferencePersonId != null ->
                com.example.domain.engine.TreeConnectivityHelper.defaultAnchorPersonForParentTree(
                    parentTree = initParent,
                    allPersons = data.persons,
                    currentAnchorPersonId = initialReferencePersonId
                )
            else ->
                com.example.domain.engine.TreeConnectivityHelper.defaultAnchorPersonForParentTree(
                    parentTree = initParent,
                    allPersons = data.persons
                )
        }
        mutableStateOf(defaultAnchor)
    }
    var autoAddedAnchorId by remember { mutableStateOf<String?>(null) }
    var expAnchor by remember { mutableStateOf(false) }
    var expParentTree by remember { mutableStateOf(false) }

    val selectedParentTree = remember(selectedParentTreeId, allParentTreeOptions) {
        allParentTreeOptions.firstOrNull { it.id == selectedParentTreeId }
    }
    val parentAnchorCandidates = remember(selectedParentTree, data.persons) {
        com.example.domain.engine.TreeConnectivityHelper.membersOfTree(selectedParentTree, data.persons)
    }
    LaunchedEffect(selectedParentTree?.id, parentAnchorCandidates) {
        val parent = selectedParentTree
        if (parent == null) {
            anchorPersonId = ""
        } else if (anchorPersonId.isBlank() || parentAnchorCandidates.none { it.id == anchorPersonId }) {
            val nextAnchor = com.example.domain.engine.TreeConnectivityHelper.defaultAnchorPersonForParentTree(
                parentTree = parent,
                allPersons = data.persons
            )
            anchorPersonId = nextAnchor
            if (nextAnchor.isNotBlank() && nextAnchor !in selectedIds) {
                selectedIds.add(0, nextAnchor)
                autoAddedAnchorId = nextAnchor
            }
        }
    }

    val effectiveAnchorId = remember(anchorPersonId, parentAnchorCandidates, selectedParentTree) {
        if (selectedParentTree == null) {
            ""
        } else {
            parentAnchorCandidates.firstOrNull { it.id == anchorPersonId }?.id
                ?: com.example.domain.engine.TreeConnectivityHelper.defaultAnchorPersonForParentTree(
                    parentTree = selectedParentTree,
                    allPersons = data.persons
                )
        }
    }
    val effectiveAnchorPerson = remember(effectiveAnchorId, parentAnchorCandidates) {
        parentAnchorCandidates.firstOrNull { it.id == effectiveAnchorId }
    }

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = {
            Text(
                if (selectedParentTree != null) "Create Sub-Tree" else "Create New Family Tree"
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = adaptiveMetrics.dialogMaxBodyHeight),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (selectedParentTree != null) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth().testTag("create_subtree_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "Sub-Tree of \"${selectedParentTree.treeName}\"",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = if (effectiveAnchorPerson != null) {
                                        "Attached to ${PersonNameDisambiguator.displayName(effectiveAnchorPerson, data.displayNameByPersonId)} • One person can have multiple sub-trees."
                                    } else {
                                        "Select a member from \"${selectedParentTree.treeName}\" below as the sub-tree anchor."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(if (selectedParentTree != null) "Sub-Tree Name *" else "Tree Name (e.g. Father's Family, In-Laws)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("create_tree_name_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Description (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (allParentTreeOptions.isNotEmpty()) {
                    item {
                        ExposedDropdownMenuBox(expanded = expParentTree, onExpandedChange = { expParentTree = it }) {
                            OutlinedTextField(
                                value = selectedParentTree?.treeName ?: "None (Independent Main Tree)",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Sub-Tree Of (Parent Tree)") },
                                supportingText = {
                                    Text(
                                        if (selectedParentTree == null) {
                                            "Pick a parent tree to create a sub-tree anchored on one of its members"
                                        } else {
                                            "Anchor choices below are filtered to ${selectedParentTree.treeName}"
                                        }
                                    )
                                },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expParentTree) },
                                modifier = Modifier.menuAnchor().fillMaxWidth().testTag("create_tree_parent_dropdown")
                            )
                            ExposedDropdownMenu(expanded = expParentTree, onDismissRequest = { expParentTree = false }) {
                                DropdownMenuItem(
                                    text = { Text("None (Independent Main Tree)") },
                                    onClick = {
                                        if (autoAddedAnchorId != null && autoAddedAnchorId !in initialSelectedPersonIds) {
                                            selectedIds.remove(autoAddedAnchorId)
                                        }
                                        autoAddedAnchorId = null
                                        selectedParentTreeId = ""
                                        anchorPersonId = ""
                                        expParentTree = false
                                    }
                                )
                                allParentTreeOptions.forEach { pt ->
                                    val memberCount = com.example.domain.engine.TreeConnectivityHelper.membersOfTree(pt, data.persons).size
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (pt.parentTreeId.isNotBlank()) "${pt.treeName} (Sub-Tree • $memberCount)"
                                                else "${pt.treeName} ($memberCount)"
                                            )
                                        },
                                        onClick = {
                                            selectedParentTreeId = pt.id
                                            val nextAnchor = com.example.domain.engine.TreeConnectivityHelper.defaultAnchorPersonForParentTree(
                                                parentTree = pt,
                                                allPersons = data.persons,
                                                currentAnchorPersonId = anchorPersonId
                                            )
                                            if (autoAddedAnchorId != null && autoAddedAnchorId != nextAnchor && autoAddedAnchorId !in initialSelectedPersonIds) {
                                                selectedIds.remove(autoAddedAnchorId)
                                            }
                                            anchorPersonId = nextAnchor
                                            if (nextAnchor.isNotBlank() && nextAnchor !in selectedIds) {
                                                selectedIds.add(0, nextAnchor)
                                                autoAddedAnchorId = nextAnchor
                                            } else {
                                                autoAddedAnchorId = null
                                            }
                                            expParentTree = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                if (selectedParentTree != null) {
                    item {
                        ExposedDropdownMenuBox(
                            expanded = expAnchor && parentAnchorCandidates.isNotEmpty(),
                            onExpandedChange = { if (parentAnchorCandidates.isNotEmpty()) expAnchor = it }
                        ) {
                            OutlinedTextField(
                                value = effectiveAnchorPerson?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) }
                                    ?: if (parentAnchorCandidates.isEmpty()) "No members in ${selectedParentTree.treeName}" else "Select Sub-Tree Anchor Person",
                                onValueChange = {},
                                readOnly = true,
                                enabled = parentAnchorCandidates.isNotEmpty(),
                                label = { Text("Sub-Tree Anchor Person") },
                                supportingText = {
                                    Text(
                                        if (parentAnchorCandidates.isEmpty()) {
                                            "Add at least one member to \"${selectedParentTree.treeName}\" first"
                                        } else {
                                            "Showing ${parentAnchorCandidates.size} member(s) from \"${selectedParentTree.treeName}\""
                                        }
                                    )
                                },
                                trailingIcon = {
                                    if (parentAnchorCandidates.isNotEmpty()) {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expAnchor)
                                    }
                                },
                                modifier = Modifier.menuAnchor().fillMaxWidth().testTag("create_tree_anchor_dropdown")
                            )
                            ExposedDropdownMenu(expanded = expAnchor, onDismissRequest = { expAnchor = false }) {
                                parentAnchorCandidates.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text(PersonNameDisambiguator.displayName(p, data.displayNameByPersonId)) },
                                        onClick = {
                                            if (autoAddedAnchorId != null && autoAddedAnchorId != p.id && autoAddedAnchorId !in initialSelectedPersonIds) {
                                                selectedIds.remove(autoAddedAnchorId)
                                            }
                                            anchorPersonId = p.id
                                            if (p.id !in selectedIds) {
                                                selectedIds.add(0, p.id)
                                                autoAddedAnchorId = p.id
                                            } else {
                                                autoAddedAnchorId = null
                                            }
                                            expAnchor = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("PATERNAL", "MATERNAL", "IN_LAWS", "GRANDPARENTS", "CUSTOM").forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Require edit approval", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = approvalReq, onCheckedChange = { approvalReq = it })
                    }
                }
                item {
                    Text("Include Existing Relatives (No Duplicate Profiles):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                items(data.persons.size) { idx ->
                    val p = data.persons[idx]
                    val checked = p.id in selectedIds
                    val togglePersonSelection = { nextChecked: Boolean ->
                        if (nextChecked) {
                            if (p.id !in selectedIds) selectedIds.add(p.id)
                            if (selectedParentTreeId.isBlank()) {
                                val inferredParent = com.example.domain.engine.TreeConnectivityHelper.candidateParentTreesForPersons(
                                    personIds = listOf(p.id),
                                    existingTrees = data.trees,
                                    activeTreeId = data.activeTree?.id
                                ).firstOrNull()
                                if (inferredParent != null) {
                                    selectedParentTreeId = inferredParent.id
                                    anchorPersonId = p.id
                                }
                            }
                        } else {
                            selectedIds.remove(p.id)
                            if (autoAddedAnchorId == p.id) autoAddedAnchorId = null
                            if (anchorPersonId == p.id && selectedParentTree != null) {
                                anchorPersonId = selectedIds.firstOrNull { sid ->
                                    parentAnchorCandidates.any { it.id == sid }
                                } ?: com.example.domain.engine.TreeConnectivityHelper.defaultAnchorPersonForParentTree(
                                    parentTree = selectedParentTree,
                                    allPersons = data.persons
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { togglePersonSelection(!checked) }
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = togglePersonSelection
                        )
                        Text(PersonNameDisambiguator.displayName(p, data.displayNameByPersonId))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val finalRefId = effectiveAnchorId.ifBlank {
                        selectedIds.firstOrNull().orEmpty()
                    }
                    onCreate(
                        name,
                        desc,
                        category,
                        finalRefId,
                        selectedIds.toList(),
                        approvalReq,
                        selectedParentTree?.id.orEmpty(),
                        effectiveAnchorId
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_create_tree_button")
            ) {
                Text(if (selectedParentTree != null) "Create Sub-Tree" else "Create Tree")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditFamilySpaceDialog(
    space: FamilySpace,
    persons: List<Person>,
    displayNameByPersonId: Map<String, String> = emptyMap(),
    onDismiss: () -> Unit,
    onSave: (spaceName: String, selfPersonId: String) -> Unit,
) {
    var spaceName by remember(space.id) { mutableStateOf(space.spaceName) }
    var selfPersonId by remember(space.id) { mutableStateOf(space.selfPersonId) }
    var expSelf by remember { mutableStateOf(false) }

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Edit Family Information") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Update your overall family space title and primary root member.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = spaceName,
                    onValueChange = { spaceName = it },
                    label = { Text("Family Name / Space Title *") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth().testTag("edit_space_name_input")
                )
                if (persons.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = expSelf, onExpandedChange = { expSelf = it }) {
                        val currentSelf = persons.firstOrNull { it.id == selfPersonId }
                        OutlinedTextField(
                            value = currentSelf?.let { PersonNameDisambiguator.displayName(it, displayNameByPersonId) } ?: "Select Primary Member",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Primary / Self Member") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expSelf) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expSelf, onDismissRequest = { expSelf = false }) {
                            persons.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(PersonNameDisambiguator.displayName(p, displayNameByPersonId)) },
                                    onClick = {
                                        selfPersonId = p.id
                                        expSelf = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = spaceName.isNotBlank(),
                onClick = {
                    onSave(spaceName.trim(), selfPersonId)
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_edit_space_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditFamilyTreeDialog(
    tree: FamilyTree,
    allTrees: List<FamilyTree> = emptyList(),
    persons: List<Person>,
    displayNameByPersonId: Map<String, String> = emptyMap(),
    onDismiss: () -> Unit,
    onSave: (FamilyTree) -> Unit,
) {
    var name by remember(tree.id) { mutableStateOf(tree.treeName) }
    var description by remember(tree.id) { mutableStateOf(tree.description) }
    var category by remember(tree.id) { mutableStateOf(tree.branchCategory.ifBlank { "CUSTOM" }) }
    var referencePersonId by remember(tree.id) { mutableStateOf(tree.referencePersonId) }
    var parentTreeId by remember(tree.id) { mutableStateOf(tree.parentTreeId) }
    var anchorPersonId by remember(tree.id) { mutableStateOf(tree.anchorPersonId) }
    var approvalRequired by remember(tree.id) { mutableStateOf(tree.approvalRequired) }
    var expRef by remember { mutableStateOf(false) }
    var expParentTree by remember { mutableStateOf(false) }
    var expAnchorPerson by remember { mutableStateOf(false) }
    val selectedIds = remember(tree.id) {
        mutableStateListOf<String>().apply { addAll(tree.personIds.distinct()) }
    }
    val parentTreeOptions = remember(tree.id, allTrees) {
        com.example.domain.engine.TreeConnectivityHelper.validParentTreeOptions(
            targetTreeId = tree.id,
            allTrees = allTrees,
            includeArchived = true
        )
    }
    val selectedParentTree = remember(parentTreeId, parentTreeOptions) {
        parentTreeOptions.firstOrNull { it.id == parentTreeId }
    }
    val anchorCandidates = remember(selectedParentTree, persons) {
        com.example.domain.engine.TreeConnectivityHelper.membersOfTree(selectedParentTree, persons)
    }
    LaunchedEffect(selectedParentTree?.id, anchorCandidates) {
        val parent = selectedParentTree
        if (parent != null && (anchorPersonId.isBlank() || anchorCandidates.none { it.id == anchorPersonId })) {
            val nextAnchor = com.example.domain.engine.TreeConnectivityHelper.defaultAnchorPersonForParentTree(
                parentTree = parent,
                allPersons = persons
            )
            anchorPersonId = nextAnchor
            if (nextAnchor.isNotBlank() && nextAnchor !in selectedIds) {
                selectedIds.add(0, nextAnchor)
            }
        }
    }

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Edit Family Tree Details") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = adaptiveMetrics.dialogMaxBodyHeight),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Family Tree Name *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth().testTag("edit_tree_name_input")
                    )
                }
                item {
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(500) },
                        label = { Text("Family Tree Description & History") },
                        placeholder = { Text("Add ancestral roots, hometown, lineage story, or notes...") },
                        minLines = 3,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth().testTag("edit_tree_description_input")
                    )
                }
                if (parentTreeOptions.isNotEmpty()) {
                    item {
                        ExposedDropdownMenuBox(expanded = expParentTree, onExpandedChange = { expParentTree = it }) {
                            OutlinedTextField(
                                value = selectedParentTree?.treeName ?: "Main Tree (Standalone)",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Sub-Tree Of (Parent Tree)") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expParentTree) },
                                modifier = Modifier.menuAnchor().fillMaxWidth().testTag("edit_tree_parent_dropdown")
                            )
                            ExposedDropdownMenu(expanded = expParentTree, onDismissRequest = { expParentTree = false }) {
                                DropdownMenuItem(
                                    text = { Text("Main Tree (Standalone)") },
                                    onClick = {
                                        parentTreeId = ""
                                        anchorPersonId = ""
                                        expParentTree = false
                                    }
                                )
                                parentTreeOptions.forEach { pt ->
                                    val memberCount = com.example.domain.engine.TreeConnectivityHelper.membersOfTree(pt, persons).size
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (pt.parentTreeId.isNotBlank()) "${pt.treeName} (Sub-Tree • $memberCount)"
                                                else "${pt.treeName} ($memberCount)"
                                            )
                                        },
                                        onClick = {
                                            parentTreeId = pt.id
                                            val nextAnchor = com.example.domain.engine.TreeConnectivityHelper.defaultAnchorPersonForParentTree(
                                                parentTree = pt,
                                                allPersons = persons,
                                                currentAnchorPersonId = anchorPersonId
                                            )
                                            anchorPersonId = nextAnchor
                                            if (nextAnchor.isNotBlank() && nextAnchor !in selectedIds) {
                                                selectedIds.add(0, nextAnchor)
                                            }
                                            expParentTree = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                if (selectedParentTree != null) {
                    item {
                        ExposedDropdownMenuBox(
                            expanded = expAnchorPerson && anchorCandidates.isNotEmpty(),
                            onExpandedChange = { if (anchorCandidates.isNotEmpty()) expAnchorPerson = it }
                        ) {
                            val currentAnchor = anchorCandidates.firstOrNull { it.id == anchorPersonId }
                            OutlinedTextField(
                                value = currentAnchor?.let { PersonNameDisambiguator.displayName(it, displayNameByPersonId) }
                                    ?: if (anchorCandidates.isEmpty()) "No members in ${selectedParentTree.treeName}" else "Select Anchor Person",
                                onValueChange = {},
                                readOnly = true,
                                enabled = anchorCandidates.isNotEmpty(),
                                label = { Text("Sub-Tree Anchor Person") },
                                supportingText = {
                                    Text(
                                        if (anchorCandidates.isEmpty()) {
                                            "No members found in \"${selectedParentTree.treeName}\""
                                        } else {
                                            "Showing ${anchorCandidates.size} member(s) from \"${selectedParentTree.treeName}\""
                                        }
                                    )
                                },
                                trailingIcon = {
                                    if (anchorCandidates.isNotEmpty()) {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expAnchorPerson)
                                    }
                                },
                                modifier = Modifier.menuAnchor().fillMaxWidth().testTag("edit_tree_anchor_dropdown")
                            )
                            ExposedDropdownMenu(expanded = expAnchorPerson, onDismissRequest = { expAnchorPerson = false }) {
                                anchorCandidates.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text(PersonNameDisambiguator.displayName(p, displayNameByPersonId)) },
                                        onClick = {
                                            anchorPersonId = p.id
                                            if (p.id !in selectedIds) selectedIds.add(p.id)
                                            expAnchorPerson = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Text("Branch Category:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("PATERNAL", "MATERNAL", "IN_LAWS", "GRANDPARENTS", "CUSTOM").forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                        }
                    }
                }
                if (persons.isNotEmpty()) {
                    item {
                        ExposedDropdownMenuBox(expanded = expRef, onExpandedChange = { expRef = it }) {
                            val currentRef = persons.firstOrNull { it.id == referencePersonId }
                            OutlinedTextField(
                                value = currentRef?.let { PersonNameDisambiguator.displayName(it, displayNameByPersonId) } ?: "Select Focus Member",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Center / Focus Member") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expRef) },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = expRef, onDismissRequest = { expRef = false }) {
                                persons.forEach { p ->
                                    DropdownMenuItem(
                                        text = { Text(PersonNameDisambiguator.displayName(p, displayNameByPersonId)) },
                                        onClick = {
                                            referencePersonId = p.id
                                            if (p.id !in selectedIds) selectedIds.add(p.id)
                                            expRef = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Require edit approval", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = approvalRequired, onCheckedChange = { approvalRequired = it })
                    }
                }
                item {
                    Text("Members in This Family Tree:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                items(persons.size) { idx ->
                    val p = persons[idx]
                    val checked = p.id in selectedIds
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (checked) selectedIds.remove(p.id) else selectedIds.add(p.id) }
                    ) {
                        Checkbox(checked = checked, onCheckedChange = { if (it) selectedIds.add(p.id) else selectedIds.remove(p.id) })
                        Text(PersonNameDisambiguator.displayName(p, displayNameByPersonId))
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val updatedPersonIds = selectedIds.distinct()
                    val effectiveRef = referencePersonId.takeIf { it.isNotBlank() } ?: updatedPersonIds.firstOrNull().orEmpty()
                    val effectiveAnchor = if (selectedParentTree != null) {
                        anchorCandidates.firstOrNull { it.id == anchorPersonId }?.id
                            ?: com.example.domain.engine.TreeConnectivityHelper.defaultAnchorPersonForParentTree(
                                parentTree = selectedParentTree,
                                allPersons = persons
                            )
                    } else {
                        ""
                    }
                    onSave(
                        tree.copy(
                            treeName = name.trim(),
                            description = description.trim(),
                            branchCategory = category,
                            referencePersonId = effectiveRef,
                            parentTreeId = selectedParentTree?.id.orEmpty(),
                            anchorPersonId = effectiveAnchor,
                            personIds = updatedPersonIds,
                            approvalRequired = approvalRequired
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_edit_tree_button")
            ) { Text("Save Tree") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddOrEditPersonDialog(
    data: WorkspaceData,
    editingPerson: Person?,
    initialConnectToPersonId: String? = null,
    initialConnectRole: String = "CHILD_OF",
    onDismiss: () -> Unit,
    onSave: (
        person: Person,
        treeIdToAttach: String?,
        privateContact: PersonPrivateContact?,
        connectToPersonId: String?,
        connectAsType: RelationshipType?,
        connectAsAIsParentOrSource: Boolean,
        bioStatus: BiologicalStatus,
        relPartnershipStatus: PartnershipStatus,
        relStartDate: String,
        relEndDate: String,
        relNotes: String,
        alsoLinkCoParentId: String?,
        customForwardLabel: String,
        customInverseLabel: String,
        customSymmetric: Boolean,
        customCategory: String,
        parentAnniversaryDate: String,
        linkExistingParentAsSpouseId: String?,
        spouseRelationshipToUpdate: Relationship?,
        updatedSpouseAnniversaryDate: String?,
    ) -> Unit,
) {
    val context = LocalContext.current
    val dateFormat = LocalAppDateFormat.current
    val existingContact = editingPerson?.let { ep -> data.privateContacts.firstOrNull { it.personId == ep.id } }

    val existingSpouseRel = remember(editingPerson?.id, data.relationships) {
        val ep = editingPerson ?: return@remember null
        data.relationships
            .filter {
                it.typeEnum == RelationshipType.PARTNERSHIP &&
                    (it.personAId == ep.id || it.personBId == ep.id)
            }
            .sortedWith(
                compareByDescending<Relationship> { it.partnershipEnum == PartnershipStatus.MARRIED }
                    .thenByDescending { it.startDate.isNotBlank() }
                    .thenByDescending { it.partnershipEnum != PartnershipStatus.NONE }
            )
            .firstOrNull()
    }
    val spousePartnerPerson = remember(existingSpouseRel, editingPerson?.id, data.persons) {
        val rel = existingSpouseRel ?: return@remember null
        val ep = editingPerson ?: return@remember null
        val partnerId = if (rel.personAId == ep.id) rel.personBId else rel.personAId
        data.persons.firstOrNull { it.id == partnerId }
    }

    var fullName by remember { mutableStateOf(editingPerson?.fullName.orEmpty()) }
    var nickname by remember { mutableStateOf(editingPerson?.nickname.orEmpty()) }
    var gender by remember { mutableStateOf(editingPerson?.genderEnum ?: Gender.UNKNOWN) }
    var birthDate by remember(editingPerson?.id, dateFormat) {
        mutableStateOf(DateFormatHelper.formatDate(editingPerson?.birthDate.orEmpty(), dateFormat))
    }
    var birthOrder by remember { mutableStateOf(editingPerson?.birthOrderEnum ?: BirthOrder.UNKNOWN) }
    var birthOrderRank by remember(editingPerson?.id) { mutableLongStateOf(editingPerson?.birthOrderRank ?: 0L) }
    var userEditedRank by remember(editingPerson?.id) { mutableStateOf(editingPerson != null) }
    var living by remember { mutableStateOf(editingPerson?.living ?: true) }
    var deathDate by remember(editingPerson?.id, dateFormat) {
        mutableStateOf(DateFormatHelper.formatDate(editingPerson?.deathDate.orEmpty(), dateFormat))
    }
    val initialAutoAge = remember(editingPerson?.id, dateFormat) {
        com.example.domain.engine.AgeCalculationHelper.calculateAccurateAge(
            birthDate = editingPerson?.birthDate.orEmpty(),
            deathDate = editingPerson?.deathDate.orEmpty(),
            living = editingPerson?.living ?: true,
            inputFormatHint = dateFormat
        )
    }
    var ageInput by remember(editingPerson?.id) {
        mutableStateOf(
            initialAutoAge?.toString()
                ?: editingPerson?.age?.takeIf { it.isNotBlank() }.orEmpty()
        )
    }
    var ageFromBirthDate by remember(editingPerson?.id) { mutableStateOf(initialAutoAge != null) }
    var photoUri by remember { mutableStateOf(editingPerson?.photoUri.orEmpty()) }
    var place by remember { mutableStateOf(editingPerson?.place.orEmpty()) }
    var city by remember { mutableStateOf(editingPerson?.city.orEmpty()) }
    var district by remember { mutableStateOf(editingPerson?.district.orEmpty()) }
    var state by remember { mutableStateOf(editingPerson?.state.orEmpty()) }
    var country by remember { mutableStateOf(editingPerson?.country.orEmpty()) }
    var countryAutoFilled by remember(editingPerson?.id) { mutableStateOf(false) }
    var userEditedCountry by remember(editingPerson?.id) {
        mutableStateOf(editingPerson?.country?.isNotBlank() == true)
    }
    var anniversaryDate by remember(editingPerson?.id, existingSpouseRel?.id, dateFormat) {
        mutableStateOf(DateFormatHelper.formatDate(existingSpouseRel?.startDate.orEmpty(), dateFormat))
    }
    var occupation by remember { mutableStateOf(editingPerson?.occupation.orEmpty()) }
    var notes by remember { mutableStateOf(editingPerson?.notes.orEmpty()) }
    var hiddenFromGuests by remember { mutableStateOf(editingPerson?.hiddenFromGuests ?: false) }

    val computedBirthDateAge = remember(birthDate, deathDate, living, dateFormat) {
        com.example.domain.engine.AgeCalculationHelper.calculateAccurateAge(
            birthDate = birthDate,
            deathDate = deathDate,
            living = living,
            inputFormatHint = dateFormat
        )
    }
    LaunchedEffect(computedBirthDateAge) {
        if (computedBirthDateAge != null) {
            ageInput = computedBirthDateAge.toString()
            ageFromBirthDate = true
        } else if (ageFromBirthDate) {
            ageInput = ""
            ageFromBirthDate = false
        }
    }

    var phone by remember { mutableStateOf(existingContact?.phone.orEmpty()) }
    var email by remember { mutableStateOf(existingContact?.email.orEmpty()) }
    var privateNotes by remember { mutableStateOf(existingContact?.privateNotes.orEmpty()) }

    val presetCustomRole = remember(initialConnectRole) {
        when (initialConnectRole) {
            "CUSTOM_FRIEND" -> Triple("Friend", true, "Friends")
            "CUSTOM_BEST_FRIEND" -> Triple("Best Friend", true, "Friends")
            "CUSTOM_KNOWN_PERSON" -> Triple("Known Person", true, "Known")
            "CUSTOM_KNOWN_RELATIVE" -> Triple("Known Relative", true, "Distant Kin")
            else -> null
        }
    }

    // Initial connection when adding new person
    var linkMode by remember(editingPerson?.id, data.persons.isNotEmpty(), data.isAlternateSpace, initialConnectToPersonId, initialConnectRole) {
        mutableStateOf(
            when {
                editingPerson != null || data.persons.isEmpty() -> InitialPersonLinkMode.NO_CONNECTION
                presetCustomRole != null -> InitialPersonLinkMode.CUSTOM_LINK
                initialConnectToPersonId != null -> InitialPersonLinkMode.FAMILY_LINK
                data.isAlternateSpace -> InitialPersonLinkMode.NO_CONNECTION
                else -> InitialPersonLinkMode.FAMILY_LINK
            }
        )
    }
    var connectPersonId by remember(initialConnectToPersonId, data.referencePerson?.id) {
        mutableStateOf(initialConnectToPersonId ?: data.referencePerson?.id ?: data.persons.firstOrNull()?.id.orEmpty())
    }
    var connectRole by remember(initialConnectRole) {
        mutableStateOf(if (initialConnectRole.startsWith("CUSTOM_")) "CHILD_OF" else initialConnectRole)
    } // PARENT_OF, CHILD_OF, SPOUSE_OF, SIBLING_OF
    var customForwardLabel by remember(editingPerson?.id, initialConnectRole, initialConnectToPersonId) {
        mutableStateOf(presetCustomRole?.first.orEmpty())
    }
    var customInverseLabel by remember(editingPerson?.id, initialConnectRole, initialConnectToPersonId) {
        mutableStateOf(presetCustomRole?.first.orEmpty())
    }
    var customSymmetric by remember(editingPerson?.id, initialConnectRole, initialConnectToPersonId) {
        mutableStateOf(presetCustomRole?.second ?: true)
    }
    var customCategory by remember(editingPerson?.id, initialConnectRole, initialConnectToPersonId, data.isAlternateSpace) {
        mutableStateOf(presetCustomRole?.third ?: if (data.isAlternateSpace) "Friends & Custom" else "Custom")
    }
    var bioStatus by remember { mutableStateOf(BiologicalStatus.BIOLOGICAL) }
    var relPartnershipStatus by remember { mutableStateOf(PartnershipStatus.MARRIED) }
    var relStartDate by remember { mutableStateOf("") }
    var relEndDate by remember { mutableStateOf("") }
    var relNotes by remember { mutableStateOf("") }
    var expConnect by remember { mutableStateOf(false) }

    val activeSpouseOfAnchor = remember(connectPersonId, data.persons, data.relationships) {
        val spouseRel = data.relationships.firstOrNull { rel ->
            CoupleGroupingHelper.isActiveMarriage(rel) &&
                (rel.personAId == connectPersonId || rel.personBId == connectPersonId)
        }
        val spouseId = spouseRel?.let { if (it.personAId == connectPersonId) it.personBId else it.personAId }
        spouseId?.let { id -> data.persons.firstOrNull { it.id == id } }
    }
    var linkSpouseAsCoParent by remember(connectPersonId) { mutableStateOf(true) }

    val existingParentOfTarget = remember(connectPersonId, data.persons, data.relationships) {
        val parentIds = data.relationships
            .filter { it.typeEnum == RelationshipType.PARENT_CHILD && it.personBId == connectPersonId }
            .map { it.personAId }
            .toSet()
        data.persons.firstOrNull { it.id in parentIds }
    }
    var linkNewParentWithExistingParent by remember(connectPersonId) { mutableStateOf(true) }

    val showAnniversaryBelowCityCountry = (editingPerson != null && existingSpouseRel != null) ||
        (editingPerson == null &&
            data.persons.isNotEmpty() &&
            linkMode == InitialPersonLinkMode.FAMILY_LINK &&
            (connectRole == "SPOUSE_OF" || connectRole == "PARENT_OF"))

    LaunchedEffect(editingPerson?.id, linkMode, connectPersonId, connectRole) {
        if (editingPerson == null && !userEditedRank) {
            birthOrderRank = if (linkMode == InitialPersonLinkMode.FAMILY_LINK &&
                (connectRole == "CHILD_OF" || connectRole == "SIBLING_OF")
            ) {
                CoupleGroupingHelper.nextSuggestedChildOrder(
                    anchorPersonId = connectPersonId,
                    roleCode = connectRole,
                    persons = data.persons,
                    relationships = data.relationships
                )
            } else {
                0L
            }
        }
    }

    val duplicates = remember(fullName, birthDate, data.persons, editingPerson) {
        if (editingPerson != null || fullName.isBlank()) emptyList()
        else RelationshipGraphEngine.findPotentialDuplicates(data.persons, fullName, birthDate)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) { }
            photoUri = uri.toString()
        }
    }

    val anchorTargetPerson = remember(initialConnectToPersonId, data.persons) {
        initialConnectToPersonId?.let { id -> data.persons.firstOrNull { it.id == id } }
    }
    var showRemovePhotoConfirm by remember { mutableStateOf(false) }

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = {
            Text(
                when {
                    editingPerson != null -> "Edit ${PersonNameDisambiguator.displayName(editingPerson, data.displayNameByPersonId)}"
                    anchorTargetPerson != null -> "Add Relative for ${PersonNameDisambiguator.displayName(anchorTargetPerson, data.displayNameByPersonId)}"
                    data.isAlternateSpace -> "Add Person / Block"
                    else -> "Add Relative"
                }
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = adaptiveMetrics.dialogMaxBodyHeight),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Full Name *") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth().testTag("person_full_name_input")
                    )
                }
                if (duplicates.isNotEmpty()) {
                    item {
                        Surface(color = MaterialTheme.colorScheme.tertiaryContainer, shape = RoundedCornerShape(10.dp)) {
                            Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Filled.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                Text(
                                    text = "Possible duplicate match: ${duplicates.joinToString { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) }}. Consider linking the existing profile instead.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = nickname,
                        onValueChange = { nickname = it },
                        label = { Text("Nickname / Pet Name") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Gender.entries.forEach { g ->
                            FilterChip(selected = gender == g, onClick = { gender = g }, label = { Text(g.displayLabel) })
                        }
                    }
                }
                item {
                    OutlinedTextField(
                        value = birthDate,
                        onValueChange = { birthDate = it },
                        label = {
                            Text(
                                text = "Birth Date (optional, ${dateFormat.patternLabel})",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        placeholder = { Text("e.g. ${dateFormat.example}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("person_birth_date_input")
                    )
                }
                item {
                    Text("Birth Order (for Elder/Younger terms):", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BirthOrder.entries.forEach { bo ->
                            FilterChip(selected = birthOrder == bo, onClick = { birthOrder = bo }, label = { Text(bo.displayLabel) })
                        }
                    }
                }
                item {
                    Text(
                        text = "Child Birth Order Number (#1 = 1st born, #2 = 2nd born...):",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = birthOrderRank == 0L,
                            onClick = {
                                userEditedRank = true
                                birthOrderRank = 0L
                            },
                            label = { Text("None") },
                            modifier = Modifier.testTag("dialog_child_order_none")
                        )
                        (1L..6L).forEach { rank ->
                            FilterChip(
                                selected = birthOrderRank == rank,
                                onClick = {
                                    userEditedRank = true
                                    birthOrderRank = rank
                                },
                                label = { Text("#$rank") },
                                modifier = Modifier.testTag("dialog_child_order_$rank")
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            enabled = birthOrderRank > 0L,
                            onClick = {
                                userEditedRank = true
                                birthOrderRank = (birthOrderRank - 1L).coerceAtLeast(0L)
                            },
                            modifier = Modifier.testTag("dialog_child_order_dec")
                        ) { Text("-") }
                        Text(
                            text = if (birthOrderRank > 0L) {
                                "#$birthOrderRank (${CoupleGroupingHelper.formatOrdinalChildOrder(birthOrderRank)})"
                            } else {
                                "Order not set"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            enabled = birthOrderRank < 99L,
                            onClick = {
                                userEditedRank = true
                                birthOrderRank = (birthOrderRank + 1L).coerceAtMost(99L)
                            },
                            modifier = Modifier.testTag("dialog_child_order_inc")
                        ) { Text("+") }
                    }
                }
                item {
                    if (photoUri.isBlank()) {
                        OutlinedButton(
                            onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.fillMaxWidth().testTag("person_add_photo_button")
                        ) {
                            Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Add Profile Photo")
                        }
                    } else {
                        val safePhotoPreview = remember(photoUri) { SecuritySanitizer.sanitizeMediaUri(photoUri) }
                        val photoRequest = remember(safePhotoPreview, context) {
                            coil.request.ImageRequest.Builder(context)
                                .data(safePhotoPreview.ifBlank { null })
                                .crossfade(true)
                                .size(192)
                                .build()
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth().testTag("person_photo_preview_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AsyncImage(
                                    model = photoRequest,
                                    contentDescription = "Selected profile photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(CircleShape)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Profile Photo",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Attached",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                OutlinedButton(
                                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    modifier = Modifier.testTag("person_change_photo_button")
                                ) {
                                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Change")
                                }
                                TextButton(
                                    onClick = { showRemovePhotoConfirm = true },
                                    modifier = Modifier.testTag("person_remove_photo_button")
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove profile photo",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text("Remove", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        val manualAgeRangePreview = if (computedBirthDateAge == null) {
                            com.example.domain.engine.AgeCalculationHelper.formatManualAgeRange(ageInput)
                        } else {
                            ""
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = ageInput,
                                onValueChange = { raw ->
                                    val filtered = raw.filter { it.isDigit() || it == '-' }.take(7)
                                    ageInput = filtered
                                    ageFromBirthDate = false
                                },
                                label = { Text("Age") },
                                placeholder = { Text("e.g. 53") },
                                supportingText = when {
                                    computedBirthDateAge != null -> {
                                        { Text("Auto from DOB ($computedBirthDateAge yrs)") }
                                    }
                                    manualAgeRangePreview.isNotBlank() -> {
                                        { Text("Displays as $manualAgeRangePreview") }
                                    }
                                    else -> null
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f).testTag("person_age_input")
                            )
                            OutlinedTextField(
                                value = place,
                                onValueChange = { place = it },
                                label = { Text("Place") },
                                placeholder = { Text("Area / Village") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier.weight(1f).testTag("person_place_input")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = city,
                                onValueChange = { city = it },
                                label = { Text("City") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier.weight(1f).testTag("person_city_input")
                            )
                            OutlinedTextField(
                                value = district,
                                onValueChange = { district = it },
                                label = { Text("District") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier.weight(1f).testTag("person_district_input")
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = state,
                                onValueChange = { newState ->
                                    state = newState
                                    val matchedCountry = LocationAutoFillHelper.resolveCountryForState(newState)
                                    if (matchedCountry != null && (country.isBlank() || countryAutoFilled || !userEditedCountry)) {
                                        country = matchedCountry
                                        countryAutoFilled = true
                                    } else if (matchedCountry == null && countryAutoFilled && !userEditedCountry) {
                                        country = ""
                                        countryAutoFilled = false
                                    }
                                },
                                label = { Text("State") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier.weight(1f).testTag("person_state_input")
                            )
                            OutlinedTextField(
                                value = country,
                                onValueChange = { newCountry ->
                                    country = newCountry
                                    countryAutoFilled = false
                                    userEditedCountry = newCountry.isNotBlank()
                                },
                                label = { Text("Country") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier.weight(1f).testTag("person_country_input")
                            )
                        }
                    }
                }
                if (showAnniversaryBelowCityCountry) {
                    item {
                        val annivExample = DateFormatHelper.formatDate("2015-05-20", dateFormat)
                        val spouseName = spousePartnerPerson?.let {
                            PersonNameDisambiguator.displayName(it, data.displayNameByPersonId)
                        }
                        val otherParentName = existingParentOfTarget?.let {
                            PersonNameDisambiguator.displayName(it, data.displayNameByPersonId)
                        }
                        val annivSupportText: String? = when {
                            spouseName != null -> "Spouse: $spouseName"
                            editingPerson == null && connectRole == "PARENT_OF" && otherParentName != null ->
                                "Optional wedding anniversary (with $otherParentName)"
                            editingPerson == null && connectRole == "PARENT_OF" ->
                                "Optional wedding anniversary for this parent"
                            else -> null
                        }
                        OutlinedTextField(
                            value = anniversaryDate,
                            onValueChange = { anniversaryDate = it },
                            label = {
                                Text(
                                    text = "Anniversary (opt., ${dateFormat.patternLabel})",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            placeholder = { Text("e.g. $annivExample") },
                            supportingText = annivSupportText?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("person_anniversary_date_input")
                        )
                    }
                }
                item {
                    OutlinedTextField(
                        value = occupation,
                        onValueChange = { occupation = it },
                        label = { Text("Occupation / Role") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Shared Family Bio / Notes") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Living Relative")
                        Switch(
                            checked = living,
                            onCheckedChange = { living = it },
                            modifier = Modifier.testTag("person_living_switch")
                        )
                    }
                    if (!living) {
                        Spacer(Modifier.height(6.dp))
                        val deathExample = DateFormatHelper.formatDate("2021-08-14", dateFormat)
                        OutlinedTextField(
                            value = deathDate,
                            onValueChange = { deathDate = it },
                            label = { Text("Death Date (optional, ${dateFormat.patternLabel})") },
                            placeholder = { Text("e.g. $deathExample") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("person_death_date_input")
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Hide from Guests / Viewers")
                        Switch(checked = hiddenFromGuests, onCheckedChange = { hiddenFromGuests = it })
                    }
                }

                // Private contact
                item {
                    Text("Private Contact (Owner-Only):", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone (private)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Email (private)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, capitalization = KeyboardCapitalization.None),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Quick initial connection for new person
                if (editingPerson == null && data.persons.isNotEmpty()) {
                    item {
                        Text("Connection Option:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = linkMode == InitialPersonLinkMode.NO_CONNECTION,
                                onClick = { linkMode = InitialPersonLinkMode.NO_CONNECTION },
                                label = { Text("No Direct Connection") },
                                modifier = Modifier.testTag("add_person_link_mode_no_connection")
                            )
                            FilterChip(
                                selected = linkMode == InitialPersonLinkMode.CUSTOM_LINK,
                                onClick = { linkMode = InitialPersonLinkMode.CUSTOM_LINK },
                                label = { Text("Friend / Custom") },
                                modifier = Modifier.testTag("add_person_link_mode_custom")
                            )
                            FilterChip(
                                selected = linkMode == InitialPersonLinkMode.FAMILY_LINK,
                                onClick = { linkMode = InitialPersonLinkMode.FAMILY_LINK },
                                label = { Text("Family Link") },
                                modifier = Modifier.testTag("add_person_link_mode_family")
                            )
                        }
                    }
                    if (linkMode == InitialPersonLinkMode.NO_CONNECTION) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("add_person_no_direct_connection_notice")
                            ) {
                                Text(
                                    text = "No Direct Connection — saved as an independent block with no link lines. You can connect them anytime later.",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    } else {
                        item {
                            ExposedDropdownMenuBox(expanded = expConnect, onExpandedChange = { expConnect = it }) {
                                val selectedAnchor = data.persons.firstOrNull { it.id == connectPersonId }
                                OutlinedTextField(
                                    value = selectedAnchor?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) } ?: "Select",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Connected To") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expConnect) },
                                    modifier = Modifier.menuAnchor().fillMaxWidth()
                                )
                                ExposedDropdownMenu(expanded = expConnect, onDismissRequest = { expConnect = false }) {
                                    data.persons.forEach { p ->
                                        DropdownMenuItem(
                                            text = { Text(PersonNameDisambiguator.displayName(p, data.displayNameByPersonId)) },
                                            onClick = { connectPersonId = p.id; expConnect = false }
                                        )
                                    }
                                }
                            }
                        }
                        if (linkMode == InitialPersonLinkMode.CUSTOM_LINK) {
                            item {
                                Text("Quick Presets:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(4.dp))
                                val customPresets = listOf(
                                    listOf("Friend", "Friend", "true", "Friends"),
                                    listOf("Best Friend", "Best Friend", "true", "Friends"),
                                    listOf("Known Person", "Known Person", "true", "Known"),
                                    listOf("Known Relative", "Known Relative", "true", "Distant Kin"),
                                    listOf("Distant Relative", "Distant Relative", "true", "Distant Kin"),
                                    listOf("Classmate", "Classmate", "true", "Friends"),
                                    listOf("Colleague", "Colleague", "true", "Work"),
                                    listOf("Mentor", "Mentee", "false", "Chosen")
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    customPresets.forEach { (fwd, inv, symStr, cat) ->
                                        FilterChip(
                                            selected = customForwardLabel.equals(fwd, ignoreCase = true),
                                            onClick = {
                                                customForwardLabel = fwd
                                                customInverseLabel = inv
                                                customSymmetric = symStr == "true"
                                                customCategory = cat
                                            },
                                            label = { Text(fwd) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(
                                    value = customForwardLabel,
                                    onValueChange = { customForwardLabel = it },
                                    label = { Text("Custom Relation Name (e.g. Friend, Distant Cousin) *") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("add_person_custom_forward_input")
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Same label both ways", style = MaterialTheme.typography.bodySmall)
                                    Switch(checked = customSymmetric, onCheckedChange = { customSymmetric = it })
                                }
                                if (!customSymmetric) {
                                    OutlinedTextField(
                                        value = customInverseLabel,
                                        onValueChange = { customInverseLabel = it },
                                        label = { Text("Reverse Label (e.g. Mentee)") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        } else {
                            item {
                                val selectedAnchor = data.persons.firstOrNull { it.id == connectPersonId }
                                val targetFirstName = selectedAnchor?.fullName?.substringBefore(" ") ?: "selected"
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        "CHILD_OF" to "Child of $targetFirstName",
                                        "PARENT_OF" to "Parent of $targetFirstName",
                                        "SPOUSE_OF" to "Spouse of $targetFirstName",
                                        "SIBLING_OF" to "Sibling of $targetFirstName"
                                    ).forEach { (code, label) ->
                                        FilterChip(selected = connectRole == code, onClick = { connectRole = code }, label = { Text(label) })
                                    }
                                }
                            }
                            item {
                                Text("Bond / Biological Status:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf(
                                        BiologicalStatus.BIOLOGICAL,
                                        BiologicalStatus.ADOPTIVE,
                                        BiologicalStatus.STEP,
                                        BiologicalStatus.FOSTER,
                                        BiologicalStatus.LEGAL,
                                        BiologicalStatus.SOCIAL
                                    ).forEach { b ->
                                        FilterChip(selected = bioStatus == b, onClick = { bioStatus = b }, label = { Text(b.displayLabel) })
                                    }
                                }
                            }
                            if (connectRole == "SPOUSE_OF") {
                                item {
                                    Text("Relation / Marriage Status:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        PartnershipStatus.entries.filter { it != PartnershipStatus.NONE }.forEach { ps ->
                                            FilterChip(
                                                selected = relPartnershipStatus == ps,
                                                onClick = { relPartnershipStatus = ps },
                                                label = { Text(ps.displayLabel) },
                                                modifier = Modifier.testTag("add_person_partnership_status_${ps.name}")
                                            )
                                        }
                                    }
                                }
                            }
                            item {
                                if (connectRole != "SPOUSE_OF" && connectRole != "PARENT_OF") {
                                    val startExample = DateFormatHelper.formatDate("2015-05-20", dateFormat)
                                    OutlinedTextField(
                                        value = relStartDate,
                                        onValueChange = { relStartDate = it },
                                        label = { Text("Relation Start Date (optional, ${dateFormat.patternLabel})") },
                                        placeholder = { Text("e.g. $startExample") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("add_person_relation_start_date_input")
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                                if (connectRole == "SPOUSE_OF" && relPartnershipStatus != PartnershipStatus.MARRIED) {
                                    OutlinedTextField(
                                        value = relEndDate,
                                        onValueChange = { relEndDate = it },
                                        label = { Text("End Date (optional, ${dateFormat.patternLabel})") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Spacer(Modifier.height(6.dp))
                                }
                                OutlinedTextField(
                                    value = relNotes,
                                    onValueChange = { relNotes = it },
                                    label = { Text("Relation Details / Notes (optional)") },
                                    minLines = 2,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    modifier = Modifier.fillMaxWidth().testTag("add_person_relation_notes_input")
                                )
                            }
                            if (connectRole == "PARENT_OF" && existingParentOfTarget != null) {
                                item {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { linkNewParentWithExistingParent = !linkNewParentWithExistingParent }
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Checkbox(
                                                checked = linkNewParentWithExistingParent,
                                                onCheckedChange = { linkNewParentWithExistingParent = it },
                                                modifier = Modifier.testTag("add_person_link_existing_parent_checkbox")
                                            )
                                            Text(
                                                text = "Also link as married spouse of ${PersonNameDisambiguator.displayName(existingParentOfTarget, data.displayNameByPersonId)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                            if (connectRole == "CHILD_OF" && bioStatus != BiologicalStatus.STEP && activeSpouseOfAnchor != null) {
                                item {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { linkSpouseAsCoParent = !linkSpouseAsCoParent }
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            Checkbox(
                                                checked = linkSpouseAsCoParent,
                                                onCheckedChange = { linkSpouseAsCoParent = it },
                                                modifier = Modifier.testTag("add_person_link_coparent_checkbox")
                                            )
                                            Text(
                                                text = "Also link spouse (${PersonNameDisambiguator.displayName(activeSpouseOfAnchor, data.displayNameByPersonId)}) as parent",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                            if (connectRole == "SIBLING_OF") {
                                item {
                                    val parentNames = remember(connectPersonId, data.relationships, data.persons, data.displayNameByPersonId) {
                                        val pIds = data.relationships
                                            .filter { it.typeEnum == RelationshipType.PARENT_CHILD && it.personBId == connectPersonId }
                                            .map { it.personAId }
                                            .toSet()
                                        data.persons.filter { it.id in pIds }.map {
                                            PersonNameDisambiguator.displayName(it, data.displayNameByPersonId)
                                        }
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (parentNames.isNotEmpty() && bioStatus != BiologicalStatus.STEP) {
                                                "Auto-link: Will automatically link as child of ${parentNames.joinToString(" & ")} and connect to all siblings, grandparents, aunts/uncles, and cousins."
                                            } else {
                                                "Auto-link: Will connect to existing siblings and automatically link to parents when they are added."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val isLinking = editingPerson == null && data.persons.isNotEmpty() && linkMode != InitialPersonLinkMode.NO_CONNECTION
            val isCustomValid = linkMode != InitialPersonLinkMode.CUSTOM_LINK || editingPerson != null || data.persons.isEmpty() || customForwardLabel.isNotBlank()
            Button(
                enabled = fullName.isNotBlank() && isCustomValid,
                onClick = {
                    val resolvedBirthOrder = when {
                        birthOrder != BirthOrder.UNKNOWN -> birthOrder
                        birthOrderRank == 1L -> BirthOrder.ELDER
                        birthOrderRank > 1L -> BirthOrder.YOUNGER
                        else -> BirthOrder.UNKNOWN
                    }
                    val normalizedBirthDate = DateFormatHelper.normalizeForStorage(birthDate, dateFormat)
                    val normalizedDeathDate = if (living) "" else DateFormatHelper.normalizeForStorage(deathDate, dateFormat)
                    val normalizedAnnivDate = DateFormatHelper.normalizeForStorage(anniversaryDate, dateFormat)
                    val normalizedRelStart = when {
                        isLinking && linkMode == InitialPersonLinkMode.FAMILY_LINK && connectRole == "SPOUSE_OF" -> normalizedAnnivDate
                        isLinking && linkMode == InitialPersonLinkMode.FAMILY_LINK && connectRole == "PARENT_OF" -> ""
                        isLinking -> DateFormatHelper.normalizeForStorage(relStartDate, dateFormat)
                        else -> ""
                    }
                    val normalizedRelEnd = if (isLinking) DateFormatHelper.normalizeForStorage(relEndDate, dateFormat) else ""

                    val resolvedStoredAge = computedBirthDateAge?.toString()
                        ?: com.example.domain.engine.AgeCalculationHelper.sanitizeStoredAgeInput(ageInput)

                    val personObj = (editingPerson ?: Person()).copy(
                        fullName = fullName.trim(),
                        nickname = nickname.trim(),
                        gender = gender.name,
                        birthDate = normalizedBirthDate,
                        birthOrder = resolvedBirthOrder.name,
                        birthOrderRank = birthOrderRank.coerceIn(0L, 100L),
                        living = living,
                        deathDate = normalizedDeathDate,
                        age = resolvedStoredAge,
                        photoUri = photoUri,
                        place = place.trim(),
                        city = city.trim(),
                        district = district.trim(),
                        state = state.trim(),
                        country = country.trim(),
                        occupation = occupation.trim(),
                        notes = notes.trim(),
                        hiddenFromGuests = hiddenFromGuests
                    )
                    val contact = if (phone.isNotBlank() || email.isNotBlank() || privateNotes.isNotBlank()) {
                        PersonPrivateContact(phone = phone.trim(), email = email.trim(), privateNotes = privateNotes.trim())
                    } else null

                    val (type, aIsExisting) = when {
                        !isLinking -> null to true
                        linkMode == InitialPersonLinkMode.CUSTOM_LINK -> RelationshipType.CUSTOM to true
                        connectRole == "CHILD_OF" -> RelationshipType.PARENT_CHILD to true
                        connectRole == "PARENT_OF" -> RelationshipType.PARENT_CHILD to false
                        connectRole == "SPOUSE_OF" -> RelationshipType.PARTNERSHIP to true
                        else -> RelationshipType.SIBLING_FALLBACK to true
                    }

                    val coParentId = if (
                        isLinking &&
                        linkMode == InitialPersonLinkMode.FAMILY_LINK &&
                        connectRole == "CHILD_OF" &&
                        bioStatus != BiologicalStatus.STEP &&
                        linkSpouseAsCoParent
                    ) {
                        activeSpouseOfAnchor?.id
                    } else null

                    val parentSpouseId = if (
                        isLinking &&
                        linkMode == InitialPersonLinkMode.FAMILY_LINK &&
                        connectRole == "PARENT_OF" &&
                        linkNewParentWithExistingParent
                    ) {
                        existingParentOfTarget?.id
                    } else null

                    onSave(
                        personObj,
                        data.activeTree?.id,
                        contact,
                        if (isLinking) connectPersonId else null,
                        type,
                        aIsExisting,
                        if (linkMode == InitialPersonLinkMode.CUSTOM_LINK) BiologicalStatus.SOCIAL else bioStatus,
                        if (isLinking && linkMode == InitialPersonLinkMode.FAMILY_LINK && connectRole == "SPOUSE_OF") relPartnershipStatus else PartnershipStatus.NONE,
                        normalizedRelStart,
                        normalizedRelEnd,
                        if (isLinking) relNotes else "",
                        coParentId,
                        if (isLinking && linkMode == InitialPersonLinkMode.CUSTOM_LINK) customForwardLabel.trim() else "",
                        if (isLinking && linkMode == InitialPersonLinkMode.CUSTOM_LINK) {
                            if (customSymmetric) customForwardLabel.trim() else customInverseLabel.trim().ifBlank { customForwardLabel.trim() }
                        } else "",
                        isLinking && linkMode == InitialPersonLinkMode.CUSTOM_LINK && customSymmetric,
                        if (isLinking && linkMode == InitialPersonLinkMode.CUSTOM_LINK) customCategory.trim() else "",
                        if (isLinking && linkMode == InitialPersonLinkMode.FAMILY_LINK && connectRole == "PARENT_OF") normalizedAnnivDate else "",
                        parentSpouseId,
                        if (editingPerson != null) existingSpouseRel else null,
                        if (editingPerson != null && existingSpouseRel != null) normalizedAnnivDate else null
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("save_person_confirm_button")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )

    if (showRemovePhotoConfirm) {
        com.example.ui.components.ConfirmDeleteDialog(
            title = "Remove Profile Photo?",
            message = "Remove the attached profile photo from ${fullName.trim().ifBlank { "this profile" }}?",
            confirmLabel = "Remove Photo",
            confirmTestTag = "confirm_dialog_remove_photo_button",
            onConfirm = { photoUri = "" },
            onDismiss = { showRemovePhotoConfirm = false }
        )
    }
}

@Composable
fun DescribeRelativeDialog(
    isLoading: Boolean,
    proposal: ProposedGraphChanges?,
    onDismiss: () -> Unit,
    onParse: (sentence: String, preferAi: Boolean) -> Unit,
    onConfirmCommit: () -> Unit,
    onDiscardProposal: () -> Unit,
) {
    var sentence by remember { mutableStateOf("") }
    var useAi by remember { mutableStateOf(true) }

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Add Relative Using Description") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Describe how someone is related in plain English or Tamil (e.g. \"He is my father's elder brother's son\" or \"My mother's younger sister is Lakshmi\"). Nothing is saved until you confirm.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = sentence,
                    onValueChange = { sentence = it },
                    label = { Text("Describe Relative...") },
                    minLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth().testTag("nl_description_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Use Gemini AI Assistant", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = useAi, onCheckedChange = { useAi = it })
                }

                Button(
                    enabled = sentence.isNotBlank() && !isLoading,
                    onClick = { onParse(sentence, useAi) },
                    modifier = Modifier.fillMaxWidth().testTag("nl_interpret_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Interpreting...")
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Interpret Description")
                    }
                }

                if (proposal != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Preview (${if (proposal.usedAi) "Gemini AI" else "Offline Parser"})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(proposal.summary, style = MaterialTheme.typography.bodySmall)
                            Text("New Profiles: ${proposal.newPersons.joinToString { it.fullName }.ifBlank { "Matched existing profiles" }}", style = MaterialTheme.typography.labelSmall)
                            Text("Proposed Edges: ${proposal.proposedEdges.size}", style = MaterialTheme.typography.labelSmall)
                            proposal.duplicateWarnings.forEach { warn ->
                                Text("⚠ $warn", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                            }
                            proposal.contradictionWarnings.forEach { warn ->
                                Text("⚠ $warn", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (proposal != null) {
                Button(
                    onClick = {
                        onConfirmCommit()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("nl_confirm_commit_button")
                ) { Text("Confirm & Add") }
            }
        },
        dismissButton = {
            TextButton(onClick = {
                onDiscardProposal()
                onDismiss()
            }) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomRelationBuilderDialog(
    data: WorkspaceData,
    initialPersonAId: String?,
    initialPersonBId: String?,
    onDismiss: () -> Unit,
    onCreateRelation: (
        personAId: String,
        personBId: String,
        type: RelationshipType,
        bioStatus: BiologicalStatus,
        partnershipStatus: PartnershipStatus,
        startDate: String,
        endDate: String,
        customForwardLabel: String,
        customInverseLabel: String,
        symmetric: Boolean,
        customCategory: String,
        customColorToken: EdgeColorToken,
        customLineStyle: EdgeLineStyle,
        notes: String,
        saveAsTemplateName: String,
        extraCallingLang: String,
        extraCallingTerm: String,
        extraCallingTranslit: String,
    ) -> Unit,
    onSetNoDirectConnection: (String, String) -> Unit = { _, _ -> },
) {
    var personAId by remember { mutableStateOf(initialPersonAId ?: data.referencePerson?.id ?: data.persons.firstOrNull()?.id.orEmpty()) }
    var personBId by remember { mutableStateOf(initialPersonBId ?: data.persons.firstOrNull { it.id != personAId }?.id.orEmpty()) }
    var expA by remember { mutableStateOf(false) }
    var expB by remember { mutableStateOf(false) }

    var noDirectConnection by remember { mutableStateOf(false) }
    var relType by remember { mutableStateOf(RelationshipType.CUSTOM) }
    var bioStatus by remember { mutableStateOf(BiologicalStatus.SOCIAL) }
    var partnershipStatus by remember { mutableStateOf(PartnershipStatus.MARRIED) }

    var forwardLabel by remember { mutableStateOf("") }
    var inverseLabel by remember { mutableStateOf("") }
    var symmetric by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("Custom") }
    var colorToken by remember { mutableStateOf(EdgeColorToken.PURPLE) }
    var lineStyle by remember { mutableStateOf(EdgeLineStyle.DASHED) }
    val dateFormat = LocalAppDateFormat.current
    var startDate by remember { mutableStateOf("") }
    var endDate by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    var saveTemplate by remember { mutableStateOf(false) }
    var templateName by remember { mutableStateOf("") }

    var callingTerm by remember { mutableStateOf("") }
    var callingLang by remember { mutableStateOf("ta") }
    var callingTranslit by remember { mutableStateOf("") }

    val personMap = remember(data.persons) { data.persons.associateBy { it.id } }

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Custom Relationship Builder") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = adaptiveMetrics.dialogMaxBodyHeight),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Text(
                        text = "Connect any two people with a fully customizable relation (or add a second role to an existing relative).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (data.customTemplates.isNotEmpty()) {
                    item {
                        Text("Quick Templates:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            data.customTemplates.forEach { tpl ->
                                AssistChip(
                                    onClick = {
                                        relType = RelationshipType.CUSTOM
                                        forwardLabel = tpl.forwardLabel
                                        inverseLabel = tpl.inverseLabel
                                        symmetric = tpl.symmetric
                                        category = tpl.categoryTag
                                        colorToken = EdgeColorToken.safeValueOf(tpl.colorToken)
                                        lineStyle = EdgeLineStyle.safeValueOf(tpl.lineStyle)
                                    },
                                    label = { Text(tpl.templateName) }
                                )
                            }
                        }
                    }
                }

                item {
                    ExposedDropdownMenuBox(expanded = expA, onExpandedChange = { expA = it }) {
                        OutlinedTextField(
                            value = personMap[personAId]?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) } ?: "Select Person A",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Person A (Source)") },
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
                }

                item {
                    ExposedDropdownMenuBox(expanded = expB, onExpandedChange = { expB = it }) {
                        OutlinedTextField(
                            value = personMap[personBId]?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) } ?: "Select Person B",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Person B (Target)") },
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

                item {
                    Text("Relationship Type:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = noDirectConnection,
                            onClick = { noDirectConnection = true },
                            label = { Text("No Direct Connection") },
                            modifier = Modifier.testTag("custom_option_no_direct_connection")
                        )
                        RelationshipType.entries.forEach { rt ->
                            FilterChip(
                                selected = !noDirectConnection && relType == rt,
                                onClick = {
                                    noDirectConnection = false
                                    relType = rt
                                },
                                label = { Text(rt.displayLabel) }
                            )
                        }
                    }
                }

                if (noDirectConnection) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_no_direct_connection_notice")
                        ) {
                            Text(
                                text = "No Direct Connection: Both blocks remain completely separate with no link line. Saving removes any direct link between them.",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                } else {
                    if (relType == RelationshipType.CUSTOM) {
                        item {
                            Text("Friend & Custom Presets:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    listOf("Friend", "Friend", "true", "Friends"),
                                    listOf("Best Friend", "Best Friend", "true", "Friends"),
                                    listOf("Known Person", "Known Person", "true", "Known"),
                                    listOf("Known Relative", "Known Relative", "true", "Distant Kin"),
                                    listOf("Distant Relative", "Distant Relative", "true", "Distant Kin"),
                                    listOf("Classmate", "Classmate", "true", "Friends"),
                                    listOf("Colleague", "Colleague", "true", "Work"),
                                    listOf("Godparent", "Godchild", "false", "Ceremonial")
                                ).forEach { (fwd, inv, symStr, cat) ->
                                    AssistChip(
                                        onClick = {
                                            forwardLabel = fwd
                                            inverseLabel = inv
                                            symmetric = symStr == "true"
                                            category = cat
                                        },
                                        label = { Text(fwd) }
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = forwardLabel,
                                onValueChange = { forwardLabel = it },
                                label = { Text("A → B Label (e.g. Friend, Distant Relative, Godfather) *") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier.fillMaxWidth().testTag("custom_forward_label_input")
                            )
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Symmetric (same label both ways)")
                                Switch(checked = symmetric, onCheckedChange = { symmetric = it })
                            }
                        }
                        if (!symmetric) {
                            item {
                                OutlinedTextField(
                                    value = inverseLabel,
                                    onValueChange = { inverseLabel = it },
                                    label = { Text("B → A Inverse Label (e.g. Godchild, Mentee)") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    modifier = Modifier.fillMaxWidth().testTag("custom_inverse_label_input")
                                )
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = category,
                                onValueChange = { category = it },
                                label = { Text("Category (e.g. Friends, Distant Kin, Chosen Family)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        item {
                            Text("Graph Line Color & Style:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                EdgeColorToken.entries.forEach { ct ->
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(Color(ct.hex))
                                            .border(
                                                width = if (colorToken == ct) 3.dp else 1.dp,
                                                color = if (colorToken == ct) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable { colorToken = ct }
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Line Form Preview:", style = MaterialTheme.typography.labelSmall)
                                ConnectionStylePreviewLine(color = Color(colorToken.hex), lineStyle = lineStyle)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                EdgeLineStyle.entries.forEach { ls ->
                                    FilterChip(selected = lineStyle == ls, onClick = { lineStyle = ls }, label = { Text(ls.displayLabel) })
                                }
                            }
                        }
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = saveTemplate, onCheckedChange = { saveTemplate = it })
                                Text("Save as reusable custom template")
                            }
                            if (saveTemplate) {
                                OutlinedTextField(
                                    value = templateName,
                                    onValueChange = { templateName = it },
                                    label = { Text("Template Name") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        item {
                            Text("Biological / Legal Status:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                BiologicalStatus.entries.forEach { b ->
                                    FilterChip(selected = bioStatus == b, onClick = { bioStatus = b }, label = { Text(b.displayLabel) })
                                }
                            }
                        }
                        if (relType == RelationshipType.PARTNERSHIP) {
                            item {
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    PartnershipStatus.entries.filter { it != PartnershipStatus.NONE }.forEach { ps ->
                                        FilterChip(selected = partnershipStatus == ps, onClick = { partnershipStatus = ps }, label = { Text(ps.displayLabel) })
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text("Optional Calling Name for This Relation:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("en", "ta", "hi", "te", "ml", "kn", "ar").forEach { code ->
                                FilterChip(
                                    selected = callingLang == code,
                                    onClick = { callingLang = code },
                                    label = { Text(LanguageRegistry.byCode(code).nativeName) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = callingTerm,
                            onValueChange = { callingTerm = it },
                            label = { Text("Calling Name in ${LanguageRegistry.byCode(callingLang).englishName}") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (callingTerm.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = callingTranslit,
                                onValueChange = { callingTranslit = it },
                                label = { Text("Transliteration (optional)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    item {
                        val dateExample = DateFormatHelper.formatDate("2018-06-12", dateFormat)
                        OutlinedTextField(
                            value = startDate,
                            onValueChange = { startDate = it },
                            label = {
                                Text(
                                    when {
                                        relType == RelationshipType.PARTNERSHIP && partnershipStatus == PartnershipStatus.MARRIED ->
                                            "Anniversary / Married Date (optional, ${dateFormat.patternLabel})"
                                        relType == RelationshipType.PARTNERSHIP ->
                                            "Marriage / Start Date (optional, ${dateFormat.patternLabel})"
                                        else ->
                                            "Relation Start Date (optional, ${dateFormat.patternLabel})"
                                    }
                                )
                            },
                            placeholder = { Text("e.g. $dateExample") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("custom_relation_start_date_input")
                        )
                        if (relType == RelationshipType.PARTNERSHIP && partnershipStatus != PartnershipStatus.MARRIED) {
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(
                                value = endDate,
                                onValueChange = { endDate = it },
                                label = { Text("End Date (optional, ${dateFormat.patternLabel})") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Relationship Details & Notes") },
                            minLines = 2,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            val valid = personAId.isNotBlank() && personBId.isNotBlank() && personAId != personBId &&
                (noDirectConnection || relType != RelationshipType.CUSTOM || forwardLabel.isNotBlank())
            Button(
                enabled = valid,
                onClick = {
                    if (noDirectConnection) {
                        onSetNoDirectConnection(personAId, personBId)
                    } else {
                        onCreateRelation(
                            personAId,
                            personBId,
                            relType,
                            bioStatus,
                            if (relType == RelationshipType.PARTNERSHIP) partnershipStatus else PartnershipStatus.NONE,
                            DateFormatHelper.normalizeForStorage(startDate, dateFormat),
                            DateFormatHelper.normalizeForStorage(endDate, dateFormat),
                            forwardLabel,
                            inverseLabel,
                            symmetric,
                            category,
                            colorToken,
                            lineStyle,
                            notes,
                            if (saveTemplate) templateName.ifBlank { forwardLabel } else "",
                            callingLang,
                            callingTerm,
                            callingTranslit
                        )
                    }
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_custom_relation_button")
            ) { Text(if (noDirectConnection) "Set No Direct Connection" else "Save Link") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun EditRelationshipDialog(
    relationship: Relationship,
    personA: Person?,
    personB: Person?,
    displayNameByPersonId: Map<String, String> = emptyMap(),
    onDismiss: () -> Unit,
    onSave: (Relationship) -> Unit,
) {
    var relType by remember(relationship.id) { mutableStateOf(relationship.typeEnum) }
    var bioStatus by remember(relationship.id) { mutableStateOf(relationship.bioEnum) }
    var partnershipStatus by remember(relationship.id) {
        mutableStateOf(
            if (relationship.partnershipEnum == PartnershipStatus.NONE && relationship.typeEnum == RelationshipType.PARTNERSHIP) {
                PartnershipStatus.MARRIED
            } else {
                relationship.partnershipEnum
            }
        )
    }
    val dateFormat = LocalAppDateFormat.current
    var startDate by remember(relationship.id, dateFormat) {
        mutableStateOf(DateFormatHelper.formatDate(relationship.startDate, dateFormat))
    }
    var endDate by remember(relationship.id, dateFormat) {
        mutableStateOf(DateFormatHelper.formatDate(relationship.endDate, dateFormat))
    }
    var forwardLabel by remember(relationship.id) { mutableStateOf(relationship.customForwardLabel) }
    var inverseLabel by remember(relationship.id) { mutableStateOf(relationship.customInverseLabel) }
    var symmetric by remember(relationship.id) { mutableStateOf(relationship.symmetric) }
    var customCategory by remember(relationship.id) { mutableStateOf(relationship.customCategory) }
    var colorToken by remember(relationship.id) { mutableStateOf(EdgeColorToken.safeValueOf(relationship.customColorToken)) }
    var lineStyle by remember(relationship.id) { mutableStateOf(EdgeLineStyle.safeValueOf(relationship.customLineStyle)) }
    var notes by remember(relationship.id) { mutableStateOf(relationship.notes) }

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Edit Relation Status & Details") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = adaptiveMetrics.dialogMaxBodyHeight),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val nameA = personA?.let { PersonNameDisambiguator.displayName(it, displayNameByPersonId) } ?: "Member A"
                        val nameB = personB?.let { PersonNameDisambiguator.displayName(it, displayNameByPersonId) } ?: "Member B"
                        Text(
                            text = "$nameA ↔ $nameB",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                item {
                    Text("Relationship Type:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RelationshipType.entries.forEach { rt ->
                            FilterChip(
                                selected = relType == rt,
                                onClick = {
                                    relType = rt
                                    if (rt == RelationshipType.PARTNERSHIP && partnershipStatus == PartnershipStatus.NONE) {
                                        partnershipStatus = PartnershipStatus.MARRIED
                                    }
                                },
                                label = { Text(rt.displayLabel) }
                            )
                        }
                    }
                }
                if (relType == RelationshipType.PARTNERSHIP) {
                    item {
                        Text("Relation / Marriage Status:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PartnershipStatus.entries.forEach { ps ->
                                FilterChip(
                                    selected = partnershipStatus == ps,
                                    onClick = { partnershipStatus = ps },
                                    label = { Text(ps.displayLabel) },
                                    modifier = Modifier.testTag("edit_relation_partnership_status_${ps.name}")
                                )
                            }
                        }
                    }
                }
                item {
                    Text("Bond / Biological Status:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BiologicalStatus.entries.forEach { bs ->
                            FilterChip(
                                selected = bioStatus == bs,
                                onClick = { bioStatus = bs },
                                label = { Text(bs.displayLabel) },
                                modifier = Modifier.testTag("edit_relation_bio_status_${bs.name}")
                            )
                        }
                    }
                }
                if (relType == RelationshipType.CUSTOM) {
                    item {
                        OutlinedTextField(
                            value = forwardLabel,
                            onValueChange = { forwardLabel = it },
                            label = { Text("Forward Relation Label *") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Same label both directions")
                            Switch(checked = symmetric, onCheckedChange = { symmetric = it })
                        }
                        if (!symmetric) {
                            OutlinedTextField(
                                value = inverseLabel,
                                onValueChange = { inverseLabel = it },
                                label = { Text("Inverse Relation Label") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = customCategory,
                            onValueChange = { customCategory = it },
                            label = { Text("Category") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Connection Form & Color:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            ConnectionStylePreviewLine(color = Color(colorToken.hex), lineStyle = lineStyle)
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            EdgeColorToken.entries.forEach { ct ->
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color(ct.hex))
                                        .border(
                                            width = if (colorToken == ct) 2.5.dp else 1.dp,
                                            color = if (colorToken == ct) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable { colorToken = ct }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EdgeLineStyle.entries.forEach { ls ->
                                FilterChip(
                                    selected = lineStyle == ls,
                                    onClick = { lineStyle = ls },
                                    label = { Text(ls.displayLabel) }
                                )
                            }
                        }
                    }
                }
                item {
                    val dateExample = DateFormatHelper.formatDate("2018-06-12", dateFormat)
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = {
                            Text(
                                when {
                                    relType == RelationshipType.PARTNERSHIP && partnershipStatus == PartnershipStatus.MARRIED ->
                                        "Anniversary / Married Date (optional, ${dateFormat.patternLabel})"
                                    relType == RelationshipType.PARTNERSHIP ->
                                        "Marriage / Start Date (optional, ${dateFormat.patternLabel})"
                                    else ->
                                        "Start Date (optional, ${dateFormat.patternLabel})"
                                }
                            )
                        },
                        placeholder = { Text("e.g. $dateExample") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("edit_relation_start_date_input")
                    )
                    if (relType == RelationshipType.PARTNERSHIP && partnershipStatus != PartnershipStatus.MARRIED) {
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = endDate,
                            onValueChange = { endDate = it },
                            label = { Text("End Date (optional, ${dateFormat.patternLabel})") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("edit_relation_end_date_input")
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it.take(1000) },
                        label = { Text("Relationship Details & Notes") },
                        placeholder = { Text("Add ceremony location, relation context, or family notes...") },
                        minLines = 3,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth().testTag("edit_relation_notes_input")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = relType != RelationshipType.CUSTOM || forwardLabel.isNotBlank(),
                onClick = {
                    onSave(
                        relationship.copy(
                            relationshipType = relType.name,
                            biologicalStatus = bioStatus.name,
                            partnershipStatus = if (relType == RelationshipType.PARTNERSHIP) {
                                partnershipStatus.name
                            } else {
                                PartnershipStatus.NONE.name
                            },
                            startDate = DateFormatHelper.normalizeForStorage(startDate, dateFormat),
                            endDate = if (relType == RelationshipType.PARTNERSHIP) {
                                DateFormatHelper.normalizeForStorage(endDate, dateFormat)
                            } else "",
                            customForwardLabel = forwardLabel.trim(),
                            customInverseLabel = if (symmetric) forwardLabel.trim() else inverseLabel.trim(),
                            symmetric = symmetric,
                            customCategory = customCategory.trim(),
                            customColorToken = colorToken.name,
                            customLineStyle = lineStyle.name,
                            notes = notes.trim()
                        )
                    )
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_edit_relation_button")
            ) { Text("Save Details") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
