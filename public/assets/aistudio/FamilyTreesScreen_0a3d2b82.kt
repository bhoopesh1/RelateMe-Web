package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.domain.engine.CoupleGroupingHelper
import com.example.domain.engine.DateFormatHelper
import com.example.domain.engine.FamilyBlockKind
import com.example.domain.engine.FamilyDisplayUnit
import com.example.domain.engine.FamilyGraphLayoutHelper
import com.example.domain.engine.GraphOverlapHelper
import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.engine.RelationshipGraphEngine
import com.example.domain.engine.TreeConnectivityHelper
import com.example.domain.engine.UnitWorldBounds
import com.example.domain.i18n.CallingNameResolver
import com.example.domain.model.BiologicalStatus
import com.example.domain.model.ConnectionStyleConfig
import com.example.domain.model.EdgeColorToken
import com.example.domain.model.EdgeLineStyle
import com.example.domain.model.FamilyTree
import com.example.domain.model.Gender
import com.example.domain.model.KinshipKey
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import com.example.domain.model.ResolvedRelation
import com.example.domain.model.TreeViewMode
import com.example.domain.model.VisualMode
import com.example.domain.model.CustomCallingName
import com.example.ui.components.ActiveSpaceSwitcherChip
import com.example.ui.components.AvatarBadge
import com.example.ui.components.ConnectionStylePreviewLine
import com.example.ui.components.CosmicTreeModesCanvas
import com.example.ui.components.OtherFamiliesPickerDialog
import com.example.ui.components.drawStyledConnectionPath
import com.example.ui.theme.DeceasedAccent
import com.example.ui.theme.DeceasedSurface
import com.example.ui.theme.HeritageNavy
import com.example.ui.theme.LivingAccent
import com.example.ui.theme.LocalAdaptiveScreenMetrics
import com.example.ui.theme.responsiveDialogModifier
import com.example.ui.theme.LivingSurface
import com.example.ui.theme.LocalAppDateFormat
import com.example.ui.theme.RoseCoral
import com.example.ui.theme.SageTeal
import com.example.ui.theme.VioletPlum
import com.example.ui.theme.WarmGold
import com.example.ui.viewmodel.WorkspaceData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilyTreesScreen(
    data: WorkspaceData,
    treeViewMode: TreeViewMode,
    visualMode: VisualMode,
    onTreeViewModeChange: (TreeViewMode) -> Unit,
    onVisualModeChange: (VisualMode) -> Unit,
    onSwitchTree: (String) -> Unit,
    onOpenCreateTreeDialog: () -> Unit,
    onCreateSubTreeForPerson: (Person) -> Unit = {},
    onEditTreeDetails: (FamilyTree) -> Unit = {},
    onToggleArchiveTree: (FamilyTree) -> Unit,
    onDeleteTree: (String) -> Unit,
    onAddExistingPersonToTree: (FamilyTree, String) -> Unit,
    onMergeTrees: (FamilyTree, FamilyTree, Boolean) -> Unit,
    onConnectViaMarriage: (String, String, PartnershipStatus, String, String) -> Unit,
    onShareTreeInvite: (String, String, String) -> Unit,
    onOpenPerson: (String) -> Unit,
    onAddCustomRelation: () -> Unit,
    onCreateBlockRelationship: (
        personAId: String,
        personBId: String,
        type: RelationshipType,
        biologicalStatus: BiologicalStatus,
        partnershipStatus: PartnershipStatus,
        startDate: String,
        customForwardLabel: String,
        customInverseLabel: String,
        symmetric: Boolean,
        colorToken: EdgeColorToken,
        lineStyle: EdgeLineStyle,
        notes: String,
    ) -> Unit = { aId, bId, _, _, status, startDate, _, _, _, _, _, notes ->
        onConnectViaMarriage(aId, bId, status, startDate, notes)
    },
    onSetNoDirectConnection: (String, String) -> Unit = { _, _ -> },
    connectionStyleConfig: ConnectionStyleConfig = ConnectionStyleConfig(),
    onOpenSpacesManager: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var treeSearch by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var includeUnconnectedInTreeSearch by remember { mutableStateOf(false) }
    var showTreeActionsDialog by remember { mutableStateOf(false) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var showMarriageBridgeDialog by remember { mutableStateOf(false) }
    var showLinkExistingDialog by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var showOtherFamiliesDialog by remember { mutableStateOf(false) }
    var showSubTreeSwitcherDialog by remember { mutableStateOf(false) }
    var pendingDeleteTree by remember { mutableStateOf<FamilyTree?>(null) }
    var inspectSubTreesTarget by remember { mutableStateOf<Pair<List<Person>, List<FamilyTree>>?>(null) }
    var highlightedPersonId by remember(data.referencePerson?.id) { mutableStateOf(data.referencePerson?.id) }

    var isControlsExpanded by rememberSaveable { mutableStateOf(false) }

    val partitionedTrees = remember(data.trees, showArchived, data.space.selfPersonId) {
        TreeConnectivityHelper.partitionImmediateAndOtherTrees(
            trees = data.trees,
            includeArchived = showArchived,
            spaceSelfPersonId = data.space.selfPersonId
        )
    }

    val subTreesByPersonId = remember(data.trees, showArchived) {
        data.trees
            .filter { (showArchived || !it.archived) && it.parentTreeId.isNotBlank() }
            .groupBy { it.anchorPersonId.ifBlank { it.referencePersonId } }
            .filterKeys { it.isNotBlank() }
    }

    val activeParentTree = remember(data.activeTree, data.trees) {
        data.activeTree?.let { TreeConnectivityHelper.resolveParentTree(it, data.trees) }
    }

    val rootSuperTree = remember(data.activeTree, data.trees) {
        data.activeTree?.let { TreeConnectivityHelper.rootSuperTree(it, data.trees) }
    }

    val otherSubTrees = remember(data.activeTree, data.trees, showArchived) {
        TreeConnectivityHelper.otherSubTreesContextually(
            activeTree = data.activeTree,
            trees = data.trees,
            includeArchived = showArchived
        )
    }

    val directChildSubTrees = remember(data.activeTree, data.trees, showArchived) {
        data.activeTree?.let { TreeConnectivityHelper.subTreesOfTree(it.id, data.trees, showArchived) }.orEmpty()
    }

    val treeConnectivityScope = remember(data.activeTree, data.trees, data.relationships, showArchived) {
        TreeConnectivityHelper.computeScope(
            activeTree = data.activeTree,
            allTrees = data.trees,
            allRelationships = data.relationships,
            includeArchived = showArchived
        )
    }

    val personById = remember(data.persons) { data.persons.associateBy { it.id } }

    val allSearchMatchingTrees = remember(
        data.trees,
        treeSearch,
        showArchived,
        personById,
        data.displayNameByPersonId,
        partitionedTrees.primaryImmediateTree?.id
    ) {
        val q = treeSearch.trim()
        data.trees.filter { tree ->
            (showArchived || !tree.archived) &&
                (q.isBlank() ||
                    tree.treeName.contains(q, ignoreCase = true) ||
                    tree.branchCategory.contains(q, ignoreCase = true) ||
                    tree.description.contains(q, ignoreCase = true) ||
                    tree.personIds.any { pid ->
                        val p = personById[pid]
                        p != null && (
                            p.fullName.contains(q, ignoreCase = true) ||
                                data.displayNameByPersonId[pid]?.contains(q, ignoreCase = true) == true
                            )
                    })
        }.sortedWith(
            compareByDescending<FamilyTree> { it.id == partitionedTrees.primaryImmediateTree?.id }
                .thenBy { it.archived }
                .thenBy { it.treeName.lowercase() }
        )
    }

    val filteredTrees = remember(
        allSearchMatchingTrees,
        treeSearch,
        includeUnconnectedInTreeSearch,
        treeConnectivityScope
    ) {
        if (treeSearch.isBlank() || includeUnconnectedInTreeSearch || treeConnectivityScope.connectedTreeIds.isEmpty()) {
            allSearchMatchingTrees
        } else {
            allSearchMatchingTrees.filter { it.id in treeConnectivityScope.connectedTreeIds }
        }
    }

    val excludedUnconnectedTreeCount = remember(
        allSearchMatchingTrees,
        filteredTrees,
        treeSearch,
        includeUnconnectedInTreeSearch
    ) {
        if (treeSearch.isBlank() || includeUnconnectedInTreeSearch) 0
        else (allSearchMatchingTrees.size - filteredTrees.size).coerceAtLeast(0)
    }

    val visiblePersons = data.visiblePersonsInView
    val visibleIdSet = remember(visiblePersons) { visiblePersons.map { it.id }.toSet() }
    val visibleRels = remember(data.relationships, visibleIdSet) {
        data.relationships.filter { it.personAId in visibleIdSet && it.personBId in visibleIdSet }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Compact Top Strip (always visible, tap or swipe down to bring the full tab down)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = if (isControlsExpanded) 0.dp else 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(isControlsExpanded) {
                    var dragDelta = 0f
                    detectVerticalDragGestures(
                        onDragStart = { dragDelta = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            dragDelta += dragAmount
                            if (!isControlsExpanded && dragDelta > 28f) {
                                isControlsExpanded = true
                            } else if (isControlsExpanded && dragDelta < -28f) {
                                isControlsExpanded = false
                            }
                        }
                    )
                }
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { isControlsExpanded = !isControlsExpanded }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AccountTree,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        val activeTitle = data.activeTree?.let {
                            if (it.archived) "${it.treeName} (Archived)" else "${it.treeName} (${it.personIds.size})"
                        } ?: "Family Trees & Network"
                        val anchorHint = if (activeParentTree != null) {
                            data.activeTree?.anchorPersonId?.takeIf { it.isNotBlank() }?.let { aid ->
                                personById[aid]?.let { " • Anchor: ${PersonNameDisambiguator.displayName(it, data.displayNameByPersonId)}" }
                            }.orEmpty()
                        } else {
                            ""
                        }
                        Text(
                            text = activeTitle,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${treeViewMode.displayLabel} • ${visualMode.displayLabel}$anchorHint",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        color = if (isControlsExpanded) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        },
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .testTag("toggle_tree_controls_tab")
                            .clickable { isControlsExpanded = !isControlsExpanded }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = when {
                                    isControlsExpanded -> "Hide Tab"
                                    activeParentTree != null -> "Super & Sub-Trees"
                                    else -> "Trees & Options"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isControlsExpanded) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                maxLines = 1,
                                softWrap = false
                            )
                            Icon(
                                imageVector = if (isControlsExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                contentDescription = if (isControlsExpanded) "Hide tree controls" else "Bring tree controls down",
                                tint = if (isControlsExpanded) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
                if (activeParentTree != null) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f))
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSwitchTree(activeParentTree.id) }
                                .testTag("subtree_super_tree_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.KeyboardArrowUp,
                                    contentDescription = "Switch to super tree",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Super: ${activeParentTree.treeName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showSubTreeSwitcherDialog = true }
                                .testTag("subtree_other_subtrees_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SwapHoriz,
                                    contentDescription = "Switch to other sub-tree",
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Other Sub-Trees (${otherSubTrees.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (!isControlsExpanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(4.dp)
                                .background(
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(2.dp)
                                )
                        )
                    }
                }
            }
        }

        // Interactive Visualization Canvas + Pull-down Controls Overlay
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (visiblePersons.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = if (data.isAlternateSpace) {
                                "No blocks in this alternate space yet. Add people from Home or link blocks anytime."
                            } else {
                                "No relatives in this branch yet. Add or link a relative!"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = { isControlsExpanded = true }) {
                            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Show Trees & Options")
                        }
                    }
                }
            } else {
                val graphRootId = remember(treeViewMode, data.activeTree, data.referencePerson, visibleIdSet, visiblePersons) {
                    (if (treeViewMode == TreeViewMode.SINGLE_BRANCH) {
                        data.activeTree?.referencePersonId?.takeIf { it in visibleIdSet }
                    } else {
                        null
                    }) ?: data.referencePerson?.id?.takeIf { it in visibleIdSet }
                        ?: visiblePersons.firstOrNull()?.id
                }
                val graphRelationsByPersonId by produceState(
                    initialValue = if (graphRootId == null || graphRootId == data.referencePerson?.id) {
                        data.relationsByPersonId
                    } else {
                        emptyMap()
                    },
                    graphRootId,
                    data.referencePerson?.id,
                    data.relationsByPersonId,
                    data.callingNames,
                    visibleIdSet,
                    data.persons,
                    data.relationships
                ) {
                    if (graphRootId == null || graphRootId == data.referencePerson?.id) {
                        value = data.relationsByPersonId
                        return@produceState
                    }
                    value = withContext(Dispatchers.Default) {
                        val batch = RelationshipGraphEngine.findAllRelationshipsBatch(
                            fromPersonId = graphRootId,
                            targetPersonIds = visibleIdSet,
                            allPersons = data.persons,
                            allRelationships = data.relationships
                        )
                        batch.mapValues { (personId, rels) ->
                            CallingNameResolver.applyCustomRelationshipTitles(
                                fromPersonId = graphRootId,
                                targetPersonId = personId,
                                relations = rels,
                                customNames = data.callingNames
                            )
                        }
                    }
                }
                InteractiveGraphCanvas(
                    persons = visiblePersons,
                    relationships = visibleRels,
                    allPersons = data.persons,
                    allRelationships = data.relationships,
                    callingNames = data.callingNames,
                    referencePersonId = graphRootId,
                    highlightedPersonId = highlightedPersonId,
                    relationsByPersonId = graphRelationsByPersonId,
                    displayNameByPersonId = data.displayNameByPersonId,
                    subTreesByPersonId = subTreesByPersonId,
                    visualMode = visualMode,
                    treeViewMode = treeViewMode,
                    onTreeViewModeChange = onTreeViewModeChange,
                    onNodeClick = { person ->
                        highlightedPersonId = person.id
                        onOpenPerson(person.id)
                    },
                    onSubTreesBadgeClick = { anchorPersons, subTrees ->
                        inspectSubTreesTarget = anchorPersons to subTrees
                    },
                    onCreateBlockRelationship = onCreateBlockRelationship,
                    onSetNoDirectConnection = onSetNoDirectConnection,
                    connectionStyleConfig = connectionStyleConfig
                )
            }

            // Bottom Bar: Legend (left, shrinks cleanly) + Custom Link Button (right) without overlapping
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Row(
                        modifier = Modifier
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot("Alive", LivingAccent)
                        LegendDot("Deceased", DeceasedAccent)
                        LegendDot("Parent-Child", Color(connectionStyleConfig.parentChild.colorToken.hex))
                        LegendDot("Marriage", Color(connectionStyleConfig.partnership.colorToken.hex))
                        LegendDot("Custom", Color(connectionStyleConfig.customDefault.colorToken.hex))
                    }
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onAddCustomRelation,
                    modifier = Modifier.testTag("graph_add_custom_relation")
                ) {
                    Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Custom Link", maxLines = 1, softWrap = false)
                }
            }

            // Tap-outside scrim when the top tab is pulled down
            androidx.compose.animation.AnimatedVisibility(
                visible = isControlsExpanded,
                enter = fadeIn(animationSpec = tween(100)),
                exit = fadeOut(animationSpec = tween(80))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.28f))
                        .clickable { isControlsExpanded = false }
                )
            }

            // Pull-down Controls & Tree Switcher Tab Overlay (keeps canvas size constant!)
            val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
            androidx.compose.animation.AnimatedVisibility(
                visible = isControlsExpanded,
                enter = fadeIn(animationSpec = tween(110)),
                exit = fadeOut(animationSpec = tween(90)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    shadowElevation = 8.dp,
                    shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tree_controls_dropdown_panel")
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ActiveSpaceSwitcherChip(
                                spaceName = data.space.spaceName,
                                spaceCount = data.spaces.size.coerceAtLeast(1),
                                onClick = {
                                    isControlsExpanded = false
                                    onOpenSpacesManager()
                                },
                                modifier = Modifier.testTag("trees_switch_space_button")
                            )

                            // Tree Actions Row (evenly spaced, no single-letter vertical wrapping)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = onOpenCreateTreeDialog,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("trees_new_button"),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("New Tree", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                }
                                if (data.activeTree != null) {
                                    OutlinedButton(
                                        onClick = { onEditTreeDetails(data.activeTree) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tree_edit_info_button"),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit Info", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                    }
                                    OutlinedButton(
                                        onClick = { showTreeActionsDialog = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("tree_manage_actions_button"),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                                    ) {
                                        Text("Manage", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            }

                            // Tree Search + Archived / Connectivity Filter
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = treeSearch,
                                        onValueChange = { treeSearch = it },
                                        placeholder = { Text("Search connected trees or members...") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("trees_search_input")
                                    )
                                    FilterChip(
                                        selected = showArchived,
                                        onClick = { showArchived = !showArchived },
                                        label = { Text("Archived") }
                                    )
                                }
                                if (treeSearch.isNotBlank()) {
                                    val memberSearchPool = remember(includeUnconnectedInTreeSearch, data.persons, treeConnectivityScope.connectedPersonIds) {
                                        if (includeUnconnectedInTreeSearch || treeConnectivityScope.connectedPersonIds.isEmpty()) {
                                            data.persons
                                        } else {
                                            data.persons.filter { it.id in treeConnectivityScope.connectedPersonIds }
                                        }
                                    }
                                    val memberMatches = remember(treeSearch, memberSearchPool, data.displayNameByPersonId) {
                                        val q = treeSearch.trim()
                                        CoupleGroupingHelper.sortSiblingsByBirthOrder(
                                            memberSearchPool.filter { p ->
                                                p.fullName.contains(q, ignoreCase = true) ||
                                                    data.displayNameByPersonId[p.id]?.contains(q, ignoreCase = true) == true ||
                                                    p.nickname.contains(q, ignoreCase = true) ||
                                                    p.place.contains(q, ignoreCase = true) ||
                                                    p.city.contains(q, ignoreCase = true) ||
                                                    p.district.contains(q, ignoreCase = true) ||
                                                    p.state.contains(q, ignoreCase = true) ||
                                                    p.country.contains(q, ignoreCase = true)
                                            }
                                        ).take(12)
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("trees_search_results_panel")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "Results (${memberMatches.size} members • ${filteredTrees.size} trees)",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            if (memberMatches.isEmpty() && filteredTrees.isEmpty()) {
                                                Text(
                                                    text = "No connected trees or members matched \"$treeSearch\".",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            } else {
                                                if (memberMatches.isNotEmpty()) {
                                                    LazyRow(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        modifier = Modifier.testTag("trees_member_search_results")
                                                    ) {
                                                        items(memberMatches, key = { "tree_member_${it.id}" }) { member ->
                                                            val display = PersonNameDisambiguator.displayName(member, data.displayNameByPersonId)
                                                            FilterChip(
                                                                selected = member.id == highlightedPersonId,
                                                                onClick = {
                                                                    val targetTree = data.activeTree?.takeIf { member.id in it.personIds }
                                                                        ?: filteredTrees.firstOrNull { member.id in it.personIds }
                                                                        ?: allSearchMatchingTrees.firstOrNull { member.id in it.personIds }
                                                                    if (targetTree != null && targetTree.id != data.activeTree?.id) {
                                                                        onSwitchTree(targetTree.id)
                                                                    }
                                                                    highlightedPersonId = member.id
                                                                    isControlsExpanded = false
                                                                },
                                                                label = { Text(display, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                                            )
                                                        }
                                                    }
                                                }
                                                if (filteredTrees.isNotEmpty()) {
                                                    LazyRow(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        modifier = Modifier.testTag("trees_branch_search_results")
                                                    ) {
                                                        items(filteredTrees, key = { "search_tree_${it.id}" }) { tree ->
                                                            FilterChip(
                                                                selected = tree.id == data.activeTree?.id,
                                                                onClick = { onSwitchTree(tree.id) },
                                                                label = {
                                                                    Text(
                                                                        text = if (tree.archived) "${tree.treeName} (Archived)" else "${tree.treeName} (${tree.personIds.size})",
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                }
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    if (excludedUnconnectedTreeCount > 0 || includeUnconnectedInTreeSearch) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = if (includeUnconnectedInTreeSearch) {
                                                    "Showing all trees (including unconnected)"
                                                } else {
                                                    "Searching connected trees ($excludedUnconnectedTreeCount unconnected hidden)"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                            FilterChip(
                                                selected = includeUnconnectedInTreeSearch,
                                                onClick = { includeUnconnectedInTreeSearch = !includeUnconnectedInTreeSearch },
                                                label = { Text(if (includeUnconnectedInTreeSearch) "Connected Only" else "Show Unconnected") }
                                            )
                                        }
                                    }
                                }
                            }

                            // Branch Chips: switch cleanly to Super Tree & Other Sub-Trees when viewing a sub-tree
                            val primaryTree = partitionedTrees.primaryImmediateTree
                            val otherTrees = partitionedTrees.otherTrees
                            val hasAnyOtherTrees = otherTrees.isNotEmpty() ||
                                data.trees.any { it.id != primaryTree?.id }
                            val activeOtherTree = data.activeTree?.takeIf { it.id != primaryTree?.id }

                            if (treeSearch.isBlank()) {
                                if (activeParentTree != null) {
                                    Text(
                                        text = "Super Tree & Other Sub-Trees:",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        item(key = "chip_super_${activeParentTree.id}") {
                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    onSwitchTree(activeParentTree.id)
                                                    isControlsExpanded = false
                                                },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled.KeyboardArrowUp,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = "Super Tree: ${activeParentTree.treeName}",
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                modifier = Modifier.testTag("tree_chip_super_tree")
                                            )
                                        }
                                        if (rootSuperTree != null && rootSuperTree.id != activeParentTree.id) {
                                            item(key = "chip_root_super_${rootSuperTree.id}") {
                                                FilterChip(
                                                    selected = false,
                                                    onClick = {
                                                        onSwitchTree(rootSuperTree.id)
                                                        isControlsExpanded = false
                                                    },
                                                    label = {
                                                        Text(
                                                            text = "Root Super: ${rootSuperTree.treeName}",
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("tree_chip_root_super_tree")
                                                )
                                            }
                                        }
                                        item(key = "chip_other_subtrees_picker") {
                                            FilterChip(
                                                selected = showSubTreeSwitcherDialog,
                                                onClick = { showSubTreeSwitcherDialog = true },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Filled.SwapHoriz,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        text = "Other Sub-Trees (${otherSubTrees.size})",
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                modifier = Modifier.testTag("tree_chip_other_subtrees")
                                            )
                                        }
                                        items(otherSubTrees.take(3), key = { "inline_sub_${it.id}" }) { siblingOrChild ->
                                            FilterChip(
                                                selected = false,
                                                onClick = {
                                                    onSwitchTree(siblingOrChild.id)
                                                    isControlsExpanded = false
                                                },
                                                label = {
                                                    Text(
                                                        text = "${siblingOrChild.treeName} (${siblingOrChild.personIds.size})",
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                modifier = Modifier.testTag("tree_chip_other_sub_${siblingOrChild.id}")
                                            )
                                        }
                                        item(key = "chip_all_trees_picker") {
                                            FilterChip(
                                                selected = false,
                                                onClick = { showOtherFamiliesDialog = true },
                                                label = { Text("All Trees", maxLines = 1) },
                                                modifier = Modifier.testTag("tree_chip_all_trees")
                                            )
                                        }
                                    }
                                } else {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (primaryTree != null) {
                                            item(key = primaryTree.id) {
                                                FilterChip(
                                                    selected = primaryTree.id == data.activeTree?.id,
                                                    onClick = { onSwitchTree(primaryTree.id) },
                                                    label = {
                                                        Text(
                                                            text = if (primaryTree.archived) {
                                                                "${primaryTree.treeName} (Archived)"
                                                            } else {
                                                                "${primaryTree.treeName} (${primaryTree.personIds.size})"
                                                            },
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("tree_chip_immediate")
                                                )
                                            }
                                        }
                                        if (hasAnyOtherTrees) {
                                            item(key = "other_families_chip") {
                                                val othersCount = otherTrees.size
                                                FilterChip(
                                                    selected = activeOtherTree != null,
                                                    onClick = { showOtherFamiliesDialog = true },
                                                    label = {
                                                        Text(
                                                            text = if (activeOtherTree != null) {
                                                                "Others ($othersCount) • ${activeOtherTree.treeName}"
                                                            } else {
                                                                "Others ($othersCount)"
                                                            },
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    trailingIcon = {
                                                        Icon(
                                                            Icons.Filled.KeyboardArrowDown,
                                                            contentDescription = "Select or search other families",
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("tree_chip_others")
                                                )
                                            }
                                        }
                                        if (directChildSubTrees.isNotEmpty()) {
                                            item(key = "child_subtrees_chip") {
                                                FilterChip(
                                                    selected = false,
                                                    onClick = { showSubTreeSwitcherDialog = true },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Filled.AccountTree,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    },
                                                    label = {
                                                        Text(
                                                            text = "Sub-Trees (${directChildSubTrees.size})",
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("tree_chip_child_subtrees")
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (data.activeTree != null) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("active_tree_description_banner")
                                        .clickable { onEditTreeDetails(data.activeTree) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = data.activeTree.description.ifBlank {
                                                "Add a description & details for \"${data.activeTree.treeName}\"..."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (data.activeTree.description.isNotBlank()) {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Edit tree description",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            // View Scope + Visualization Toggle
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TreeViewMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = treeViewMode == mode,
                                        onClick = { onTreeViewModeChange(mode) },
                                        label = { Text(mode.displayLabel) }
                                    )
                                }
                            }

                            Text(
                                text = "Tree & Connection Style:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                VisualMode.entries.forEach { mode ->
                                    val modeIcon = when (mode) {
                                        VisualMode.TRADITIONAL_TREE -> Icons.Filled.AccountTree
                                        VisualMode.NETWORK_GRAPH -> Icons.Filled.Hub
                                        VisualMode.STAR_ORBIT -> Icons.Filled.AutoAwesome
                                    }
                                    FilterChip(
                                        selected = visualMode == mode,
                                        onClick = { onVisualModeChange(mode) },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = modeIcon,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text(mode.displayLabel, maxLines = 1, softWrap = false) },
                                        modifier = Modifier.testTag("tree_visual_mode_${mode.name}")
                                    )
                                }
                            }
                            Text(
                                text = visualMode.description,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        // Pull-up / Collapse Handle Strip
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { isControlsExpanded = false }
                                .pointerInput(Unit) {
                                    var dragDelta = 0f
                                    detectVerticalDragGestures(
                                        onDragStart = { dragDelta = 0f },
                                        onVerticalDrag = { _, dragAmount ->
                                            dragDelta += dragAmount
                                            if (dragDelta < -24f) {
                                                isControlsExpanded = false
                                            }
                                        }
                                    )
                                }
                                .padding(vertical = 8.dp)
                                .testTag("collapse_tree_controls_handle"),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(36.dp)
                                    .height(4.dp)
                                    .background(
                                        MaterialTheme.colorScheme.outlineVariant,
                                        RoundedCornerShape(2.dp)
                                    )
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Pull up or tap to hide",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.KeyboardArrowUp,
                                contentDescription = "Hide tree controls",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    // Other Families Search & Select Tab Dialog
    if (showOtherFamiliesDialog) {
        OtherFamiliesPickerDialog(
            allTrees = data.trees,
            primaryTree = partitionedTrees.primaryImmediateTree,
            activeTreeId = data.activeTree?.id,
            allPersons = data.persons,
            allRelationships = data.relationships,
            displayNameByPersonId = data.displayNameByPersonId,
            initialShowArchived = showArchived,
            onSelectTree = { treeId ->
                onSwitchTree(treeId)
                isControlsExpanded = false
            },
            onCreateNewTree = onOpenCreateTreeDialog,
            onEditTree = onEditTreeDetails,
            onDismiss = { showOtherFamiliesDialog = false }
        )
    }

    // Active Tree Management Dialog
    val activeTree = data.activeTree
    if (showTreeActionsDialog && activeTree != null) {
        val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
        AlertDialog(
            onDismissRequest = { showTreeActionsDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = responsiveDialogModifier(),
            title = { Text("Manage \"${activeTree.treeName}\"") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = activeTree.description.ifBlank { "Category: ${activeTree.branchCategory} • ${activeTree.personIds.size} members" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (activeParentTree != null) {
                        Button(
                            onClick = {
                                showTreeActionsDialog = false
                                isControlsExpanded = false
                                onSwitchTree(activeParentTree.id)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manage_switch_super_tree_button")
                        ) {
                            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Switch to Super Tree (${activeParentTree.treeName})")
                        }
                        OutlinedButton(
                            onClick = {
                                showTreeActionsDialog = false
                                showSubTreeSwitcherDialog = true
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("manage_browse_other_subtrees_button")
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Other Sub-Trees (${otherSubTrees.size})")
                        }
                    }
                    Button(
                        onClick = {
                            showTreeActionsDialog = false
                            onEditTreeDetails(activeTree)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("manage_edit_tree_info_button")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Edit Tree Info & Description")
                    }
                    OutlinedButton(
                        onClick = {
                            showTreeActionsDialog = false
                            showLinkExistingDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Add Existing Relative (No Duplicate)")
                    }
                    OutlinedButton(
                        onClick = {
                            showTreeActionsDialog = false
                            showMarriageBridgeDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Favorite, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Connect Branch via Marriage")
                    }
                    if (data.trees.size >= 2) {
                        OutlinedButton(
                            onClick = {
                                showTreeActionsDialog = false
                                showMergeDialog = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.CallMerge, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Merge With Another Tree")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            showTreeActionsDialog = false
                            showShareDialog = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Share Tree Invitation")
                    }
                    OutlinedButton(
                        onClick = {
                            onToggleArchiveTree(activeTree)
                            showTreeActionsDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            if (activeTree.archived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(if (activeTree.archived) "Unarchive Tree" else "Archive Tree")
                    }
                    if (data.trees.size > 1) {
                        TextButton(
                            onClick = {
                                pendingDeleteTree = activeTree
                                showTreeActionsDialog = false
                            },
                            modifier = Modifier.fillMaxWidth().testTag("delete_tree_action_button")
                        ) {
                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(8.dp))
                            Text("Delete Tree", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTreeActionsDialog = false }) { Text("Done") }
            }
        )
    }

    if (showLinkExistingDialog && activeTree != null) {
        val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
        val candidates = data.persons.filter { it.id !in activeTree.personIds }
        AlertDialog(
            onDismissRequest = { showLinkExistingDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = responsiveDialogModifier(),
            title = { Text("Link Relative to ${activeTree.treeName}") },
            text = {
                if (candidates.isEmpty()) {
                    Text("All existing relatives are already linked to this tree.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(min = 120.dp, max = adaptiveMetrics.dialogMaxBodyHeight)) {
                        items(candidates, key = { it.id }) { p ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onAddExistingPersonToTree(activeTree, p.id)
                                        showLinkExistingDialog = false
                                    }
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AvatarBadge(p, size = 36.dp)
                                Column {
                                    Text(PersonNameDisambiguator.displayName(p, data.displayNameByPersonId), fontWeight = FontWeight.SemiBold)
                                    Text(
                                        data.relationsByPersonId[p.id]?.firstOrNull()?.displayTitle ?: "Relative",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLinkExistingDialog = false }) { Text("Close") } }
        )
    }

    if (showMergeDialog && activeTree != null) {
        val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
        val others = data.trees.filter { it.id != activeTree.id }
        var targetTree by remember { mutableStateOf(others.firstOrNull()) }
        var archiveAfter by remember { mutableStateOf(true) }
        AlertDialog(
            onDismissRequest = { showMergeDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = responsiveDialogModifier(),
            title = { Text("Merge \"${activeTree.treeName}\"") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Select the destination tree. Shared Person IDs are deduplicated automatically.")
                    others.forEach { t ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { targetTree = t }
                                .padding(vertical = 4.dp)
                        ) {
                            Checkbox(checked = targetTree?.id == t.id, onCheckedChange = { targetTree = t })
                            Text("${t.treeName} (${t.personIds.size} members)")
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = archiveAfter, onCheckedChange = { archiveAfter = it })
                        Text("Archive \"${activeTree.treeName}\" after merge")
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = targetTree != null,
                    onClick = {
                        targetTree?.let { onMergeTrees(activeTree, it, archiveAfter) }
                        showMergeDialog = false
                    }
                ) { Text("Merge Trees") }
            },
            dismissButton = { TextButton(onClick = { showMergeDialog = false }) { Text("Cancel") } }
        )
    }

    if (showMarriageBridgeDialog && data.persons.size >= 2) {
        val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
        var personA by remember { mutableStateOf(data.persons.first()) }
        var personB by remember { mutableStateOf(data.persons.last()) }
        var partnershipStatus by remember { mutableStateOf(PartnershipStatus.MARRIED) }
        var startDate by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        var expA by remember { mutableStateOf(false) }
        var expB by remember { mutableStateOf(false) }
        val marriageDateFormat = LocalAppDateFormat.current
        AlertDialog(
            onDismissRequest = { showMarriageBridgeDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = responsiveDialogModifier(),
            title = { Text("Connect Branches via Marriage") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Select two people from any branches to create a marriage partnership edge.", style = MaterialTheme.typography.bodySmall)
                    ExposedDropdownMenuBox(expanded = expA, onExpandedChange = { expA = it }) {
                        OutlinedTextField(
                            value = PersonNameDisambiguator.displayName(personA, data.displayNameByPersonId),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Partner 1") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expA) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expA, onDismissRequest = { expA = false }) {
                            data.persons.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(PersonNameDisambiguator.displayName(p, data.displayNameByPersonId)) },
                                    onClick = { personA = p; expA = false }
                                )
                            }
                        }
                    }
                    ExposedDropdownMenuBox(expanded = expB, onExpandedChange = { expB = it }) {
                        OutlinedTextField(
                            value = PersonNameDisambiguator.displayName(personB, data.displayNameByPersonId),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Partner 2") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expB) },
                            modifier = Modifier.menuAnchor().fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = expB, onDismissRequest = { expB = false }) {
                            data.persons.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(PersonNameDisambiguator.displayName(p, data.displayNameByPersonId)) },
                                    onClick = { personB = p; expB = false }
                                )
                            }
                        }
                    }
                    Text("Relation Status:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PartnershipStatus.entries.filter { it != PartnershipStatus.NONE }.forEach { ps ->
                            FilterChip(
                                selected = partnershipStatus == ps,
                                onClick = { partnershipStatus = ps },
                                label = { Text(ps.displayLabel) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = startDate,
                        onValueChange = { startDate = it },
                        label = {
                            Text(
                                if (partnershipStatus == PartnershipStatus.MARRIED) {
                                    "Married Date (optional, ${marriageDateFormat.patternLabel})"
                                } else {
                                    "Marriage / Start Date (optional, ${marriageDateFormat.patternLabel})"
                                }
                            )
                        },
                        placeholder = { Text("e.g. ${marriageDateFormat.example}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("connect_marriage_date_input")
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Details / Notes (optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = personA.id != personB.id,
                    onClick = {
                        onConnectViaMarriage(
                            personA.id,
                            personB.id,
                            partnershipStatus,
                            DateFormatHelper.normalizeForStorage(startDate, marriageDateFormat),
                            notes
                        )
                        showMarriageBridgeDialog = false
                    }
                ) { Text("Connect") }
            },
            dismissButton = { TextButton(onClick = { showMarriageBridgeDialog = false }) { Text("Cancel") } }
        )
    }

    if (showShareDialog && activeTree != null) {
        val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
        var role by remember { mutableStateOf("VIEWER") }
        var email by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showShareDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = responsiveDialogModifier(),
            title = { Text("Share \"${activeTree.treeName}\"") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Generate an invite code with role-based permissions:", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("VIEWER", "CONTRIBUTOR", "EDITOR").forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r) })
                        }
                    }
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Collaborator Email (optional)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, capitalization = KeyboardCapitalization.None),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onShareTreeInvite(activeTree.id, role, email)
                    showShareDialog = false
                }) { Text("Create Invite") }
            },
            dismissButton = { TextButton(onClick = { showShareDialog = false }) { Text("Cancel") } }
        )
    }

    pendingDeleteTree?.let { tree ->
        com.example.ui.components.ConfirmDeleteDialog(
            title = "Delete \"${tree.treeName}\"?",
            message = "This removes this tree view and its branch memberships. People profiles stay safely in your family space.",
            confirmLabel = "Delete Tree",
            confirmTestTag = "confirm_delete_tree_button",
            onConfirm = { onDeleteTree(tree.id) },
            onDismiss = { pendingDeleteTree = null }
        )
    }

    inspectSubTreesTarget?.let { (anchorPersons, subTrees) ->
        val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
        val anchorNames = anchorPersons.joinToString(", ") {
            PersonNameDisambiguator.displayName(it, data.displayNameByPersonId)
        }
        val defaultAnchor = anchorPersons.firstOrNull()
        AlertDialog(
            onDismissRequest = { inspectSubTreesTarget = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = responsiveDialogModifier(),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (subTrees.size == 1) "Sub-Tree (1)" else "Sub-Trees (${subTrees.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = adaptiveMetrics.dialogMaxBodyHeight),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text(
                            text = "Sub-trees linked from $anchorNames:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(subTrees, key = { it.id }) { subTree ->
                        val parentName = data.trees.firstOrNull { it.id == subTree.parentTreeId }?.treeName
                        val anchorPerson = subTree.anchorPersonId.takeIf { it.isNotBlank() }?.let { aid ->
                            personById[aid]?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) }
                        }
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("subtree_chooser_item_${subTree.id}")
                                .clickable {
                                    inspectSubTreesTarget = null
                                    onSwitchTree(subTree.id)
                                }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = subTree.treeName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val infoParts = listOfNotNull(
                                        parentName?.let { "Main: $it" },
                                        anchorPerson?.let { "From: $it" },
                                        "${subTree.personIds.size} members"
                                    ).joinToString(" • ")
                                    Text(
                                        text = infoParts,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (subTree.description.isNotBlank()) {
                                        Text(
                                            text = subTree.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        inspectSubTreesTarget = null
                                        onSwitchTree(subTree.id)
                                    },
                                    modifier = Modifier.testTag("open_subtree_${subTree.id}")
                                ) {
                                    Text("Open")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                if (defaultAnchor != null) {
                    Button(
                        onClick = {
                            inspectSubTreesTarget = null
                            onCreateSubTreeForPerson(defaultAnchor)
                        },
                        modifier = Modifier.testTag("dialog_add_subtree_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New Sub-Tree")
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectSubTreesTarget = null }) { Text("Close") }
            }
        )
    }

    if (showSubTreeSwitcherDialog) {
        val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
        val currentActiveTree = data.activeTree
        val currentAnchorPerson = currentActiveTree?.anchorPersonId?.takeIf { it.isNotBlank() }?.let { personById[it] }
        val hierarchySubTrees = remember(activeParentTree, otherSubTrees, directChildSubTrees) {
            if (activeParentTree != null) otherSubTrees else directChildSubTrees
        }
        AlertDialog(
            onDismissRequest = { showSubTreeSwitcherDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = responsiveDialogModifier().testTag("subtree_hierarchy_dialog"),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (activeParentTree != null) "Super Tree & Other Sub-Trees" else "Sub-Trees of ${currentActiveTree?.treeName ?: "Tree"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 140.dp, max = adaptiveMetrics.dialogMaxBodyHeight),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeParentTree != null) {
                        item(key = "hierarchy_super_section_title") {
                            Text(
                                text = "Super Tree",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        item(key = "hierarchy_super_${activeParentTree.id}") {
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        showSubTreeSwitcherDialog = false
                                        isControlsExpanded = false
                                        onSwitchTree(activeParentTree.id)
                                    }
                                    .testTag("switch_to_super_tree_${activeParentTree.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.KeyboardArrowUp,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = activeParentTree.treeName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Parent Super Tree • ${activeParentTree.personIds.size} members",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            showSubTreeSwitcherDialog = false
                                            isControlsExpanded = false
                                            onSwitchTree(activeParentTree.id)
                                        }
                                    ) { Text("Open") }
                                }
                            }
                        }
                        if (rootSuperTree != null && rootSuperTree.id != activeParentTree.id) {
                            item(key = "hierarchy_root_super_${rootSuperTree.id}") {
                                Card(
                                    shape = RoundedCornerShape(14.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            showSubTreeSwitcherDialog = false
                                            isControlsExpanded = false
                                            onSwitchTree(rootSuperTree.id)
                                        }
                                        .testTag("switch_to_root_super_tree_${rootSuperTree.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(
                                                text = rootSuperTree.treeName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "Top Root Super Tree • ${rootSuperTree.personIds.size} members",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                showSubTreeSwitcherDialog = false
                                                isControlsExpanded = false
                                                onSwitchTree(rootSuperTree.id)
                                            }
                                        ) { Text("Open") }
                                    }
                                }
                            }
                        }
                    }

                    item(key = "hierarchy_other_subtrees_title") {
                        Text(
                            text = if (activeParentTree != null) {
                                "Other Sub-Trees (${hierarchySubTrees.size})"
                            } else {
                                "Connected Sub-Trees (${hierarchySubTrees.size})"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }

                    if (hierarchySubTrees.isEmpty()) {
                        item(key = "hierarchy_empty_subtrees") {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (activeParentTree != null) {
                                        "No other sub-trees yet. You can create another sub-tree or return to your super tree above."
                                    } else {
                                        "No sub-trees anchored from this tree yet."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    } else {
                        items(hierarchySubTrees, key = { "hierarchy_sub_${it.id}" }) { subTree ->
                            val relationKind = when {
                                currentActiveTree != null && subTree.parentTreeId == currentActiveTree.id -> "Child Sub-Tree"
                                currentActiveTree != null && subTree.parentTreeId == currentActiveTree.parentTreeId -> "Sibling Sub-Tree"
                                else -> "Sub-Tree"
                            }
                            val parentName = data.trees.firstOrNull { it.id == subTree.parentTreeId }?.treeName
                            val anchorName = subTree.anchorPersonId.takeIf { it.isNotBlank() }?.let { aid ->
                                personById[aid]?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) }
                            }
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable {
                                        showSubTreeSwitcherDialog = false
                                        isControlsExpanded = false
                                        onSwitchTree(subTree.id)
                                    }
                                    .testTag("switch_to_other_subtree_${subTree.id}")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = subTree.treeName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val meta = listOfNotNull(
                                            relationKind,
                                            parentName?.let { "Super: $it" },
                                            anchorName?.let { "From: $it" },
                                            "${subTree.personIds.size} members"
                                        ).joinToString(" • ")
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            showSubTreeSwitcherDialog = false
                                            isControlsExpanded = false
                                            onSwitchTree(subTree.id)
                                        }
                                    ) { Text("Open") }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (currentAnchorPerson != null) {
                        OutlinedButton(
                            onClick = {
                                showSubTreeSwitcherDialog = false
                                onCreateSubTreeForPerson(currentAnchorPerson)
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Sub-Tree")
                        }
                    }
                    Button(
                        onClick = {
                            showSubTreeSwitcherDialog = false
                            showOtherFamiliesDialog = true
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("All Trees")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSubTreeSwitcherDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Close") }
            }
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(color, RoundedCornerShape(5.dp))
        )
        Text(label, style = MaterialTheme.typography.labelSmall)
    }
}

private object GraphMetrics {
    val SingleCardW = 136.dp
    val SingleCardHalfW = 68.dp
    val SingleCardHalfH = 40.dp

    val BlockCardW = 182.dp
    val BlockCardHalfW = 91.dp
    val BlockCardHalfH = 45.dp

    // Sleek compact card proportions (wider than tall, ~1.8:1) for individual & split family blocks
    val SplitCardW = 136.dp
    val SplitCardH = 78.dp
    val SplitCardHalfW = 68.dp
    val SplitCardHalfH = 39.dp

    val SplitColGap = 162.dp
    val SplitRowGap = 122.dp
    val MergeAboveRow = 56.dp

    val BoxPadX = 12.dp
    val BoxHeaderPadTop = 42.dp
    val BoxPadBottom = 10.dp
}

private data class BlockLinkSelection(
    val unit: FamilyDisplayUnit,
    val preferredPersonId: String? = null,
)

@Composable
private fun InteractiveGraphCanvas(
    persons: List<Person>,
    relationships: List<Relationship>,
    allPersons: List<Person> = persons,
    allRelationships: List<Relationship> = relationships,
    callingNames: List<CustomCallingName> = emptyList(),
    referencePersonId: String?,
    highlightedPersonId: String?,
    relationsByPersonId: Map<String, List<ResolvedRelation>>,
    displayNameByPersonId: Map<String, String> = emptyMap(),
    subTreesByPersonId: Map<String, List<FamilyTree>> = emptyMap(),
    visualMode: VisualMode,
    treeViewMode: TreeViewMode = TreeViewMode.SINGLE_BRANCH,
    onTreeViewModeChange: (TreeViewMode) -> Unit = {},
    onNodeClick: (Person) -> Unit,
    onSubTreesBadgeClick: (anchorPersons: List<Person>, subTrees: List<FamilyTree>) -> Unit = { _, _ -> },
    onCreateBlockRelationship: (
        personAId: String,
        personBId: String,
        type: RelationshipType,
        biologicalStatus: BiologicalStatus,
        partnershipStatus: PartnershipStatus,
        startDate: String,
        customForwardLabel: String,
        customInverseLabel: String,
        symmetric: Boolean,
        colorToken: EdgeColorToken,
        lineStyle: EdgeLineStyle,
        notes: String,
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onSetNoDirectConnection: (String, String) -> Unit = { _, _ -> },
    connectionStyleConfig: ConnectionStyleConfig = ConnectionStyleConfig(),
) {
    var zoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val unitPositions = remember { mutableStateMapOf<String, Offset>() }
    val renderedPositions = remember { mutableStateMapOf<String, Offset>() }
    val preSplitPositions = remember { mutableStateMapOf<String, Offset>() }
    var didManualDragWhileSplit by remember { mutableStateOf(false) }
    var draggingUnitId by remember { mutableStateOf<String?>(null) }
    var splitUnitIds by remember { mutableStateOf(setOf<String>()) }
    var linkingSource by remember { mutableStateOf<BlockLinkSelection?>(null) }
    var linkPairPending by remember { mutableStateOf<Pair<BlockLinkSelection, BlockLinkSelection?>?>(null) }
    var canvasCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val coroutineScope = rememberCoroutineScope()
    var viewportAnimJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var overlapAnimJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    val displayUnits = remember(persons, relationships, referencePersonId) {
        CoupleGroupingHelper.buildDisplayUnits(
            persons = persons,
            relationships = relationships,
            referencePersonId = referencePersonId
        )
    }

    val familyBlockByPersonId = remember(displayUnits) {
        buildMap {
            displayUnits.filterIsInstance<FamilyDisplayUnit.FamilyBlock>().forEach { block ->
                block.members.forEach { member -> put(member.id, block) }
            }
        }
    }

    val nonStepParentsByChild = remember(relationships) {
        relationships
            .filter { it.typeEnum == RelationshipType.PARENT_CHILD && it.bioEnum != BiologicalStatus.STEP }
            .groupBy { it.personBId }
            .mapValues { (_, rels) -> rels.map { it.personAId }.toSet() }
    }

    val anniversaryByPersonId = remember(allRelationships, relationships) {
        buildMap {
            (allRelationships + relationships)
                .distinctBy { it.id }
                .forEach { rel ->
                    if (rel.typeEnum == RelationshipType.PARTNERSHIP &&
                        rel.partnershipEnum == PartnershipStatus.MARRIED &&
                        rel.startDate.isNotBlank()
                    ) {
                        val date = rel.startDate.trim()
                        putIfAbsent(rel.personAId, date)
                        putIfAbsent(rel.personBId, date)
                    }
                }
        }
    }

    val coupleAnniversaryByPair = remember(allRelationships, relationships) {
        buildMap {
            (allRelationships + relationships)
                .distinctBy { it.id }
                .forEach { rel ->
                    if (rel.typeEnum == RelationshipType.PARTNERSHIP &&
                        rel.partnershipEnum == PartnershipStatus.MARRIED &&
                        rel.startDate.isNotBlank()
                    ) {
                        val key = minOf(rel.personAId, rel.personBId) to maxOf(rel.personAId, rel.personBId)
                        putIfAbsent(key, rel.startDate.trim())
                    }
                }
        }
    }

    if (visualMode == VisualMode.STAR_ORBIT) {
        fun selectionForPerson(person: Person): BlockLinkSelection {
            val unit = familyBlockByPersonId[person.id] ?: FamilyDisplayUnit.Single(person)
            return BlockLinkSelection(unit = unit, preferredPersonId = person.id)
        }
        CosmicTreeModesCanvas(
            persons = persons,
            relationships = relationships,
            allPersons = allPersons,
            allRelationships = allRelationships,
            callingNames = callingNames,
            referencePersonId = referencePersonId,
            displayNameByPersonId = displayNameByPersonId,
            visualMode = visualMode,
            treeViewMode = treeViewMode,
            onTreeViewModeChange = onTreeViewModeChange,
            initialRelationsByPersonId = relationsByPersonId,
            connectionStyleConfig = connectionStyleConfig,
            onOpenPerson = { pid ->
                val found = persons.firstOrNull { it.id == pid } ?: allPersons.firstOrNull { it.id == pid }
                if (found != null) onNodeClick(found)
            },
            onRequestLink = { sourcePerson, targetPerson ->
                linkPairPending = selectionForPerson(sourcePerson) to targetPerson?.let { selectionForPerson(it) }
            },
            modifier = Modifier.fillMaxSize()
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val splitColGapPx = with(density) { GraphMetrics.SplitColGap.toPx() }
        val splitRowGapPx = with(density) { GraphMetrics.SplitRowGap.toPx() }
        val mergeAboveRowPx = with(density) { GraphMetrics.MergeAboveRow.toPx() }
        val minZoom = 0.25f
        val maxZoom = 2.5f

        val splitCardHalfW = with(density) { GraphMetrics.SplitCardHalfW.toPx() }
        val splitCardHalfH = with(density) { GraphMetrics.SplitCardHalfH.toPx() }
        val boxPadX = with(density) { GraphMetrics.BoxPadX.toPx() }
        val boxHeaderPadTop = with(density) { GraphMetrics.BoxHeaderPadTop.toPx() }
        val boxPadBottom = with(density) { GraphMetrics.BoxPadBottom.toPx() }

        val familyBlocks = remember(displayUnits) {
            displayUnits.filterIsInstance<FamilyDisplayUnit.FamilyBlock>()
        }

        val splitLayoutsByUnitId = remember(
            familyBlocks,
            splitColGapPx,
            splitRowGapPx,
            mergeAboveRowPx,
            splitCardHalfW,
            splitCardHalfH,
            boxPadX,
            boxHeaderPadTop,
            boxPadBottom
        ) {
            familyBlocks.associate { block ->
                block.unitId to computeSplitMemberOffsets(
                    block = block,
                    colGapPx = splitColGapPx,
                    rowGapPx = splitRowGapPx,
                    mergeAboveRowPx = mergeAboveRowPx,
                    cardHalfW = splitCardHalfW,
                    cardHalfH = splitCardHalfH,
                    boxPadX = boxPadX,
                    boxHeaderPadTop = boxHeaderPadTop,
                    boxPadBottom = boxPadBottom
                )
            }
        }

        fun buildWorldBoundsList(splitSet: Set<String>): List<UnitWorldBounds> {
            val singleHalfW = with(density) { GraphMetrics.SingleCardHalfW.toPx() }
            val singleHalfH = with(density) { GraphMetrics.SingleCardHalfH.toPx() }
            val blockHalfW = with(density) { GraphMetrics.BlockCardHalfW.toPx() }
            val blockHalfH = with(density) { GraphMetrics.BlockCardHalfH.toPx() }

            return displayUnits.mapNotNull { unit ->
                val pos = unitPositions[unit.unitId] ?: return@mapNotNull null
                when (unit) {
                    is FamilyDisplayUnit.Single -> UnitWorldBounds(
                        unitId = unit.unitId,
                        centerX = pos.x,
                        centerY = pos.y,
                        relMinX = -singleHalfW,
                        relMaxX = singleHalfW,
                        relMinY = -singleHalfH,
                        relMaxY = singleHalfH
                    )
                    is FamilyDisplayUnit.FamilyBlock -> {
                        val splitLayout = if (unit.unitId in splitSet) splitLayoutsByUnitId[unit.unitId] else null
                        if (splitLayout != null && splitLayout.memberOffsets.isNotEmpty()) {
                            UnitWorldBounds(
                                unitId = unit.unitId,
                                centerX = pos.x,
                                centerY = pos.y,
                                relMinX = splitLayout.memberOffsets.values.minOf { it.x } - splitCardHalfW - boxPadX,
                                relMaxX = splitLayout.memberOffsets.values.maxOf { it.x } + splitCardHalfW + boxPadX,
                                relMinY = splitLayout.memberOffsets.values.minOf { it.y } - splitCardHalfH - boxHeaderPadTop,
                                relMaxY = splitLayout.memberOffsets.values.maxOf { it.y } + splitCardHalfH + boxPadBottom
                            )
                        } else {
                            UnitWorldBounds(
                                unitId = unit.unitId,
                                centerX = pos.x,
                                centerY = pos.y,
                                relMinX = -blockHalfW,
                                relMaxX = blockHalfW,
                                relMinY = -blockHalfH,
                                relMaxY = blockHalfH
                            )
                        }
                    }
                }
            }
        }

        fun syncRenderedPositions(animate: Boolean) {
            if (!animate) {
                overlapAnimJob?.cancel()
                unitPositions.forEach { (id, target) ->
                    if (renderedPositions[id] != target) {
                        renderedPositions[id] = target
                    }
                }
                return
            }
            val targets = unitPositions.toMap()
            val starts = targets.mapValues { (id, target) ->
                if (id == draggingUnitId) target else (renderedPositions[id] ?: target)
            }
            val movingIds = starts.filter { (id, s) ->
                val t = targets[id] ?: s
                id != draggingUnitId && (s - t).getDistanceSquared() > 0.25f
            }.keys
            if (movingIds.isEmpty()) {
                targets.forEach { (id, t) ->
                    if (renderedPositions[id] != t) renderedPositions[id] = t
                }
                return
            }
            overlapAnimJob?.cancel()
            overlapAnimJob = coroutineScope.launch {
                val anim = Animatable(0f)
                anim.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 150)
                ) {
                    val t = value
                    movingIds.forEach { id ->
                        val s = starts[id] ?: return@forEach
                        val e = targets[id] ?: return@forEach
                        renderedPositions[id] = Offset(
                            x = s.x + (e.x - s.x) * t,
                            y = s.y + (e.y - s.y) * t
                        )
                    }
                }
            }
        }

        fun applyOverlapResolution(
            splitSet: Set<String>,
            pinnedUnitId: String? = null,
            animateNeighbors: Boolean = false,
        ) {
            val bounds = buildWorldBoundsList(splitSet)
            if (bounds.size <= 1) return
            val resolved = GraphOverlapHelper.resolveOverlaps(
                units = bounds,
                pinnedUnitId = pinnedUnitId,
                minGapPx = with(density) { 26.dp.toPx() }
            )
            resolved.forEach { (id, coords) ->
                if (id != pinnedUnitId || id != draggingUnitId) {
                    unitPositions[id] = Offset(coords.first, coords.second)
                }
            }
            syncRenderedPositions(animate = animateNeighbors)
        }

        fun animateViewportTo(targetZoom: Float, targetPan: Offset) {
            viewportAnimJob?.cancel()
            val clampedZoom = targetZoom.coerceIn(minZoom, maxZoom)
            val startZoom = zoom.coerceAtLeast(0.01f)
            val startPan = panOffset
            val screenMid = Offset(widthPx / 2f, heightPx / 2f)
            val startWorldMid = (screenMid - startPan) / startZoom
            val endWorldMid = (screenMid - targetPan) / clampedZoom

            viewportAnimJob = coroutineScope.launch {
                val progress = Animatable(0f)
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 160)
                ) {
                    val t = value
                    val curZoom = startZoom + (clampedZoom - startZoom) * t
                    val curWorldMid = Offset(
                        x = startWorldMid.x + (endWorldMid.x - startWorldMid.x) * t,
                        y = startWorldMid.y + (endWorldMid.y - startWorldMid.y) * t
                    )
                    zoom = curZoom
                    panOffset = screenMid - curWorldMid * curZoom
                }
            }
        }

        fun zoomAt(targetZoom: Float, pivot: Offset, panDelta: Offset = Offset.Zero, animate: Boolean = false) {
            val oldZoom = zoom.coerceAtLeast(0.01f)
            val newZoom = targetZoom.coerceIn(minZoom, maxZoom)
            val ratio = newZoom / oldZoom
            val newPan = pivot + panDelta - (pivot - panOffset) * ratio
            if (animate) {
                animateViewportTo(newZoom, newPan)
            } else {
                viewportAnimJob?.cancel()
                panOffset = newPan
                zoom = newZoom
            }
        }

        fun resetToFit(animate: Boolean = false) {
            val (fitZoom, fitPan) = computeFitTransform(
                displayUnits = displayUnits,
                unitPositions = unitPositions,
                splitUnitIds = splitUnitIds,
                splitLayoutsByUnitId = splitLayoutsByUnitId,
                widthPx = widthPx,
                heightPx = heightPx,
                density = density,
                minZoom = minZoom,
                maxZoom = maxZoom
            )
            if (animate) {
                animateViewportTo(fitZoom, fitPan)
            } else {
                viewportAnimJob?.cancel()
                zoom = fitZoom
                panOffset = fitPan
            }
        }

        fun frameExpandedUnitIfNeeded(unitId: String) {
            val pos = unitPositions[unitId] ?: return
            val layout = splitLayoutsByUnitId[unitId] ?: return
            if (layout.memberOffsets.isEmpty() || widthPx <= 0f || heightPx <= 0f) return
            val minWorldX = pos.x + layout.memberOffsets.values.minOf { it.x } - splitCardHalfW - boxPadX
            val maxWorldX = pos.x + layout.memberOffsets.values.maxOf { it.x } + splitCardHalfW + boxPadX
            val minWorldY = pos.y + layout.memberOffsets.values.minOf { it.y } - splitCardHalfH - boxHeaderPadTop
            val maxWorldY = pos.y + layout.memberOffsets.values.maxOf { it.y } + splitCardHalfH + boxPadBottom

            val sideMargin = with(density) { 20.dp.toPx() }
            val topMargin = with(density) { 64.dp.toPx() }
            val bottomMargin = with(density) { 24.dp.toPx() }

            val curLeft = minWorldX * zoom + panOffset.x
            val curRight = maxWorldX * zoom + panOffset.x
            val curTop = minWorldY * zoom + panOffset.y
            val curBottom = maxWorldY * zoom + panOffset.y

            val isAlreadyFramed = curLeft >= sideMargin && curRight <= widthPx - sideMargin &&
                curTop >= topMargin && curBottom <= heightPx - bottomMargin
            if (isAlreadyFramed) return

            val boxW = (maxWorldX - minWorldX).coerceAtLeast(1f)
            val boxH = (maxWorldY - minWorldY).coerceAtLeast(1f)
            val availW = (widthPx - sideMargin * 2f).coerceAtLeast(100f)
            val availH = (heightPx - topMargin - bottomMargin).coerceAtLeast(100f)

            val targetZoom = minOf(zoom, availW / boxW, availH / boxH).coerceIn(minZoom, maxZoom)
            val boxCenterX = (minWorldX + maxWorldX) / 2f
            val boxCenterY = (minWorldY + maxWorldY) / 2f
            val screenCenterX = widthPx / 2f
            val screenCenterY = topMargin + availH / 2f
            val targetPan = Offset(
                x = screenCenterX - boxCenterX * targetZoom,
                y = screenCenterY - boxCenterY * targetZoom
            )
            animateViewportTo(targetZoom, targetPan)
        }

        val unitSignature = remember(displayUnits) {
            displayUnits.map { u -> u.unitId to u.members.map { it.id } }
        }
        val relSignature = remember(relationships) {
            relationships.map { r ->
                listOf(r.id, r.personAId, r.personBId, r.relationshipType, r.partnershipStatus, r.biologicalStatus)
            }
        }

        // Compute deterministic, density-scaled unit layout whenever units/rels/mode/size change
        LaunchedEffect(unitSignature, relSignature, referencePersonId, visualMode, widthPx, heightPx) {
            unitPositions.clear()
            renderedPositions.clear()
            preSplitPositions.clear()
            didManualDragWhileSplit = false
            draggingUnitId = null
            val validUnitIds = displayUnits.map { it.unitId }.toSet()
            splitUnitIds = splitUnitIds.filter { it in validUnitIds }.toSet()
            var anchorUnitId: String? = null

            fun placeSurroundingRings(centerPos: Offset, others: List<FamilyDisplayUnit>) {
                val rx1 = with(density) { 195.dp.toPx() }
                val ry1 = with(density) { 145.dp.toPx() }
                val rx2 = with(density) { 365.dp.toPx() }
                val ry2 = with(density) { 265.dp.toPx() }
                val rx3 = with(density) { 535.dp.toPx() }
                val ry3 = with(density) { 385.dp.toPx() }

                others.forEachIndexed { idx, unit ->
                    val countInRing: Int
                    val idxInRing: Int
                    val rx: Float
                    val ry: Float
                    when {
                        idx < 6 -> {
                            countInRing = minOf(6, others.size)
                            idxInRing = idx
                            rx = rx1
                            ry = ry1
                        }
                        idx < 18 -> {
                            countInRing = minOf(12, others.size - 6)
                            idxInRing = idx - 6
                            rx = rx2
                            ry = ry2
                        }
                        else -> {
                            countInRing = maxOf(1, others.size - 18)
                            idxInRing = idx - 18
                            rx = rx3
                            ry = ry3
                        }
                    }
                    val angle = when (countInRing) {
                        1 -> 0.0
                        2 -> if (idxInRing == 0) PI else 0.0
                        4 -> (-3.0 * PI / 4.0) + (idxInRing * PI / 2.0)
                        else -> (2.0 * PI * idxInRing / countInRing) - (PI / 2.0)
                    }
                    unitPositions[unit.unitId] = Offset(
                        x = centerPos.x + (rx * cos(angle)).toFloat(),
                        y = centerPos.y + (ry * sin(angle)).toFloat()
                    )
                }
            }

            if (visualMode == VisualMode.TRADITIONAL_TREE) {
                val levels = FamilyGraphLayoutHelper.computeGenerationLevels(persons, relationships, referencePersonId)
                val plan = FamilyGraphLayoutHelper.buildAroundMainLayoutPlan(
                    displayUnits = displayUnits,
                    relationships = relationships,
                    levels = levels,
                    referencePersonId = referencePersonId
                )
                val vGap = with(density) { 128.dp.toPx() }
                val hGap = with(density) { 198.dp.toPx() }
                val startY = with(density) { 90.dp.toPx() }

                if (plan.useRadialAroundMain && plan.centerUnit != null) {
                    val centerPos = Offset(widthPx / 2f, heightPx / 2f)
                    anchorUnitId = plan.centerUnit.unitId
                    unitPositions[plan.centerUnit.unitId] = centerPos
                    placeSurroundingRings(centerPos, plan.surroundingUnits)
                } else {
                    anchorUnitId = plan.centerUnit?.unitId
                    plan.connectedGenerationRows.forEachIndexed { lvlIdx, row ->
                        val rowWidth = (row.size - 1) * hGap
                        val startX = (widthPx / 2f) - (rowWidth / 2f)
                        row.forEachIndexed { colIdx, unit ->
                            unitPositions[unit.unitId] = Offset(
                                x = startX + colIdx * hGap,
                                y = startY + lvlIdx * vGap
                            )
                        }
                    }

                    if (plan.isolatedUnits.isNotEmpty()) {
                        val connectedPositions = plan.connectedGenerationRows.flatten()
                            .mapNotNull { unitPositions[it.unitId] }
                        val minConnX = connectedPositions.minOfOrNull { it.x } ?: (widthPx / 2f)
                        val maxConnX = connectedPositions.maxOfOrNull { it.x } ?: (widthPx / 2f)
                        val minConnY = connectedPositions.minOfOrNull { it.y } ?: startY
                        val maxConnY = connectedPositions.maxOfOrNull { it.y } ?: startY
                        val midConnY = (minConnY + maxConnY) / 2f

                        val sideFlank = plan.isolatedUnits.take(6)
                        val bottomOverflow = plan.isolatedUnits.drop(6)

                        val rightFlank = sideFlank.filterIndexed { i, _ -> i % 2 == 0 }
                        val leftFlank = sideFlank.filterIndexed { i, _ -> i % 2 == 1 }
                        val flankVGap = vGap * 0.85f
                        val rightX = maxConnX + hGap * 1.05f
                        val leftX = minConnX - hGap * 1.05f

                        rightFlank.forEachIndexed { i, unit ->
                            val yOffset = (i - (rightFlank.size - 1) / 2f) * flankVGap
                            unitPositions[unit.unitId] = Offset(rightX, midConnY + yOffset)
                        }
                        leftFlank.forEachIndexed { i, unit ->
                            val yOffset = (i - (leftFlank.size - 1) / 2f) * flankVGap
                            unitPositions[unit.unitId] = Offset(leftX, midConnY + yOffset)
                        }

                        if (bottomOverflow.isNotEmpty()) {
                            val chunkSize = if (bottomOverflow.size == 4) 2 else 3
                            val baseBottomY = maxOf(
                                maxConnY + vGap,
                                midConnY + ((maxOf(rightFlank.size, leftFlank.size) - 1) / 2f) * flankVGap + flankVGap
                            )
                            bottomOverflow.chunked(chunkSize).forEachIndexed { rIdx, rowUnits ->
                                val rowWidth = (rowUnits.size - 1) * hGap
                                val rowStartX = (widthPx / 2f) - (rowWidth / 2f)
                                rowUnits.forEachIndexed { colIdx, unit ->
                                    unitPositions[unit.unitId] = Offset(
                                        x = rowStartX + colIdx * hGap,
                                        y = baseBottomY + rIdx * vGap
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Network Graph: main connected unit at center, others arranged cleanly around it
                val cx = widthPx / 2f
                val cy = heightPx / 2f
                val centerUnit = FamilyGraphLayoutHelper.selectMainConnectedUnit(
                    displayUnits = displayUnits,
                    relationships = relationships,
                    referencePersonId = referencePersonId
                ) ?: displayUnits.firstOrNull()
                anchorUnitId = centerUnit?.unitId
                val others = CoupleGroupingHelper.sortByPersonBirthOrder(
                    items = displayUnits.filter { it.unitId != centerUnit?.unitId },
                    personSelector = { it.members.firstOrNull() }
                )
                if (centerUnit != null) unitPositions[centerUnit.unitId] = Offset(cx, cy)
                placeSurroundingRings(Offset(cx, cy), others)
            }
            applyOverlapResolution(splitSet = splitUnitIds, pinnedUnitId = anchorUnitId, animateNeighbors = false)
            renderedPositions.clear()
            renderedPositions.putAll(unitPositions)
            resetToFit(animate = false)
        }

        val highlightedEdgeIds = remember(highlightedPersonId, relationsByPersonId) {
            relationsByPersonId[highlightedPersonId]?.flatMap { rel -> rel.steps.map { it.relationshipId } }?.toSet() ?: emptySet()
        }

        fun screenPosForPerson(personId: String): Offset? {
            val block = familyBlockByPersonId[personId]
            return if (block != null) {
                val base = renderedPositions[block.unitId] ?: unitPositions[block.unitId] ?: return null
                val screenBase = Offset(base.x * zoom + panOffset.x, base.y * zoom + panOffset.y)
                if (block.unitId in splitUnitIds) {
                    val delta = splitLayoutsByUnitId[block.unitId]?.memberOffsets?.get(personId) ?: Offset.Zero
                    Offset(screenBase.x + delta.x * zoom, screenBase.y + delta.y * zoom)
                } else {
                    screenBase
                }
            } else {
                val base = renderedPositions[personId] ?: unitPositions[personId] ?: return null
                Offset(base.x * zoom + panOffset.x, base.y * zoom + panOffset.y)
            }
        }

        fun handleUnitDragDelta(unitId: String, worldDelta: Offset) {
            if (splitUnitIds.isNotEmpty()) didManualDragWhileSplit = true
            val current = unitPositions[unitId] ?: Offset.Zero
            val next = current + worldDelta
            unitPositions[unitId] = next
            renderedPositions[unitId] = next
            applyOverlapResolution(splitSet = splitUnitIds, pinnedUnitId = unitId)
        }

        val precomputedExternalEdges = remember(
            relationships,
            displayUnits,
            splitUnitIds,
            familyBlockByPersonId,
            nonStepParentsByChild,
            connectionStyleConfig
        ) {
            val drawnVisualPairs = mutableSetOf<String>()
            relationships.mapNotNull { rel ->
                val blockA = familyBlockByPersonId[rel.personAId]
                val blockB = familyBlockByPersonId[rel.personBId]
                if (blockA != null && blockA.unitId == blockB?.unitId && rel.typeEnum != RelationshipType.CUSTOM) {
                    return@mapNotNull null
                }
                val belongsSolelyToBlockA = if (blockA != null && blockA.isMarriedUnit) {
                    val coupleIds = setOfNotNull(blockA.headPartnerA.id, blockA.headPartnerB?.id)
                    val nonStepParents = nonStepParentsByChild[rel.personBId].orEmpty()
                    nonStepParents.isEmpty() || nonStepParents.all { it in coupleIds }
                } else false
                val useSplitCoupleMidpoint = rel.typeEnum == RelationshipType.PARENT_CHILD &&
                    blockA != null &&
                    blockA.isMarriedUnit &&
                    blockA.unitId in splitUnitIds &&
                    belongsSolelyToBlockA &&
                    (rel.personAId == blockA.headPartnerA.id || rel.personAId == blockA.headPartnerB?.id)
                val unitKeyA = if (
                    rel.typeEnum == RelationshipType.PARENT_CHILD &&
                    blockA != null &&
                    blockA.isMarriedUnit &&
                    belongsSolelyToBlockA &&
                    (rel.personAId == blockA.headPartnerA.id || rel.personAId == blockA.headPartnerB?.id)
                ) {
                    blockA.unitId
                } else {
                    CoupleGroupingHelper.unitIdForPerson(rel.personAId, displayUnits, splitUnitIds)
                }
                val unitKeyB = CoupleGroupingHelper.unitIdForPerson(rel.personBId, displayUnits, splitUnitIds)
                val pairKey = if (rel.typeEnum == RelationshipType.CUSTOM) {
                    "custom_${rel.id}"
                } else {
                    "${rel.typeEnum.name}_${minOf(unitKeyA, unitKeyB)}_${maxOf(unitKeyA, unitKeyB)}"
                }
                if (!drawnVisualPairs.add(pairKey)) return@mapNotNull null

                val configSpec = connectionStyleConfig.specFor(rel.typeEnum)
                val baseColor = when (rel.typeEnum) {
                    RelationshipType.CUSTOM -> Color(
                        EdgeColorToken.entries.firstOrNull { it.name == rel.customColorToken }?.hex
                            ?: configSpec.colorToken.hex
                    )
                    else -> Color(configSpec.colorToken.hex)
                }
                val lineStyle = when {
                    rel.typeEnum == RelationshipType.CUSTOM ->
                        EdgeLineStyle.entries.firstOrNull { it.name == rel.customLineStyle }
                            ?: configSpec.lineStyle
                    rel.bioEnum != BiologicalStatus.BIOLOGICAL || rel.partnershipEnum == PartnershipStatus.DIVORCED ->
                        connectionStyleConfig.nonBioOverrideStyle
                    else -> configSpec.lineStyle
                }
                PrecomputedGraphEdge(
                    rel = rel,
                    blockA = blockA,
                    useSplitCoupleMidpoint = useSplitCoupleMidpoint,
                    baseColor = baseColor,
                    lineStyle = lineStyle
                )
            }
        }

        Box(
            contentAlignment = androidx.compose.ui.AbsoluteAlignment.TopLeft,
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds()
                .onGloballyPositioned { canvasCoords = it }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, gestureZoom, _ ->
                        zoomAt(
                            targetZoom = zoom * gestureZoom,
                            pivot = centroid,
                            panDelta = pan,
                            animate = false
                        )
                    }
                }
        ) {
            // Layer 1: Unbounded drag hit-target for expanded Family Enclosure Containers (never clamped to viewport width)
            familyBlocks.forEach { unit ->
                if (unit.unitId !in splitUnitIds) return@forEach
                val splitLayout = splitLayoutsByUnitId[unit.unitId] ?: return@forEach
                key("enclosure_${unit.unitId}") {
                    val minX = splitLayout.minLocalX
                    val maxX = splitLayout.maxLocalX
                    val minY = splitLayout.minLocalY
                    val maxY = splitLayout.maxLocalY

                    val boxWpx = maxX - minX
                    val boxHpx = maxY - minY
                    val midX = (minX + maxX) / 2f
                    val midY = (minY + maxY) / 2f
                    val boxW = with(density) { boxWpx.toDp() }
                    val boxH = with(density) { boxHpx.toDp() }

                    Box(
                        modifier = Modifier
                            .unboundedRequiredSize(boxW, boxH)
                            .graphicsLayer {
                                val rawPos = renderedPositions[unit.unitId] ?: unitPositions[unit.unitId] ?: Offset.Zero
                                val sx = rawPos.x * zoom + panOffset.x
                                val sy = rawPos.y * zoom + panOffset.y
                                transformOrigin = TransformOrigin(0f, 0f)
                                scaleX = zoom
                                scaleY = zoom
                                translationX = sx + midX * zoom - (size.width * zoom) / 2f
                                translationY = sy + midY * zoom - (size.height * zoom) / 2f
                            }
                            .worldDraggable(
                                unitId = unit.unitId,
                                zoomProvider = { zoom },
                                canvasCoordsProvider = { canvasCoords },
                                onDragStart = { draggingUnitId = unit.unitId },
                                onDragDelta = { worldDelta -> handleUnitDragDelta(unit.unitId, worldDelta) },
                                onDragFinished = {
                                    draggingUnitId = null
                                    applyOverlapResolution(splitSet = splitUnitIds, pinnedUnitId = unit.unitId)
                                }
                            )
                    )
                }
            }

            // Layer 2: Enclosure Boxes + Designer Genealogy Connectors (Exact Float coordinates, zero layout clamping)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val railStroke = Stroke(
                    width = (4.8f * zoom).coerceAtLeast(1.8f),
                    cap = StrokeCap.Round,
                    join = StrokeJoin.Round
                )
                val cornerPx = with(density) { 24.dp.toPx() } * zoom

                // 2.0. Draw exact symmetric enclosure boxes around every expanded FamilyBlock
                familyBlocks.forEach { unit ->
                    if (unit.unitId !in splitUnitIds) return@forEach
                    val splitLayout = splitLayoutsByUnitId[unit.unitId] ?: return@forEach
                    if (splitLayout.memberOffsets.isEmpty()) return@forEach
                    val base = renderedPositions[unit.unitId] ?: unitPositions[unit.unitId] ?: return@forEach

                    val left = (base.x + splitLayout.minLocalX) * zoom + panOffset.x
                    val top = (base.y + splitLayout.minLocalY) * zoom + panOffset.y
                    val right = (base.x + splitLayout.maxLocalX) * zoom + panOffset.x
                    val bottom = (base.y + splitLayout.maxLocalY) * zoom + panOffset.y

                    drawRoundRect(
                        color = HeritageNavy.copy(alpha = 0.045f),
                        topLeft = Offset(left, top),
                        size = Size(right - left, bottom - top),
                        cornerRadius = CornerRadius(cornerPx, cornerPx)
                    )
                    drawRoundRect(
                        color = HeritageNavy.copy(alpha = 0.42f),
                        topLeft = Offset(left, top),
                        size = Size(right - left, bottom - top),
                        cornerRadius = CornerRadius(cornerPx, cornerPx),
                        style = Stroke(width = (1.6f * density.density * zoom).coerceAtLeast(1.4f))
                    )
                }

                // 2A. Draw clean internal pedigree T-connectors inside every expanded (Split) FamilyBlock
                familyBlocks.forEach { block ->
                    if (block.unitId !in splitUnitIds) return@forEach

                    val posHeadA = screenPosForPerson(block.headPartnerA.id) ?: return@forEach
                    val posHeadB = block.headPartnerB?.let { screenPosForPerson(it.id) }

                    // Marriage bridge + central heart hub cleanly spanning the gap between spouse card edges
                    if (block.isMarriedUnit && posHeadB != null) {
                        val leftX = minOf(posHeadA.x, posHeadB.x) + splitCardHalfW * zoom
                        val rightX = maxOf(posHeadA.x, posHeadB.x) - splitCardHalfW * zoom
                        val startPt = if (rightX > leftX) Offset(leftX, posHeadA.y) else posHeadA
                        val endPt = if (rightX > leftX) Offset(rightX, posHeadB.y) else posHeadB
                        drawLine(
                            color = RoseCoral.copy(alpha = 0.85f),
                            start = startPt,
                            end = endPt,
                            strokeWidth = (5.4f * zoom).coerceAtLeast(2f),
                            cap = StrokeCap.Round
                        )
                        val mid = Offset((posHeadA.x + posHeadB.x) / 2f, (posHeadA.y + posHeadB.y) / 2f)
                        drawCircle(color = Color.White, radius = (11.5f * zoom).coerceAtLeast(4f), center = mid)
                        drawCircle(color = RoseCoral, radius = (8.5f * zoom).coerceAtLeast(3f), center = mid)
                        drawCircle(color = Color.White, radius = (3.2f * zoom).coerceAtLeast(1.2f), center = mid)
                    }

                    val deps = block.unmarriedDependents
                    if (deps.isNotEmpty()) {
                        val depPositions = deps.mapNotNull { dep -> screenPosForPerson(dep.id) }
                        if (block.blockKind == FamilyBlockKind.SIBLING_HOUSEHOLD) {
                            // Unmarried sibling household horizontal tie rail
                            val allPos = listOf(posHeadA) + depPositions
                            val minX = allPos.minOf { it.x }
                            val maxX = allPos.maxOf { it.x }
                            val railY = allPos.minOf { it.y } - (splitCardHalfH + 22f) * zoom
                            if (maxX > minX) {
                                val sibPath = Path().apply {
                                    allPos.forEach { pt ->
                                        moveTo(pt.x, pt.y - splitCardHalfH * zoom)
                                        lineTo(pt.x, railY)
                                    }
                                    moveTo(minX, railY)
                                    lineTo(maxX, railY)
                                }
                                drawPath(
                                    path = sibPath,
                                    color = WarmGold.copy(alpha = 0.85f),
                                    style = railStroke
                                )
                                allPos.forEach { pt ->
                                    drawCircle(
                                        color = WarmGold,
                                        radius = (4.8f * zoom).coerceAtLeast(2f),
                                        center = Offset(pt.x, railY)
                                    )
                                    drawCircle(
                                        color = WarmGold,
                                        radius = (3.8f * zoom).coerceAtLeast(1.8f),
                                        center = Offset(pt.x, pt.y - splitCardHalfH * zoom)
                                    )
                                }
                            }
                        } else if (depPositions.isNotEmpty()) {
                            // Crisp Pedigree T-Rail centered in the corridor between parent bottom edge and child top edge
                            val stemX = if (posHeadB != null) (posHeadA.x + posHeadB.x) / 2f else posHeadA.x
                            val stemStartY = if (posHeadB != null) {
                                (posHeadA.y + posHeadB.y) / 2f
                            } else {
                                posHeadA.y + splitCardHalfH * zoom
                            }
                            val firstChildRowY = depPositions.minOf { it.y }
                            val parentGapBottom = ((posHeadA.y + (posHeadB?.y ?: posHeadA.y)) / 2f) + splitCardHalfH * zoom
                            val firstChildTop = firstChildRowY - splitCardHalfH * zoom
                            val railY = (parentGapBottom + firstChildTop) / 2f

                            val railMinX = minOf(stemX, depPositions.minOf { it.x })
                            val railMaxX = maxOf(stemX, depPositions.maxOf { it.x })

                            val treePath = Path().apply {
                                moveTo(stemX, stemStartY)
                                lineTo(stemX, railY)
                                moveTo(railMinX, railY)
                                lineTo(railMaxX, railY)
                                depPositions.forEach { childPt ->
                                    val childTopY = childPt.y - splitCardHalfH * zoom
                                    if (kotlin.math.abs(childPt.y - firstChildRowY) < 20f * zoom) {
                                        moveTo(childPt.x, railY)
                                        lineTo(childPt.x, childTopY)
                                    } else {
                                        val midDropY = railY + (childTopY - railY) * 0.55f
                                        moveTo(childPt.x, railY)
                                        cubicTo(
                                            childPt.x, midDropY,
                                            childPt.x, midDropY,
                                            childPt.x, childTopY
                                        )
                                    }
                                }
                            }
                            drawPath(
                                path = treePath,
                                color = HeritageNavy.copy(alpha = 0.85f),
                                style = railStroke
                            )
                            drawCircle(color = HeritageNavy, radius = (5.8f * zoom).coerceAtLeast(2.2f), center = Offset(stemX, railY))
                            depPositions.forEach { childPt ->
                                drawCircle(color = HeritageNavy, radius = (4.2f * zoom).coerceAtLeast(1.8f), center = Offset(childPt.x, railY))
                                drawCircle(color = HeritageNavy, radius = (3.8f * zoom).coerceAtLeast(1.6f), center = Offset(childPt.x, childPt.y - splitCardHalfH * zoom))
                            }
                        }
                    }
                }

                // 2B. Draw external / inter-block connections using precomputed visual metadata
                precomputedExternalEdges.forEach { edge ->
                    val rel = edge.rel
                    val sARaw = screenPosForPerson(rel.personAId) ?: return@forEach
                    val sB = screenPosForPerson(rel.personBId) ?: return@forEach
                    if (sARaw == sB) return@forEach

                    val blockA = edge.blockA
                    val sA = if (edge.useSplitCoupleMidpoint && blockA != null) {
                        val posA = screenPosForPerson(blockA.headPartnerA.id)
                        val posB = blockA.headPartnerB?.let { screenPosForPerson(it.id) }
                        if (posA != null && posB != null) {
                            val midX = (posA.x + posB.x) / 2f
                            val midY = (posA.y + posB.y) / 2f
                            if (blockA.unmarriedDependents.isNotEmpty() && blockA.blockKind != FamilyBlockKind.SIBLING_HOUSEHOLD) {
                                val firstChildY = blockA.unmarriedDependents.mapNotNull { screenPosForPerson(it.id)?.y }.minOrNull()
                                val railY = if (firstChildY != null) (midY + firstChildY) / 2f else midY
                                Offset(midX, railY)
                            } else {
                                Offset(midX, midY)
                            }
                        } else {
                            sARaw
                        }
                    } else {
                        sARaw
                    }

                    val isHighlighted = rel.id in highlightedEdgeIds
                    val baseColor = edge.baseColor
                    val strokeColor = if (isHighlighted) baseColor else baseColor.copy(alpha = 0.78f)
                    val strokeWidth = ((if (isHighlighted) 6.2f else 4.2f) * zoom).coerceAtLeast(1.8f)

                    val curvePath = Path().apply {
                        moveTo(sA.x, sA.y)
                        if (visualMode == VisualMode.TRADITIONAL_TREE) {
                            if (kotlin.math.abs(sA.y - sB.y) < 16f * zoom) {
                                // Arch cleanly above same-row cards instead of slicing straight across them
                                val archLift = maxOf(56f * zoom, kotlin.math.abs(sB.x - sA.x) * 0.18f)
                                val ctrlY = minOf(sA.y, sB.y) - archLift
                                quadraticTo((sA.x + sB.x) / 2f, ctrlY, sB.x, sB.y)
                            } else {
                                val midY = (sA.y + sB.y) / 2f
                                cubicTo(sA.x, midY, sB.x, midY, sB.x, sB.y)
                            }
                        } else {
                            val midX = (sA.x + sB.x) / 2f
                            val midY = (sA.y + sB.y) / 2f
                            val dx = sB.x - sA.x
                            val dy = sB.y - sA.y
                            quadraticTo(midX - dy * 0.14f, midY + dx * 0.14f, sB.x, sB.y)
                        }
                    }
                    drawStyledConnectionPath(
                        start = sA,
                        end = sB,
                        curvePath = curvePath,
                        color = strokeColor,
                        strokeWidth = strokeWidth,
                        lineStyle = edge.lineStyle,
                        zoom = zoom
                    )
                    drawCircle(
                        color = baseColor,
                        radius = ((if (isHighlighted) 5.5f else 4.0f) * zoom).coerceAtLeast(2f),
                        center = sA
                    )
                    drawCircle(
                        color = baseColor,
                        radius = ((if (isHighlighted) 5.5f else 4.0f) * zoom).coerceAtLeast(2f),
                        center = sB
                    )
                }
            }

            // Render Interactive Node Cards without reading zoom/panOffset in composition scope (60fps smooth)
            displayUnits.forEach { unit ->
                key(unit.unitId) {
                    when (unit) {
                        is FamilyDisplayUnit.Single -> {
                            val person = unit.person
                            val cardW = GraphMetrics.SingleCardW

                            val rels = relationsByPersonId[person.id].orEmpty()
                                .filter { it.kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION }
                            val primaryTitle = if (person.id == referencePersonId) "Self (Reference)"
                            else if (rels.size > 1) "${rels.first().displayTitle} (+${rels.size - 1})"
                            else rels.firstOrNull()?.displayTitle ?: "No Direct Connection"

                            val isRef = person.id == referencePersonId
                            val isHighlighted = person.id == highlightedPersonId
                            val isLinkSource = linkingSource?.unit?.unitId == unit.unitId
                            val isLinkTargetCandidate = linkingSource != null && !isLinkSource
                            val vitalAccent = if (person.living) LivingAccent else DeceasedAccent
                            val vitalSurface = if (person.living) LivingSurface else DeceasedSurface
                            val cardBorderColor = when {
                                isLinkSource -> VioletPlum
                                isLinkTargetCandidate -> HeritageNavy
                                else -> vitalAccent
                            }

                            val isNetworkHub = visualMode == VisualMode.NETWORK_GRAPH
                            Card(
                                shape = if (isNetworkHub) RoundedCornerShape(34.dp) else RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isNetworkHub) {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                                    } else {
                                        vitalSurface
                                    }
                                ),
                                border = BorderStroke(
                                    width = if (isLinkSource || isLinkTargetCandidate || isRef || isHighlighted) 2.5.dp else 1.6.dp,
                                    color = cardBorderColor
                                ),
                                modifier = Modifier
                                    .unboundedRequiredWidth(cardW)
                                    .graphicsLayer {
                                        val rawPos = renderedPositions[unit.unitId] ?: unitPositions[unit.unitId] ?: Offset.Zero
                                        val sx = rawPos.x * zoom + panOffset.x
                                        val sy = rawPos.y * zoom + panOffset.y
                                        transformOrigin = TransformOrigin(0f, 0f)
                                        scaleX = zoom
                                        scaleY = zoom
                                        translationX = sx - (size.width * zoom) / 2f
                                        translationY = sy - (size.height * zoom) / 2f
                                    }
                                    .testTag("graph_node_${person.id}")
                                    .worldDraggable(
                                        unitId = unit.unitId,
                                        zoomProvider = { zoom },
                                        canvasCoordsProvider = { canvasCoords },
                                        onDragStart = { draggingUnitId = unit.unitId },
                                        onDragDelta = { worldDelta -> handleUnitDragDelta(unit.unitId, worldDelta) },
                                        onDragFinished = {
                                            draggingUnitId = null
                                            applyOverlapResolution(splitSet = splitUnitIds, pinnedUnitId = unit.unitId)
                                        }
                                    )
                                    .clickable {
                                        val activeSource = linkingSource
                                        if (activeSource != null) {
                                            if (activeSource.unit.unitId == unit.unitId) {
                                                linkingSource = null
                                            } else {
                                                linkPairPending = activeSource to BlockLinkSelection(unit, person.id)
                                            }
                                        } else {
                                            onNodeClick(person)
                                        }
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        AvatarBadge(person = person, size = 20.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Text(
                                                    text = PersonNameDisambiguator.displayName(person, displayNameByPersonId),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontSize = 11.sp,
                                                    lineHeight = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (person.birthOrderRank > 0L) {
                                                    Surface(
                                                        color = vitalAccent.copy(alpha = 0.16f),
                                                        shape = RoundedCornerShape(5.dp)
                                                    ) {
                                                        Text(
                                                            text = "#${person.birthOrderRank}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = vitalAccent,
                                                            modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = primaryTitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                lineHeight = 11.5.sp,
                                                color = if (rels.size > 1) WarmGold else vitalAccent,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    BlockMilestoneDatesBadge(
                                        birthDate = person.birthDate,
                                        anniversaryDate = anniversaryByPersonId[person.id].orEmpty(),
                                        accentColor = vitalAccent
                                    )
                                    val personSubTrees = subTreesByPersonId[person.id].orEmpty()
                                    if (personSubTrees.isNotEmpty()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("graph_subtree_badge_${unit.unitId}")
                                                .clickable { onSubTreesBadgeClick(listOf(person), personSubTrees) }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.AccountTree,
                                                    contentDescription = "Sub-Trees",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(10.dp)
                                                )
                                                Text(
                                                    text = if (personSubTrees.size == 1) "1 Sub-Tree" else "${personSubTrees.size} Sub-Trees",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = when {
                                                isLinkSource -> "Source"
                                                isLinkTargetCandidate -> "Tap link"
                                                else -> "Profile →"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 9.sp,
                                            lineHeight = 11.sp,
                                            color = if (isLinkSource || isLinkTargetCandidate) cardBorderColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = if (isLinkSource || isLinkTargetCandidate) FontWeight.Bold else FontWeight.Normal,
                                            maxLines = 1
                                        )
                                        Surface(
                                            color = if (isLinkSource) VioletPlum else HeritageNavy.copy(alpha = 0.10f),
                                            shape = RoundedCornerShape(7.dp),
                                            modifier = Modifier
                                                .testTag("graph_link_from_${unit.unitId}")
                                                .clickable {
                                                    val activeSource = linkingSource
                                                    linkingSource = if (activeSource?.unit?.unitId == unit.unitId) null
                                                    else BlockLinkSelection(unit, person.id)
                                                }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Link,
                                                    contentDescription = "Link person block",
                                                    tint = if (isLinkSource) Color.White else HeritageNavy,
                                                    modifier = Modifier.size(10.dp)
                                                )
                                                Text(
                                                    text = if (isLinkSource) "Cancel" else "Link",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = if (isLinkSource) Color.White else HeritageNavy,
                                                    maxLines = 1
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        is FamilyDisplayUnit.FamilyBlock -> {
                            val unitId = unit.unitId
                            val isSplit = unitId in splitUnitIds
                            val containsRef = unit.contains(referencePersonId ?: "")
                            val containsHighlighted = unit.contains(highlightedPersonId ?: "")
                            val allDeceased = unit.members.all { !it.living }
                            val vitalBlockAccent = if (allDeceased) DeceasedAccent else LivingAccent
                            val vitalBlockSurface = if (allDeceased) DeceasedSurface else LivingSurface

                            if (!isSplit) {
                                val blockW = GraphMetrics.BlockCardW
                                val headA = unit.headPartnerA
                                val headB = unit.headPartnerB
                                val deps = unit.unmarriedDependents
                                val visibleAvatars = unit.members.take(3)
                                val extraCount = (unit.members.size - visibleAvatars.size).coerceAtLeast(0)

                                val headerText = if (headB != null) {
                                    val base = PersonNameDisambiguator.formatCoupleTitle(headA, headB, displayNameByPersonId)
                                    if (deps.isNotEmpty()) "$base (+${deps.size})" else base
                                } else {
                                    "${PersonNameDisambiguator.displayName(headA, displayNameByPersonId)}'s Family"
                                }

                                val subLabel = if (headB != null) {
                                    val labelA = if (headA.id == referencePersonId) "Self"
                                    else relationsByPersonId[headA.id]?.firstOrNull()?.displayTitle ?: "Partner"
                                    val labelB = if (headB.id == referencePersonId) "Self"
                                    else relationsByPersonId[headB.id]?.firstOrNull()?.displayTitle ?: "Spouse"
                                    if (deps.isNotEmpty()) "$labelA & $labelB • ${deps.size} unmarried"
                                    else "$labelA & $labelB"
                                } else {
                                    val headLabel = if (headA.id == referencePersonId) "Self"
                                    else relationsByPersonId[headA.id]?.firstOrNull()?.displayTitle ?: "Family"
                                    "$headLabel • ${unit.members.size} members"
                                }

                                val isLinkSource = linkingSource?.unit?.unitId == unitId
                                val isLinkTargetCandidate = linkingSource != null && !isLinkSource
                                val blockBorderColor = when {
                                    isLinkSource -> VioletPlum
                                    isLinkTargetCandidate -> HeritageNavy
                                    else -> vitalBlockAccent
                                }
                                val isNetworkHubBlock = visualMode == VisualMode.NETWORK_GRAPH
                                Card(
                                    shape = if (isNetworkHubBlock) RoundedCornerShape(38.dp) else RoundedCornerShape(16.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (isNetworkHubBlock) {
                                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                                        } else {
                                            vitalBlockSurface
                                        }
                                    ),
                                    border = BorderStroke(
                                        width = if (isLinkSource || isLinkTargetCandidate || containsRef || containsHighlighted) 2.5.dp else 1.6.dp,
                                        color = blockBorderColor
                                    ),
                                    modifier = Modifier
                                        .unboundedRequiredWidth(blockW)
                                        .graphicsLayer {
                                            val rawPos = renderedPositions[unitId] ?: unitPositions[unitId] ?: Offset.Zero
                                            val sx = rawPos.x * zoom + panOffset.x
                                            val sy = rawPos.y * zoom + panOffset.y
                                            transformOrigin = TransformOrigin(0f, 0f)
                                            scaleX = zoom
                                            scaleY = zoom
                                            translationX = sx - (size.width * zoom) / 2f
                                            translationY = sy - (size.height * zoom) / 2f
                                        }
                                        .testTag("graph_family_node_$unitId")
                                        .worldDraggable(
                                            unitId = unitId,
                                            zoomProvider = { zoom },
                                            canvasCoordsProvider = { canvasCoords },
                                            onDragStart = { draggingUnitId = unitId },
                                            onDragDelta = { worldDelta -> handleUnitDragDelta(unitId, worldDelta) },
                                            onDragFinished = {
                                                draggingUnitId = null
                                                applyOverlapResolution(splitSet = splitUnitIds, pinnedUnitId = unitId)
                                            }
                                        )
                                        .clickable {
                                            val activeSource = linkingSource
                                            if (activeSource != null) {
                                                if (activeSource.unit.unitId == unitId) {
                                                    linkingSource = null
                                                } else {
                                                    linkPairPending = activeSource to BlockLinkSelection(unit, headA.id)
                                                }
                                            } else {
                                                if (splitUnitIds.isEmpty()) {
                                                    preSplitPositions.clear()
                                                    preSplitPositions.putAll(unitPositions)
                                                    didManualDragWhileSplit = false
                                                }
                                                val nextSplit = splitUnitIds + unitId
                                                splitUnitIds = nextSplit
                                                applyOverlapResolution(splitSet = nextSplit, pinnedUnitId = unitId, animateNeighbors = true)
                                                frameExpandedUnitIfNeeded(unitId)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        val avatarStripW = when (visibleAvatars.size) {
                                            1 -> 22.dp
                                            2 -> 34.dp
                                            else -> if (extraCount > 0) 50.dp else 44.dp
                                        }
                                        Box(modifier = Modifier.width(avatarStripW), contentAlignment = Alignment.CenterStart) {
                                            visibleAvatars.forEachIndexed { idx, member ->
                                                AvatarBadge(
                                                    person = member,
                                                    size = 20.dp,
                                                    modifier = Modifier
                                                        .offset(x = (idx * 11).dp)
                                                        .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                                )
                                            }
                                            if (extraCount > 0) {
                                                Surface(
                                                    color = vitalBlockAccent,
                                                    shape = CircleShape,
                                                    modifier = Modifier
                                                        .offset(x = (visibleAvatars.size * 11).dp)
                                                        .size(17.dp)
                                                        .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = "+$extraCount",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 8.sp,
                                                            color = MaterialTheme.colorScheme.onPrimary,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.5.dp)) {
                                            Text(
                                                text = headerText,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontSize = 11.sp,
                                                lineHeight = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = subLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                lineHeight = 11.5.sp,
                                                color = vitalBlockAccent,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val blockDateFormat = LocalAppDateFormat.current
                                            val blockBirthSummary = listOfNotNull(
                                                headA.birthDate.trim().takeIf { it.isNotBlank() }?.let { DateFormatHelper.formatDate(it, blockDateFormat) },
                                                headB?.birthDate?.trim()?.takeIf { it.isNotBlank() }?.let { DateFormatHelper.formatDate(it, blockDateFormat) }
                                            ).joinToString(" & ")
                                            val blockAnniv = if (headB != null) {
                                                coupleAnniversaryByPair[minOf(headA.id, headB.id) to maxOf(headA.id, headB.id)].orEmpty()
                                            } else {
                                                anniversaryByPersonId[headA.id].orEmpty()
                                            }
                                            BlockMilestoneDatesBadge(
                                                birthDate = blockBirthSummary,
                                                anniversaryDate = blockAnniv,
                                                accentColor = vitalBlockAccent
                                            )
                                            val blockSubTrees = remember(unit.members, subTreesByPersonId) {
                                                unit.members.flatMap { m -> subTreesByPersonId[m.id].orEmpty() }.distinctBy { it.id }
                                            }
                                            if (blockSubTrees.isNotEmpty()) {
                                                val anchorMembers = unit.members.filter { m -> subTreesByPersonId[m.id].orEmpty().isNotEmpty() }
                                                    .ifEmpty { unit.members }
                                                Surface(
                                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                                                    shape = RoundedCornerShape(6.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("graph_subtree_badge_$unitId")
                                                        .clickable { onSubTreesBadgeClick(anchorMembers, blockSubTrees) }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.AccountTree,
                                                            contentDescription = "Sub-Trees",
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(10.dp)
                                                        )
                                                        Text(
                                                            text = if (blockSubTrees.size == 1) "1 Sub-Tree" else "${blockSubTrees.size} Sub-Trees",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    modifier = Modifier.weight(1f, fill = false)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.OpenInFull,
                                                        contentDescription = null,
                                                        tint = if (isLinkTargetCandidate) HeritageNavy else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(10.dp)
                                                    )
                                                    Text(
                                                        text = when {
                                                            isLinkSource -> "Source"
                                                            isLinkTargetCandidate -> "Tap link"
                                                            else -> "Split (${unit.members.size})"
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 9.sp,
                                                        color = if (isLinkTargetCandidate || isLinkSource) blockBorderColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        fontWeight = if (isLinkTargetCandidate || isLinkSource) FontWeight.Bold else FontWeight.Normal,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Surface(
                                                    color = if (isLinkSource) VioletPlum else HeritageNavy.copy(alpha = 0.10f),
                                                    shape = RoundedCornerShape(7.dp),
                                                    modifier = Modifier
                                                        .testTag("graph_link_from_$unitId")
                                                        .clickable {
                                                            val activeSource = linkingSource
                                                            linkingSource = if (activeSource?.unit?.unitId == unitId) null
                                                            else BlockLinkSelection(unit, headA.id)
                                                        }
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.5.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Link,
                                                            contentDescription = "Link family block",
                                                            tint = if (isLinkSource) Color.White else HeritageNavy,
                                                            modifier = Modifier.size(10.dp)
                                                        )
                                                        Text(
                                                            text = if (isLinkSource) "Cancel" else "Link",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isLinkSource) Color.White else HeritageNavy,
                                                            maxLines = 1
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                // SPLIT VIEW: Expand ALL members with uniform 1.68:1 card ratio inside exact Layer-1 enclosure
                                val splitLayout = splitLayoutsByUnitId[unitId]
                                val splitCardW = GraphMetrics.SplitCardW
                                val splitCardH = GraphMetrics.SplitCardH

                                unit.members.forEach { member ->
                                    key(member.id) {
                                        val relOffset = splitLayout?.memberOffsets?.get(member.id) ?: Offset.Zero
                                        val memberSubTrees = subTreesByPersonId[member.id].orEmpty()
                                        SplitGraphPersonCard(
                                            person = member,
                                            isReference = member.id == referencePersonId,
                                            relations = relationsByPersonId[member.id].orEmpty(),
                                            displayName = PersonNameDisambiguator.displayName(member, displayNameByPersonId),
                                            anniversaryDate = anniversaryByPersonId[member.id].orEmpty(),
                                            subTreeCount = memberSubTrees.size,
                                            onOpenSubTrees = { onSubTreesBadgeClick(listOf(member), memberSubTrees) },
                                            modifier = Modifier
                                                .unboundedRequiredSize(width = splitCardW, height = splitCardH)
                                                .graphicsLayer {
                                                    val rawPos = renderedPositions[unitId] ?: unitPositions[unitId] ?: Offset.Zero
                                                    val sx = rawPos.x * zoom + panOffset.x
                                                    val sy = rawPos.y * zoom + panOffset.y
                                                    transformOrigin = TransformOrigin(0f, 0f)
                                                    scaleX = zoom
                                                    scaleY = zoom
                                                    translationX = sx + relOffset.x * zoom - (size.width * zoom) / 2f
                                                    translationY = sy + relOffset.y * zoom - (size.height * zoom) / 2f
                                                }
                                                .testTag("graph_split_member_${unitId}_${member.id}")
                                                .worldDraggable(
                                                    unitId = unitId,
                                                    zoomProvider = { zoom },
                                                    canvasCoordsProvider = { canvasCoords },
                                                    onDragStart = { draggingUnitId = unitId },
                                                    onDragDelta = { worldDelta -> handleUnitDragDelta(unitId, worldDelta) },
                                                    onDragFinished = {
                                                        draggingUnitId = null
                                                        applyOverlapResolution(splitSet = splitUnitIds, pinnedUnitId = unitId)
                                                    }
                                                )
                                                .clickable {
                                                    val activeSource = linkingSource
                                                    if (activeSource != null) {
                                                        if (activeSource.unit.unitId == unitId && activeSource.preferredPersonId == member.id) {
                                                            linkingSource = null
                                                        } else {
                                                            linkPairPending = activeSource to BlockLinkSelection(unit, member.id)
                                                        }
                                                    } else {
                                                        onNodeClick(member)
                                                    }
                                                }
                                        )
                                    }
                                }

                                // Top Enclosure Header + Merge Button rendered cleanly inside the top header band of the box
                                if (splitLayout != null) {
                                    val minX = (splitLayout.memberOffsets.values.minOfOrNull { it.x } ?: 0f) - splitCardHalfW - boxPadX
                                    val maxX = (splitLayout.memberOffsets.values.maxOfOrNull { it.x } ?: 0f) + splitCardHalfW + boxPadX
                                    val minY = (splitLayout.memberOffsets.values.minOfOrNull { it.y } ?: 0f) - splitCardHalfH - boxHeaderPadTop
                                    val headerWpx = maxX - minX
                                    val midX = (minX + maxX) / 2f
                                    val headerTopY = minY + with(density) { 8.dp.toPx() }
                                    val headerW = with(density) { headerWpx.toDp() }
                                    val headB = unit.headPartnerB
                                    val headADisplay = PersonNameDisambiguator.displayName(unit.headPartnerA, displayNameByPersonId)
                                    val coupleHeader = if (headB != null) {
                                        PersonNameDisambiguator.formatCoupleTitle(unit.headPartnerA, headB, displayNameByPersonId)
                                    } else headADisplay
                                    val boxTitle = when (unit.blockKind) {
                                        FamilyBlockKind.MARRIED_COUPLE -> coupleHeader
                                        FamilyBlockKind.MARRIED_NUCLEAR_FAMILY -> "$coupleHeader • Children (${unit.unmarriedDependents.size})"
                                        FamilyBlockKind.SINGLE_PARENT_FAMILY -> "$headADisplay's Family • Children (${unit.unmarriedDependents.size})"
                                        FamilyBlockKind.SIBLING_HOUSEHOLD -> "Siblings (${unit.members.size})"
                                    }

                                    Row(
                                        modifier = Modifier
                                            .unboundedRequiredWidth(headerW)
                                            .graphicsLayer {
                                                val rawPos = renderedPositions[unitId] ?: unitPositions[unitId] ?: Offset.Zero
                                                val sx = rawPos.x * zoom + panOffset.x
                                                val sy = rawPos.y * zoom + panOffset.y
                                                transformOrigin = TransformOrigin(0f, 0f)
                                                scaleX = zoom
                                                scaleY = zoom
                                                translationX = sx + midX * zoom - (size.width * zoom) / 2f
                                                translationY = sy + headerTopY * zoom
                                            }
                                            .padding(horizontal = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                            shape = RoundedCornerShape(9.dp),
                                            border = BorderStroke(1.dp, HeritageNavy.copy(alpha = 0.22f)),
                                            modifier = Modifier.weight(1f, fill = false).padding(end = 6.dp)
                                        ) {
                                            Text(
                                                text = boxTitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = HeritageNavy,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                            )
                                        }
                                        val isSplitLinkSource = linkingSource?.unit?.unitId == unitId
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                color = if (isSplitLinkSource) VioletPlum else MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(1.4.dp, if (isSplitLinkSource) VioletPlum else HeritageNavy),
                                                modifier = Modifier
                                                    .testTag("graph_link_from_$unitId")
                                                    .clickable {
                                                        val activeSource = linkingSource
                                                        linkingSource = if (activeSource?.unit?.unitId == unitId) null
                                                        else BlockLinkSelection(unit, unit.headPartnerA.id)
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Link,
                                                        contentDescription = "Link this family block",
                                                        tint = if (isSplitLinkSource) Color.White else HeritageNavy,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Text(
                                                        text = if (isSplitLinkSource) "Cancel" else "Link",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        color = if (isSplitLinkSource) Color.White else HeritageNavy,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(14.dp),
                                                border = BorderStroke(1.4.dp, HeritageNavy),
                                                modifier = Modifier
                                                    .testTag("graph_merge_family_$unitId")
                                                    .clickable {
                                                        val nextSplit = splitUnitIds - unitId
                                                        splitUnitIds = nextSplit
                                                        if (nextSplit.isEmpty() && !didManualDragWhileSplit && preSplitPositions.isNotEmpty()) {
                                                            unitPositions.putAll(preSplitPositions)
                                                            preSplitPositions.clear()
                                                            syncRenderedPositions(animate = true)
                                                            resetToFit(animate = true)
                                                        } else {
                                                            applyOverlapResolution(splitSet = nextSplit, pinnedUnitId = nextSplit.firstOrNull(), animateNeighbors = true)
                                                        }
                                                    }
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Filled.CallMerge,
                                                        contentDescription = "Merge family block",
                                                        tint = HeritageNavy,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Text(
                                                        text = "Merge",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontSize = 10.sp,
                                                        color = HeritageNavy,
                                                        fontWeight = FontWeight.Bold,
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
                    }
                }
            }

            GraphZoomControlsBar(
                zoomProvider = { zoom },
                minZoom = minZoom,
                maxZoom = maxZoom,
                onZoomOut = {
                    zoomAt(
                        targetZoom = zoom / 1.25f,
                        pivot = Offset(widthPx / 2f, heightPx / 2f),
                        animate = true
                    )
                },
                onZoomIn = {
                    zoomAt(
                        targetZoom = zoom * 1.25f,
                        pivot = Offset(widthPx / 2f, heightPx / 2f),
                        animate = true
                    )
                },
                onResetFit = { resetToFit(animate = true) },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )

            // Active Two-Block Linking Mode Banner
            val activeLinkSrc = linkingSource
            if (activeLinkSrc != null) {
                val srcLabel = formatBlockSelectionLabel(activeLinkSrc, displayNameByPersonId)
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, VioletPlum),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 68.dp, start = 12.dp, end = 12.dp)
                        .fillMaxWidth()
                        .testTag("link_blocks_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Link,
                            contentDescription = null,
                            tint = VioletPlum,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Linking from: $srcLabel",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Tap any second block on the graph, or choose from list",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(
                            onClick = { linkPairPending = activeLinkSrc to null },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("link_mode_choose_list_button")
                        ) {
                            Text("Choose", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(
                            onClick = { linkingSource = null },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("cancel_link_mode_button")
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Cancel block linking")
                        }
                    }
                }
            }
        }
    }
    }

    val pendingLink = linkPairPending
    if (pendingLink != null) {
        LinkTwoBlocksDialog(
            sourceSelection = pendingLink.first,
            targetSelection = pendingLink.second,
            displayUnits = displayUnits,
            allPersons = allPersons,
            displayNameByPersonId = displayNameByPersonId,
            onDismiss = {
                linkPairPending = null
            },
            onConfirmLink = { aId, bId, type, bio, partnership, startDate, fwd, inv, sym, color, style, notes ->
                onCreateBlockRelationship(aId, bId, type, bio, partnership, startDate, fwd, inv, sym, color, style, notes)
                linkPairPending = null
                linkingSource = null
            },
            onSetNoDirectConnection = { aId, bId ->
                onSetNoDirectConnection(aId, bId)
                linkPairPending = null
                linkingSource = null
            }
        )
    }
}

private fun Modifier.unboundedRequiredSize(width: Dp, height: Dp): Modifier = layout { measurable, constraints ->
    val w = width.roundToPx().coerceAtLeast(1)
    val h = height.roundToPx().coerceAtLeast(1)
    val placeable = measurable.measure(Constraints.fixed(w, h))
    val reportedW = w.coerceIn(constraints.minWidth, constraints.maxWidth)
    val reportedH = h.coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(reportedW, reportedH) {
        placeable.place(0, 0)
    }
}

private fun Modifier.unboundedRequiredWidth(width: Dp): Modifier = layout { measurable, constraints ->
    val w = width.roundToPx().coerceAtLeast(1)
    val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
    val reportedW = w.coerceIn(constraints.minWidth, constraints.maxWidth)
    val reportedH = placeable.height.coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(reportedW, reportedH) {
        placeable.place(0, 0)
    }
}

private fun Modifier.worldDraggable(
    unitId: String,
    zoomProvider: () -> Float,
    canvasCoordsProvider: () -> LayoutCoordinates?,
    onDragStart: () -> Unit,
    onDragDelta: (Offset) -> Unit,
    onDragFinished: () -> Unit,
): Modifier = composed {
    var itemCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentOnStart by rememberUpdatedState(onDragStart)
    val currentOnDelta by rememberUpdatedState(onDragDelta)
    val currentOnFinished by rememberUpdatedState(onDragFinished)
    val currentZoomProvider by rememberUpdatedState(zoomProvider)
    val currentCanvasProvider by rememberUpdatedState(canvasCoordsProvider)

    this
        .onGloballyPositioned { itemCoords = it }
        .pointerInput(unitId) {
            var lastCanvasPos: Offset? = null
            detectDragGestures(
                onDragStart = { localOffset ->
                    currentOnStart()
                    val root = currentCanvasProvider()
                    val item = itemCoords
                    lastCanvasPos = if (root != null && item != null && root.isAttached && item.isAttached) {
                        root.localPositionOf(item, localOffset)
                    } else null
                },
                onDragEnd = {
                    lastCanvasPos = null
                    currentOnFinished()
                },
                onDragCancel = {
                    lastCanvasPos = null
                    currentOnFinished()
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    val z = currentZoomProvider().coerceAtLeast(0.1f)
                    val root = currentCanvasProvider()
                    val item = itemCoords
                    val screenDelta = if (root != null && item != null && root.isAttached && item.isAttached && lastCanvasPos != null) {
                        val curr = root.localPositionOf(item, change.position)
                        val delta = curr - lastCanvasPos!!
                        lastCanvasPos = curr
                        delta
                    } else {
                        dragAmount * z
                    }
                    currentOnDelta(screenDelta / z)
                }
            )
        }
}

@Composable
private fun GraphZoomControlsBar(
    zoomProvider: () -> Float,
    minZoom: Float,
    maxZoom: Float,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onResetFit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoomPercent by remember(zoomProvider) { derivedStateOf { (zoomProvider() * 100f).roundToInt() } }
    val canZoomOut by remember(zoomProvider, minZoom) { derivedStateOf { zoomProvider() > minZoom + 0.01f } }
    val canZoomIn by remember(zoomProvider, maxZoom) { derivedStateOf { zoomProvider() < maxZoom - 0.01f } }
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                enabled = canZoomOut,
                onClick = onZoomOut,
                modifier = Modifier.testTag("graph_zoom_out")
            ) {
                Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out")
            }
            Text(
                text = "$zoomPercent%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .testTag("graph_zoom_label")
            )
            IconButton(
                enabled = canZoomIn,
                onClick = onZoomIn,
                modifier = Modifier.testTag("graph_zoom_in")
            ) {
                Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in")
            }
            IconButton(
                onClick = onResetFit,
                modifier = Modifier.testTag("graph_zoom_reset")
            ) {
                Icon(Icons.Filled.CenterFocusStrong, contentDescription = "Fit & reset graph view")
            }
        }
    }
}

private fun computeFitTransform(
    displayUnits: List<FamilyDisplayUnit>,
    unitPositions: Map<String, Offset>,
    splitUnitIds: Set<String>,
    splitLayoutsByUnitId: Map<String, SplitBlockLayout>,
    widthPx: Float,
    heightPx: Float,
    density: Density,
    minZoom: Float,
    maxZoom: Float,
): Pair<Float, Offset> {
    if (displayUnits.isEmpty() || unitPositions.isEmpty() || widthPx <= 0f || heightPx <= 0f) {
        return 1f to Offset.Zero
    }

    val singleHalfW = with(density) { GraphMetrics.SingleCardHalfW.toPx() }
    val singleHalfH = with(density) { GraphMetrics.SingleCardHalfH.toPx() }
    val blockHalfW = with(density) { GraphMetrics.BlockCardHalfW.toPx() }
    val blockHalfH = with(density) { GraphMetrics.BlockCardHalfH.toPx() }
    val splitCardHalfW = with(density) { GraphMetrics.SplitCardHalfW.toPx() }
    val splitCardHalfH = with(density) { GraphMetrics.SplitCardHalfH.toPx() }
    val padX = with(density) { GraphMetrics.BoxPadX.toPx() }
    val headerPadTop = with(density) { GraphMetrics.BoxHeaderPadTop.toPx() }
    val padBottom = with(density) { GraphMetrics.BoxPadBottom.toPx() }

    var minWorldX = Float.POSITIVE_INFINITY
    var maxWorldX = Float.NEGATIVE_INFINITY
    var minWorldY = Float.POSITIVE_INFINITY
    var maxWorldY = Float.NEGATIVE_INFINITY

    displayUnits.forEach { unit ->
        val pos = unitPositions[unit.unitId] ?: return@forEach
        when (unit) {
            is FamilyDisplayUnit.Single -> {
                minWorldX = minOf(minWorldX, pos.x - singleHalfW)
                maxWorldX = maxOf(maxWorldX, pos.x + singleHalfW)
                minWorldY = minOf(minWorldY, pos.y - singleHalfH)
                maxWorldY = maxOf(maxWorldY, pos.y + singleHalfH)
            }
            is FamilyDisplayUnit.FamilyBlock -> {
                val splitLayout = if (unit.unitId in splitUnitIds) splitLayoutsByUnitId[unit.unitId] else null
                if (splitLayout != null && splitLayout.memberOffsets.isNotEmpty()) {
                    val relMinX = splitLayout.memberOffsets.values.minOf { it.x } - splitCardHalfW - padX
                    val relMaxX = splitLayout.memberOffsets.values.maxOf { it.x } + splitCardHalfW + padX
                    val relMinY = splitLayout.memberOffsets.values.minOf { it.y } - splitCardHalfH - headerPadTop
                    val relMaxY = splitLayout.memberOffsets.values.maxOf { it.y } + splitCardHalfH + padBottom
                    minWorldX = minOf(minWorldX, pos.x + relMinX)
                    maxWorldX = maxOf(maxWorldX, pos.x + relMaxX)
                    minWorldY = minOf(minWorldY, pos.y + relMinY)
                    maxWorldY = maxOf(maxWorldY, pos.y + relMaxY)
                } else {
                    minWorldX = minOf(minWorldX, pos.x - blockHalfW)
                    maxWorldX = maxOf(maxWorldX, pos.x + blockHalfW)
                    minWorldY = minOf(minWorldY, pos.y - blockHalfH)
                    maxWorldY = maxOf(maxWorldY, pos.y + blockHalfH)
                }
            }
        }
    }

    if (!minWorldX.isFinite() || !maxWorldX.isFinite() || !minWorldY.isFinite() || !maxWorldY.isFinite()) {
        return 1f to Offset.Zero
    }

    val contentW = (maxWorldX - minWorldX).coerceAtLeast(1f)
    val contentH = (maxWorldY - minWorldY).coerceAtLeast(1f)
    val sideMargin = with(density) { 28.dp.toPx() }
    val topMargin = with(density) { 64.dp.toPx() }
    val bottomMargin = with(density) { 28.dp.toPx() }
    val availW = (widthPx - sideMargin * 2f).coerceAtLeast(100f)
    val availH = (heightPx - topMargin - bottomMargin).coerceAtLeast(100f)

    val fitZoom = minOf(availW / contentW, availH / contentH, 1.0f).coerceIn(minZoom, maxZoom)
    val worldCenterX = (minWorldX + maxWorldX) / 2f
    val worldCenterY = (minWorldY + maxWorldY) / 2f
    val screenCenterX = widthPx / 2f
    val screenCenterY = topMargin + availH / 2f
    val fitPan = Offset(
        x = screenCenterX - worldCenterX * fitZoom,
        y = screenCenterY - worldCenterY * fitZoom
    )
    return fitZoom to fitPan
}

private data class PrecomputedGraphEdge(
    val rel: Relationship,
    val blockA: FamilyDisplayUnit.FamilyBlock?,
    val useSplitCoupleMidpoint: Boolean,
    val baseColor: Color,
    val lineStyle: EdgeLineStyle,
)

private data class SplitBlockLayout(
    val memberOffsets: Map<String, Offset>,
    val mergePillOffsetY: Float,
    val minLocalX: Float,
    val maxLocalX: Float,
    val minLocalY: Float,
    val maxLocalY: Float,
)

private fun computeSplitMemberOffsets(
    block: FamilyDisplayUnit.FamilyBlock,
    colGapPx: Float,
    rowGapPx: Float,
    mergeAboveRowPx: Float,
    cardHalfW: Float = 0f,
    cardHalfH: Float = 0f,
    boxPadX: Float = 0f,
    boxHeaderPadTop: Float = 0f,
    boxPadBottom: Float = 0f,
): SplitBlockLayout {
    fun childColsForCount(count: Int): Int = when {
        count <= 1 -> 1
        count == 2 -> 2
        count == 4 -> 2
        else -> 3
    }

    val orderedDependents = CoupleGroupingHelper.sortSiblingsByBirthOrder(block.unmarriedDependents)
    val rows: List<List<Person>> = when {
        block.isMarriedUnit && block.headPartnerB != null -> {
            val heads = listOf(block.headPartnerA, block.headPartnerB)
            if (orderedDependents.isEmpty()) {
                listOf(heads)
            } else {
                val childCols = childColsForCount(orderedDependents.size)
                listOf(heads) + orderedDependents.chunked(childCols)
            }
        }
        block.blockKind == FamilyBlockKind.SINGLE_PARENT_FAMILY -> {
            val childCols = childColsForCount(orderedDependents.size)
            listOf(listOf(block.headPartnerA)) + orderedDependents.chunked(childCols)
        }
        else -> {
            val orderedSiblings = CoupleGroupingHelper.sortSiblingsByBirthOrder(block.members)
            val cols = childColsForCount(orderedSiblings.size)
            orderedSiblings.chunked(cols)
        }
    }

    val offsets = mutableMapOf<String, Offset>()
    val firstRowY = -((rows.size - 1) * rowGapPx) / 2f
    var rawMinX = Float.POSITIVE_INFINITY
    var rawMaxX = Float.NEGATIVE_INFINITY
    var rawMinY = Float.POSITIVE_INFINITY
    var rawMaxY = Float.NEGATIVE_INFINITY
    rows.forEachIndexed { rowIdx, rowMembers ->
        val y = firstRowY + rowIdx * rowGapPx
        val startX = -((rowMembers.size - 1) * colGapPx) / 2f
        rowMembers.forEachIndexed { colIdx, person ->
            val x = startX + colIdx * colGapPx
            offsets[person.id] = Offset(x, y)
            if (x < rawMinX) rawMinX = x
            if (x > rawMaxX) rawMaxX = x
            if (y < rawMinY) rawMinY = y
            if (y > rawMaxY) rawMaxY = y
        }
    }
    if (offsets.isEmpty()) {
        rawMinX = 0f
        rawMaxX = 0f
        rawMinY = 0f
        rawMaxY = 0f
    }
    return SplitBlockLayout(
        memberOffsets = offsets,
        mergePillOffsetY = firstRowY - mergeAboveRowPx,
        minLocalX = rawMinX - cardHalfW - boxPadX,
        maxLocalX = rawMaxX + cardHalfW + boxPadX,
        minLocalY = rawMinY - cardHalfH - boxHeaderPadTop,
        maxLocalY = rawMaxY + cardHalfH + boxPadBottom
    )
}

@Composable
private fun BlockMilestoneDatesBadge(
    birthDate: String,
    anniversaryDate: String,
    accentColor: Color,
) {
    val dateFormat = LocalAppDateFormat.current
    val rawBirth = birthDate.trim()
    val b = if (rawBirth.isBlank() || rawBirth.contains(" & ")) {
        rawBirth
    } else {
        DateFormatHelper.formatDate(rawBirth, dateFormat)
    }
    val a = DateFormatHelper.formatDate(anniversaryDate, dateFormat)
    if (b.isBlank() && a.isBlank()) return
    val text = buildString {
        if (b.isNotBlank()) append("🎂 $b")
        if (a.isNotBlank()) {
            if (isNotEmpty()) append(" • ")
            append("💍 $a")
        }
    }
    Surface(
        color = accentColor.copy(alpha = 0.11f),
        shape = RoundedCornerShape(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            lineHeight = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = accentColor,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
        )
    }
}

@Composable
private fun SplitGraphPersonCard(
    person: Person,
    isReference: Boolean,
    relations: List<ResolvedRelation>,
    displayName: String = person.fullName,
    anniversaryDate: String = "",
    subTreeCount: Int = 0,
    onOpenSubTrees: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val activeRelations = relations.filter { it.kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION }
    val primaryRel = if (isReference) "Self (Reference)"
    else if (activeRelations.size > 1) "${activeRelations.first().displayTitle} (+${activeRelations.size - 1})"
    else relsTitleOrDefault(activeRelations)

    val vitalAccent = if (person.living) LivingAccent else DeceasedAccent
    val vitalSurface = if (person.living) LivingSurface else DeceasedSurface

    val detailsLine = listOfNotNull(
        person.genderEnum.displayLabel.takeIf { person.genderEnum != Gender.UNKNOWN },
        if (person.living) "Alive" else "Deceased"
    ).joinToString(" • ")

    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = vitalSurface),
        border = BorderStroke(if (isReference) 2.2.dp else 1.5.dp, vitalAccent),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                AvatarBadge(person = person, size = 20.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 11.sp,
                            lineHeight = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (person.birthOrderRank > 0L) {
                            Surface(
                                color = vitalAccent.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(5.dp)
                            ) {
                                Text(
                                    text = "#${person.birthOrderRank}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = vitalAccent,
                                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 0.5.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = primaryRel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        lineHeight = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (activeRelations.size > 1) WarmGold else vitalAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (person.birthDate.isNotBlank() || anniversaryDate.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                BlockMilestoneDatesBadge(
                    birthDate = person.birthDate,
                    anniversaryDate = anniversaryDate,
                    accentColor = vitalAccent
                )
            }
            if (subTreeCount > 0) {
                Spacer(Modifier.height(2.dp))
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("graph_split_subtree_badge_${person.id}")
                        .clickable { onOpenSubTrees() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AccountTree,
                            contentDescription = "Sub-Trees",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(9.dp)
                        )
                        Text(
                            text = if (subTreeCount == 1) "Sub-Tree (1)" else "Sub-Trees ($subTreeCount)",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = detailsLine,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false).padding(end = 3.dp)
                )
                Text(
                    text = "Profile →",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    lineHeight = 11.sp,
                    color = vitalAccent,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }
    }
}

private fun relsTitleOrDefault(relations: List<ResolvedRelation>): String =
    relations.firstOrNull { it.kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION }?.displayTitle ?: "No Direct Connection"

private fun formatBlockSelectionLabel(
    selection: BlockLinkSelection,
    displayNameByPersonId: Map<String, String>,
): String {
    val preferred = selection.preferredPersonId?.let { pid ->
        selection.unit.members.firstOrNull { it.id == pid }
    }
    if (preferred != null && selection.unit is FamilyDisplayUnit.Single) {
        return PersonNameDisambiguator.displayName(preferred, displayNameByPersonId)
    }
    return when (val u = selection.unit) {
        is FamilyDisplayUnit.Single -> PersonNameDisambiguator.displayName(u.person, displayNameByPersonId)
        is FamilyDisplayUnit.FamilyBlock -> {
            val headB = u.headPartnerB
            if (headB != null) PersonNameDisambiguator.formatCoupleTitle(u.headPartnerA, headB, displayNameByPersonId)
            else "${PersonNameDisambiguator.displayName(u.headPartnerA, displayNameByPersonId)}'s Family"
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LinkTwoBlocksDialog(
    sourceSelection: BlockLinkSelection,
    targetSelection: BlockLinkSelection?,
    displayUnits: List<FamilyDisplayUnit>,
    allPersons: List<Person>,
    displayNameByPersonId: Map<String, String>,
    onDismiss: () -> Unit,
    onConfirmLink: (
        personAId: String,
        personBId: String,
        type: RelationshipType,
        biologicalStatus: BiologicalStatus,
        partnershipStatus: PartnershipStatus,
        startDate: String,
        customForwardLabel: String,
        customInverseLabel: String,
        symmetric: Boolean,
        colorToken: EdgeColorToken,
        lineStyle: EdgeLineStyle,
        notes: String,
    ) -> Unit,
    onSetNoDirectConnection: (String, String) -> Unit = { _, _ -> },
) {
    val sourceMembers = sourceSelection.unit.members
    var personAId by remember(sourceSelection) {
        mutableStateOf(
            sourceSelection.preferredPersonId?.takeIf { id -> sourceMembers.any { it.id == id } }
                ?: sourceMembers.firstOrNull()?.id.orEmpty()
        )
    }

    val initialTargetUnit = targetSelection?.unit ?: displayUnits.firstOrNull { it.unitId != sourceSelection.unit.unitId }
    var selectedTargetUnitId by remember(targetSelection, displayUnits) {
        mutableStateOf(initialTargetUnit?.unitId.orEmpty())
    }
    val selectedTargetUnit = displayUnits.firstOrNull { it.unitId == selectedTargetUnitId }
    val targetCandidatePersons = remember(selectedTargetUnit, allPersons, personAId) {
        (selectedTargetUnit?.members ?: allPersons).filter { it.id != personAId }
    }
    var personBId by remember(selectedTargetUnitId, targetSelection) {
        mutableStateOf(
            targetSelection?.preferredPersonId?.takeIf { id -> id != personAId }
                ?: targetCandidatePersons.firstOrNull()?.id.orEmpty()
        )
    }
    var expTargetBlock by remember { mutableStateOf(false) }

    var noDirectConnection by remember { mutableStateOf(false) }
    var relType by remember { mutableStateOf(RelationshipType.PARTNERSHIP) }
    var parentIsA by remember { mutableStateOf(true) }
    var bioStatus by remember { mutableStateOf(BiologicalStatus.BIOLOGICAL) }
    var partnershipStatus by remember { mutableStateOf(PartnershipStatus.MARRIED) }
    var forwardLabel by remember { mutableStateOf("") }
    var inverseLabel by remember { mutableStateOf("") }
    var symmetric by remember { mutableStateOf(false) }
    var colorToken by remember { mutableStateOf(EdgeColorToken.PURPLE) }
    var lineStyle by remember { mutableStateOf(EdgeLineStyle.SOLID) }
    var startDate by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val personMap = remember(allPersons) { allPersons.associateBy { it.id } }
    val personA = personMap[personAId]
    val personB = personMap[personBId]

    val previewNames = remember(personA, personB, noDirectConnection, relType, parentIsA, bioStatus, partnershipStatus, forwardLabel, inverseLabel, symmetric) {
        if (personA == null || personB == null) {
            "Select two people to preview relation names"
        } else if (noDirectConnection) {
            "No Direct Connection — Both blocks remain separate with no link line (removes any direct link between them)."
        } else {
            val bioMod = when (bioStatus) {
                BiologicalStatus.ADOPTIVE -> "Adoptive "
                BiologicalStatus.STEP -> "Step-"
                BiologicalStatus.FOSTER -> "Foster "
                else -> ""
            }
            when (relType) {
                RelationshipType.PARTNERSHIP -> {
                    val pPref = when (partnershipStatus) {
                        PartnershipStatus.DIVORCED -> "Former "
                        PartnershipStatus.SEPARATED -> "Separated "
                        PartnershipStatus.WIDOWED -> "Late "
                        else -> ""
                    }
                    val aRole = pPref + when (personB.genderEnum) {
                        Gender.FEMALE -> "Wife"
                        Gender.MALE -> "Husband"
                        else -> "Spouse"
                    }
                    val bRole = pPref + when (personA.genderEnum) {
                        Gender.FEMALE -> "Wife"
                        Gender.MALE -> "Husband"
                        else -> "Spouse"
                    }
                    "${personA.fullName} → ${personB.fullName}: $aRole • ${personB.fullName} → ${personA.fullName}: $bRole"
                }
                RelationshipType.PARENT_CHILD -> {
                    val parent = if (parentIsA) personA else personB
                    val child = if (parentIsA) personB else personA
                    val childLabel = bioMod + when (child.genderEnum) {
                        Gender.FEMALE -> "Daughter"
                        Gender.MALE -> "Son"
                        else -> "Child"
                    }
                    val parentLabel = bioMod + when (parent.genderEnum) {
                        Gender.FEMALE -> "Mother"
                        Gender.MALE -> "Father"
                        else -> "Parent"
                    }
                    "${parent.fullName} → ${child.fullName}: $childLabel • ${child.fullName} → ${parent.fullName}: $parentLabel"
                }
                RelationshipType.SIBLING_FALLBACK -> {
                    val sMod = if (bioStatus == BiologicalStatus.STEP) "Step-" else ""
                    val bLabel = sMod + when (personB.genderEnum) {
                        Gender.FEMALE -> "Sister"
                        Gender.MALE -> "Brother"
                        else -> "Sibling"
                    }
                    val aLabel = sMod + when (personA.genderEnum) {
                        Gender.FEMALE -> "Sister"
                        Gender.MALE -> "Brother"
                        else -> "Sibling"
                    }
                    "${personA.fullName} → ${personB.fullName}: $bLabel • ${personB.fullName} → ${personA.fullName}: $aLabel"
                }
                RelationshipType.GUARDIANSHIP -> {
                    val guardian = if (parentIsA) personA else personB
                    val ward = if (parentIsA) personB else personA
                    val wLbl = when (ward.genderEnum) {
                        Gender.FEMALE -> "Female Ward"
                        Gender.MALE -> "Male Ward"
                        else -> "Ward"
                    }
                    val gLbl = when (guardian.genderEnum) {
                        Gender.FEMALE -> "Female Guardian"
                        Gender.MALE -> "Male Guardian"
                        else -> "Guardian"
                    }
                    "${guardian.fullName} → ${ward.fullName}: $wLbl • ${ward.fullName} → ${guardian.fullName}: $gLbl"
                }
                RelationshipType.CUSTOM -> {
                    val fwd = forwardLabel.trim().ifBlank { "Custom Relation" }
                    val inv = if (symmetric) fwd else inverseLabel.trim().ifBlank { fwd }
                    "${personA.fullName} → ${personB.fullName}: $fwd • ${personB.fullName} → ${personA.fullName}: $inv"
                }
            }
        }
    }

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Link Two Blocks") },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = adaptiveMetrics.dialogMaxBodyHeight),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Block 1 section
                item {
                    Text(
                        text = "Block 1 (${formatBlockSelectionLabel(sourceSelection, displayNameByPersonId)}):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        sourceMembers.forEach { m ->
                            FilterChip(
                                selected = personAId == m.id,
                                onClick = {
                                    personAId = m.id
                                    if (personBId == m.id) {
                                        personBId = targetCandidatePersons.firstOrNull { it.id != m.id }?.id.orEmpty()
                                    }
                                },
                                label = { Text(PersonNameDisambiguator.displayName(m, displayNameByPersonId)) }
                            )
                        }
                    }
                }

                // Block 2 section
                item {
                    Text(
                        text = "Block 2 (Target):",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(4.dp))
                    val targetUnits = displayUnits.filter { it.unitId != sourceSelection.unit.unitId || it.members.size > 1 }
                    ExposedDropdownMenuBox(
                        expanded = expTargetBlock,
                        onExpandedChange = { expTargetBlock = it }
                    ) {
                        val currentUnitLabel = selectedTargetUnit?.let {
                            formatBlockSelectionLabel(BlockLinkSelection(it), displayNameByPersonId)
                        } ?: "Select Block 2"
                        OutlinedTextField(
                            value = currentUnitLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Target Block") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expTargetBlock) },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                                .testTag("link_target_block_dropdown")
                        )
                        ExposedDropdownMenu(expanded = expTargetBlock, onDismissRequest = { expTargetBlock = false }) {
                            targetUnits.forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(formatBlockSelectionLabel(BlockLinkSelection(u), displayNameByPersonId)) },
                                    onClick = {
                                        selectedTargetUnitId = u.unitId
                                        personBId = u.members.firstOrNull { it.id != personAId }?.id.orEmpty()
                                        expTargetBlock = false
                                    }
                                )
                            }
                        }
                    }
                    if (targetCandidatePersons.isNotEmpty()) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            targetCandidatePersons.forEach { m ->
                                FilterChip(
                                    selected = personBId == m.id,
                                    onClick = { personBId = m.id },
                                    label = { Text(PersonNameDisambiguator.displayName(m, displayNameByPersonId)) }
                                )
                            }
                        }
                    }
                }

                // Link / Relation option selector
                item {
                    Text("Relationship Option:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = noDirectConnection,
                            onClick = { noDirectConnection = true },
                            label = { Text("No Direct Connection") },
                            modifier = Modifier.testTag("link_option_NO_DIRECT_CONNECTION")
                        )
                        listOf(
                            RelationshipType.PARTNERSHIP to "Marriage / Spouse",
                            RelationshipType.PARENT_CHILD to "Parent → Child",
                            RelationshipType.SIBLING_FALLBACK to "Sibling",
                            RelationshipType.GUARDIANSHIP to "Guardian / Ward",
                            RelationshipType.CUSTOM to "Custom Name"
                        ).forEach { (rt, label) ->
                            FilterChip(
                                selected = !noDirectConnection && relType == rt,
                                onClick = {
                                    noDirectConnection = false
                                    relType = rt
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag("link_option_${rt.name}")
                            )
                        }
                    }
                }

                // Direction swap for directional relations
                if (!noDirectConnection && (relType == RelationshipType.PARENT_CHILD || relType == RelationshipType.GUARDIANSHIP)) {
                    item {
                        val nameA = personA?.fullName ?: "Person A"
                        val nameB = personB?.fullName ?: "Person B"
                        val roleWord = if (relType == RelationshipType.PARENT_CHILD) "Parent" else "Guardian"
                        OutlinedButton(
                            onClick = { parentIsA = !parentIsA },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (parentIsA) "$nameA is $roleWord of $nameB (Tap to swap)"
                                else "$nameB is $roleWord of $nameA (Tap to swap)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (!noDirectConnection && relType == RelationshipType.PARTNERSHIP) {
                    item {
                        Text("Relation Status:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PartnershipStatus.entries.filter { it != PartnershipStatus.NONE }.forEach { ps ->
                                FilterChip(
                                    selected = partnershipStatus == ps,
                                    onClick = { partnershipStatus = ps },
                                    label = { Text(ps.displayLabel) }
                                )
                            }
                        }
                    }
                }

                if (!noDirectConnection && (relType == RelationshipType.PARENT_CHILD || relType == RelationshipType.SIBLING_FALLBACK)) {
                    item {
                        Text("Biological / Legal Status:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            BiologicalStatus.entries.forEach { b ->
                                FilterChip(
                                    selected = bioStatus == b,
                                    onClick = { bioStatus = b },
                                    label = { Text(b.displayLabel) }
                                )
                            }
                        }
                    }
                }

                if (!noDirectConnection && relType == RelationshipType.CUSTOM) {
                    item {
                        Text("Friend & Custom Presets:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple("Friend", "Friend", true),
                                Triple("Best Friend", "Best Friend", true),
                                Triple("Distant Relative", "Distant Relative", true),
                                Triple("Classmate", "Classmate", true),
                                Triple("Colleague", "Colleague", true),
                                Triple("Godparent", "Godchild", false)
                            ).forEach { (fwd, inv, symVal) ->
                                FilterChip(
                                    selected = forwardLabel.equals(fwd, ignoreCase = true),
                                    onClick = {
                                        forwardLabel = fwd
                                        inverseLabel = inv
                                        symmetric = symVal
                                    },
                                    label = { Text(fwd) }
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = forwardLabel,
                            onValueChange = { forwardLabel = it },
                            label = { Text("Relation Name (A → B) *") },
                            placeholder = { Text("e.g. Friend, Distant Relative, Godfather") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("link_custom_forward_input")
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Same name both ways", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = symmetric, onCheckedChange = { symmetric = it })
                        }
                        if (!symmetric) {
                            OutlinedTextField(
                                value = inverseLabel,
                                onValueChange = { inverseLabel = it },
                                label = { Text("Reverse Name (B → A)") },
                                placeholder = { Text("e.g. Godchild, Mentee") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("link_custom_inverse_input")
                            )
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("Preview:", style = MaterialTheme.typography.labelSmall)
                            ConnectionStylePreviewLine(color = Color(colorToken.hex), lineStyle = lineStyle)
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

                // Live Relation Name Preview
                item {
                    Surface(
                        color = HeritageNavy.copy(alpha = 0.07f),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, HeritageNavy.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Relation Name Preview:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = HeritageNavy
                            )
                            Text(
                                text = previewNames,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                if (!noDirectConnection) {
                    item {
                        val linkDateFormat = LocalAppDateFormat.current
                        OutlinedTextField(
                            value = startDate,
                            onValueChange = { startDate = it },
                            label = {
                                Text(
                                    if (relType == RelationshipType.PARTNERSHIP && partnershipStatus == PartnershipStatus.MARRIED) {
                                        "Married Date (optional, ${linkDateFormat.patternLabel})"
                                    } else {
                                        "Date / Year (optional, ${linkDateFormat.patternLabel})"
                                    }
                                )
                            },
                            placeholder = { Text("e.g. ${linkDateFormat.example}") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("link_blocks_date_input")
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Notes / Details (optional)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            val linkSaveDateFormat = LocalAppDateFormat.current
            val isValid = personAId.isNotBlank() &&
                personBId.isNotBlank() &&
                personAId != personBId &&
                (noDirectConnection || relType != RelationshipType.CUSTOM || forwardLabel.isNotBlank())
            Button(
                enabled = isValid,
                onClick = {
                    if (noDirectConnection) {
                        onSetNoDirectConnection(personAId, personBId)
                    } else {
                        val effectiveA = if ((relType == RelationshipType.PARENT_CHILD || relType == RelationshipType.GUARDIANSHIP) && !parentIsA) {
                            personBId
                        } else {
                            personAId
                        }
                        val effectiveB = if (effectiveA == personAId) personBId else personAId
                        onConfirmLink(
                            effectiveA,
                            effectiveB,
                            relType,
                            if (relType == RelationshipType.CUSTOM) BiologicalStatus.SOCIAL else bioStatus,
                            if (relType == RelationshipType.PARTNERSHIP) partnershipStatus else PartnershipStatus.NONE,
                            DateFormatHelper.normalizeForStorage(startDate, linkSaveDateFormat),
                            forwardLabel.trim(),
                            if (symmetric) forwardLabel.trim() else inverseLabel.trim().ifBlank { forwardLabel.trim() },
                            symmetric,
                            colorToken,
                            lineStyle,
                            notes.trim()
                        )
                    }
                },
                modifier = Modifier.testTag("confirm_link_blocks_button")
            ) {
                Text(if (noDirectConnection) "Set No Direct Connection" else "Create Link")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
