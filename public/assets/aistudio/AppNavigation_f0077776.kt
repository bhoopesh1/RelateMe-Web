package com.example.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.UiState
import com.example.domain.model.BiologicalStatus
import com.example.domain.model.EdgeColorToken
import com.example.domain.model.EdgeLineStyle
import com.example.domain.model.FamilyTree
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import com.example.domain.model.TreeViewMode
import com.example.ui.components.CreateAlternateSpaceDialog
import com.example.ui.components.SpacesManagerDialog
import com.example.ui.screens.AddOrEditPersonDialog
import com.example.ui.screens.CreateFamilyTreeDialog
import com.example.ui.screens.CustomRelationBuilderDialog
import com.example.ui.screens.DescribeRelativeDialog
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.EditFamilySpaceDialog
import com.example.ui.screens.EditFamilyTreeDialog
import com.example.ui.screens.EditRelationshipDialog
import com.example.ui.screens.EventsAndMemoriesScreen
import com.example.ui.screens.FamilyTreesScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.PersonProfileScreen
import com.example.ui.screens.ProfileAndSettingsScreen
import com.example.ui.theme.AdaptiveScreenMetrics
import com.example.ui.theme.LocalAdaptiveScreenMetrics
import com.example.ui.components.LanSyncDashboardDialog
import com.example.ui.components.MasterReviewDialog
import com.example.ui.viewmodel.RelateYouViewModel
import com.example.ui.viewmodel.WorkspaceData

enum class MainTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    TREES("trees", "Trees", Icons.Filled.AccountTree, Icons.Outlined.AccountTree),
    DISCOVER("discover", "Discover", Icons.Filled.Search, Icons.Outlined.Search),
    EVENTS("events", "Events", Icons.Filled.Cake, Icons.Outlined.Cake),
    PROFILE("profile", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun RelateYouAppShell(
    viewModel: RelateYouViewModel,
    onSignOut: () -> Unit,
    onSignInToSync: () -> Unit = {},
    onLockAppNow: () -> Unit = {},
    onRetryBootstrap: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.workspaceState.collectAsStateWithLifecycle()
    val prefs by viewModel.localPrefs.collectAsStateWithLifecycle()
    val treeViewMode by viewModel.treeViewMode.collectAsStateWithLifecycle()
    val visualMode by viewModel.visualMode.collectAsStateWithLifecycle()
    val selectedPersonId by viewModel.selectedPersonId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val nlLoading by viewModel.nlParsingLoading.collectAsStateWithLifecycle()
    val proposedChanges by viewModel.proposedChanges.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val exportJsonOutput by viewModel.exportJsonOutput.collectAsStateWithLifecycle()
    val importPreview by viewModel.importPreview.collectAsStateWithLifecycle()
    val lastInviteSecret by viewModel.lastInviteSecret.collectAsStateWithLifecycle()
    val lanSyncState by viewModel.lanSyncState.collectAsStateWithLifecycle()

    var currentTab by rememberSaveable { mutableStateOf(MainTab.HOME) }
    var showCreateTree by remember { mutableStateOf(false) }
    var createTreeAnchorPerson by remember { mutableStateOf<Person?>(null) }
    var showEditFamilySpace by remember { mutableStateOf(false) }
    var editingTree by remember { mutableStateOf<FamilyTree?>(null) }
    var editingRelationship by remember { mutableStateOf<Relationship?>(null) }
    var showAddEditPerson by remember { mutableStateOf(false) }
    var editingPerson by remember { mutableStateOf<Person?>(null) }
    var addRelativeTargetPersonId by remember { mutableStateOf<String?>(null) }
    var addRelativeDefaultRole by remember { mutableStateOf("CHILD_OF") }
    var showDescribeRelative by remember { mutableStateOf(false) }
    var showCustomRelation by remember { mutableStateOf(false) }
    var customRelationInitialPair by remember { mutableStateOf<Pair<String?, String?>>(null to null) }
    var showSpacesManager by remember { mutableStateOf(false) }
    var showCreateAlternateSpace by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val adaptiveMetrics = remember(maxWidth, maxHeight) {
            AdaptiveScreenMetrics(
                isCompactWidth = maxWidth < 380.dp,
                isMediumOrExpanded = maxWidth >= 600.dp,
                dialogMaxBodyHeight = (maxHeight * 0.56f).coerceIn(180.dp, 460.dp),
                dialogMaxWidth = if (maxWidth >= 600.dp) 560.dp else (maxWidth - 24.dp).coerceAtLeast(280.dp)
            )
        }
        CompositionLocalProvider(LocalAdaptiveScreenMetrics provides adaptiveMetrics) {
    when (val current = state) {
        UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.size(12.dp))
                    Text("Loading Relate-Me workspace...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = current.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.size(16.dp))
                    Button(onClick = onRetryBootstrap) { Text("Retry") }
                }
            }
        }

        is UiState.Success -> {
            val data: WorkspaceData = current.data
            val selectedPerson = selectedPersonId?.let { id -> data.persons.firstOrNull { it.id == id } }

            AnimatedContent(
                targetState = selectedPerson?.id,
                transitionSpec = {
                    fadeIn(animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(animationSpec = tween(durationMillis = 90, easing = FastOutSlowInEasing))
                },
                label = "profile_or_shell_transition"
            ) { targetPersonId ->
                val targetPerson = targetPersonId?.let { id -> data.persons.firstOrNull { it.id == id } }
                if (targetPerson != null) {
                    PersonProfileScreen(
                        person = targetPerson,
                        data = data,
                        onBack = { viewModel.selectPerson(null) },
                    onEditPerson = { p ->
                        editingPerson = p
                        addRelativeTargetPersonId = null
                        showAddEditPerson = true
                    },
                    onSetAsReference = { pid -> viewModel.switchReferencePerson(pid) },
                    onAddAnotherRelation = { targetId ->
                        customRelationInitialPair = data.referencePerson?.id to targetId
                        showCustomRelation = true
                    },
                    onAddDirectRelative = { targetPersonId, defaultRole ->
                        editingPerson = null
                        addRelativeTargetPersonId = targetPersonId
                        addRelativeDefaultRole = defaultRole
                        showAddEditPerson = true
                    },
                    onUpdateBirthOrderRank = { p, newRank ->
                        viewModel.updatePersonBirthOrderRank(p, newRank)
                    },
                    onCreateNewFamilyTreeForPerson = { p ->
                        createTreeAnchorPerson = p
                        showCreateTree = true
                    },
                    onEditTreeDetails = { tree -> editingTree = tree },
                    onViewPersonTree = { targetTreeId, personId ->
                        viewModel.selectPerson(null)
                        if (targetTreeId != null) {
                            viewModel.setTreeViewMode(TreeViewMode.SINGLE_BRANCH)
                            viewModel.switchActiveTree(targetTreeId)
                        } else {
                            viewModel.setTreeViewMode(TreeViewMode.FULL_NETWORK)
                            viewModel.switchReferencePerson(personId)
                        }
                        currentTab = MainTab.TREES
                    },
                    onOpenPerson = { pid -> viewModel.selectPerson(pid) },
                    onEditRelationship = { rel -> editingRelationship = rel },
                    onDeleteRelationship = { relId -> viewModel.deleteRelationship(relId) },
                    onLinkToTree = { tree, pid -> viewModel.addExistingPersonToTree(tree, pid) },
                    onPreviewDeletion = { pid -> viewModel.previewDeletion(pid) },
                    onConfirmDeletePerson = { pid -> viewModel.deletePersonSafely(pid) },
                    defaultCallingLanguage = prefs.secondaryLanguage,
                    onSaveCustomCallingName = viewModel::saveCustomCallingName,
                    onDeleteCustomCallingName = viewModel::deleteCustomCallingName,
                    onSaveCloseOne = viewModel::saveCloseOne,
                    onUpdatePersonPhoto = viewModel::updatePersonPhoto,
                    onSavePersonMemory = viewModel::savePersonMemory,
                    onUpdatePersonMemory = viewModel::updatePersonMemory,
                    onDeleteMemory = viewModel::deleteMemory
                )
            } else {
                val useNavRail = adaptiveMetrics.isMediumOrExpanded

                Scaffold(
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useNavRail) {
                                Column {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                        thickness = 0.75.dp
                                    )
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 2.dp,
                                        windowInsets = NavigationBarDefaults.windowInsets
                                    ) {
                                        MainTab.entries.forEach { tab ->
                                            val isSelected = currentTab == tab
                                            NavigationBarItem(
                                                selected = isSelected,
                                                onClick = { currentTab = tab },
                                                icon = {
                                                    Icon(
                                                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                                        contentDescription = tab.label
                                                    )
                                                },
                                                label = {
                                                    Text(
                                                        tab.label,
                                                        maxLines = 1,
                                                        softWrap = false,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                },
                                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useNavRail) {
                                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                    MainTab.entries.forEach { tab ->
                                        val isSelected = currentTab == tab
                                        NavigationRailItem(
                                            selected = isSelected,
                                            onClick = { currentTab = tab },
                                            icon = {
                                                Icon(
                                                    imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label
                                                )
                                            },
                                            label = { Text(tab.label, maxLines = 1, softWrap = false) },
                                            modifier = Modifier.testTag("rail_tab_${tab.route}")
                                        )
                                    }
                                }
                                VerticalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                    thickness = 0.75.dp
                                )
                            }

                            val tabStateHolder = rememberSaveableStateHolder()
                            Crossfade(
                                targetState = currentTab,
                                animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
                                label = "main_tab_crossfade",
                                modifier = Modifier.weight(1f).fillMaxSize()
                            ) { activeTab ->
                                tabStateHolder.SaveableStateProvider(activeTab.route) {
                                    when (activeTab) {
                                    MainTab.HOME -> HomeDashboardScreen(
                                        data = data,
                                        primaryLang = prefs.primaryLanguage,
                                        secondaryLang = prefs.secondaryLanguage,
                                        includeHiddenForSelf = prefs.includeHiddenForSelf,
                                        onSwitchTree = viewModel::switchActiveTree,
                                        onCreateTreeClick = {
                                            createTreeAnchorPerson = null
                                            showCreateTree = true
                                        },
                                        onEditFamilySpaceClick = { showEditFamilySpace = true },
                                        onEditTreeClick = { tree -> editingTree = tree },
                                        onSwitchReferencePerson = viewModel::switchReferencePerson,
                                        onToggleGuestPrivacy = viewModel::toggleGuestPrivacyPreview,
                                        onAddRelativeClick = {
                                            editingPerson = null
                                            addRelativeTargetPersonId = null
                                            addRelativeDefaultRole = "CHILD_OF"
                                            showAddEditPerson = true
                                        },
                                        onDescribeRelativeClick = { showDescribeRelative = true },
                                        onCustomRelationClick = {
                                            customRelationInitialPair = data.referencePerson?.id to null
                                            showCustomRelation = true
                                        },
                                        onOpenDiscoverClick = { currentTab = MainTab.DISCOVER },
                                        onOpenTreesClick = { currentTab = MainTab.TREES },
                                        onOpenPersonClick = { pid -> viewModel.selectPerson(pid) },
                                        onLoadSampleFamily = viewModel::loadSampleExtendedFamily,
                                        onSignInToSyncClick = onSignInToSync,
                                        onOpenSpacesManager = { showSpacesManager = true },
                                        onSwitchSpace = viewModel::switchSpace,
                                        onCreateAlternateSpaceClick = { showCreateAlternateSpace = true }
                                    )

                                    MainTab.TREES -> FamilyTreesScreen(
                                        data = data,
                                        treeViewMode = treeViewMode,
                                        visualMode = visualMode,
                                        onTreeViewModeChange = viewModel::setTreeViewMode,
                                        onVisualModeChange = viewModel::setVisualMode,
                                        onSwitchTree = viewModel::switchActiveTree,
                                        onOpenCreateTreeDialog = {
                                            createTreeAnchorPerson = null
                                            showCreateTree = true
                                        },
                                        onCreateSubTreeForPerson = { anchorPerson ->
                                            createTreeAnchorPerson = anchorPerson
                                            showCreateTree = true
                                        },
                                        onEditTreeDetails = { tree -> editingTree = tree },
                                        onToggleArchiveTree = viewModel::toggleArchiveTree,
                                        onDeleteTree = viewModel::deleteTree,
                                        onAddExistingPersonToTree = viewModel::addExistingPersonToTree,
                                        onMergeTrees = viewModel::mergeTrees,
                                        onConnectViaMarriage = { aId, bId, status, startDate, notes ->
                                            viewModel.createStandardOrCustomRelationship(
                                                personAId = aId,
                                                personBId = bId,
                                                type = RelationshipType.PARTNERSHIP,
                                                biologicalStatus = BiologicalStatus.BIOLOGICAL,
                                                partnershipStatus = status,
                                                startDate = startDate,
                                                endDate = "",
                                                customForwardLabel = "",
                                                customInverseLabel = "",
                                                symmetric = false,
                                                customCategory = "",
                                                customColorToken = com.example.domain.model.EdgeColorToken.CORAL,
                                                customLineStyle = com.example.domain.model.EdgeLineStyle.SOLID,
                                                notes = notes.ifBlank { "Connected branches via marriage" }
                                            )
                                        },
                                        onShareTreeInvite = viewModel::createInvitation,
                                        onOpenPerson = { pid -> viewModel.selectPerson(pid) },
                                        onAddCustomRelation = {
                                            customRelationInitialPair = data.referencePerson?.id to null
                                            showCustomRelation = true
                                        },
                                        onCreateBlockRelationship = { aId, bId, type, bio, partnership, startDate, fwd, inv, sym, color, style, notes ->
                                            viewModel.createStandardOrCustomRelationship(
                                                personAId = aId,
                                                personBId = bId,
                                                type = type,
                                                biologicalStatus = bio,
                                                partnershipStatus = partnership,
                                                startDate = startDate,
                                                endDate = "",
                                                customForwardLabel = fwd,
                                                customInverseLabel = inv,
                                                symmetric = sym,
                                                customCategory = if (type == RelationshipType.CUSTOM) "Custom" else "",
                                                customColorToken = color,
                                                customLineStyle = style,
                                                notes = notes.ifBlank { "Linked from family tree block" }
                                            )
                                        },
                                        onSetNoDirectConnection = viewModel::setNoDirectConnectionBetween,
                                        connectionStyleConfig = prefs.connectionStyleConfig,
                                        onOpenSpacesManager = { showSpacesManager = true }
                                    )

                                    MainTab.DISCOVER -> DiscoverScreen(
                                        data = data,
                                        primaryLang = prefs.primaryLanguage,
                                        secondaryLang = prefs.secondaryLanguage,
                                        comparisonLangs = prefs.comparisonLanguages,
                                        regionCode = prefs.regionCode,
                                        includeHiddenForSelf = prefs.includeHiddenForSelf,
                                        searchQuery = searchQuery,
                                        onSearchQueryChange = viewModel::setSearchQuery,
                                        onOpenPerson = { pid -> viewModel.selectPerson(pid) },
                                        onAddRelationBetween = { aId, bId ->
                                            customRelationInitialPair = aId to bId
                                            showCustomRelation = true
                                        },
                                        onSaveCustomCallingName = viewModel::saveCustomCallingName,
                                        onDeleteCustomCallingName = viewModel::deleteCustomCallingName,
                                        onEditRelationship = { rel -> editingRelationship = rel },
                                        onSetNoDirectConnection = viewModel::setNoDirectConnectionBetween,
                                        onOpenSpacesManager = { showSpacesManager = true }
                                    )

                                    MainTab.EVENTS -> EventsAndMemoriesScreen(
                                        data = data,
                                        onSaveEvent = viewModel::saveEvent,
                                        onUpdateEvent = viewModel::updateEvent,
                                        onDeleteEvent = viewModel::deleteEvent,
                                        onSaveMemory = viewModel::saveMemory,
                                        onSaveMemoryWithEmotion = viewModel::savePersonMemory,
                                        onUpdateMemory = viewModel::updatePersonMemory,
                                        onDeleteMemory = viewModel::deleteMemory,
                                        onSaveLendingRecord = viewModel::saveLendingRecord,
                                        onToggleLendingReturned = viewModel::toggleLendingReturned,
                                        onDeleteLendingRecord = viewModel::deleteLendingRecord,
                                        onQuickAddPersonForLending = viewModel::quickAddPersonForLending,
                                        onOpenPerson = { pid -> viewModel.selectPerson(pid) },
                                        onEditPerson = { person ->
                                            editingPerson = person
                                            addRelativeTargetPersonId = null
                                            showAddEditPerson = true
                                        },
                                        onEditRelationship = { rel -> editingRelationship = rel },
                                        onOpenSpacesManager = { showSpacesManager = true }
                                    )

                                    MainTab.PROFILE -> ProfileAndSettingsScreen(
                                        data = data,
                                        primaryLang = prefs.primaryLanguage,
                                        secondaryLang = prefs.secondaryLanguage,
                                        comparisonLangs = prefs.comparisonLanguages,
                                        regionCode = prefs.regionCode,
                                        themeMode = prefs.themeMode,
                                        themePalette = prefs.themePalette,
                                        dateFormat = prefs.dateFormat,
                                        visualMode = visualMode,
                                        connectionStyleConfig = prefs.connectionStyleConfig,
                                        rtlPreviewEnabled = prefs.rtlPreviewEnabled,
                                        screenPrivacyEnabled = prefs.screenPrivacyEnabled,
                                        appLockEnabled = prefs.isAppLockEnabled,
                                        exportJsonOutput = exportJsonOutput,
                                        importPreview = importPreview,
                                        lastInviteSecret = lastInviteSecret,
                                        onUpdateLanguages = viewModel::updateLanguageSettings,
                                        onUpdateTheme = viewModel::updateThemeSettings,
                                        onUpdateDateFormat = viewModel::updateDateFormat,
                                        onToggleScreenPrivacy = viewModel::updateScreenPrivacy,
                                        onSetAppPin = viewModel::setAppPin,
                                        onDisableAppPin = viewModel::disableAppPin,
                                        onLockAppNow = onLockAppNow,
                                        onVisualModeChange = viewModel::setVisualMode,
                                        onUpdateConnectionStyles = viewModel::updateConnectionStyleConfig,
                                        onSaveOrUpdateCustomTemplate = viewModel::saveOrUpdateCustomTemplate,
                                        onDeleteCustomTemplate = viewModel::deleteCustomTemplate,
                                        onExportJson = { passphrase -> viewModel.generateBackupJson(passphrase) },
                                        onClearExportJson = viewModel::clearExportJson,
                                        onPreviewImportJson = viewModel::previewImportJson,
                                        onConfirmImport = viewModel::confirmImportBackup,
                                        onCancelImport = viewModel::cancelImportPreview,
                                        onRevokeInvite = viewModel::revokeInvitation,
                                        onDismissConflict = viewModel::dismissConflict,
                                        onSignOut = onSignOut,
                                        onSignInToSync = onSignInToSync,
                                        onOpenSpacesManager = { showSpacesManager = true },
                                        onCreateAlternateSpace = { showCreateAlternateSpace = true },
                                        onSwitchSpace = viewModel::switchSpace,
                                        onDeleteAlternateSpace = viewModel::deleteAlternateSpace,
                                        lanSyncState = lanSyncState,
                                        onOpenLanSync = viewModel.lanSyncController::openDashboard
                                    )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Modals accessible from anywhere in the app
            if (showCreateTree) {
                val anchor = createTreeAnchorPerson
                val preselectedIds = remember(anchor?.id, data.relationships) {
                    if (anchor == null) {
                        emptyList()
                    } else {
                        buildList {
                            add(anchor.id)
                            data.relationships.forEach { rel ->
                                if (rel.personAId == anchor.id) add(rel.personBId)
                                if (rel.personBId == anchor.id) add(rel.personAId)
                            }
                        }.distinct()
                    }
                }
                CreateFamilyTreeDialog(
                    data = data,
                    initialReferencePersonId = anchor?.id,
                    suggestedTreeName = anchor?.let { "${it.fullName}'s Family" } ?: "",
                    initialSelectedPersonIds = preselectedIds,
                    onDismiss = {
                        showCreateTree = false
                        createTreeAnchorPerson = null
                    },
                    onCreate = viewModel::createFamilyTree
                )
            }

            if (showEditFamilySpace) {
                EditFamilySpaceDialog(
                    space = data.space,
                    persons = data.persons,
                    displayNameByPersonId = data.displayNameByPersonId,
                    onDismiss = { showEditFamilySpace = false },
                    onSave = viewModel::updateFamilySpace
                )
            }

            editingTree?.let { targetTree ->
                EditFamilyTreeDialog(
                    tree = targetTree,
                    allTrees = data.trees,
                    persons = data.persons,
                    displayNameByPersonId = data.displayNameByPersonId,
                    onDismiss = { editingTree = null },
                    onSave = viewModel::updateFamilyTreeDetails
                )
            }

            editingRelationship?.let { targetRel ->
                val pA = data.persons.firstOrNull { it.id == targetRel.personAId }
                val pB = data.persons.firstOrNull { it.id == targetRel.personBId }
                EditRelationshipDialog(
                    relationship = targetRel,
                    personA = pA,
                    personB = pB,
                    displayNameByPersonId = data.displayNameByPersonId,
                    onDismiss = { editingRelationship = null },
                    onSave = viewModel::updateRelationship
                )
            }

            if (showAddEditPerson) {
                AddOrEditPersonDialog(
                    data = data,
                    editingPerson = editingPerson,
                    initialConnectToPersonId = addRelativeTargetPersonId,
                    initialConnectRole = addRelativeDefaultRole,
                    onDismiss = {
                        showAddEditPerson = false
                        editingPerson = null
                        addRelativeTargetPersonId = null
                    },
                    onSave = { person, treeId, contact, connectId, type, aIsParent, bio, relPartnerStatus, relStart, relEnd, relNotes, alsoCoParentId, customFwd, customInv, customSym, customCat, parentAnnivDate, linkExistingParentSpouseId, spouseRelToUpdate, updatedSpouseAnniv ->
                        viewModel.savePersonAndOptionalLink(
                            person = person,
                            treeIdToAttach = treeId,
                            privateContact = contact,
                            connectToPersonId = connectId,
                            connectAsType = type,
                            connectAsAIsParentOrSource = aIsParent,
                            biologicalStatus = bio,
                            partnershipStatus = relPartnerStatus,
                            relationshipStartDate = relStart,
                            relationshipEndDate = relEnd,
                            relationshipNotes = relNotes,
                            alsoLinkCoParentId = alsoCoParentId,
                            customForwardLabel = customFwd,
                            customInverseLabel = customInv,
                            customSymmetric = customSym,
                            customCategory = customCat,
                            parentAnniversaryDate = parentAnnivDate,
                            linkExistingParentAsSpouseId = linkExistingParentSpouseId,
                            spouseRelationshipToUpdate = spouseRelToUpdate,
                            updatedSpouseAnniversaryDate = updatedSpouseAnniv
                        )
                    }
                )
            }

            if (showDescribeRelative) {
                DescribeRelativeDialog(
                    isLoading = nlLoading,
                    proposal = proposedChanges,
                    onDismiss = { showDescribeRelative = false },
                    onParse = viewModel::parseRelativeDescription,
                    onConfirmCommit = viewModel::confirmProposedChanges,
                    onDiscardProposal = viewModel::dismissProposedChanges
                )
            }

            if (showCustomRelation) {
                CustomRelationBuilderDialog(
                    data = data,
                    initialPersonAId = customRelationInitialPair.first,
                    initialPersonBId = customRelationInitialPair.second,
                    onDismiss = { showCustomRelation = false },
                    onCreateRelation = { aId, bId, type, bio, part, sDate, eDate, fwd, inv, sym, cat, color, style, notes, tplName, cLang, cTerm, cTranslit ->
                        viewModel.createStandardOrCustomRelationship(
                            personAId = aId,
                            personBId = bId,
                            type = type,
                            biologicalStatus = bio,
                            partnershipStatus = part,
                            startDate = sDate,
                            endDate = eDate,
                            customForwardLabel = fwd,
                            customInverseLabel = inv,
                            symmetric = sym,
                            customCategory = cat,
                            customColorToken = color,
                            customLineStyle = style,
                            notes = notes,
                            saveAsTemplateName = tplName,
                            extraCallingNameLang = cLang,
                            extraCallingNameTerm = cTerm,
                            extraCallingNameTranslit = cTranslit
                        )
                    },
                    onSetNoDirectConnection = viewModel::setNoDirectConnectionBetween
                )
            }

            if (showSpacesManager) {
                SpacesManagerDialog(
                    spaces = data.spaces,
                    activeSpaceId = data.space.id,
                    defaultSpaceId = data.userProfile.defaultSpaceId,
                    onSelectSpace = viewModel::switchSpace,
                    onCreateAlternateSpace = { showCreateAlternateSpace = true },
                    onDeleteAlternateSpace = viewModel::deleteAlternateSpace,
                    onDismiss = { showSpacesManager = false }
                )
            }

            if (showCreateAlternateSpace) {
                CreateAlternateSpaceDialog(
                    defaultSelfName = data.referencePerson?.fullName ?: data.userProfile.displayName,
                    onDismiss = { showCreateAlternateSpace = false },
                    onCreate = viewModel::createAlternateSpace
                )
            }

            if (lanSyncState.showDashboard) {
                LanSyncDashboardDialog(
                    state = lanSyncState,
                    onDismiss = viewModel.lanSyncController::closeDashboard,
                    onToggleHost = viewModel.lanSyncController::setHostEnabled,
                    onToggleKeyVisibility = viewModel.lanSyncController::togglePairingKeyVisibility,
                    onRotateKey = viewModel.lanSyncController::rotatePairingKey,
                    onPeerUrlChange = viewModel.lanSyncController::updatePeerUrlInput,
                    onApplyHotspotPreset = viewModel.lanSyncController::applyHotspotPreset,
                    onPeerKeyChange = viewModel.lanSyncController::updatePeerPairingKeyInput,
                    onToggleDiscovery = viewModel.lanSyncController::toggleDiscovery,
                    onSelectPeer = viewModel.lanSyncController::selectDiscoveredPeer,
                    onTestAndConnect = viewModel.lanSyncController::testAndConnect,
                    onStartSyncReview = viewModel.lanSyncController::startTwoPhaseSyncReview,
                    onRequestRestoreBackup = viewModel.lanSyncController::requestRestoreBackup,
                    onCancelRestoreBackup = viewModel.lanSyncController::cancelRestoreBackup,
                    onConfirmRestoreBackup = viewModel.lanSyncController::confirmRestoreBackup
                )
            }

            if (lanSyncState.showMasterReview) {
                MasterReviewDialog(
                    state = lanSyncState,
                    onSelectResolution = viewModel.lanSyncController::setItemResolution,
                    onKeepAllPhone = viewModel.lanSyncController::bulkKeepAllPhone,
                    onKeepAllDesktop = viewModel.lanSyncController::bulkKeepAllDesktop,
                    onCancel = viewModel.lanSyncController::cancelMasterReview,
                    onCommit = viewModel.lanSyncController::commitMasterReview
                )
            }
        }
    }
    }
    }
}
