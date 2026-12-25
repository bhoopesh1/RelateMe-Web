package com.example.ui.viewmodel

import android.app.Application
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.LocalCryptoHelper
import com.example.core.UiState
import com.example.data.local.BackupImportPreview
import com.example.data.local.BackupManager
import com.example.data.local.PendingMutationEntity
import com.example.data.local.SyncConflictEntity
import com.example.data.repository.FamilyRepository
import com.example.data.repository.LocalAppPreferences
import com.example.data.repository.UserPreferencesRepository
import com.example.domain.ai.RelativeDescriptionParser
import com.example.domain.engine.CoupleGroupingHelper
import com.example.domain.engine.LendingTrackerHelper
import com.example.domain.engine.PersonMemoriesHelper
import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.engine.RelationshipGraphEngine
import com.example.domain.engine.TreeConnectivityHelper
import com.example.domain.i18n.CallingNameResolver
import com.example.domain.i18n.ResolvedCallingName
import com.example.domain.model.AppDateFormat
import com.example.domain.model.AppThemePalette
import com.example.domain.model.BiologicalStatus
import com.example.domain.model.BirthOrder
import com.example.domain.model.CallingNameTargetType
import com.example.domain.model.ConnectionStyleConfig
import com.example.domain.model.CustomCallingName
import com.example.domain.model.CustomRelationTemplate
import com.example.domain.model.DeletionImpactPreview
import com.example.domain.model.EdgeColorToken
import com.example.domain.model.EdgeLineStyle
import com.example.domain.model.EventType
import com.example.domain.model.FamilyEvent
import com.example.domain.model.FamilyMemory
import com.example.domain.model.FamilySpace
import com.example.domain.model.FamilyTree
import com.example.domain.model.Gender
import com.example.domain.model.Invitation
import com.example.domain.model.LendingDirection
import com.example.domain.model.LendingRecord
import com.example.domain.model.MemoryEmotionColor
import com.example.domain.model.MemoryType
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.PersonPrivateContact
import com.example.domain.model.ProposedGraphChanges
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import com.example.domain.model.ResolvedRelation
import com.example.domain.model.SpaceHelper
import com.example.domain.model.ThemeMode
import com.example.domain.model.TreeViewMode
import com.example.domain.model.UserProfile
import com.example.domain.model.VisualMode
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.TimeZone
import java.util.UUID

@Immutable
data class WorkspaceData(
    val userProfile: UserProfile,
    val space: FamilySpace,
    val spaces: List<FamilySpace> = emptyList(),
    val isAlternateSpace: Boolean = false,
    val trees: List<FamilyTree>,
    val persons: List<Person>,
    val privateContacts: List<PersonPrivateContact>,
    val relationships: List<Relationship>,
    val customTemplates: List<CustomRelationTemplate>,
    val callingNames: List<CustomCallingName>,
    val events: List<FamilyEvent>,
    val memories: List<FamilyMemory>,
    val lendingRecords: List<LendingRecord> = emptyList(),
    val invitations: List<Invitation>,
    val activeTree: FamilyTree?,
    val referencePerson: Person?,
    val visiblePersonsInView: List<Person>,
    val relationsByPersonId: Map<String, List<ResolvedRelation>>,
    val callingNamesByPersonId: Map<String, List<Pair<ResolvedRelation, List<ResolvedCallingName>>>>,
    val pendingMutations: List<PendingMutationEntity>,
    val conflicts: List<SyncConflictEntity>,
    val isGuestMode: Boolean = false,
    val displayNameByPersonId: Map<String, String> = emptyMap(),
)

class RelateYouViewModel(application: Application) : AndroidViewModel(application) {

    private val repo = FamilyRepository(application)
    private val prefsRepo = UserPreferencesRepository(application)
    private val nlParser = RelativeDescriptionParser()

    private val _session = MutableStateFlow<Pair<UserProfile, FamilySpace>?>(null)
    private val _bootstrapError = MutableStateFlow<String?>(null)
    private val _isBootstrapping = MutableStateFlow(false)

    private val _treeViewMode = MutableStateFlow(TreeViewMode.SINGLE_BRANCH)
    val treeViewMode: StateFlow<TreeViewMode> = _treeViewMode.asStateFlow()

    private val _visualMode = MutableStateFlow(VisualMode.TRADITIONAL_TREE)
    val visualMode: StateFlow<VisualMode> = _visualMode.asStateFlow()

    init {
        viewModelScope.launch {
            prefsRepo.preferencesFlow
                .map { it.defaultVisualMode }
                .distinctUntilChanged()
                .collect { savedMode ->
                    _visualMode.value = savedMode
                }
        }
    }

    private val _selectedPersonId = MutableStateFlow<String?>(null)
    val selectedPersonId: StateFlow<String?> = _selectedPersonId.asStateFlow()

    private val _comparePersonAId = MutableStateFlow<String?>(null)
    val comparePersonAId: StateFlow<String?> = _comparePersonAId.asStateFlow()

    private val _comparePersonBId = MutableStateFlow<String?>(null)
    val comparePersonBId: StateFlow<String?> = _comparePersonBId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _nlParsingLoading = MutableStateFlow(false)
    val nlParsingLoading: StateFlow<Boolean> = _nlParsingLoading.asStateFlow()

    private val _proposedChanges = MutableStateFlow<ProposedGraphChanges?>(null)
    val proposedChanges: StateFlow<ProposedGraphChanges?> = _proposedChanges.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _exportJsonOutput = MutableStateFlow<String?>(null)
    val exportJsonOutput: StateFlow<String?> = _exportJsonOutput.asStateFlow()

    private val _importPreview = MutableStateFlow<BackupImportPreview?>(null)
    val importPreview: StateFlow<BackupImportPreview?> = _importPreview.asStateFlow()

    private val _lastInviteSecret = MutableStateFlow<String?>(null)
    val lastInviteSecret: StateFlow<String?> = _lastInviteSecret.asStateFlow()

    val localPrefs: StateFlow<LocalAppPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LocalAppPreferences())

    private var activeUid: String = ""

    val lanSyncController: LanSyncController = LanSyncController(
        application = application,
        scope = viewModelScope,
        repo = repo,
        prefsRepo = prefsRepo,
        activeUidProvider = { activeUid.ifBlank { FamilyRepository.GUEST_UID } },
        isGuestModeProvider = { FamilyRepository.isGuestUid(activeUid) || activeUid.isBlank() },
        onStatusBanner = { msg -> _statusBanner.value = msg }
    )
    val lanSyncState = lanSyncController.state

    fun bootstrapForUser(user: FirebaseUser) {
        if (activeUid == user.uid && _session.value != null) return
        activeUid = user.uid
        viewModelScope.launch {
            _isBootstrapping.value = true
            _bootstrapError.value = null
            val res = repo.ensureUserAndDefaultSpace(
                uid = user.uid,
                displayName = user.displayName ?: user.email?.substringBefore("@") ?: "Family Member",
                prefs = localPrefs.value
            )
            res.onSuccess { pair ->
                val migratedCount = repo.migrateGuestWorkspaceIfPresent(user.uid, pair.second)
                    .getOrDefault(0)
                _session.value = pair
                prefsRepo.setActiveSpaceId(pair.second.id)
                prefsRepo.setActiveTreeId("")
                val currentRef = localPrefs.value.referencePersonId
                if ((currentRef.isBlank() || currentRef == "person_guest_self") && pair.second.selfPersonId.isNotBlank()) {
                    prefsRepo.setReferencePersonId(pair.second.selfPersonId)
                }
                if (migratedCount > 0) {
                    _statusBanner.value = "Synced $migratedCount local Guest profile(s) to your Google Cloud space!"
                }
            }.onFailure { err ->
                _bootstrapError.value = err.message ?: "Failed to initialize family workspace."
            }
            _isBootstrapping.value = false
        }
    }

    fun bootstrapGuestMode() {
        if (activeUid == FamilyRepository.GUEST_UID && _session.value != null) return
        activeUid = FamilyRepository.GUEST_UID
        viewModelScope.launch {
            _isBootstrapping.value = true
            _bootstrapError.value = null
            val res = repo.ensureGuestWorkspace(localPrefs.value)
            res.onSuccess { pair ->
                _session.value = pair
                prefsRepo.setActiveSpaceId(pair.second.id)
                prefsRepo.setActiveTreeId("")
                if (localPrefs.value.referencePersonId.isBlank() && pair.second.selfPersonId.isNotBlank()) {
                    prefsRepo.setReferencePersonId(pair.second.selfPersonId)
                }
            }.onFailure { err ->
                _bootstrapError.value = err.message ?: "Failed to initialize guest workspace."
            }
            _isBootstrapping.value = false
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val workspaceState: StateFlow<UiState<WorkspaceData>> = combine(
        _session,
        _bootstrapError,
        _isBootstrapping
    ) { session, err, loading -> Triple(session, err, loading) }
        .flatMapLatest { (session, err, loading) ->
            when {
                err != null -> flowOf(UiState.Error(err))
                loading || session == null -> flowOf(UiState.Loading)
                else -> {
                    val (profile, defaultSpace) = session
                    val uid = profile.userId
                    combine(
                        repo.observeSpaces(uid),
                        localPrefs.map { it.activeSpaceId }.distinctUntilChanged()
                    ) { spacesList, prefSpaceId ->
                        val merged = if (spacesList.any { it.id == defaultSpace.id }) {
                            spacesList
                        } else {
                            listOf(defaultSpace) + spacesList
                        }
                        val sortedSpaces = SpaceHelper.sortSpaces(
                            merged.distinctBy { it.id },
                            profile.defaultSpaceId.ifBlank { defaultSpace.id }
                        )
                        val activeSpace = sortedSpaces.firstOrNull { it.id == prefSpaceId }
                            ?: sortedSpaces.firstOrNull { it.id == defaultSpace.id }
                            ?: sortedSpaces.firstOrNull { !SpaceHelper.isAlternateSpace(it) }
                            ?: defaultSpace
                        sortedSpaces to activeSpace
                    }.distinctUntilChanged().flatMapLatest { (sortedSpaces, space) ->
                        val computePrefsFlow = localPrefs
                            .map { p ->
                                WorkspaceComputePrefs(
                                    primaryLanguage = p.primaryLanguage,
                                    secondaryLanguage = p.secondaryLanguage,
                                    comparisonLanguages = p.comparisonLanguages,
                                    regionCode = p.regionCode,
                                    activeTreeId = p.activeTreeId,
                                    referencePersonId = p.referencePersonId,
                                    includeHiddenForSelf = p.includeHiddenForSelf
                                )
                            }
                            .distinctUntilChanged()

                        var cachedRelKey: List<Any?>? = null
                        var cachedRelations: Map<String, List<ResolvedRelation>> = emptyMap()
                        var cachedCallingNames: Map<String, List<Pair<ResolvedRelation, List<ResolvedCallingName>>>> = emptyMap()
                        var cachedDisplayKey: Triple<List<Person>, List<FamilyTree>, List<Relationship>>? = null
                        var cachedDisplayNames: Map<String, String> = emptyMap()

                        val graphCoreFlow = combine(
                            repo.observeTrees(space.id, uid),
                            repo.observePersons(space.id, uid),
                            repo.observeRelationships(space.id, uid),
                            repo.observeCallingNames(space.id, uid),
                            computePrefsFlow
                        ) { trees, persons, rels, callingNames, prefs ->
                            GraphInputSlice(trees, persons, rels, callingNames, prefs)
                        }.distinctUntilChanged().map { input ->
                            val activeTrees = input.trees.sortedWith(
                                compareBy<FamilyTree> { it.archived }.thenBy { it.treeName }
                            )
                            val immediatePrimaryTree = TreeConnectivityHelper.partitionImmediateAndOtherTrees(
                                trees = activeTrees,
                                includeArchived = true,
                                spaceSelfPersonId = space.selfPersonId
                            ).primaryImmediateTree
                            val activeTree = activeTrees.firstOrNull { it.id == input.prefs.activeTreeId }
                                ?: immediatePrimaryTree
                                ?: activeTrees.firstOrNull { !it.archived }
                                ?: activeTrees.firstOrNull()

                            val includeHidden = input.prefs.includeHiddenForSelf
                            val accessiblePersons = if (includeHidden) {
                                input.persons
                            } else {
                                input.persons.filter { !it.hiddenFromGuests }
                            }

                            val refPerson = accessiblePersons.firstOrNull { it.id == input.prefs.referencePersonId }
                                ?: accessiblePersons.firstOrNull { it.id == activeTree?.referencePersonId }
                                ?: accessiblePersons.firstOrNull { it.id == space.selfPersonId }
                                ?: accessiblePersons.firstOrNull()

                            val activeLanguages = buildList {
                                add(input.prefs.primaryLanguage)
                                add(input.prefs.secondaryLanguage)
                                addAll(input.prefs.comparisonLanguages)
                            }.distinct()

                            val legacyScopeOwnerId = space.selfPersonId.ifBlank { refPerson?.id }

                            val relCacheKey = listOf(
                                refPerson?.id,
                                accessiblePersons,
                                input.relationships,
                                input.callingNames,
                                activeLanguages,
                                input.prefs.regionCode,
                                includeHidden,
                                legacyScopeOwnerId
                            )
                            val relationsByPerson: Map<String, List<ResolvedRelation>>
                            val callingNamesByPerson: Map<String, List<Pair<ResolvedRelation, List<ResolvedCallingName>>>>
                            if (relCacheKey == cachedRelKey) {
                                relationsByPerson = cachedRelations
                                callingNamesByPerson = cachedCallingNames
                            } else {
                                val rawRelationsByPerson = if (refPerson != null) {
                                    RelationshipGraphEngine.findAllRelationshipsBatch(
                                        fromPersonId = refPerson.id,
                                        targetPersonIds = accessiblePersons.map { it.id },
                                        allPersons = accessiblePersons,
                                        allRelationships = input.relationships,
                                        includeHidden = includeHidden
                                    )
                                } else emptyMap()

                                relationsByPerson = rawRelationsByPerson.mapValues { (personId, rels) ->
                                    CallingNameResolver.applyCustomRelationshipTitles(
                                        fromPersonId = refPerson?.id,
                                        targetPersonId = personId,
                                        relations = rels,
                                        customNames = input.callingNames
                                    )
                                }

                                callingNamesByPerson = accessiblePersons.associate { person ->
                                    val rels = relationsByPerson[person.id].orEmpty()
                                    val resolved = CallingNameResolver.resolveAllCallingNamesForPerson(
                                        relations = rels,
                                        personId = person.id,
                                        languages = activeLanguages,
                                        regionCode = input.prefs.regionCode,
                                        customNames = input.callingNames,
                                        fromPersonId = refPerson?.id,
                                        legacyPersonScopeOwnerId = legacyScopeOwnerId
                                    )
                                    person.id to resolved
                                }
                                cachedRelKey = relCacheKey
                                cachedRelations = relationsByPerson
                                cachedCallingNames = callingNamesByPerson
                            }

                            val displayKey = Triple(accessiblePersons, activeTrees, input.relationships)
                            val displayNamesByPerson = if (displayKey == cachedDisplayKey) {
                                cachedDisplayNames
                            } else {
                                PersonNameDisambiguator.buildDisplayNameMap(
                                    persons = accessiblePersons,
                                    trees = activeTrees,
                                    relationships = input.relationships
                                ).also {
                                    cachedDisplayKey = displayKey
                                    cachedDisplayNames = it
                                }
                            }

                            PrecomputedGraphSlice(
                                activeTrees = activeTrees,
                                activeTree = activeTree,
                                accessiblePersons = accessiblePersons,
                                relationships = input.relationships,
                                callingNames = input.callingNames,
                                refPerson = refPerson,
                                relationsByPerson = relationsByPerson,
                                callingNamesByPerson = callingNamesByPerson,
                                displayNamesByPerson = displayNamesByPerson
                            )
                        }.flowOn(Dispatchers.Default)

                        val secondaryFlow = combine(
                            repo.observePrivateContacts(space.id, uid),
                            repo.observeCustomTemplates(space.id, uid),
                            repo.observeEvents(space.id, uid),
                            repo.observeMemories(space.id, uid),
                            repo.observeLendingRecords(space.id, uid),
                            repo.observeInvitations(uid),
                            repo.observePendingMutations(),
                            repo.observeConflicts()
                        ) { args ->
                            @Suppress("UNCHECKED_CAST")
                            SecondarySlice(
                                privateContacts = args[0] as List<PersonPrivateContact>,
                                customTemplates = args[1] as List<CustomRelationTemplate>,
                                events = args[2] as List<FamilyEvent>,
                                memories = args[3] as List<FamilyMemory>,
                                lendingRecords = args[4] as List<LendingRecord>,
                                invitations = args[5] as List<Invitation>,
                                pending = args[6] as List<PendingMutationEntity>,
                                conflicts = args[7] as List<SyncConflictEntity>
                            )
                        }.distinctUntilChanged().map { sec ->
                            sec.copy(
                                events = sec.events.sortedBy { it.eventDate },
                                memories = PersonMemoriesHelper.sortNewestFirst(sec.memories),
                                lendingRecords = LendingTrackerHelper.sortByReturnDate(sec.lendingRecords)
                            )
                        }.flowOn(Dispatchers.Default)

                        combine(graphCoreFlow, secondaryFlow, _treeViewMode) { graph, sec, viewMode ->
                            val filteredForView = computePersonsInViewMode(
                                mode = viewMode,
                                activeTree = graph.activeTree,
                                referencePerson = graph.refPerson,
                                persons = graph.accessiblePersons,
                                relationships = graph.relationships
                            )
                            UiState.Success(
                                WorkspaceData(
                                    userProfile = profile,
                                    space = space,
                                    spaces = sortedSpaces,
                                    isAlternateSpace = SpaceHelper.isAlternateSpace(space),
                                    trees = graph.activeTrees,
                                    persons = graph.accessiblePersons,
                                    privateContacts = sec.privateContacts,
                                    relationships = graph.relationships,
                                    customTemplates = sec.customTemplates,
                                    callingNames = graph.callingNames,
                                    events = sec.events,
                                    memories = sec.memories,
                                    lendingRecords = sec.lendingRecords,
                                    invitations = sec.invitations,
                                    activeTree = graph.activeTree,
                                    referencePerson = graph.refPerson,
                                    visiblePersonsInView = filteredForView,
                                    relationsByPersonId = graph.relationsByPerson,
                                    callingNamesByPersonId = graph.callingNamesByPerson,
                                    pendingMutations = sec.pending,
                                    conflicts = sec.conflicts,
                                    isGuestMode = FamilyRepository.isGuestUid(profile.userId),
                                    displayNameByPersonId = graph.displayNamesByPerson
                                )
                            ) as UiState<WorkspaceData>
                        }
                            .flowOn(Dispatchers.Default)
                            .catch { flowErr ->
                                emit(UiState.Error(flowErr.localizedMessage ?: "Failed to sync family workspace."))
                            }
                    }
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState.Loading)

    private data class GraphInputSlice(
        val trees: List<FamilyTree>,
        val persons: List<Person>,
        val relationships: List<Relationship>,
        val callingNames: List<CustomCallingName>,
        val prefs: WorkspaceComputePrefs,
    )

    private data class PrecomputedGraphSlice(
        val activeTrees: List<FamilyTree>,
        val activeTree: FamilyTree?,
        val accessiblePersons: List<Person>,
        val relationships: List<Relationship>,
        val callingNames: List<CustomCallingName>,
        val refPerson: Person?,
        val relationsByPerson: Map<String, List<ResolvedRelation>>,
        val callingNamesByPerson: Map<String, List<Pair<ResolvedRelation, List<ResolvedCallingName>>>>,
        val displayNamesByPerson: Map<String, String>,
    )

    private data class SecondarySlice(
        val privateContacts: List<PersonPrivateContact>,
        val customTemplates: List<CustomRelationTemplate>,
        val events: List<FamilyEvent>,
        val memories: List<FamilyMemory>,
        val lendingRecords: List<LendingRecord>,
        val invitations: List<Invitation>,
        val pending: List<PendingMutationEntity>,
        val conflicts: List<SyncConflictEntity>,
    )

    private data class WorkspaceComputePrefs(
        val primaryLanguage: String,
        val secondaryLanguage: String,
        val comparisonLanguages: List<String>,
        val regionCode: String,
        val activeTreeId: String,
        val referencePersonId: String,
        val includeHiddenForSelf: Boolean,
    )

    private fun computePersonsInViewMode(
        mode: TreeViewMode,
        activeTree: FamilyTree?,
        referencePerson: Person?,
        persons: List<Person>,
        relationships: List<Relationship>,
    ): List<Person> {
        val map = persons.associateBy { it.id }
        return when (mode) {
            TreeViewMode.FULL_NETWORK -> persons
            TreeViewMode.SINGLE_BRANCH -> {
                if (activeTree == null || activeTree.personIds.isEmpty()) persons
                else activeTree.personIds.mapNotNull { map[it] }.ifEmpty { persons }
            }
            TreeViewMode.ANCESTOR_TREE -> {
                val startId = referencePerson?.id ?: return persons
                val parentsByChild = mutableMapOf<String, MutableList<String>>()
                relationships.forEach { rel ->
                    if (rel.typeEnum == RelationshipType.PARENT_CHILD) {
                        parentsByChild.getOrPut(rel.personBId) { mutableListOf() }.add(rel.personAId)
                    }
                }
                val resultIds = linkedSetOf(startId)
                val queue = ArrayDeque<String>().apply { add(startId) }
                while (queue.isNotEmpty()) {
                    val cur = queue.removeFirst()
                    parentsByChild[cur].orEmpty().forEach { parentId ->
                        if (resultIds.add(parentId)) queue.add(parentId)
                    }
                }
                // Include active married spouses of ancestors so couples & co-parents stay intact
                val ancestorIds = resultIds.toSet()
                relationships.forEach { mar ->
                    if (CoupleGroupingHelper.isActiveMarriage(mar)) {
                        if (mar.personAId in ancestorIds && mar.personBId in map) resultIds.add(mar.personBId)
                        if (mar.personBId in ancestorIds && mar.personAId in map) resultIds.add(mar.personAId)
                    }
                }
                resultIds.mapNotNull { map[it] }
            }
            TreeViewMode.DESCENDANT_TREE -> {
                val startId = referencePerson?.id ?: return persons
                val resultIds = linkedSetOf(startId)
                val descendants = RelationshipGraphEngine.findConnectedThroughAncestor(startId, persons, relationships)
                descendants.forEach { resultIds.add(it.id) }
                // Include active married spouses of descendants so child-couple blocks render together
                val descIds = resultIds.toSet()
                relationships.filter { CoupleGroupingHelper.isActiveMarriage(it) }.forEach { mar ->
                    if (mar.personAId in descIds && mar.personBId in map) resultIds.add(mar.personBId)
                    if (mar.personBId in descIds && mar.personAId in map) resultIds.add(mar.personAId)
                }
                resultIds.mapNotNull { map[it] }
            }
        }
    }

    // --- UI Actions & Selection ---

    fun clearStatusBanner() { _statusBanner.value = null }
    fun showBannerMessage(message: String) { _statusBanner.value = message }
    fun setTreeViewMode(mode: TreeViewMode) { _treeViewMode.value = mode }
    fun setVisualMode(mode: VisualMode) {
        _visualMode.value = mode
        viewModelScope.launch {
            prefsRepo.updateDefaultVisualMode(mode)
        }
    }
    fun selectPerson(personId: String?) { _selectedPersonId.value = personId }
    fun setSearchQuery(query: String) { _searchQuery.value = query }
    fun setComparePair(aId: String?, bId: String?) {
        _comparePersonAId.value = aId
        _comparePersonBId.value = bId
    }

    fun switchActiveTree(treeId: String) {
        viewModelScope.launch { prefsRepo.setActiveTreeId(treeId) }
    }

    fun switchReferencePerson(personId: String) {
        viewModelScope.launch { prefsRepo.setReferencePersonId(personId) }
    }

    fun toggleGuestPrivacyPreview(includeHidden: Boolean) {
        viewModelScope.launch { prefsRepo.setIncludeHidden(includeHidden) }
    }

    fun updateLanguageSettings(primary: String, secondary: String, comparison: List<String>, regionCode: String) {
        viewModelScope.launch {
            prefsRepo.updateLanguages(primary, secondary, comparison, regionCode)
            val session = _session.value ?: return@launch
            repo.updateUserProfilePreferences(
                uid = session.first.userId,
                primaryLanguage = primary,
                secondaryLanguage = secondary,
                comparisonLanguages = comparison,
                countryCode = session.first.countryCode,
                regionCode = regionCode,
                themeMode = localPrefs.value.themeMode.name,
                rtlPreviewEnabled = localPrefs.value.rtlPreviewEnabled
            )
            _statusBanner.value = "Updated language & regional preferences."
        }
    }

    fun updateThemeSettings(mode: ThemeMode, palette: AppThemePalette, rtlPreview: Boolean) {
        viewModelScope.launch {
            prefsRepo.updateTheme(mode, palette, rtlPreview)
            val session = _session.value ?: return@launch
            repo.updateUserProfilePreferences(
                uid = session.first.userId,
                primaryLanguage = localPrefs.value.primaryLanguage,
                secondaryLanguage = localPrefs.value.secondaryLanguage,
                comparisonLanguages = localPrefs.value.comparisonLanguages,
                countryCode = session.first.countryCode,
                regionCode = localPrefs.value.regionCode,
                themeMode = mode.name,
                rtlPreviewEnabled = rtlPreview
            )
            _statusBanner.value = "Applied ${palette.displayLabel} (${mode.displayLabel})."
        }
    }

    fun updateConnectionStyleConfig(config: ConnectionStyleConfig) {
        viewModelScope.launch {
            prefsRepo.updateConnectionStyles(config)
            _statusBanner.value = "Updated connection line forms & colors."
        }
    }

    fun updateDateFormat(format: AppDateFormat) {
        viewModelScope.launch {
            prefsRepo.updateDateFormat(format)
            _statusBanner.value = "Date format set to ${format.displayLabel}."
        }
    }

    fun updateScreenPrivacy(enabled: Boolean) {
        viewModelScope.launch {
            prefsRepo.updateScreenPrivacy(enabled)
            _statusBanner.value = if (enabled) {
                "Screen Privacy Shield enabled: screenshots & previews blocked."
            } else {
                "Screen Privacy Shield disabled."
            }
        }
    }

    fun setAppPin(pin: String) {
        viewModelScope.launch {
            runCatching {
                LocalCryptoHelper.hashPin(pin)
            }.onSuccess { hash ->
                prefsRepo.updateAppPinHash(hash)
                _statusBanner.value = "App PIN Lock enabled."
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "PIN must be 4 to 8 digits."
            }
        }
    }

    fun disableAppPin() {
        viewModelScope.launch {
            prefsRepo.updateAppPinHash("")
            _statusBanner.value = "App PIN Lock turned off."
        }
    }

    suspend fun clearCloudSessionOnSignOut() {
        _session.value = null
        activeUid = ""
        _selectedPersonId.value = null
        _comparePersonAId.value = null
        _comparePersonBId.value = null
        _proposedChanges.value = null
        _exportJsonOutput.value = null
        _importPreview.value = null
        _lastInviteSecret.value = null
        repo.clearCloudCacheOnSignOut()
    }

    suspend fun wipeAllLocalVaultForReset() {
        clearCloudSessionOnSignOut()
        repo.wipeAllLocalVaultData()
        prefsRepo.updateAppPinHash("")
        prefsRepo.setGuestModeEnabled(false)
    }

    fun saveOrUpdateCustomTemplate(
        existing: CustomRelationTemplate?,
        templateName: String,
        forwardLabel: String,
        inverseLabel: String,
        symmetric: Boolean,
        categoryTag: String,
        colorToken: EdgeColorToken,
        lineStyle: EdgeLineStyle,
    ) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            val res = if (existing == null) {
                repo.saveCustomTemplate(
                    space = session.second,
                    uid = session.first.userId,
                    templateName = templateName,
                    forwardLabel = forwardLabel,
                    inverseLabel = inverseLabel,
                    symmetric = symmetric,
                    categoryTag = categoryTag,
                    colorToken = colorToken,
                    lineStyle = lineStyle
                )
            } else {
                repo.updateCustomTemplate(
                    space = session.second,
                    uid = session.first.userId,
                    existing = existing,
                    templateName = templateName,
                    forwardLabel = forwardLabel,
                    inverseLabel = inverseLabel,
                    symmetric = symmetric,
                    categoryTag = categoryTag,
                    colorToken = colorToken,
                    lineStyle = lineStyle
                )
            }
            res.onSuccess {
                _statusBanner.value = if (existing == null) {
                    "Added connection form \"${it.templateName}\"."
                } else {
                    "Updated connection form \"${it.templateName}\"."
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to save connection form."
            }
        }
    }

    fun deleteCustomTemplate(templateId: String) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.deleteCustomTemplate(session.second.id, session.first.userId, templateId)
                .onSuccess { _statusBanner.value = "Removed connection form." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to remove connection form." }
        }
    }

    private fun activeSessionPair(): Pair<UserProfile, FamilySpace>? {
        val current = (workspaceState.value as? UiState.Success)?.data
        return if (current != null) current.userProfile to current.space else _session.value
    }

    // --- Family Space & Alternate Spaces + Tree Operations ---

    fun switchSpace(spaceId: String) {
        val currentData = (workspaceState.value as? UiState.Success)?.data
        val target = currentData?.spaces?.firstOrNull { it.id == spaceId } ?: return
        _selectedPersonId.value = null
        _comparePersonAId.value = null
        _comparePersonBId.value = null
        _treeViewMode.value = TreeViewMode.SINGLE_BRANCH
        viewModelScope.launch {
            prefsRepo.switchActiveSpacePrefs(target.id, target.selfPersonId)
            _statusBanner.value = if (SpaceHelper.isAlternateSpace(target)) {
                "Switched to Alternate Space \"${target.spaceName}\" (Friends & Custom Blocks)."
            } else {
                "Switched to \"${target.spaceName}\"."
            }
        }
    }

    fun createAlternateSpace(spaceName: String, selfName: String, initialGroupName: String) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.createAlternateSpace(
                uid = session.first.userId,
                spaceName = spaceName,
                selfDisplayName = selfName.ifBlank { session.first.displayName },
                initialGroupName = initialGroupName
            ).onSuccess { created ->
                _selectedPersonId.value = null
                _comparePersonAId.value = null
                _comparePersonBId.value = null
                _treeViewMode.value = TreeViewMode.SINGLE_BRANCH
                prefsRepo.switchActiveSpacePrefs(created.id, created.selfPersonId)
                _statusBanner.value = "Created alternate space \"${created.spaceName}\". Add people as independent blocks or link anytime."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to create alternate space."
            }
        }
    }

    fun deleteAlternateSpace(spaceId: String) {
        val session = activeSessionPair() ?: return
        val currentData = (workspaceState.value as? UiState.Success)?.data ?: return
        val fallback = currentData.spaces.firstOrNull { it.id != spaceId && !SpaceHelper.isAlternateSpace(it) }
            ?: currentData.spaces.firstOrNull { it.id != spaceId }
        viewModelScope.launch {
            repo.deleteAlternateSpace(spaceId, session.first.userId)
                .onSuccess {
                    if (currentData.space.id == spaceId && fallback != null) {
                        _selectedPersonId.value = null
                        _comparePersonAId.value = null
                        _comparePersonBId.value = null
                        _treeViewMode.value = TreeViewMode.SINGLE_BRANCH
                        prefsRepo.switchActiveSpacePrefs(fallback.id, fallback.selfPersonId)
                    }
                    _statusBanner.value = "Deleted alternate space."
                }.onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Unable to delete space."
                }
        }
    }

    fun updateFamilySpace(spaceName: String, selfPersonId: String) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.updateFamilySpace(
                space = session.second,
                uid = session.first.userId,
                spaceName = spaceName,
                selfPersonId = selfPersonId
            ).onSuccess { updatedSpace ->
                if (_session.value?.second?.id == updatedSpace.id) {
                    _session.value = session.first to updatedSpace
                }
                if (selfPersonId.isNotBlank()) {
                    prefsRepo.setReferencePersonId(selfPersonId)
                }
                _statusBanner.value = "Updated space information."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to update space information."
            }
        }
    }

    fun updateFamilyTreeDetails(tree: FamilyTree) {
        val session = activeSessionPair() ?: return
        val cleaned = tree.copy(
            treeName = tree.treeName.trim().take(120),
            description = tree.description.trim().take(500)
        )
        if (cleaned.treeName.isBlank()) {
            _statusBanner.value = "Group / branch name cannot be empty."
            return
        }
        viewModelScope.launch {
            repo.updateFamilyTree(session.second.id, session.first.userId, cleaned)
                .onSuccess {
                    _statusBanner.value = "Updated \"${cleaned.treeName}\" details."
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to update tree details."
                }
        }
    }

    fun createFamilyTree(
        name: String,
        description: String,
        branchCategory: String,
        referencePersonId: String,
        initialPersonIds: List<String>,
        approvalRequired: Boolean,
        parentTreeId: String = "",
        anchorPersonId: String = "",
    ) {
        val session = activeSessionPair() ?: return
        val currentState = (workspaceState.value as? UiState.Success)?.data
        val (resolvedParentId, resolvedAnchorId) = if (parentTreeId.isNotBlank()) {
            parentTreeId to anchorPersonId.ifBlank { referencePersonId }
        } else {
            com.example.domain.engine.TreeConnectivityHelper.resolveAutoSubTreeLink(
                selectedPersonIds = initialPersonIds,
                preferredAnchorPersonId = anchorPersonId.ifBlank { referencePersonId },
                existingTrees = currentState?.trees.orEmpty(),
                activeTreeId = currentState?.activeTree?.id
            )
        }
        viewModelScope.launch {
            repo.createFamilyTree(
                space = session.second,
                uid = session.first.userId,
                treeName = name,
                description = description,
                branchCategory = branchCategory,
                referencePersonId = referencePersonId.ifBlank { resolvedAnchorId },
                initialPersonIds = initialPersonIds,
                approvalRequired = approvalRequired,
                parentTreeId = resolvedParentId,
                anchorPersonId = resolvedAnchorId
            ).onSuccess { created ->
                prefsRepo.setActiveTreeId(created.id)
                _statusBanner.value = if (created.parentTreeId.isNotBlank()) {
                    "Created sub-tree \"${created.treeName}\"."
                } else {
                    "Created \"${created.treeName}\"."
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to create tree."
            }
        }
    }

    fun toggleArchiveTree(tree: FamilyTree) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.updateFamilyTree(session.second.id, session.first.userId, tree.copy(archived = !tree.archived))
                .onSuccess {
                    _statusBanner.value = if (!tree.archived) "Archived \"${tree.treeName}\"." else "Restored \"${tree.treeName}\"."
                }
        }
    }

    fun addExistingPersonToTree(tree: FamilyTree, personId: String) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.addExistingPersonToTree(session.second.id, session.first.userId, tree, personId)
                .onSuccess { _statusBanner.value = "Added profile into \"${tree.treeName}\" without duplication." }
        }
    }

    fun mergeTrees(source: FamilyTree, target: FamilyTree, archiveSource: Boolean) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.mergeFamilyTrees(session.second.id, session.first.userId, source, target, archiveSource)
                .onSuccess {
                    prefsRepo.setActiveTreeId(target.id)
                    _statusBanner.value = "Merged \"${source.treeName}\" into \"${target.treeName}\"."
                }
        }
    }

    fun deleteTree(treeId: String) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.deleteFamilyTree(session.second.id, session.first.userId, treeId)
                .onSuccess {
                    if (localPrefs.value.activeTreeId == treeId) {
                        prefsRepo.setActiveTreeId("")
                    }
                    _statusBanner.value = "Deleted group / branch."
                }
        }
    }

    // --- Person & Relationship CRUD ---

    fun savePersonAndOptionalLink(
        person: Person,
        treeIdToAttach: String?,
        privateContact: PersonPrivateContact?,
        connectToPersonId: String? = null,
        connectAsType: RelationshipType? = null,
        connectAsAIsParentOrSource: Boolean = true,
        biologicalStatus: BiologicalStatus = BiologicalStatus.BIOLOGICAL,
        partnershipStatus: PartnershipStatus = PartnershipStatus.NONE,
        relationshipStartDate: String = "",
        relationshipEndDate: String = "",
        relationshipNotes: String = "",
        alsoLinkCoParentId: String? = null,
        customForwardLabel: String = "",
        customInverseLabel: String = "",
        customSymmetric: Boolean = false,
        customCategory: String = "",
        parentAnniversaryDate: String = "",
        linkExistingParentAsSpouseId: String? = null,
        spouseRelationshipToUpdate: Relationship? = null,
        updatedSpouseAnniversaryDate: String? = null,
    ) {
        val session = activeSessionPair() ?: return
        val currentData = (workspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val savedRes = repo.savePerson(
                space = session.second,
                uid = session.first.userId,
                person = person,
                treeIdToAttach = treeIdToAttach,
                allTrees = currentData.trees,
                privateContact = privateContact
            )
            savedRes.onSuccess { savedPerson ->
                if (spouseRelationshipToUpdate != null && updatedSpouseAnniversaryDate != null) {
                    val cleanDate = updatedSpouseAnniversaryDate.trim()
                    if (spouseRelationshipToUpdate.startDate.trim() != cleanDate) {
                        repo.updateRelationship(
                            spaceId = session.second.id,
                            uid = session.first.userId,
                            existingRelationships = currentData.relationships,
                            relationship = spouseRelationshipToUpdate.copy(startDate = cleanDate)
                        )
                    }
                }
                var createdLinksCount = 0
                if (!connectToPersonId.isNullOrBlank() && connectAsType != null && connectToPersonId != savedPerson.id) {
                    val aId = if (connectAsAIsParentOrSource) connectToPersonId else savedPerson.id
                    val bId = if (connectAsAIsParentOrSource) savedPerson.id else connectToPersonId
                    val effectivePartnershipStatus = if (connectAsType == RelationshipType.PARTNERSHIP && partnershipStatus == PartnershipStatus.NONE) {
                        PartnershipStatus.MARRIED
                    } else {
                        partnershipStatus
                    }
                    val createdRes = repo.createRelationshipWithAutoLinks(
                        space = session.second,
                        uid = session.first.userId,
                        existingRelationships = currentData.relationships,
                        personAId = aId,
                        personBId = bId,
                        type = connectAsType,
                        biologicalStatus = biologicalStatus,
                        partnershipStatus = effectivePartnershipStatus,
                        startDate = relationshipStartDate,
                        endDate = relationshipEndDate,
                        customForwardLabel = customForwardLabel,
                        customInverseLabel = if (customSymmetric) customForwardLabel else customInverseLabel,
                        symmetric = customSymmetric,
                        customCategory = customCategory,
                        notes = relationshipNotes
                    )
                    val createdLinks = createdRes.getOrDefault(emptyList())
                    createdLinksCount = createdLinks.size

                    if (
                        !alsoLinkCoParentId.isNullOrBlank() &&
                        connectAsType == RelationshipType.PARENT_CHILD &&
                        connectAsAIsParentOrSource &&
                        alsoLinkCoParentId != connectToPersonId &&
                        alsoLinkCoParentId != savedPerson.id
                    ) {
                        val coRes = repo.createRelationshipWithAutoLinks(
                            space = session.second,
                            uid = session.first.userId,
                            existingRelationships = currentData.relationships + createdLinks,
                            personAId = alsoLinkCoParentId,
                            personBId = savedPerson.id,
                            type = RelationshipType.PARENT_CHILD,
                            biologicalStatus = biologicalStatus,
                            notes = relationshipNotes
                        )
                        createdLinksCount += coRes.getOrDefault(emptyList()).size
                    }

                    // When adding a parent with an optional anniversary date:
                    // pair with existing co-parent if selected, otherwise store as a Wedding Anniversary event
                    if (connectAsType == RelationshipType.PARENT_CHILD && !connectAsAIsParentOrSource) {
                        val cleanParentAnniv = parentAnniversaryDate.trim()
                        if (!linkExistingParentAsSpouseId.isNullOrBlank() && linkExistingParentAsSpouseId != savedPerson.id) {
                            val existingPartnerEdge = (currentData.relationships + createdLinks).firstOrNull { rel ->
                                rel.typeEnum == RelationshipType.PARTNERSHIP &&
                                    ((rel.personAId == savedPerson.id && rel.personBId == linkExistingParentAsSpouseId) ||
                                        (rel.personAId == linkExistingParentAsSpouseId && rel.personBId == savedPerson.id))
                            }
                            if (existingPartnerEdge != null) {
                                if (cleanParentAnniv.isNotBlank() && existingPartnerEdge.startDate != cleanParentAnniv) {
                                    repo.updateRelationship(
                                        spaceId = session.second.id,
                                        uid = session.first.userId,
                                        existingRelationships = currentData.relationships + createdLinks,
                                        relationship = existingPartnerEdge.copy(startDate = cleanParentAnniv)
                                    )
                                }
                            } else {
                                val partnerRes = repo.createRelationshipWithAutoLinks(
                                    space = session.second,
                                    uid = session.first.userId,
                                    existingRelationships = currentData.relationships + createdLinks,
                                    personAId = linkExistingParentAsSpouseId,
                                    personBId = savedPerson.id,
                                    type = RelationshipType.PARTNERSHIP,
                                    biologicalStatus = BiologicalStatus.BIOLOGICAL,
                                    partnershipStatus = PartnershipStatus.MARRIED,
                                    startDate = cleanParentAnniv,
                                    notes = relationshipNotes.ifBlank { "Parents" }
                                )
                                createdLinksCount += partnerRes.getOrDefault(emptyList()).size
                            }
                        } else if (cleanParentAnniv.isNotBlank()) {
                            repo.saveEvent(
                                space = session.second,
                                uid = session.first.userId,
                                personId = savedPerson.id,
                                title = "${savedPerson.fullName}'s Anniversary",
                                eventType = EventType.WEDDING_ANNIVERSARY,
                                eventDate = cleanParentAnniv,
                                timezoneId = TimeZone.getDefault().id,
                                description = "Wedding Anniversary",
                                reminderEnabled = true
                            )
                        }
                    }

                    // Attach connected relative to branch trees anchored on connectToPersonId (or parent branch trees for siblings)
                    val siblingParentIds = if (connectAsType == RelationshipType.SIBLING_FALLBACK) {
                        createdLinks
                            .filter { it.typeEnum == RelationshipType.PARENT_CHILD && it.personBId == savedPerson.id }
                            .map { it.personAId }
                            .toSet()
                    } else emptySet()

                    currentData.trees
                        .filter { tree ->
                            !tree.archived &&
                                tree.id != treeIdToAttach &&
                                savedPerson.id !in tree.personIds && (
                                    tree.referencePersonId == connectToPersonId ||
                                        (treeIdToAttach.isNullOrBlank() && connectToPersonId in tree.personIds) ||
                                        (siblingParentIds.isNotEmpty() &&
                                            connectToPersonId in tree.personIds &&
                                            siblingParentIds.any { it in tree.personIds })
                                )
                        }
                        .forEach { branchTree ->
                            repo.addExistingPersonToTree(session.second.id, session.first.userId, branchTree, savedPerson.id)
                        }
                }
                _statusBanner.value = if (connectAsType == RelationshipType.SIBLING_FALLBACK && createdLinksCount > 0) {
                    "Saved ${savedPerson.fullName} and auto-linked to parents & family relations."
                } else {
                    "Saved ${savedPerson.fullName}."
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to save profile."
            }
        }
    }

    fun updatePersonPhoto(person: Person, newPhotoUri: String) {
        val session = activeSessionPair() ?: return
        val currentData = (workspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repo.savePerson(
                space = session.second,
                uid = session.first.userId,
                person = person.copy(photoUri = newPhotoUri),
                treeIdToAttach = null,
                allTrees = currentData.trees,
                privateContact = null
            ).onSuccess {
                _statusBanner.value = if (newPhotoUri.isBlank()) {
                    "Removed profile photo for ${person.fullName}."
                } else {
                    "Updated profile photo for ${person.fullName}."
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to update profile photo."
            }
        }
    }

    fun updatePersonBirthOrderRank(person: Person, newRank: Long) {
        val session = activeSessionPair() ?: return
        val currentData = (workspaceState.value as? UiState.Success)?.data ?: return
        val clamped = newRank.coerceIn(0L, 100L)
        val updatedBirthOrder = when {
            clamped == 1L && person.birthOrderEnum == BirthOrder.UNKNOWN -> BirthOrder.ELDER.name
            clamped > 1L && person.birthOrderEnum == BirthOrder.UNKNOWN -> BirthOrder.YOUNGER.name
            else -> person.birthOrder
        }
        val updated = person.copy(
            birthOrderRank = clamped,
            birthOrder = updatedBirthOrder
        )
        viewModelScope.launch {
            repo.savePerson(
                space = session.second,
                uid = session.first.userId,
                person = updated,
                treeIdToAttach = null,
                allTrees = currentData.trees,
                privateContact = null
            ).onSuccess {
                _statusBanner.value = if (clamped > 0L) {
                    "Updated ${person.fullName}'s child birth order to #$clamped."
                } else {
                    "Cleared ${person.fullName}'s child birth order number."
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to update child order."
            }
        }
    }

    fun previewDeletion(personId: String): DeletionImpactPreview? {
        val currentData = (workspaceState.value as? UiState.Success)?.data ?: return null
        return RelationshipGraphEngine.previewPersonDeletion(
            personId = personId,
            persons = currentData.persons,
            relationships = currentData.relationships,
            trees = currentData.trees
        )
    }

    fun deletePersonSafely(personId: String) {
        val session = activeSessionPair() ?: return
        val currentData = (workspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repo.deletePersonSafely(
                spaceId = session.second.id,
                uid = session.first.userId,
                personId = personId,
                relationships = currentData.relationships,
                trees = currentData.trees
            ).onSuccess {
                if (_selectedPersonId.value == personId) _selectedPersonId.value = null
                _statusBanner.value = "Safely removed profile and updated connections."
            }
        }
    }

    fun createStandardOrCustomRelationship(
        personAId: String,
        personBId: String,
        type: RelationshipType,
        biologicalStatus: BiologicalStatus,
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
        saveAsTemplateName: String = "",
        extraCallingNameLang: String = "",
        extraCallingNameTerm: String = "",
        extraCallingNameTranslit: String = "",
    ) {
        val session = activeSessionPair() ?: return
        val currentData = (workspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            var templateId = ""
            if (saveAsTemplateName.isNotBlank() && type == RelationshipType.CUSTOM) {
                repo.saveCustomTemplate(
                    space = session.second,
                    uid = session.first.userId,
                    templateName = saveAsTemplateName,
                    forwardLabel = customForwardLabel,
                    inverseLabel = customInverseLabel,
                    symmetric = symmetric,
                    categoryTag = customCategory,
                    colorToken = customColorToken,
                    lineStyle = customLineStyle
                ).onSuccess { templateId = it.id }
            }

            repo.createRelationship(
                space = session.second,
                uid = session.first.userId,
                existingRelationships = currentData.relationships,
                personAId = personAId,
                personBId = personBId,
                type = type,
                biologicalStatus = biologicalStatus,
                partnershipStatus = partnershipStatus,
                startDate = startDate,
                endDate = endDate,
                customForwardLabel = customForwardLabel,
                customInverseLabel = customInverseLabel,
                symmetric = symmetric,
                customCategory = customCategory,
                customColorToken = customColorToken,
                customLineStyle = customLineStyle,
                customTemplateId = templateId,
                notes = notes
            ).onSuccess { rel ->
                if (extraCallingNameTerm.isNotBlank() && extraCallingNameLang.isNotBlank()) {
                    repo.saveCustomCallingName(
                        space = session.second,
                        uid = session.first.userId,
                        targetType = CallingNameTargetType.RELATIONSHIP,
                        targetId = rel.id,
                        languageCode = extraCallingNameLang,
                        callingName = extraCallingNameTerm,
                        transliteration = extraCallingNameTranslit,
                        pronunciation = "",
                        familyTradition = customCategory.ifBlank { "Custom Relation" },
                        preferred = true
                    )
                }
                _statusBanner.value = if (type == RelationshipType.CUSTOM) {
                    "Added custom relation \"$customForwardLabel\"."
                } else {
                    "Added ${type.displayLabel} connection."
                }
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to add relationship."
            }
        }
    }

    fun updateRelationship(relationship: Relationship) {
        val session = activeSessionPair() ?: return
        val currentData = (workspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repo.updateRelationship(
                spaceId = session.second.id,
                uid = session.first.userId,
                existingRelationships = currentData.relationships,
                relationship = relationship
            ).onSuccess {
                _statusBanner.value = "Updated relationship status & details."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to update relationship."
            }
        }
    }

    fun setNoDirectConnectionBetween(personAId: String, personBId: String) {
        val session = activeSessionPair() ?: return
        val currentData = (workspaceState.value as? UiState.Success)?.data ?: return
        if (personAId == personBId) return
        val directEdges = currentData.relationships.filter { rel ->
            (rel.personAId == personAId && rel.personBId == personBId) ||
                (rel.personAId == personBId && rel.personBId == personAId)
        }
        if (directEdges.isEmpty()) {
            _statusBanner.value = "No Direct Connection — keeping them as independent blocks."
            return
        }
        viewModelScope.launch {
            var removed = 0
            directEdges.forEach { rel ->
                if (repo.deleteRelationship(session.second.id, session.first.userId, rel.id).isSuccess) {
                    removed++
                }
            }
            _statusBanner.value = if (removed > 0) {
                "Set No Direct Connection — blocks now remain separate with no link line."
            } else {
                "Unable to clear connection."
            }
        }
    }

    fun deleteRelationship(relationshipId: String) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.deleteRelationship(session.second.id, session.first.userId, relationshipId)
                .onSuccess { _statusBanner.value = "Removed relationship link." }
        }
    }

    // --- Natural Language Parsing & Confirmation Gate ---

    fun parseRelativeDescription(sentence: String, preferAi: Boolean = true) {
        val currentData = (workspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _nlParsingLoading.value = true
            val res = nlParser.parseDescription(
                sentence = sentence,
                referencePerson = currentData.referencePerson,
                existingPersons = currentData.persons,
                existingRelationships = currentData.relationships,
                preferAi = preferAi
            )
            res.onSuccess { proposal ->
                _proposedChanges.value = proposal
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Unable to parse sentence."
            }
            _nlParsingLoading.value = false
        }
    }

    fun dismissProposedChanges() { _proposedChanges.value = null }

    fun confirmProposedChanges() {
        val session = activeSessionPair() ?: return
        val currentData = (workspaceState.value as? UiState.Success)?.data ?: return
        val proposal = _proposedChanges.value ?: return
        viewModelScope.launch {
            repo.commitProposedGraphChanges(
                space = session.second,
                uid = session.first.userId,
                proposal = proposal,
                targetTree = currentData.activeTree,
                existingRelationships = currentData.relationships
            ).onSuccess {
                _proposedChanges.value = null
                _statusBanner.value = "Confirmed and added relative(s) to your family graph."
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to apply proposed graph changes."
            }
        }
    }

    // --- Calling Names, Events, Memories, Invitations ---

    fun saveCustomCallingName(
        targetType: CallingNameTargetType,
        targetId: String,
        languageCode: String,
        callingName: String,
        transliteration: String,
        pronunciation: String,
        familyTradition: String,
    ) {
        val session = activeSessionPair() ?: return
        val currentData = (workspaceState.value as? UiState.Success)?.data
        viewModelScope.launch {
            currentData?.callingNames
                ?.filter {
                    it.targetType == targetType.name &&
                        it.targetId == targetId &&
                        it.languageCode.equals(languageCode, ignoreCase = true)
                }
                ?.forEach { existing ->
                    repo.deleteCustomCallingName(session.second.id, session.first.userId, existing.id)
                }

            repo.saveCustomCallingName(
                space = session.second,
                uid = session.first.userId,
                targetType = targetType,
                targetId = targetId,
                languageCode = languageCode,
                callingName = callingName,
                transliteration = transliteration,
                pronunciation = pronunciation,
                familyTradition = familyTradition,
                preferred = true
            ).onSuccess {
                _statusBanner.value = "Saved custom label \"$callingName\"."
            }
        }
    }

    fun deleteCustomCallingName(callingNameId: String) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.deleteCustomCallingName(session.second.id, session.first.userId, callingNameId)
                .onSuccess {
                    _statusBanner.value = "Removed custom label."
                }
        }
    }

    fun saveCloseOne(
        ownerPersonId: String,
        existingEntryId: String?,
        relativeName: String,
        relationType: String,
        note: String = "",
        birthDate: String = "",
        phone: String = "",
        location: String = "",
        occupation: String = "",
    ) {
        val cleanName = relativeName.trim().take(120)
        val cleanType = relationType.trim().take(120)
        if (cleanName.isBlank() || cleanType.isBlank()) return
        val session = activeSessionPair() ?: return
        val currentData = (workspaceState.value as? UiState.Success)?.data
        val encodedDetails = CallingNameResolver.encodeCloseOneDetails(
            birthDate = birthDate,
            phone = phone,
            location = location,
            occupation = occupation
        )
        viewModelScope.launch {
            val existingEntry = existingEntryId?.let { id ->
                currentData?.callingNames?.firstOrNull { it.id == id }
            }
            val targetId = existingEntry?.targetId
                ?: CallingNameResolver.closeOneTargetId(ownerPersonId, UUID.randomUUID().toString().take(8))
            if (existingEntry != null) {
                repo.deleteCustomCallingName(session.second.id, session.first.userId, existingEntry.id)
            }
            repo.saveCustomCallingName(
                space = session.second,
                uid = session.first.userId,
                targetType = CallingNameTargetType.RELATIONSHIP,
                targetId = targetId,
                languageCode = "en",
                callingName = cleanName,
                transliteration = note.trim().take(120),
                pronunciation = encodedDetails,
                familyTradition = cleanType,
                preferred = true
            ).onSuccess {
                val verb = if (existingEntry != null) "Updated" else "Added"
                _statusBanner.value = "$verb \"$cleanName\" ($cleanType) under Close Ones."
            }
        }
    }

    fun saveEvent(
        personId: String,
        title: String,
        eventType: EventType,
        eventDate: String,
        timezoneId: String,
        description: String,
        reminderEnabled: Boolean,
    ) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.saveEvent(session.second, session.first.userId, personId, title, eventType, eventDate, timezoneId, description, reminderEnabled)
                .onSuccess { _statusBanner.value = "Saved event \"$title\"." }
                .onFailure { err -> _statusBanner.value = err.localizedMessage ?: "Failed to save event." }
        }
    }

    fun updateEvent(
        existing: com.example.domain.model.FamilyEvent,
        personId: String,
        title: String,
        eventType: EventType,
        eventDate: String,
        timezoneId: String,
        description: String,
        reminderEnabled: Boolean,
    ) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.updateEvent(
                space = session.second,
                uid = session.first.userId,
                existing = existing,
                personId = personId,
                title = title,
                eventType = eventType,
                eventDate = eventDate,
                timezoneId = timezoneId,
                description = description,
                reminderEnabled = reminderEnabled
            )
                .onSuccess { updated -> _statusBanner.value = "Updated event \"${updated.title}\"." }
                .onFailure { err -> _statusBanner.value = err.localizedMessage ?: "Failed to update event." }
        }
    }

    fun deleteEvent(eventId: String) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.deleteEvent(session.second.id, session.first.userId, eventId)
                .onSuccess { _statusBanner.value = "Deleted event." }
                .onFailure { err -> _statusBanner.value = err.localizedMessage ?: "Could not delete event." }
        }
    }

    fun saveMemory(
        title: String,
        description: String,
        memoryType: MemoryType,
        eventDate: String,
        mediaUri: String,
        linkedPersonIds: List<String>,
    ) {
        savePersonMemory(
            title = title,
            description = description,
            memoryType = memoryType,
            eventDate = eventDate,
            mediaUri = mediaUri,
            linkedPersonIds = linkedPersonIds,
            emotionColor = MemoryEmotionColor.NONE
        )
    }

    fun savePersonMemory(
        title: String,
        description: String,
        memoryType: MemoryType,
        eventDate: String,
        mediaUri: String,
        linkedPersonIds: List<String>,
        emotionColor: MemoryEmotionColor,
    ) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.saveMemory(
                space = session.second,
                uid = session.first.userId,
                title = title,
                description = description,
                memoryType = memoryType,
                eventDate = eventDate,
                mediaUri = mediaUri,
                linkedPersonIds = linkedPersonIds,
                emotionColor = emotionColor
            )
                .onSuccess { saved -> _statusBanner.value = "Saved memory \"${saved.title}\"." }
                .onFailure { err -> _statusBanner.value = err.localizedMessage ?: "Failed to save memory." }
        }
    }

    fun updateMemoryEmotion(memory: FamilyMemory, emotionColor: MemoryEmotionColor) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.updateMemoryEmotion(session.second, session.first.userId, memory, emotionColor)
                .onFailure { err -> _statusBanner.value = err.localizedMessage ?: "Failed to update emotion color." }
        }
    }

    fun updatePersonMemory(
        existing: FamilyMemory,
        title: String,
        description: String,
        memoryType: MemoryType,
        eventDate: String,
        mediaUri: String,
        emotionColor: MemoryEmotionColor,
        linkedPersonIds: List<String> = existing.linkedPersonIds,
    ) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.updateMemory(
                space = session.second,
                uid = session.first.userId,
                existing = existing,
                title = title,
                description = description,
                memoryType = memoryType,
                eventDate = eventDate,
                mediaUri = mediaUri,
                emotionColor = emotionColor,
                linkedPersonIds = linkedPersonIds
            )
                .onSuccess { updated -> _statusBanner.value = "Updated memory \"${updated.title}\"." }
                .onFailure { err -> _statusBanner.value = err.localizedMessage ?: "Failed to update memory." }
        }
    }

    fun deleteMemory(memoryId: String) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.deleteMemory(session.second.id, session.first.userId, memoryId)
                .onSuccess { _statusBanner.value = "Removed memory from folder." }
                .onFailure { err -> _statusBanner.value = err.localizedMessage ?: "Could not delete memory." }
        }
    }

    fun saveLendingRecord(record: LendingRecord) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.saveLendingRecord(
                space = session.second,
                uid = session.first.userId,
                record = record
            ).onSuccess { saved ->
                val verb = if (saved.directionEnum == LendingDirection.LENT) "lent" else "borrowed"
                _statusBanner.value = "Saved $verb item \"${saved.itemName}\"."
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to save item."
            }
        }
    }

    fun toggleLendingReturned(record: LendingRecord) {
        val session = activeSessionPair() ?: return
        val nextReturned = !record.returned
        viewModelScope.launch {
            repo.saveLendingRecord(
                space = session.second,
                uid = session.first.userId,
                record = record.copy(returned = nextReturned)
            ).onSuccess { saved ->
                _statusBanner.value = if (nextReturned) {
                    "Marked \"${saved.itemName}\" as returned."
                } else {
                    "Marked \"${saved.itemName}\" as pending return."
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to update item status."
            }
        }
    }

    fun deleteLendingRecord(recordId: String) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.deleteLendingRecord(session.second.id, session.first.userId, recordId)
                .onSuccess { _statusBanner.value = "Removed lending/borrowed record." }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Unable to remove record." }
        }
    }

    fun quickAddPersonForLending(
        fullName: String,
        nickname: String,
        gender: Gender,
        city: String,
        relationTag: String,
        onCreated: (Person) -> Unit,
    ) {
        val cleanName = fullName.trim()
        if (cleanName.isBlank()) return
        val session = activeSessionPair() ?: return
        val currentData = (workspaceState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            val newPerson = Person(
                fullName = cleanName,
                nickname = nickname.trim(),
                gender = gender.name,
                city = city.trim(),
                living = true
            )
            repo.savePerson(
                space = session.second,
                uid = session.first.userId,
                person = newPerson,
                treeIdToAttach = currentData.activeTree?.id,
                allTrees = currentData.trees,
                privateContact = null
            ).onSuccess { savedPerson ->
                val refId = currentData.referencePerson?.id ?: session.second.selfPersonId
                val cleanTag = relationTag.trim()
                if (cleanTag.isNotBlank() && refId.isNotBlank() && refId != savedPerson.id) {
                    repo.createRelationship(
                        space = session.second,
                        uid = session.first.userId,
                        existingRelationships = currentData.relationships,
                        personAId = refId,
                        personBId = savedPerson.id,
                        type = RelationshipType.CUSTOM,
                        biologicalStatus = BiologicalStatus.SOCIAL,
                        partnershipStatus = PartnershipStatus.NONE,
                        startDate = "",
                        endDate = "",
                        customForwardLabel = cleanTag,
                        customInverseLabel = cleanTag,
                        symmetric = true,
                        customCategory = if (cleanTag.contains("Friend", ignoreCase = true)) "Friends" else "Known",
                        customColorToken = EdgeColorToken.TEAL,
                        customLineStyle = EdgeLineStyle.DASHED,
                        customTemplateId = "",
                        notes = "Added from Lent & Borrowed tracker"
                    )
                }
                _statusBanner.value = "Added ${savedPerson.fullName}."
                onCreated(savedPerson)
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to add person."
            }
        }
    }

    fun createInvitation(treeId: String, role: String, email: String) {
        val session = activeSessionPair() ?: return
        viewModelScope.launch {
            repo.createInvitation(session.second, session.first.userId, treeId, role, email)
                .onSuccess { (_, secret) ->
                    _lastInviteSecret.value = secret
                    _statusBanner.value = "Invitation created. View your private code in Settings → Sync & Invitations."
                }
                .onFailure { err ->
                    _statusBanner.value = err.message ?: "Unable to create invitation."
                }
        }
    }

    fun revokeInvitation(inviteId: String) {
        viewModelScope.launch { repo.revokeInvitation(inviteId) }
    }

    fun dismissConflict(conflictId: String) {
        viewModelScope.launch { repo.dismissConflict(conflictId) }
    }

    // --- Backup Export / Import & Sample Seed ---

    fun generateBackupJson(passphrase: String = "") {
        val data = (workspaceState.value as? UiState.Success)?.data ?: return
        val trimmedPass = passphrase.trim()
        runCatching {
            if (trimmedPass.isNotEmpty()) {
                BackupManager.exportEncryptedToJson(
                    trees = data.trees,
                    persons = data.persons,
                    relationships = data.relationships,
                    customTemplates = data.customTemplates,
                    callingNames = data.callingNames,
                    events = data.events,
                    memories = data.memories,
                    lendingRecords = data.lendingRecords,
                    passphrase = trimmedPass
                )
            } else {
                BackupManager.exportToJson(
                    trees = data.trees,
                    persons = data.persons,
                    relationships = data.relationships,
                    customTemplates = data.customTemplates,
                    callingNames = data.callingNames,
                    events = data.events,
                    memories = data.memories,
                    lendingRecords = data.lendingRecords
                )
            }
        }.onSuccess { json ->
            _exportJsonOutput.value = json
        }.onFailure { err ->
            _statusBanner.value = err.message ?: "Unable to generate backup."
        }
    }

    fun clearExportJson() { _exportJsonOutput.value = null }

    fun previewImportJson(rawJson: String, passphrase: String = "") {
        val data = (workspaceState.value as? UiState.Success)?.data ?: return
        BackupManager.parseAndPreviewImport(rawJson, data.persons, passphrase)
            .onSuccess { _importPreview.value = it }
            .onFailure { _statusBanner.value = it.message ?: "Invalid backup JSON." }
    }

    fun cancelImportPreview() { _importPreview.value = null }

    fun confirmImportBackup() {
        val session = activeSessionPair() ?: return
        val preview = _importPreview.value ?: return
        viewModelScope.launch {
            repo.importBackupPayload(session.second, session.first.userId, preview.payload)
                .onSuccess {
                    _importPreview.value = null
                    _statusBanner.value = "Imported ${preview.newPersonCount} profiles & ${preview.newTreeCount} branches."
                }.onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Backup import failed."
                }
        }
    }

    fun loadSampleExtendedFamily() {
        val session = activeSessionPair() ?: return
        val data = (workspaceState.value as? UiState.Success)?.data ?: return
        val selfPerson = data.persons.firstOrNull { it.id == session.second.selfPersonId } ?: data.persons.firstOrNull()
        viewModelScope.launch {
            _statusBanner.value = "Creating 3-generation multi-branch sample family..."
            repo.seedSampleExtendedFamily(session.second, session.first.userId, selfPerson)
                .onSuccess {
                    _statusBanner.value = "Loaded 3-generation family across Paternal, Maternal & In-Law trees!"
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Failed to seed sample family."
                }
        }
    }

    override fun onCleared() {
        lanSyncController.shutdown()
        super.onCleared()
    }
}
