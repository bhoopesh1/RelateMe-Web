package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.LocalCryptoHelper
import com.example.core.OperationType
import com.example.core.SecuritySanitizer
import com.example.core.handleFirestoreError
import com.example.data.local.BackupPayload
import com.example.data.local.CachedCallingNameEntity
import com.example.data.local.CachedCustomTemplateEntity
import com.example.data.local.CachedEventEntity
import com.example.data.local.CachedLendingRecordEntity
import com.example.data.local.CachedMemoryEntity
import com.example.data.local.CachedPersonEntity
import com.example.data.local.CachedPrivateContactEntity
import com.example.data.local.CachedRelationshipEntity
import com.example.data.local.CachedSpaceEntity
import com.example.data.local.CachedTreeEntity
import com.example.data.local.PendingMutationEntity
import com.example.data.local.RelateYouDao
import com.example.data.local.RelateYouDatabase
import com.example.data.lansync.LanSyncJson
import com.example.data.lansync.LanSyncSnapshot
import com.example.data.lansync.toDomainSafe
import com.example.data.lansync.toLanDto
import com.example.data.local.SyncConflictEntity
import com.example.domain.engine.PersonMemoriesHelper
import com.example.domain.engine.RelationshipGraphEngine
import com.example.domain.engine.SiblingAutoLinkPlanner
import com.example.domain.model.BiologicalStatus
import com.example.domain.model.BirthOrder
import com.example.domain.model.CallingNameTargetType
import com.example.domain.model.CustomCallingName
import com.example.domain.model.CustomRelationTemplate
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
import com.example.domain.model.SpaceHelper
import com.example.domain.model.UserProfile
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

private const val TAG = "FamilyRepository"

class FamilyRepository(private val context: Context) {

    companion object {
        const val GUEST_UID = "guest_local"
        const val GUEST_SPACE_ID = "space_guest_local"

        fun isGuestUid(uid: String): Boolean = uid == GUEST_UID
    }

    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
    }

    private val dao: RelateYouDao by lazy {
        RelateYouDatabase.getInstance(context).dao()
    }

    private val cacheScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lastMemoryTimestampMillis = AtomicLong(0L)

    private fun nextMemoryTimestampMillis(): Long =
        lastMemoryTimestampMillis.updateAndGet { prev ->
            maxOf(System.currentTimeMillis(), prev + 1L)
        }

    fun observePendingMutations(): Flow<List<PendingMutationEntity>> = dao.observePendingMutations()
    fun observeConflicts(): Flow<List<SyncConflictEntity>> = dao.observeConflicts()

    suspend fun dismissConflict(conflictId: String) {
        dao.deleteConflict(conflictId)
    }

    suspend fun markPendingMutationSynced(id: String) {
        dao.deletePendingMutation(id)
    }

    // --- Guest Local Mode Bootstrapping (100% On-Device Room, Zero Firestore Calls) ---

    suspend fun ensureGuestWorkspace(prefs: LocalAppPreferences): Result<Pair<UserProfile, FamilySpace>> {
        return try {
            val guestProfile = UserProfile(
                id = GUEST_UID,
                userId = GUEST_UID,
                displayName = "Guest Historian",
                primaryLanguage = prefs.primaryLanguage,
                secondaryLanguage = prefs.secondaryLanguage,
                comparisonLanguages = prefs.comparisonLanguages,
                regionCode = prefs.regionCode,
                themeMode = prefs.themeMode.name,
                rtlPreviewEnabled = prefs.rtlPreviewEnabled,
                defaultSpaceId = GUEST_SPACE_ID
            )

            val existingSpace = dao.getSpaceById(GUEST_SPACE_ID)?.toDomain()
            val hasGuestContent = dao.getTreesForSpace(GUEST_SPACE_ID).isNotEmpty() &&
                dao.getPersonsForSpace(GUEST_SPACE_ID).isNotEmpty()
            val guestSpace = if (existingSpace != null && hasGuestContent) {
                existingSpace
            } else {
                val selfPersonId = "person_guest_self"
                val createdSpace = FamilySpace(
                    id = GUEST_SPACE_ID,
                    ownerId = GUEST_UID,
                    spaceName = "Guest Family Space (Local)",
                    selfPersonId = selfPersonId,
                    memberUids = listOf(GUEST_UID)
                )
                dao.upsertSpaces(listOf(CachedSpaceEntity.fromDomain(createdSpace)))

                val selfPerson = Person(
                    id = selfPersonId,
                    spaceId = GUEST_SPACE_ID,
                    ownerId = GUEST_UID,
                    memberUids = listOf(GUEST_UID),
                    fullName = "Me (Guest)",
                    gender = Gender.UNKNOWN.name,
                    birthOrder = BirthOrder.UNKNOWN.name,
                    living = true,
                    updatedBy = GUEST_UID
                )
                dao.upsertPersons(listOf(CachedPersonEntity.fromDomain(selfPerson)))

                val defaultTree = FamilyTree(
                    id = "tree_guest_main",
                    spaceId = GUEST_SPACE_ID,
                    ownerId = GUEST_UID,
                    memberUids = listOf(GUEST_UID),
                    treeName = "My Immediate Family",
                    description = "On-device family branch (Guest Mode)",
                    branchCategory = "CORE",
                    referencePersonId = selfPersonId,
                    rootPersonIds = listOf(selfPersonId),
                    personIds = listOf(selfPersonId),
                    updatedBy = GUEST_UID
                )
                dao.upsertTrees(listOf(CachedTreeEntity.fromDomain(defaultTree)))
                createdSpace
            }

            Result.success(guestProfile to guestSpace)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(IllegalStateException("Failed to initialize local guest workspace: ${e.localizedMessage}"))
        }
    }

    /**
     * Migrates any data created in Guest Mode into the user's Cloud Firestore space when they sign in.
     */
    suspend fun migrateGuestWorkspaceIfPresent(cloudUid: String, cloudSpace: FamilySpace): Result<Int> {
        return try {
            val guestPersons = dao.getPersonsForSpace(GUEST_SPACE_ID).map { it.toDomain() }
            val guestTrees = dao.getTreesForSpace(GUEST_SPACE_ID).map { it.toDomain() }
            val guestRels = dao.getRelationshipsForSpace(GUEST_SPACE_ID).map { it.toDomain() }
            val guestTemplates = dao.getCustomTemplatesForSpace(GUEST_SPACE_ID).map { it.toDomain() }
            val guestCalling = dao.getCallingNamesForSpace(GUEST_SPACE_ID).map { it.toDomain() }
            val guestEvents = dao.getEventsForSpace(GUEST_SPACE_ID).map { it.toDomain() }
            val guestMemories = dao.getMemoriesForSpace(GUEST_SPACE_ID).map { it.toDomain() }
            val guestLending = dao.getLendingRecordsForSpace(GUEST_SPACE_ID).map { it.toDomain() }

            val hasMeaningfulData = guestPersons.size > 1 || guestTrees.size > 1 || guestRels.isNotEmpty() ||
                guestEvents.isNotEmpty() || guestMemories.isNotEmpty() || guestCalling.isNotEmpty() ||
                guestLending.isNotEmpty()
            var totalMigrated = 0
            if (hasMeaningfulData) {
                val payload = BackupPayload(
                    schemaVersion = 1,
                    exportedAtMillis = System.currentTimeMillis(),
                    trees = guestTrees,
                    persons = guestPersons,
                    relationships = guestRels,
                    customTemplates = guestTemplates,
                    callingNames = guestCalling,
                    events = guestEvents,
                    memories = guestMemories,
                    lendingRecords = guestLending
                )
                importBackupPayload(cloudSpace, cloudUid, payload).getOrThrow()
                totalMigrated += guestPersons.size
            }
            clearSpaceLocalData(GUEST_SPACE_ID)

            val guestAltSpaces = dao.getAllSpaces().filter { it.id.startsWith(SpaceHelper.GUEST_ALT_PREFIX) }
            for (altEntity in guestAltSpaces) {
                val altSpace = altEntity.toDomain()
                val altPersons = dao.getPersonsForSpace(altSpace.id).map { it.toDomain() }
                val altTrees = dao.getTreesForSpace(altSpace.id).map { it.toDomain() }
                val altRels = dao.getRelationshipsForSpace(altSpace.id).map { it.toDomain() }
                val altTemplates = dao.getCustomTemplatesForSpace(altSpace.id).map { it.toDomain() }
                val altCalling = dao.getCallingNamesForSpace(altSpace.id).map { it.toDomain() }
                val altEvents = dao.getEventsForSpace(altSpace.id).map { it.toDomain() }
                val altMemories = dao.getMemoriesForSpace(altSpace.id).map { it.toDomain() }
                val altLending = dao.getLendingRecordsForSpace(altSpace.id).map { it.toDomain() }
                if (altPersons.isNotEmpty() || altTrees.isNotEmpty() || altLending.isNotEmpty()) {
                    val cloudAltId = "${SpaceHelper.CLOUD_ALT_PREFIX}${UUID.randomUUID().toString().take(10)}"
                    val cloudAltSpace = FamilySpace(
                        id = cloudAltId,
                        ownerId = cloudUid,
                        spaceName = altSpace.spaceName,
                        selfPersonId = "",
                        memberUids = listOf(cloudUid)
                    )
                    db.collection("spaces").document(cloudAltId).set(cloudAltSpace.toCreateMap()).await()
                    val altPayload = BackupPayload(
                        schemaVersion = 1,
                        exportedAtMillis = System.currentTimeMillis(),
                        trees = altTrees,
                        persons = altPersons,
                        relationships = altRels,
                        customTemplates = altTemplates,
                        callingNames = altCalling,
                        events = altEvents,
                        memories = altMemories,
                        lendingRecords = altLending
                    )
                    importBackupPayload(cloudAltSpace, cloudUid, altPayload).getOrThrow()
                    totalMigrated += altPersons.size
                }
                clearSpaceLocalData(altSpace.id)
            }
            Result.success(totalMigrated)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Log.w(TAG, "Guest migration skipped or partial: ${e.message}")
            Result.failure(e)
        }
    }

    private suspend fun clearSpaceLocalData(spaceId: String) {
        dao.deleteSpaceById(spaceId)
        dao.clearTreesForSpace(spaceId)
        dao.clearPersonsForSpace(spaceId)
        dao.clearPrivateContactsForSpace(spaceId)
        dao.clearRelationshipsForSpace(spaceId)
        dao.clearCustomTemplatesForSpace(spaceId)
        dao.clearCallingNamesForSpace(spaceId)
        dao.clearEventsForSpace(spaceId)
        dao.clearMemoriesForSpace(spaceId)
        dao.clearLendingRecordsForSpace(spaceId)
    }

    /**
     * Purges all cached cloud-account data from Room on sign-out while preserving
     * any explicitly created local Guest Mode workspace.
     */
    suspend fun clearCloudCacheOnSignOut() {
        withContext(NonCancellable) {
            val guestAltPattern = "${SpaceHelper.GUEST_ALT_PREFIX}%"
            dao.deleteCloudPrivateContacts(GUEST_UID, GUEST_SPACE_ID, guestAltPattern)
            dao.deleteCloudMemories(GUEST_UID, GUEST_SPACE_ID, guestAltPattern)
            dao.deleteCloudEvents(GUEST_UID, GUEST_SPACE_ID, guestAltPattern)
            dao.deleteCloudCallingNames(GUEST_UID, GUEST_SPACE_ID, guestAltPattern)
            dao.deleteCloudCustomTemplates(GUEST_UID, GUEST_SPACE_ID, guestAltPattern)
            dao.deleteCloudLendingRecords(GUEST_UID, GUEST_SPACE_ID, guestAltPattern)
            dao.deleteCloudRelationships(GUEST_UID, GUEST_SPACE_ID, guestAltPattern)
            dao.deleteCloudPersons(GUEST_UID, GUEST_SPACE_ID, guestAltPattern)
            dao.deleteCloudTrees(GUEST_UID, GUEST_SPACE_ID, guestAltPattern)
            dao.deleteCloudSpaces(GUEST_UID, GUEST_SPACE_ID, guestAltPattern)
            dao.clearAllPendingMutations()
            dao.clearAllSyncConflicts()
        }
    }

    /**
     * Unconditionally wipes all local Room tables when an emergency security reset is triggered.
     */
    suspend fun wipeAllLocalVaultData() {
        withContext(NonCancellable) {
            dao.wipeAllPrivateContacts()
            dao.wipeAllMemories()
            dao.wipeAllEvents()
            dao.wipeAllCallingNames()
            dao.wipeAllCustomTemplates()
            dao.wipeAllLendingRecords()
            dao.wipeAllRelationships()
            dao.wipeAllPersons()
            dao.wipeAllTrees()
            dao.wipeAllSpaces()
            dao.clearAllPendingMutations()
            dao.clearAllSyncConflicts()
        }
    }

    // --- Cloud User Profile & Space Bootstrapping ---

    suspend fun ensureUserAndDefaultSpace(
        uid: String,
        displayName: String,
        prefs: LocalAppPreferences,
    ): Result<Pair<UserProfile, FamilySpace>> {
        if (isGuestUid(uid)) return ensureGuestWorkspace(prefs)
        return try {
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            val safeName = displayName.ifBlank { "Family Historian" }.take(100)

            var userProfile = if (userSnap.exists()) {
                userSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    ?: UserProfile(id = uid, userId = uid, displayName = safeName)
            } else {
                val created = UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = safeName,
                    primaryLanguage = prefs.primaryLanguage,
                    secondaryLanguage = prefs.secondaryLanguage,
                    comparisonLanguages = prefs.comparisonLanguages,
                    regionCode = prefs.regionCode,
                    themeMode = prefs.themeMode.name,
                    rtlPreviewEnabled = prefs.rtlPreviewEnabled,
                    defaultSpaceId = ""
                )
                userRef.set(created.toCreateMap()).await()
                created
            }

            val spaceSnaps = db.collection("spaces")
                .whereArrayContains("memberUids", uid)
                .get()
                .await()

            val existingSpaces = spaceSnaps.documents.mapNotNull { doc ->
                doc.toObject(FamilySpace::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

            val activeSpace = existingSpaces.firstOrNull { it.id == userProfile.defaultSpaceId }
                ?: existingSpaces.firstOrNull { !SpaceHelper.isAlternateSpace(it) }
                ?: existingSpaces.firstOrNull()
                ?: run {
                    val newSpaceId = "space_${uid.take(12)}_${UUID.randomUUID().toString().take(6)}"
                    val selfPersonId = "person_self_${UUID.randomUUID().toString().take(8)}"
                    val space = FamilySpace(
                        id = newSpaceId,
                        ownerId = uid,
                        spaceName = "$safeName's Family Space",
                        selfPersonId = selfPersonId,
                        memberUids = listOf(uid)
                    )
                    db.collection("spaces").document(newSpaceId).set(space.toCreateMap()).await()

                    val selfPerson = Person(
                        id = selfPersonId,
                        spaceId = newSpaceId,
                        ownerId = uid,
                        memberUids = listOf(uid),
                        fullName = safeName,
                        gender = Gender.UNKNOWN.name,
                        birthOrder = BirthOrder.UNKNOWN.name,
                        living = true,
                        updatedBy = uid
                    )
                    db.collection("spaces").document(newSpaceId)
                        .collection("persons").document(selfPersonId)
                        .set(selfPerson.toCreateMap()).await()

                    val defaultTreeId = "tree_main_${UUID.randomUUID().toString().take(8)}"
                    val defaultTree = FamilyTree(
                        id = defaultTreeId,
                        spaceId = newSpaceId,
                        ownerId = uid,
                        memberUids = listOf(uid),
                        treeName = "My Immediate Family",
                        description = "Primary family branch starting with $safeName",
                        branchCategory = "CORE",
                        referencePersonId = selfPersonId,
                        rootPersonIds = listOf(selfPersonId),
                        personIds = listOf(selfPersonId),
                        updatedBy = uid
                    )
                    db.collection("spaces").document(newSpaceId)
                        .collection("trees").document(defaultTreeId)
                        .set(defaultTree.toCreateMap()).await()

                    userRef.update(
                        mapOf(
                            "defaultSpaceId" to newSpaceId,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    userProfile = userProfile.copy(defaultSpaceId = newSpaceId)
                    space
                }

            dao.upsertSpaces((existingSpaces + activeSpace).distinctBy { it.id }.map { CachedSpaceEntity.fromDomain(it) })
            Result.success(userProfile to activeSpace)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val info = handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Log.e(TAG, "ensureUserAndDefaultSpace failed: $info", e)
            Result.failure(IllegalStateException("Failed to initialize family workspace: ${e.localizedMessage}"))
        }
    }

    suspend fun updateUserProfilePreferences(
        uid: String,
        primaryLanguage: String,
        secondaryLanguage: String,
        comparisonLanguages: List<String>,
        countryCode: String,
        regionCode: String,
        themeMode: String,
        rtlPreviewEnabled: Boolean,
    ): Result<Unit> {
        if (isGuestUid(uid)) return Result.success(Unit)
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "primaryLanguage" to primaryLanguage,
                    "secondaryLanguage" to secondaryLanguage,
                    "comparisonLanguages" to comparisonLanguages.distinct().take(15),
                    "countryCode" to countryCode,
                    "regionCode" to regionCode,
                    "themeMode" to themeMode,
                    "rtlPreviewEnabled" to rtlPreviewEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    // --- Real-Time Listeners (Cloud Firestore with Room Cache OR Pure Local Room for Guest Mode) ---

    fun observeSpaces(uid: String): Flow<List<FamilySpace>> {
        if (isGuestUid(uid)) {
            return dao.observeSpaces().map { list ->
                list.map { it.toDomain() }.filter {
                    it.ownerId == GUEST_UID || it.id == GUEST_SPACE_ID || SpaceHelper.isAlternateSpaceId(it.id)
                }
            }
        }
        return observeQueryList(
            query = db.collection("spaces").whereArrayContains("memberUids", uid),
            path = "spaces",
            clazz = FamilySpace::class.java,
            onCacheWrite = { list ->
                dao.upsertSpaces(list.map { CachedSpaceEntity.fromDomain(it) })
            }
        ).catch { err ->
            Log.w(TAG, "Spaces stream error, falling back to local cache: ${err.message}")
            dao.observeSpaces().collect { cached ->
                emit(cached.map { it.toDomain() }.filter { uid in it.memberUids || it.ownerId == uid })
            }
        }
    }

    fun observeTrees(spaceId: String, uid: String): Flow<List<FamilyTree>> {
        if (isGuestUid(uid)) {
            return dao.observeTrees(spaceId).map { list -> list.map { it.toDomain() } }
        }
        return observeQueryList(
            query = db.collection("spaces").document(spaceId).collection("trees")
                .whereArrayContains("memberUids", uid),
            path = "spaces/$spaceId/trees",
            clazz = FamilyTree::class.java,
            onCacheWrite = { list ->
                dao.clearTreesForSpace(spaceId)
                dao.upsertTrees(list.map { CachedTreeEntity.fromDomain(it) })
            }
        ).catch { err ->
            Log.w(TAG, "Trees stream error, falling back to local cache: ${err.message}")
            dao.observeTrees(spaceId).collect { cached -> emit(cached.map { it.toDomain() }) }
        }
    }

    fun observePersons(spaceId: String, uid: String): Flow<List<Person>> {
        if (isGuestUid(uid)) {
            return dao.observePersons(spaceId).map { list -> list.map { it.toDomain() } }
        }
        return observeQueryList(
            query = db.collection("spaces").document(spaceId).collection("persons")
                .whereArrayContains("memberUids", uid),
            path = "spaces/$spaceId/persons",
            clazz = Person::class.java,
            onCacheWrite = { list ->
                dao.clearPersonsForSpace(spaceId)
                dao.upsertPersons(list.map { CachedPersonEntity.fromDomain(it) })
            }
        ).catch {
            dao.observePersons(spaceId).collect { cached -> emit(cached.map { it.toDomain() }) }
        }
    }

    fun observePrivateContacts(spaceId: String, uid: String): Flow<List<PersonPrivateContact>> {
        if (isGuestUid(uid)) {
            return dao.observePrivateContacts(spaceId, uid).map { list -> list.map { it.toDomain() } }
        }
        return observeQueryList(
            query = db.collection("spaces").document(spaceId).collection("privateContacts")
                .whereEqualTo("ownerId", uid),
            path = "spaces/$spaceId/privateContacts",
            clazz = PersonPrivateContact::class.java,
            onCacheWrite = { list ->
                dao.upsertPrivateContacts(list.map { CachedPrivateContactEntity.fromDomain(it) })
            }
        ).catch {
            dao.observePrivateContacts(spaceId, uid).collect { cached -> emit(cached.map { it.toDomain() }) }
        }
    }

    fun observeRelationships(spaceId: String, uid: String): Flow<List<Relationship>> {
        if (isGuestUid(uid)) {
            return dao.observeRelationships(spaceId).map { list -> list.map { it.toDomain() } }
        }
        return observeQueryList(
            query = db.collection("spaces").document(spaceId).collection("relationships")
                .whereArrayContains("memberUids", uid),
            path = "spaces/$spaceId/relationships",
            clazz = Relationship::class.java,
            onCacheWrite = { list ->
                dao.clearRelationshipsForSpace(spaceId)
                dao.upsertRelationships(list.map { CachedRelationshipEntity.fromDomain(it) })
            }
        ).catch {
            dao.observeRelationships(spaceId).collect { cached -> emit(cached.map { it.toDomain() }) }
        }
    }

    fun observeCustomTemplates(spaceId: String, uid: String): Flow<List<CustomRelationTemplate>> {
        if (isGuestUid(uid)) {
            return dao.observeCustomTemplates(spaceId).map { list -> list.map { it.toDomain() } }
        }
        return observeQueryList(
            query = db.collection("spaces").document(spaceId).collection("customTemplates")
                .whereArrayContains("memberUids", uid),
            path = "spaces/$spaceId/customTemplates",
            clazz = CustomRelationTemplate::class.java,
            onCacheWrite = { list ->
                dao.clearCustomTemplatesForSpace(spaceId)
                dao.upsertCustomTemplates(list.map { CachedCustomTemplateEntity.fromDomain(it) })
            }
        ).catch {
            dao.observeCustomTemplates(spaceId).collect { cached -> emit(cached.map { it.toDomain() }) }
        }
    }

    fun observeCallingNames(spaceId: String, uid: String): Flow<List<CustomCallingName>> {
        if (isGuestUid(uid)) {
            return dao.observeCallingNames(spaceId).map { list -> list.map { it.toDomain() } }
        }
        return observeQueryList(
            query = db.collection("spaces").document(spaceId).collection("callingNames")
                .whereArrayContains("memberUids", uid),
            path = "spaces/$spaceId/callingNames",
            clazz = CustomCallingName::class.java,
            onCacheWrite = { list ->
                dao.clearCallingNamesForSpace(spaceId)
                dao.upsertCallingNames(list.map { CachedCallingNameEntity.fromDomain(it) })
            }
        ).catch {
            dao.observeCallingNames(spaceId).collect { cached -> emit(cached.map { it.toDomain() }) }
        }
    }

    fun observeEvents(spaceId: String, uid: String): Flow<List<FamilyEvent>> {
        if (isGuestUid(uid)) {
            return dao.observeEvents(spaceId).map { list -> list.map { it.toDomain() } }
        }
        return observeQueryList(
            query = db.collection("spaces").document(spaceId).collection("events")
                .whereArrayContains("memberUids", uid),
            path = "spaces/$spaceId/events",
            clazz = FamilyEvent::class.java,
            onCacheWrite = { list ->
                dao.clearEventsForSpace(spaceId)
                dao.upsertEvents(list.map { CachedEventEntity.fromDomain(it) })
            }
        ).catch {
            dao.observeEvents(spaceId).collect { cached -> emit(cached.map { it.toDomain() }) }
        }
    }

    fun observeMemories(spaceId: String, uid: String): Flow<List<FamilyMemory>> {
        if (isGuestUid(uid)) {
            return dao.observeMemories(spaceId).map { list -> list.map { it.toDomain() } }
        }
        return observeQueryList(
            query = db.collection("spaces").document(spaceId).collection("memories")
                .whereArrayContains("memberUids", uid),
            path = "spaces/$spaceId/memories",
            clazz = FamilyMemory::class.java,
            onCacheWrite = { list ->
                dao.clearMemoriesForSpace(spaceId)
                dao.upsertMemories(list.map { CachedMemoryEntity.fromDomain(it) })
            }
        ).catch {
            dao.observeMemories(spaceId).collect { cached -> emit(cached.map { it.toDomain() }) }
        }
    }

    fun observeLendingRecords(spaceId: String, uid: String): Flow<List<LendingRecord>> {
        if (isGuestUid(uid)) {
            return dao.observeLendingRecords(spaceId).map { list -> list.map { it.toDomain() } }
        }
        return observeQueryList(
            query = db.collection("spaces").document(spaceId).collection("lendingItems")
                .whereArrayContains("memberUids", uid),
            path = "spaces/$spaceId/lendingItems",
            clazz = LendingRecord::class.java,
            onCacheWrite = { list ->
                dao.clearLendingRecordsForSpace(spaceId)
                dao.upsertLendingRecords(list.map { CachedLendingRecordEntity.fromDomain(it) })
            }
        ).catch {
            dao.observeLendingRecords(spaceId).collect { cached -> emit(cached.map { it.toDomain() }) }
        }
    }

    fun observeInvitations(uid: String): Flow<List<Invitation>> {
        if (isGuestUid(uid)) return flowOf(emptyList())
        return observeQueryList(
            query = db.collection("invitations").whereEqualTo("ownerId", uid),
            path = "invitations",
            clazz = Invitation::class.java,
            onCacheWrite = {}
        ).catch { emit(emptyList()) }
    }

    private fun <T : Any> observeQueryList(
        query: Query,
        path: String,
        clazz: Class<T>,
        onCacheWrite: suspend (List<T>) -> Unit,
    ): Flow<List<T>> = callbackFlow {
        val registration = query.addSnapshotListener { snapshot, error ->
            if (error != null) {
                handleFirestoreError(error, OperationType.LIST, path)
                close(error)
                return@addSnapshotListener
            }
            if (snapshot != null) {
                val items = snapshot.documents.mapNotNull { doc ->
                    try {
                        doc.toObject(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } catch (e: Exception) {
                        Log.w(TAG, "Deserialization skip at $path/${doc.id}: ${e.message}")
                        null
                    }
                }
                cacheScope.launch {
                    try {
                        onCacheWrite(items)
                    } catch (ce: Exception) {
                        Log.w(TAG, "Cache write failed for $path", ce)
                    }
                }
                trySend(items)
            }
        }
        awaitClose { registration.remove() }
    }

    // --- Family Space & Multiple Family Trees Management ---

    suspend fun updateFamilySpace(
        space: FamilySpace,
        uid: String,
        spaceName: String,
        selfPersonId: String,
    ): Result<FamilySpace> {
        val cleanedName = spaceName.trim().take(120)
        if (cleanedName.isBlank()) {
            return Result.failure(IllegalArgumentException("Family space name cannot be empty."))
        }
        val updated = space.copy(
            spaceName = cleanedName,
            selfPersonId = selfPersonId.trim()
        )
        dao.upsertSpaces(listOf(CachedSpaceEntity.fromDomain(updated)))
        if (isGuestUid(uid)) {
            return Result.success(updated)
        }
        return try {
            db.collection("spaces").document(space.id).update(
                mapOf(
                    "spaceName" to updated.spaceName,
                    "selfPersonId" to updated.selfPersonId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(updated)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            queueIfOffline(e, space.id, "spaces", space.id, "UPSERT", "Update space ${updated.spaceName}", 1L)
            handleFirestoreError(e, OperationType.UPDATE, "spaces/${space.id}")
            Result.failure(e)
        }
    }

    suspend fun createAlternateSpace(
        uid: String,
        spaceName: String,
        selfDisplayName: String,
        initialGroupName: String,
    ): Result<FamilySpace> {
        val cleanedName = spaceName.trim().take(120)
        if (cleanedName.isBlank()) {
            return Result.failure(IllegalArgumentException("Alternate space name cannot be empty."))
        }
        val safeSelfName = selfDisplayName.trim().ifBlank { "Me" }.take(140)
        val safeGroupName = initialGroupName.trim().ifBlank { "Friends & Custom Blocks" }.take(120)
        val isGuest = isGuestUid(uid)
        val spaceId = if (isGuest) {
            "${SpaceHelper.GUEST_ALT_PREFIX}${UUID.randomUUID().toString().take(8)}"
        } else {
            "${SpaceHelper.CLOUD_ALT_PREFIX}${UUID.randomUUID().toString().take(10)}"
        }
        val selfPersonId = "person_alt_self_${UUID.randomUUID().toString().take(8)}"
        val initialTreeId = "tree_alt_${UUID.randomUUID().toString().take(8)}"
        val members = listOf(uid)

        val space = FamilySpace(
            id = spaceId,
            ownerId = uid,
            spaceName = cleanedName,
            selfPersonId = selfPersonId,
            memberUids = members
        )
        val selfPerson = Person(
            id = selfPersonId,
            spaceId = spaceId,
            ownerId = uid,
            memberUids = members,
            fullName = safeSelfName,
            gender = Gender.UNKNOWN.name,
            birthOrder = BirthOrder.UNKNOWN.name,
            living = true,
            updatedBy = uid
        )
        val initialTree = FamilyTree(
            id = initialTreeId,
            spaceId = spaceId,
            ownerId = uid,
            memberUids = members,
            treeName = safeGroupName,
            description = "Alternate space for friends & custom distant relatives. Unconnected people appear as independent blocks.",
            branchCategory = "ALTERNATE",
            referencePersonId = selfPersonId,
            rootPersonIds = listOf(selfPersonId),
            personIds = listOf(selfPersonId),
            updatedBy = uid
        )

        dao.upsertSpaces(listOf(CachedSpaceEntity.fromDomain(space)))
        dao.upsertPersons(listOf(CachedPersonEntity.fromDomain(selfPerson)))
        dao.upsertTrees(listOf(CachedTreeEntity.fromDomain(initialTree)))

        if (isGuest) {
            return Result.success(space)
        }

        return try {
            db.collection("spaces").document(spaceId).set(space.toCreateMap()).await()
            db.collection("spaces").document(spaceId)
                .collection("persons").document(selfPersonId)
                .set(selfPerson.toCreateMap()).await()
            db.collection("spaces").document(spaceId)
                .collection("trees").document(initialTreeId)
                .set(initialTree.toCreateMap()).await()
            Result.success(space)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, "spaces/$spaceId")
            Result.failure(e)
        }
    }

    suspend fun deleteAlternateSpace(spaceId: String, uid: String): Result<Unit> {
        if (!SpaceHelper.isAlternateSpaceId(spaceId)) {
            return Result.failure(IllegalArgumentException("Primary family space cannot be deleted."))
        }
        return try {
            clearSpaceLocalData(spaceId)
            if (!isGuestUid(uid)) {
                val spaceDoc = db.collection("spaces").document(spaceId)
                val subcollections = listOf(
                    "trees", "persons", "privateContacts", "relationships",
                    "customTemplates", "callingNames", "events", "memories", "lendingItems"
                )
                for (sub in subcollections) {
                    val snaps = spaceDoc.collection(sub).whereEqualTo("ownerId", uid).get().await()
                    snaps.documents.chunked(250).forEach { chunk ->
                        val batch = db.batch()
                        chunk.forEach { batch.delete(it.reference) }
                        batch.commit().await()
                    }
                }
                spaceDoc.delete().await()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, "spaces/$spaceId")
            Result.failure(e)
        }
    }

    suspend fun createFamilyTree(
        space: FamilySpace,
        uid: String,
        treeName: String,
        description: String,
        branchCategory: String,
        referencePersonId: String,
        initialPersonIds: List<String>,
        approvalRequired: Boolean = false,
        parentTreeId: String = "",
        anchorPersonId: String = "",
    ): Result<FamilyTree> {
        val treeId = "tree_${UUID.randomUUID().toString().take(10)}"
        val cleanParentTreeId = SecuritySanitizer.sanitizeId(parentTreeId)
        val cleanAnchorPersonId = SecuritySanitizer.sanitizeId(anchorPersonId)
        val cleanRefId = SecuritySanitizer.sanitizeId(referencePersonId).ifBlank { cleanAnchorPersonId }
        val combinedPersonIds = (initialPersonIds + listOfNotNull(cleanAnchorPersonId.takeIf { it.isNotBlank() }, cleanRefId.takeIf { it.isNotBlank() })).distinct()
        val combinedRootIds = listOfNotNull(cleanAnchorPersonId.takeIf { it.isNotBlank() }, cleanRefId.takeIf { it.isNotBlank() }).distinct()
        val tree = FamilyTree(
            id = treeId,
            spaceId = space.id,
            ownerId = uid,
            memberUids = space.memberUids.ifEmpty { listOf(uid) },
            treeName = treeName.trim(),
            description = description.trim(),
            branchCategory = branchCategory,
            referencePersonId = cleanRefId,
            parentTreeId = cleanParentTreeId,
            anchorPersonId = cleanAnchorPersonId,
            rootPersonIds = combinedRootIds,
            personIds = combinedPersonIds,
            archived = false,
            approvalRequired = approvalRequired,
            version = 1L,
            updatedBy = uid
        )
        if (isGuestUid(uid)) {
            dao.upsertTrees(listOf(CachedTreeEntity.fromDomain(tree)))
            return Result.success(tree)
        }
        return try {
            db.collection("spaces").document(space.id)
                .collection("trees").document(treeId)
                .set(tree.toCreateMap())
                .await()
            Result.success(tree)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            queueIfOffline(e, space.id, "trees", treeId, "UPSERT", "Create tree $treeName", 1L)
            handleFirestoreError(e, OperationType.CREATE, "spaces/${space.id}/trees/$treeId")
            Result.failure(e)
        }
    }

    suspend fun updateFamilyTree(
        spaceId: String,
        uid: String,
        tree: FamilyTree,
    ): Result<Unit> {
        if (isGuestUid(uid)) {
            dao.upsertTrees(listOf(CachedTreeEntity.fromDomain(tree.copy(version = tree.version + 1L, updatedBy = uid))))
            return Result.success(Unit)
        }
        return try {
            val docRef = db.collection("spaces").document(spaceId).collection("trees").document(tree.id)
            val remoteSnap = docRef.get().await()
            val remoteVer = remoteSnap.getLong("version") ?: tree.version
            if (remoteVer > tree.version) {
                dao.upsertConflict(
                    SyncConflictEntity(
                        id = "conf_${UUID.randomUUID().toString().take(8)}",
                        spaceId = spaceId,
                        entityType = "FamilyTree",
                        entityId = tree.id,
                        entityTitle = tree.treeName,
                        localSummary = "Local edit to tree '${tree.treeName}'",
                        remoteSummary = "Remote version $remoteVer updated by collaborator",
                        baseVersion = tree.version,
                        remoteVersion = remoteVer,
                        detectedAtMillis = System.currentTimeMillis()
                    )
                )
            }
            val nextVersion = maxOf(tree.version, remoteVer) + 1L
            docRef.update(
                mapOf(
                    "treeName" to tree.treeName.take(120),
                    "description" to tree.description.take(500),
                    "branchCategory" to tree.branchCategory.take(64),
                    "referencePersonId" to tree.referencePersonId,
                    "parentTreeId" to SecuritySanitizer.sanitizeId(tree.parentTreeId).take(128),
                    "anchorPersonId" to SecuritySanitizer.sanitizeId(tree.anchorPersonId).take(128),
                    "rootPersonIds" to tree.rootPersonIds.distinct().take(50),
                    "personIds" to tree.personIds.distinct().take(500),
                    "archived" to tree.archived,
                    "approvalRequired" to tree.approvalRequired,
                    "version" to nextVersion,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            queueIfOffline(e, spaceId, "trees", tree.id, "UPSERT", "Update tree ${tree.treeName}", tree.version)
            handleFirestoreError(e, OperationType.UPDATE, "spaces/$spaceId/trees/${tree.id}")
            Result.failure(e)
        }
    }

    suspend fun addExistingPersonToTree(
        spaceId: String,
        uid: String,
        tree: FamilyTree,
        personId: String,
    ): Result<Unit> {
        if (personId in tree.personIds) return Result.success(Unit)
        return updateFamilyTree(
            spaceId = spaceId,
            uid = uid,
            tree = tree.copy(personIds = (tree.personIds + personId).distinct())
        )
    }

    suspend fun mergeFamilyTrees(
        spaceId: String,
        uid: String,
        sourceTree: FamilyTree,
        targetTree: FamilyTree,
        archiveSourceAfterMerge: Boolean = true,
    ): Result<Unit> {
        val mergedPersonIds = (targetTree.personIds + sourceTree.personIds).distinct()
        val mergedRoots = (targetTree.rootPersonIds + sourceTree.rootPersonIds).distinct()
        val targetUpdate = updateFamilyTree(
            spaceId,
            uid,
            targetTree.copy(personIds = mergedPersonIds, rootPersonIds = mergedRoots)
        )
        if (targetUpdate.isFailure) return targetUpdate
        if (archiveSourceAfterMerge) {
            return updateFamilyTree(spaceId, uid, sourceTree.copy(archived = true))
        }
        return Result.success(Unit)
    }

    suspend fun deleteFamilyTree(spaceId: String, uid: String, treeId: String): Result<Unit> {
        if (isGuestUid(uid)) {
            dao.deleteTreeById(treeId)
            return Result.success(Unit)
        }
        return try {
            db.collection("spaces").document(spaceId).collection("trees").document(treeId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, "spaces/$spaceId/trees/$treeId")
            Result.failure(e)
        }
    }

    // --- Person & Private Contact CRUD ---

    suspend fun savePerson(
        space: FamilySpace,
        uid: String,
        person: Person,
        treeIdToAttach: String?,
        allTrees: List<FamilyTree>,
        privateContact: PersonPrivateContact?,
    ): Result<Person> {
        val isNew = person.id.isBlank()
        val personId = if (isNew) "person_${UUID.randomUUID().toString().take(10)}" else SecuritySanitizer.sanitizeId(person.id).ifBlank { "person_${UUID.randomUUID().toString().take(10)}" }
        val cleanName = SecuritySanitizer.sanitizeText(person.fullName, 140, allowNewlines = false)
        if (cleanName.isBlank()) {
            return Result.failure(IllegalArgumentException("Name cannot be empty."))
        }
        val normalized = person.copy(
            id = personId,
            spaceId = space.id,
            ownerId = person.ownerId.ifBlank { uid },
            memberUids = space.memberUids.ifEmpty { listOf(uid) },
            fullName = cleanName,
            nickname = SecuritySanitizer.sanitizeText(person.nickname, 100, allowNewlines = false),
            age = com.example.domain.engine.AgeCalculationHelper.sanitizeStoredAgeInput(
                SecuritySanitizer.sanitizeText(person.age, 32, allowNewlines = false)
            ),
            photoUri = SecuritySanitizer.sanitizeMediaUri(person.photoUri),
            country = SecuritySanitizer.sanitizeText(person.country, 100, allowNewlines = false),
            state = SecuritySanitizer.sanitizeText(person.state, 100, allowNewlines = false),
            district = SecuritySanitizer.sanitizeText(person.district, 100, allowNewlines = false),
            city = SecuritySanitizer.sanitizeText(person.city, 100, allowNewlines = false),
            place = SecuritySanitizer.sanitizeText(person.place, 120, allowNewlines = false),
            occupation = SecuritySanitizer.sanitizeText(person.occupation, 120, allowNewlines = false),
            notes = SecuritySanitizer.sanitizeText(person.notes, 2000),
            updatedBy = uid
        )

        if (isGuestUid(uid)) {
            val stored = if (isNew) normalized else normalized.copy(version = normalized.version + 1L)
            dao.upsertPersons(listOf(CachedPersonEntity.fromDomain(stored)))
            if (!treeIdToAttach.isNullOrBlank()) {
                allTrees.firstOrNull { it.id == treeIdToAttach }?.let { tree ->
                    if (personId !in tree.personIds) {
                        addExistingPersonToTree(space.id, uid, tree, personId)
                    }
                }
            }
            if (privateContact != null &&
                (privateContact.phone.isNotBlank() || privateContact.email.isNotBlank() || privateContact.privateNotes.isNotBlank())
            ) {
                val contactModel = privateContact.copy(id = personId, spaceId = space.id, ownerId = uid, personId = personId)
                dao.upsertPrivateContacts(listOf(CachedPrivateContactEntity.fromDomain(contactModel)))
            }
            return Result.success(stored)
        }

        return try {
            val docRef = db.collection("spaces").document(space.id).collection("persons").document(personId)
            if (isNew) {
                docRef.set(normalized.toCreateMap()).await()
            } else {
                val remoteSnap = docRef.get().await()
                val remoteVer = remoteSnap.getLong("version") ?: normalized.version
                if (remoteVer > normalized.version) {
                    dao.upsertConflict(
                        SyncConflictEntity(
                            id = "conf_${UUID.randomUUID().toString().take(8)}",
                            spaceId = space.id,
                            entityType = "Person",
                            entityId = personId,
                            entityTitle = normalized.fullName,
                            localSummary = "Local edit to ${normalized.fullName}",
                            remoteSummary = "Remote version $remoteVer changed by collaborator",
                            baseVersion = normalized.version,
                            remoteVersion = remoteVer,
                            detectedAtMillis = System.currentTimeMillis()
                        )
                    )
                }
                docRef.update(
                    mapOf(
                        "fullName" to normalized.fullName.take(140),
                        "nickname" to normalized.nickname.take(100),
                        "gender" to normalized.gender,
                        "birthDate" to normalized.birthDate.take(32),
                        "deathDate" to normalized.deathDate.take(32),
                        "age" to normalized.age.take(32),
                        "birthOrder" to normalized.birthOrder,
                        "birthOrderRank" to normalized.birthOrderRank.coerceIn(0L, 100L),
                        "living" to normalized.living,
                        "photoUri" to normalized.photoUri.take(1000),
                        "country" to normalized.country.take(100),
                        "state" to normalized.state.take(100),
                        "district" to normalized.district.take(100),
                        "city" to normalized.city.take(100),
                        "place" to normalized.place.take(120),
                        "occupation" to normalized.occupation.take(120),
                        "languagesSpoken" to normalized.languagesSpoken.take(25),
                        "notes" to normalized.notes.take(2000),
                        "hiddenFromGuests" to normalized.hiddenFromGuests,
                        "version" to (maxOf(normalized.version, remoteVer) + 1L),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            if (!treeIdToAttach.isNullOrBlank()) {
                allTrees.firstOrNull { it.id == treeIdToAttach }?.let { tree ->
                    if (personId !in tree.personIds) {
                        addExistingPersonToTree(space.id, uid, tree, personId)
                    }
                }
            }

            if (privateContact != null &&
                (privateContact.phone.isNotBlank() || privateContact.email.isNotBlank() || privateContact.privateNotes.isNotBlank())
            ) {
                val contactRef = db.collection("spaces").document(space.id)
                    .collection("privateContacts").document(personId)
                val existingContact = contactRef.get().await()
                val contactModel = privateContact.copy(
                    id = personId,
                    spaceId = space.id,
                    ownerId = uid,
                    personId = personId
                )
                if (existingContact.exists()) {
                    contactRef.update(
                        mapOf(
                            "phone" to contactModel.phone.take(40),
                            "email" to contactModel.email.take(160),
                            "privateNotes" to contactModel.privateNotes.take(2000),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    contactRef.set(contactModel.toCreateMap()).await()
                }
            }

            Result.success(normalized)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            queueIfOffline(e, space.id, "persons", personId, "UPSERT", "Save person ${normalized.fullName}", normalized.version)
            handleFirestoreError(e, OperationType.WRITE, "spaces/${space.id}/persons/$personId")
            Result.failure(e)
        }
    }

    suspend fun deletePersonSafely(
        spaceId: String,
        uid: String,
        personId: String,
        relationships: List<Relationship>,
        trees: List<FamilyTree>,
    ): Result<Unit> {
        if (isGuestUid(uid)) {
            relationships.filter { it.personAId == personId || it.personBId == personId }.forEach {
                dao.deleteRelationshipById(it.id)
            }
            trees.filter { personId in it.personIds || personId in it.rootPersonIds || it.referencePersonId == personId }.forEach { tree ->
                val nextPersons = tree.personIds.filterNot { it == personId }
                val nextRoots = tree.rootPersonIds.filterNot { it == personId }
                val nextRef = if (tree.referencePersonId == personId) nextPersons.firstOrNull().orEmpty() else tree.referencePersonId
                dao.upsertTrees(
                    listOf(
                        CachedTreeEntity.fromDomain(
                            tree.copy(
                                personIds = nextPersons,
                                rootPersonIds = nextRoots,
                                referencePersonId = nextRef,
                                version = tree.version + 1L,
                                updatedBy = uid
                            )
                        )
                    )
                )
            }
            dao.deletePersonById(personId)
            return Result.success(Unit)
        }

        return try {
            val batch = db.batch()
            relationships.filter { it.personAId == personId || it.personBId == personId }.forEach { rel ->
                val relRef = db.collection("spaces").document(spaceId).collection("relationships").document(rel.id)
                batch.delete(relRef)
            }
            trees.filter { personId in it.personIds || personId in it.rootPersonIds || it.referencePersonId == personId }.forEach { tree ->
                val treeRef = db.collection("spaces").document(spaceId).collection("trees").document(tree.id)
                val nextPersons = tree.personIds.filterNot { it == personId }
                val nextRoots = tree.rootPersonIds.filterNot { it == personId }
                val nextRef = if (tree.referencePersonId == personId) nextPersons.firstOrNull().orEmpty() else tree.referencePersonId
                batch.update(
                    treeRef,
                    mapOf(
                        "personIds" to nextPersons,
                        "rootPersonIds" to nextRoots,
                        "referencePersonId" to nextRef,
                        "version" to (tree.version + 1L),
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            val personRef = db.collection("spaces").document(spaceId).collection("persons").document(personId)
            batch.delete(personRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, "spaces/$spaceId/persons/$personId")
            Result.failure(e)
        }
    }

    // --- Relationships & Custom Relationship Adder ---

    suspend fun createRelationship(
        space: FamilySpace,
        uid: String,
        existingRelationships: List<Relationship>,
        personAId: String,
        personBId: String,
        type: RelationshipType,
        biologicalStatus: BiologicalStatus = BiologicalStatus.BIOLOGICAL,
        partnershipStatus: PartnershipStatus = PartnershipStatus.NONE,
        startDate: String = "",
        endDate: String = "",
        customForwardLabel: String = "",
        customInverseLabel: String = "",
        symmetric: Boolean = false,
        customCategory: String = "",
        customColorToken: EdgeColorToken = EdgeColorToken.GOLD,
        customLineStyle: EdgeLineStyle = EdgeLineStyle.DASHED,
        customTemplateId: String = "",
        notes: String = "",
    ): Result<Relationship> = createRelationshipWithAutoLinks(
        space = space,
        uid = uid,
        existingRelationships = existingRelationships,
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
        customTemplateId = customTemplateId,
        notes = notes
    ).map { it.first() }

    suspend fun createRelationshipWithAutoLinks(
        space: FamilySpace,
        uid: String,
        existingRelationships: List<Relationship>,
        personAId: String,
        personBId: String,
        type: RelationshipType,
        biologicalStatus: BiologicalStatus = BiologicalStatus.BIOLOGICAL,
        partnershipStatus: PartnershipStatus = PartnershipStatus.NONE,
        startDate: String = "",
        endDate: String = "",
        customForwardLabel: String = "",
        customInverseLabel: String = "",
        symmetric: Boolean = false,
        customCategory: String = "",
        customColorToken: EdgeColorToken = EdgeColorToken.GOLD,
        customLineStyle: EdgeLineStyle = EdgeLineStyle.DASHED,
        customTemplateId: String = "",
        notes: String = "",
    ): Result<List<Relationship>> {
        if (personAId == personBId) {
            return Result.failure(IllegalArgumentException("Cannot link a person to themselves."))
        }
        if (type == RelationshipType.PARENT_CHILD &&
            RelationshipGraphEngine.wouldCreateParentCycle(existingRelationships, personAId, personBId)
        ) {
            return Result.failure(IllegalArgumentException("This parent-child link would create an ancestor cycle."))
        }

        val plan = SiblingAutoLinkPlanner.planAutoLinks(
            existingRelationships = existingRelationships,
            personAId = personAId,
            personBId = personBId,
            type = type,
            biologicalStatus = biologicalStatus
        )

        val toCreate = buildList {
            if (plan.includePrimaryEdge) {
                val relId = "rel_${UUID.randomUUID().toString().take(10)}"
                add(
                    Relationship(
                        id = relId,
                        spaceId = space.id,
                        ownerId = uid,
                        memberUids = space.memberUids.ifEmpty { listOf(uid) },
                        personAId = personAId,
                        personBId = personBId,
                        relationshipType = type.name,
                        biologicalStatus = biologicalStatus.name,
                        partnershipStatus = partnershipStatus.name,
                        startDate = startDate.trim(),
                        endDate = endDate.trim(),
                        customForwardLabel = customForwardLabel.trim(),
                        customInverseLabel = if (symmetric) customForwardLabel.trim() else customInverseLabel.trim(),
                        symmetric = symmetric,
                        customCategory = customCategory.trim(),
                        customColorToken = customColorToken.name,
                        customLineStyle = customLineStyle.name,
                        customTemplateId = customTemplateId,
                        notes = notes.trim(),
                        version = 1L,
                        updatedBy = uid
                    )
                )
            }
            plan.extraEdges.forEach { extra ->
                val extraId = "rel_${UUID.randomUUID().toString().take(10)}"
                add(
                    Relationship(
                        id = extraId,
                        spaceId = space.id,
                        ownerId = uid,
                        memberUids = space.memberUids.ifEmpty { listOf(uid) },
                        personAId = extra.personAId,
                        personBId = extra.personBId,
                        relationshipType = extra.type.name,
                        biologicalStatus = extra.biologicalStatus.name,
                        partnershipStatus = PartnershipStatus.NONE.name,
                        notes = notes.trim().ifBlank { "Auto-linked via sibling/parent connection" },
                        version = 1L,
                        updatedBy = uid
                    )
                )
            }
        }

        if (toCreate.isEmpty()) {
            val existing = existingRelationships.firstOrNull {
                (it.personAId == personAId && it.personBId == personBId) ||
                    (it.personAId == personBId && it.personBId == personAId)
            }
            return if (existing != null) Result.success(listOf(existing))
            else Result.failure(IllegalStateException("Relationship already exists."))
        }

        if (isGuestUid(uid)) {
            dao.upsertRelationships(toCreate.map { CachedRelationshipEntity.fromDomain(it) })
            return Result.success(toCreate)
        }
        return try {
            toCreate.forEach { rel ->
                db.collection("spaces").document(space.id)
                    .collection("relationships").document(rel.id)
                    .set(rel.toCreateMap())
                    .await()
            }
            Result.success(toCreate)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val primary = toCreate.first()
            queueIfOffline(e, space.id, "relationships", primary.id, "UPSERT", "Add relationship ${type.displayLabel}", 1L)
            handleFirestoreError(e, OperationType.CREATE, "spaces/${space.id}/relationships/${primary.id}")
            Result.failure(e)
        }
    }

    suspend fun updateRelationship(
        spaceId: String,
        uid: String,
        existingRelationships: List<Relationship>,
        relationship: Relationship,
    ): Result<Relationship> {
        if (relationship.personAId == relationship.personBId) {
            return Result.failure(IllegalArgumentException("Cannot link a person to themselves."))
        }
        val otherEdges = existingRelationships.filterNot { it.id == relationship.id }
        if (relationship.typeEnum == RelationshipType.PARENT_CHILD &&
            RelationshipGraphEngine.wouldCreateParentCycle(otherEdges, relationship.personAId, relationship.personBId)
        ) {
            return Result.failure(IllegalArgumentException("This parent-child link would create an ancestor cycle."))
        }

        val normalized = relationship.copy(
            startDate = relationship.startDate.trim().take(32),
            endDate = relationship.endDate.trim().take(32),
            customForwardLabel = relationship.customForwardLabel.trim().take(100),
            customInverseLabel = if (relationship.symmetric) {
                relationship.customForwardLabel.trim().take(100)
            } else {
                relationship.customInverseLabel.trim().take(100)
            },
            customCategory = relationship.customCategory.trim().take(64),
            notes = relationship.notes.trim().take(1000),
            updatedBy = uid
        )

        if (isGuestUid(uid)) {
            val stored = normalized.copy(version = normalized.version + 1L)
            dao.upsertRelationships(listOf(CachedRelationshipEntity.fromDomain(stored)))
            return Result.success(stored)
        }

        return try {
            val docRef = db.collection("spaces").document(spaceId)
                .collection("relationships").document(normalized.id)
            val remoteSnap = docRef.get().await()
            val remoteVer = remoteSnap.getLong("version") ?: normalized.version
            if (remoteVer > normalized.version) {
                dao.upsertConflict(
                    SyncConflictEntity(
                        id = "conf_${UUID.randomUUID().toString().take(8)}",
                        spaceId = spaceId,
                        entityType = "Relationship",
                        entityId = normalized.id,
                        entityTitle = normalized.typeEnum.displayLabel,
                        localSummary = "Local edit to relationship details",
                        remoteSummary = "Remote version $remoteVer updated by collaborator",
                        baseVersion = normalized.version,
                        remoteVersion = remoteVer,
                        detectedAtMillis = System.currentTimeMillis()
                    )
                )
            }
            val nextVersion = maxOf(normalized.version, remoteVer) + 1L
            docRef.update(
                mapOf(
                    "relationshipType" to normalized.relationshipType,
                    "biologicalStatus" to normalized.biologicalStatus,
                    "partnershipStatus" to normalized.partnershipStatus,
                    "startDate" to normalized.startDate,
                    "endDate" to normalized.endDate,
                    "customForwardLabel" to normalized.customForwardLabel,
                    "customInverseLabel" to normalized.customInverseLabel,
                    "symmetric" to normalized.symmetric,
                    "customCategory" to normalized.customCategory,
                    "customColorToken" to normalized.customColorToken,
                    "customLineStyle" to normalized.customLineStyle,
                    "notes" to normalized.notes,
                    "version" to nextVersion,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(normalized.copy(version = nextVersion))
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            queueIfOffline(e, spaceId, "relationships", normalized.id, "UPSERT", "Update relationship ${normalized.id}", normalized.version)
            handleFirestoreError(e, OperationType.UPDATE, "spaces/$spaceId/relationships/${normalized.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteRelationship(spaceId: String, uid: String, relationshipId: String): Result<Unit> {
        if (isGuestUid(uid)) {
            dao.deleteRelationshipById(relationshipId)
            return Result.success(Unit)
        }
        return try {
            db.collection("spaces").document(spaceId).collection("relationships").document(relationshipId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, "spaces/$spaceId/relationships/$relationshipId")
            Result.failure(e)
        }
    }

    suspend fun saveCustomTemplate(
        space: FamilySpace,
        uid: String,
        templateName: String,
        forwardLabel: String,
        inverseLabel: String,
        symmetric: Boolean,
        categoryTag: String,
        colorToken: EdgeColorToken,
        lineStyle: EdgeLineStyle,
    ): Result<CustomRelationTemplate> {
        val templateId = "tpl_${UUID.randomUUID().toString().take(10)}"
        val template = CustomRelationTemplate(
            id = templateId,
            spaceId = space.id,
            ownerId = uid,
            memberUids = space.memberUids.ifEmpty { listOf(uid) },
            templateName = templateName.trim(),
            forwardLabel = forwardLabel.trim(),
            inverseLabel = if (symmetric) forwardLabel.trim() else inverseLabel.trim(),
            symmetric = symmetric,
            categoryTag = categoryTag.trim().ifBlank { "Custom" },
            colorToken = colorToken.name,
            lineStyle = lineStyle.name
        )
        if (isGuestUid(uid)) {
            dao.upsertCustomTemplates(listOf(CachedCustomTemplateEntity.fromDomain(template)))
            return Result.success(template)
        }
        return try {
            db.collection("spaces").document(space.id)
                .collection("customTemplates").document(templateId)
                .set(template.toCreateMap())
                .await()
            Result.success(template)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, "spaces/${space.id}/customTemplates/$templateId")
            Result.failure(e)
        }
    }

    suspend fun updateCustomTemplate(
        space: FamilySpace,
        uid: String,
        existing: CustomRelationTemplate,
        templateName: String,
        forwardLabel: String,
        inverseLabel: String,
        symmetric: Boolean,
        categoryTag: String,
        colorToken: EdgeColorToken,
        lineStyle: EdgeLineStyle,
    ): Result<CustomRelationTemplate> {
        val updated = existing.copy(
            templateName = templateName.trim().take(100),
            forwardLabel = forwardLabel.trim().take(100),
            inverseLabel = (if (symmetric) forwardLabel.trim() else inverseLabel.trim()).take(100),
            symmetric = symmetric,
            categoryTag = categoryTag.trim().ifBlank { "Custom" }.take(64),
            colorToken = colorToken.name,
            lineStyle = lineStyle.name
        )
        if (isGuestUid(uid)) {
            dao.upsertCustomTemplates(listOf(CachedCustomTemplateEntity.fromDomain(updated)))
            return Result.success(updated)
        }
        val updateFields = mutableMapOf<String, Any>(
            "templateName" to updated.templateName,
            "forwardLabel" to updated.forwardLabel,
            "inverseLabel" to updated.inverseLabel,
            "symmetric" to updated.symmetric,
            "categoryTag" to updated.categoryTag,
            "colorToken" to updated.colorToken,
            "lineStyle" to updated.lineStyle,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (existing.ownerId == uid) {
            updateFields["memberUids"] = (space.memberUids + existing.ownerId).distinct().take(25)
        }
        return try {
            db.collection("spaces").document(space.id)
                .collection("customTemplates").document(existing.id)
                .update(updateFields)
                .await()
            Result.success(updated)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, "spaces/${space.id}/customTemplates/${existing.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteCustomTemplate(spaceId: String, uid: String, templateId: String): Result<Unit> {
        if (isGuestUid(uid)) {
            dao.deleteCustomTemplateById(templateId)
            return Result.success(Unit)
        }
        return try {
            db.collection("spaces").document(spaceId)
                .collection("customTemplates").document(templateId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, "spaces/$spaceId/customTemplates/$templateId")
            Result.failure(e)
        }
    }

    // --- Commit Confirmed NL Proposed Graph Changes ---

    suspend fun commitProposedGraphChanges(
        space: FamilySpace,
        uid: String,
        proposal: ProposedGraphChanges,
        targetTree: FamilyTree?,
        existingRelationships: List<Relationship>,
    ): Result<Unit> {
        return try {
            val idMap = mutableMapOf<String, String>()
            val createdPersonIds = mutableListOf<String>()

            for (node in proposal.newPersons) {
                if (node.matchedExistingPerson != null) {
                    idMap[node.tempId] = node.matchedExistingPerson.id
                } else {
                    val realId = "person_${UUID.randomUUID().toString().take(10)}"
                    idMap[node.tempId] = realId
                    createdPersonIds.add(realId)
                    val newPerson = Person(
                        id = realId,
                        spaceId = space.id,
                        ownerId = uid,
                        memberUids = space.memberUids.ifEmpty { listOf(uid) },
                        fullName = node.fullName,
                        gender = node.gender.name,
                        birthOrder = node.birthOrder.name,
                        living = true,
                        updatedBy = uid
                    )
                    if (isGuestUid(uid)) {
                        dao.upsertPersons(listOf(CachedPersonEntity.fromDomain(newPerson)))
                    } else {
                        db.collection("spaces").document(space.id)
                            .collection("persons").document(realId)
                            .set(newPerson.toCreateMap())
                            .await()
                    }
                }
            }

            val runningRels = existingRelationships.toMutableList()
            for (edge in proposal.proposedEdges) {
                val fromId = idMap[edge.fromId] ?: edge.fromId
                val toId = idMap[edge.toId] ?: edge.toId
                if (fromId == "self_ref" || toId == "self_ref" || fromId == toId) continue
                val res = createRelationshipWithAutoLinks(
                    space = space,
                    uid = uid,
                    existingRelationships = runningRels,
                    personAId = fromId,
                    personBId = toId,
                    type = edge.type,
                    biologicalStatus = edge.biologicalStatus,
                    partnershipStatus = if (edge.type == RelationshipType.PARTNERSHIP) PartnershipStatus.MARRIED else PartnershipStatus.NONE,
                    customForwardLabel = edge.customLabel,
                    customInverseLabel = edge.customLabel,
                    symmetric = edge.type == RelationshipType.CUSTOM
                )
                res.getOrNull()?.let { runningRels.addAll(it) }
            }

            if (targetTree != null && createdPersonIds.isNotEmpty()) {
                updateFamilyTree(
                    space.id,
                    uid,
                    targetTree.copy(personIds = (targetTree.personIds + createdPersonIds).distinct())
                )
            }
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, "spaces/${space.id}/nl_commit")
            Result.failure(e)
        }
    }

    // --- Custom Calling Names, Events, Memories, Invitations ---

    suspend fun saveCustomCallingName(
        space: FamilySpace,
        uid: String,
        targetType: CallingNameTargetType,
        targetId: String,
        languageCode: String,
        callingName: String,
        transliteration: String,
        pronunciation: String,
        familyTradition: String,
        preferred: Boolean = true,
    ): Result<CustomCallingName> {
        val id = "cname_${UUID.randomUUID().toString().take(10)}"
        val model = CustomCallingName(
            id = id,
            spaceId = space.id,
            ownerId = uid,
            memberUids = space.memberUids.ifEmpty { listOf(uid) },
            targetType = targetType.name,
            targetId = targetId,
            languageCode = languageCode,
            callingName = callingName.trim(),
            transliteration = transliteration.trim(),
            pronunciation = pronunciation.trim(),
            familyTradition = familyTradition.trim(),
            preferred = preferred
        )
        if (isGuestUid(uid)) {
            dao.upsertCallingNames(listOf(CachedCallingNameEntity.fromDomain(model)))
            return Result.success(model)
        }
        return try {
            db.collection("spaces").document(space.id)
                .collection("callingNames").document(id)
                .set(model.toCreateMap())
                .await()
            Result.success(model)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, "spaces/${space.id}/callingNames/$id")
            Result.failure(e)
        }
    }

    suspend fun deleteCustomCallingName(spaceId: String, uid: String, callingNameId: String): Result<Unit> {
        if (isGuestUid(uid)) {
            dao.deleteCallingNameById(callingNameId)
            return Result.success(Unit)
        }
        return try {
            db.collection("spaces").document(spaceId).collection("callingNames").document(callingNameId).delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    suspend fun saveEvent(
        space: FamilySpace,
        uid: String,
        personId: String,
        title: String,
        eventType: EventType,
        eventDate: String,
        timezoneId: String,
        description: String,
        reminderEnabled: Boolean,
    ): Result<FamilyEvent> {
        val id = "evt_${UUID.randomUUID().toString().take(10)}"
        val event = FamilyEvent(
            id = id,
            spaceId = space.id,
            ownerId = uid,
            memberUids = space.memberUids.ifEmpty { listOf(uid) },
            personId = personId,
            title = title.trim(),
            eventType = eventType.name,
            eventDate = eventDate.trim(),
            timezoneId = timezoneId.trim().ifBlank { "UTC" },
            description = description.trim(),
            reminderEnabled = reminderEnabled
        )
        if (isGuestUid(uid)) {
            dao.upsertEvents(listOf(CachedEventEntity.fromDomain(event)))
            return Result.success(event)
        }
        return try {
            db.collection("spaces").document(space.id).collection("events").document(id)
                .set(event.toCreateMap()).await()
            dao.upsertEvents(listOf(CachedEventEntity.fromDomain(event)))
            Result.success(event)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, "spaces/${space.id}/events/$id")
            Result.failure(e)
        }
    }

    suspend fun updateEvent(
        space: FamilySpace,
        uid: String,
        existing: FamilyEvent,
        personId: String,
        title: String,
        eventType: EventType,
        eventDate: String,
        timezoneId: String,
        description: String,
        reminderEnabled: Boolean,
    ): Result<FamilyEvent> {
        val cleanTitle = SecuritySanitizer.sanitizeText(title, 140, allowNewlines = false)
        if (cleanTitle.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter an event title."))
        }
        val cleanDate = SecuritySanitizer.sanitizeText(eventDate, 32, allowNewlines = false)
        val cleanTz = SecuritySanitizer.sanitizeText(timezoneId, 64, allowNewlines = false).ifBlank { "UTC" }
        val cleanDesc = SecuritySanitizer.sanitizeText(description, 1000)
        val cleanPersonId = SecuritySanitizer.sanitizeId(personId)
        val updated = existing.copy(
            personId = cleanPersonId,
            title = cleanTitle,
            eventType = eventType.name,
            eventDate = cleanDate,
            timezoneId = cleanTz,
            description = cleanDesc,
            reminderEnabled = reminderEnabled
        )
        if (isGuestUid(uid)) {
            dao.upsertEvents(listOf(CachedEventEntity.fromDomain(updated)))
            return Result.success(updated)
        }
        return try {
            db.collection("spaces").document(space.id).collection("events").document(existing.id)
                .update(
                    mapOf(
                        "personId" to updated.personId,
                        "title" to updated.title,
                        "eventType" to updated.eventType,
                        "eventDate" to updated.eventDate,
                        "timezoneId" to updated.timezoneId,
                        "description" to updated.description,
                        "reminderEnabled" to updated.reminderEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            dao.upsertEvents(listOf(CachedEventEntity.fromDomain(updated)))
            Result.success(updated)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, "spaces/${space.id}/events/${existing.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteEvent(spaceId: String, uid: String, eventId: String): Result<Unit> {
        if (isGuestUid(uid)) {
            dao.deleteEventById(eventId)
            return Result.success(Unit)
        }
        return try {
            db.collection("spaces").document(spaceId).collection("events").document(eventId).delete().await()
            dao.deleteEventById(eventId)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, "spaces/$spaceId/events/$eventId")
            Result.failure(e)
        }
    }

    suspend fun saveMemory(
        space: FamilySpace,
        uid: String,
        title: String,
        description: String,
        memoryType: MemoryType,
        eventDate: String,
        mediaUri: String,
        linkedPersonIds: List<String>,
        emotionColor: MemoryEmotionColor = MemoryEmotionColor.NONE,
    ): Result<FamilyMemory> {
        val cleanDesc = SecuritySanitizer.sanitizeText(description, 4000)
        val resolvedTitle = PersonMemoriesHelper.resolveMemoryTitle(
            SecuritySanitizer.sanitizeText(title, 160, allowNewlines = false),
            cleanDesc
        )
        if (resolvedTitle.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a memory title or story."))
        }
        val id = "mem_${UUID.randomUUID().toString().take(10)}"
        val nowMillis = nextMemoryTimestampMillis()
        val safeMedia = SecuritySanitizer.sanitizeMediaUri(mediaUri)
        val memory = FamilyMemory(
            id = id,
            spaceId = space.id,
            ownerId = uid,
            memberUids = space.memberUids.ifEmpty { listOf(uid) },
            title = resolvedTitle,
            description = cleanDesc,
            memoryType = memoryType.name,
            eventDate = SecuritySanitizer.sanitizeText(eventDate, 32, allowNewlines = false),
            mediaUri = safeMedia,
            voiceNoteUri = PersonMemoriesHelper.encodeEmotionTag("", emotionColor),
            linkedPersonIds = linkedPersonIds.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct(),
            createdAtMillis = nowMillis
        )
        if (isGuestUid(uid)) {
            dao.upsertMemories(listOf(CachedMemoryEntity.fromDomain(memory)))
            return Result.success(memory)
        }
        return try {
            db.collection("spaces").document(space.id).collection("memories").document(id)
                .set(memory.toCreateMap()).await()
            dao.upsertMemories(listOf(CachedMemoryEntity.fromDomain(memory)))
            Result.success(memory)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, "spaces/${space.id}/memories/$id")
            Result.failure(e)
        }
    }

    suspend fun updateMemoryEmotion(
        space: FamilySpace,
        uid: String,
        memory: FamilyMemory,
        emotionColor: MemoryEmotionColor,
    ): Result<FamilyMemory> {
        val nextVoiceNoteUri = PersonMemoriesHelper.encodeEmotionTag(memory.voiceNoteUri, emotionColor)
        val updated = memory.copy(voiceNoteUri = nextVoiceNoteUri)
        if (isGuestUid(uid)) {
            dao.upsertMemories(listOf(CachedMemoryEntity.fromDomain(updated)))
            return Result.success(updated)
        }
        return try {
            db.collection("spaces").document(space.id).collection("memories").document(memory.id)
                .update(
                    mapOf(
                        "voiceNoteUri" to nextVoiceNoteUri,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            dao.upsertMemories(listOf(CachedMemoryEntity.fromDomain(updated)))
            Result.success(updated)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, "spaces/${space.id}/memories/${memory.id}")
            Result.failure(e)
        }
    }

    suspend fun updateMemory(
        space: FamilySpace,
        uid: String,
        existing: FamilyMemory,
        title: String,
        description: String,
        memoryType: MemoryType,
        eventDate: String,
        mediaUri: String,
        emotionColor: MemoryEmotionColor,
        linkedPersonIds: List<String> = existing.linkedPersonIds,
    ): Result<FamilyMemory> {
        val cleanDescription = SecuritySanitizer.sanitizeText(description, 4000)
        val resolvedTitle = PersonMemoriesHelper.resolveMemoryTitle(
            SecuritySanitizer.sanitizeText(title, 160, allowNewlines = false),
            cleanDescription
        )
        if (resolvedTitle.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter a memory title or story."))
        }
        val cleanDate = SecuritySanitizer.sanitizeText(eventDate, 32, allowNewlines = false)
        val cleanMediaUri = SecuritySanitizer.sanitizeMediaUri(mediaUri)
        val nextVoiceNoteUri = PersonMemoriesHelper.encodeEmotionTag(existing.voiceNoteUri, emotionColor)
        val cleanLinkedIds = linkedPersonIds
            .map { SecuritySanitizer.sanitizeId(it) }
            .filter { it.isNotBlank() }
            .distinct()
            .take(50)
        val updated = existing.copy(
            title = resolvedTitle,
            description = cleanDescription,
            memoryType = memoryType.name,
            eventDate = cleanDate,
            mediaUri = cleanMediaUri,
            voiceNoteUri = nextVoiceNoteUri,
            linkedPersonIds = cleanLinkedIds
        )
        if (isGuestUid(uid)) {
            dao.upsertMemories(listOf(CachedMemoryEntity.fromDomain(updated)))
            return Result.success(updated)
        }
        return try {
            db.collection("spaces").document(space.id).collection("memories").document(existing.id)
                .update(
                    mapOf(
                        "title" to updated.title.take(160),
                        "description" to updated.description,
                        "memoryType" to updated.memoryType,
                        "eventDate" to updated.eventDate,
                        "mediaUri" to updated.mediaUri,
                        "voiceNoteUri" to updated.voiceNoteUri,
                        "linkedPersonIds" to updated.linkedPersonIds,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            dao.upsertMemories(listOf(CachedMemoryEntity.fromDomain(updated)))
            Result.success(updated)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.UPDATE, "spaces/${space.id}/memories/${existing.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(spaceId: String, uid: String, memoryId: String): Result<Unit> {
        if (isGuestUid(uid)) {
            dao.deleteMemoryById(memoryId)
            return Result.success(Unit)
        }
        return try {
            db.collection("spaces").document(spaceId).collection("memories").document(memoryId).delete().await()
            dao.deleteMemoryById(memoryId)
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, "spaces/$spaceId/memories/$memoryId")
            Result.failure(e)
        }
    }

    suspend fun saveLendingRecord(
        space: FamilySpace,
        uid: String,
        record: LendingRecord,
    ): Result<LendingRecord> {
        val cleanItem = record.itemName.trim().take(160)
        if (cleanItem.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter the item or thing name."))
        }
        val isNew = record.id.isBlank()
        val id = if (isNew) "lend_${UUID.randomUUID().toString().take(10)}" else record.id
        val normalized = record.copy(
            id = id,
            spaceId = space.id,
            ownerId = record.ownerId.ifBlank { uid },
            memberUids = space.memberUids.ifEmpty { listOf(uid) },
            personId = record.personId.trim().take(128),
            personNameSnapshot = record.personNameSnapshot.trim().take(140),
            direction = LendingDirection.safeValueOf(record.direction).name,
            itemName = cleanItem,
            notes = record.notes.trim().take(1000),
            givenOrTakenDate = record.givenOrTakenDate.trim().take(32),
            returnDate = record.returnDate.trim().take(32),
            updatedBy = uid
        )

        if (isGuestUid(uid)) {
            val stored = if (isNew) normalized else normalized.copy(version = normalized.version + 1L)
            dao.upsertLendingRecords(listOf(CachedLendingRecordEntity.fromDomain(stored)))
            return Result.success(stored)
        }

        return try {
            val docRef = db.collection("spaces").document(space.id)
                .collection("lendingItems").document(id)
            if (isNew) {
                docRef.set(normalized.toCreateMap()).await()
            } else {
                val remoteSnap = docRef.get().await()
                val remoteVer = remoteSnap.getLong("version") ?: normalized.version
                val nextVer = maxOf(normalized.version, remoteVer) + 1L
                val updateFields = mutableMapOf<String, Any>(
                    "personId" to normalized.personId,
                    "personNameSnapshot" to normalized.personNameSnapshot,
                    "direction" to normalized.direction,
                    "itemName" to normalized.itemName,
                    "notes" to normalized.notes,
                    "givenOrTakenDate" to normalized.givenOrTakenDate,
                    "returnDate" to normalized.returnDate,
                    "returned" to normalized.returned,
                    "version" to nextVer,
                    "updatedBy" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (normalized.ownerId == uid) {
                    updateFields["memberUids"] = (normalized.memberUids + normalized.ownerId).distinct().take(25)
                }
                docRef.update(updateFields).await()
            }
            Result.success(normalized)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            queueIfOffline(e, space.id, "lendingItems", id, "UPSERT", "Save lending item $cleanItem", normalized.version)
            handleFirestoreError(e, OperationType.WRITE, "spaces/${space.id}/lendingItems/$id")
            Result.failure(e)
        }
    }

    suspend fun deleteLendingRecord(spaceId: String, uid: String, recordId: String): Result<Unit> {
        if (isGuestUid(uid)) {
            dao.deleteLendingRecordById(recordId)
            return Result.success(Unit)
        }
        return try {
            db.collection("spaces").document(spaceId)
                .collection("lendingItems").document(recordId)
                .delete().await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.DELETE, "spaces/$spaceId/lendingItems/$recordId")
            Result.failure(e)
        }
    }

    suspend fun createInvitation(
        space: FamilySpace,
        uid: String,
        treeId: String,
        role: String,
        targetEmail: String,
    ): Result<Pair<Invitation, String>> {
        if (isGuestUid(uid)) {
            return Result.failure(IllegalStateException("Sign in with Google to share cloud collaboration invitations."))
        }
        val cleanSpaceId = SecuritySanitizer.sanitizeId(space.id)
        val cleanTreeId = SecuritySanitizer.sanitizeId(treeId)
        if (cleanSpaceId.isBlank() || cleanTreeId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid workspace or branch reference."))
        }
        val inviteId = "inv_${UUID.randomUUID().toString().take(10)}"
        val rawSecret = LocalCryptoHelper.generateSecureToken(20)
        val tokenHash = LocalCryptoHelper.sha256Hex(rawSecret)
        val expiresAt = System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000
        val invite = Invitation(
            id = inviteId,
            spaceId = cleanSpaceId,
            treeId = cleanTreeId,
            ownerId = uid,
            role = SecuritySanitizer.sanitizeInviteRole(role),
            tokenHash = tokenHash,
            targetEmail = SecuritySanitizer.sanitizeEmail(targetEmail),
            status = "PENDING",
            expiresAtMillis = expiresAt
        )
        return try {
            db.collection("invitations").document(inviteId).set(invite.toCreateMap()).await()
            Result.success(invite to rawSecret)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.CREATE, "invitations/$inviteId")
            Result.failure(e)
        }
    }

    suspend fun revokeInvitation(inviteId: String): Result<Unit> {
        val cleanInviteId = SecuritySanitizer.sanitizeId(inviteId)
        if (cleanInviteId.isBlank()) {
            return Result.failure(IllegalArgumentException("Invalid invitation reference."))
        }
        return try {
            db.collection("invitations").document(cleanInviteId).update(
                mapOf(
                    "status" to "REVOKED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    // --- Backup Restore Import (Supports both Guest Local Room & Cloud Firestore) ---

    suspend fun importBackupPayload(
        space: FamilySpace,
        uid: String,
        payload: BackupPayload,
    ): Result<Unit> {
        return try {
            val idRemap = mutableMapOf<String, String>()
            val importedPersons = payload.persons.map { p ->
                val newId = "person_${UUID.randomUUID().toString().take(10)}"
                idRemap[p.id] = newId
                p.copy(
                    id = newId,
                    spaceId = space.id,
                    ownerId = uid,
                    memberUids = space.memberUids.ifEmpty { listOf(uid) },
                    version = 1L,
                    updatedBy = uid
                )
            }
            val treeIdRemap = payload.trees.associate { t ->
                t.id to "tree_${UUID.randomUUID().toString().take(10)}"
            }
            val importedTrees = payload.trees.map { t ->
                t.copy(
                    id = treeIdRemap[t.id] ?: "tree_${UUID.randomUUID().toString().take(10)}",
                    spaceId = space.id,
                    ownerId = uid,
                    memberUids = space.memberUids.ifEmpty { listOf(uid) },
                    referencePersonId = idRemap[t.referencePersonId] ?: t.referencePersonId,
                    parentTreeId = treeIdRemap[t.parentTreeId].orEmpty(),
                    anchorPersonId = idRemap[t.anchorPersonId] ?: t.anchorPersonId,
                    rootPersonIds = t.rootPersonIds.map { idRemap[it] ?: it },
                    personIds = t.personIds.map { idRemap[it] ?: it },
                    version = 1L,
                    updatedBy = uid
                )
            }
            val importedRels = payload.relationships.mapNotNull { r ->
                val aId = idRemap[r.personAId] ?: r.personAId
                val bId = idRemap[r.personBId] ?: r.personBId
                if (aId.isNotBlank() && bId.isNotBlank() && aId != bId) {
                    r.copy(
                        id = "rel_${UUID.randomUUID().toString().take(10)}",
                        spaceId = space.id,
                        ownerId = uid,
                        memberUids = space.memberUids.ifEmpty { listOf(uid) },
                        personAId = aId,
                        personBId = bId,
                        version = 1L,
                        updatedBy = uid
                    )
                } else null
            }
            val importedTemplates = payload.customTemplates.map { tpl ->
                tpl.copy(
                    id = "tpl_${UUID.randomUUID().toString().take(10)}",
                    spaceId = space.id,
                    ownerId = uid,
                    memberUids = space.memberUids.ifEmpty { listOf(uid) }
                )
            }
            val importedNames = payload.callingNames.map { cn ->
                val targetId = if (cn.targetType == CallingNameTargetType.PERSON.name) {
                    idRemap[cn.targetId] ?: cn.targetId
                } else cn.targetId
                cn.copy(
                    id = "cname_${UUID.randomUUID().toString().take(10)}",
                    spaceId = space.id,
                    ownerId = uid,
                    memberUids = space.memberUids.ifEmpty { listOf(uid) },
                    targetId = targetId
                )
            }
            val importedEvents = payload.events.map { evt ->
                evt.copy(
                    id = "evt_${UUID.randomUUID().toString().take(10)}",
                    spaceId = space.id,
                    ownerId = uid,
                    memberUids = space.memberUids.ifEmpty { listOf(uid) },
                    personId = idRemap[evt.personId] ?: evt.personId
                )
            }
            val importedMemories = payload.memories.map { mem ->
                mem.copy(
                    id = "mem_${UUID.randomUUID().toString().take(10)}",
                    spaceId = space.id,
                    ownerId = uid,
                    memberUids = space.memberUids.ifEmpty { listOf(uid) },
                    linkedPersonIds = mem.linkedPersonIds.map { idRemap[it] ?: it }
                )
            }
            val importedLending = payload.lendingRecords.map { rec ->
                rec.copy(
                    id = "lend_${UUID.randomUUID().toString().take(10)}",
                    spaceId = space.id,
                    ownerId = uid,
                    memberUids = space.memberUids.ifEmpty { listOf(uid) },
                    personId = idRemap[rec.personId] ?: rec.personId,
                    version = 1L,
                    updatedBy = uid
                )
            }

            if (isGuestUid(uid)) {
                dao.upsertPersons(importedPersons.map { CachedPersonEntity.fromDomain(it) })
                dao.upsertTrees(importedTrees.map { CachedTreeEntity.fromDomain(it) })
                dao.upsertRelationships(importedRels.map { CachedRelationshipEntity.fromDomain(it) })
                dao.upsertCustomTemplates(importedTemplates.map { CachedCustomTemplateEntity.fromDomain(it) })
                dao.upsertCallingNames(importedNames.map { CachedCallingNameEntity.fromDomain(it) })
                dao.upsertEvents(importedEvents.map { CachedEventEntity.fromDomain(it) })
                dao.upsertMemories(importedMemories.map { CachedMemoryEntity.fromDomain(it) })
                dao.upsertLendingRecords(importedLending.map { CachedLendingRecordEntity.fromDomain(it) })
                return Result.success(Unit)
            }

            importedPersons.forEach { db.collection("spaces").document(space.id).collection("persons").document(it.id).set(it.toCreateMap()).await() }
            importedTrees.forEach { db.collection("spaces").document(space.id).collection("trees").document(it.id).set(it.toCreateMap()).await() }
            importedRels.forEach { db.collection("spaces").document(space.id).collection("relationships").document(it.id).set(it.toCreateMap()).await() }
            importedTemplates.forEach { db.collection("spaces").document(space.id).collection("customTemplates").document(it.id).set(it.toCreateMap()).await() }
            importedNames.forEach { db.collection("spaces").document(space.id).collection("callingNames").document(it.id).set(it.toCreateMap()).await() }
            importedEvents.forEach { db.collection("spaces").document(space.id).collection("events").document(it.id).set(it.toCreateMap()).await() }
            importedMemories.forEach { db.collection("spaces").document(space.id).collection("memories").document(it.id).set(it.toCreateMap()).await() }
            importedLending.forEach { db.collection("spaces").document(space.id).collection("lendingItems").document(it.id).set(it.toCreateMap()).await() }

            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, "spaces/${space.id}/import")
            Result.failure(e)
        }
    }

    // --- 1-Tap Rich Sample Multi-Branch Extended Family Seed (Cloud & Guest Mode) ---

    suspend fun seedSampleExtendedFamily(
        space: FamilySpace,
        uid: String,
        selfPerson: Person?,
    ): Result<Unit> {
        return try {
            val members = space.memberUids.ifEmpty { listOf(uid) }
            val selfId = selfPerson?.id ?: space.selfPersonId.ifBlank { "person_self_${UUID.randomUUID().toString().take(6)}" }
            val prefix = UUID.randomUUID().toString().take(5)

            fun p(
                key: String,
                name: String,
                nick: String = "",
                gender: Gender,
                birth: String,
                order: BirthOrder = BirthOrder.UNKNOWN,
                rank: Long = 0L,
                city: String = "Chennai",
                country: String = "India",
                occ: String = "",
            ) = Person(
                id = "p_${prefix}_$key",
                spaceId = space.id,
                ownerId = uid,
                memberUids = members,
                fullName = name,
                nickname = nick,
                gender = gender.name,
                birthDate = birth,
                birthOrder = order.name,
                birthOrderRank = rank,
                living = true,
                city = city,
                country = country,
                occupation = occ,
                languagesSpoken = listOf("en", "ta"),
                updatedBy = uid
            )

            val patGrandpa = p("pgpa", "Sundaram Iyer", "Thatha", Gender.MALE, "1938-04-12", city = "Madurai", occ = "Retired Educator")
            val patGrandma = p("pgma", "Meenakshi Sundaram", "Paati", Gender.FEMALE, "1943-09-20", city = "Madurai", occ = "Classical Vocalist")
            val matGrandpa = p("mgpa", "Raghavan Nair", "Appachan", Gender.MALE, "1940-01-18", city = "Coimbatore", occ = "Botanist")
            val matGrandma = p("mgma", "Lakshmi Raghavan", "Ammamma", Gender.FEMALE, "1945-06-05", city = "Coimbatore")

            val father = p("father", "Karthik Sundaram", "Appa", Gender.MALE, "1968-03-14", BirthOrder.YOUNGER, 2L, city = "Chennai", occ = "Architect")
            val elderUncle = p("periyappa", "Venkatesh Sundaram", "Periyappa", Gender.MALE, "1964-11-02", BirthOrder.ELDER, 1L, city = "Bengaluru", occ = "Surgeon")
            val patAunt = p("athai", "Revathi Mohan", "Athai", Gender.FEMALE, "1971-08-22", BirthOrder.YOUNGER, 3L, city = "Singapore", country = "Singapore", occ = "Financier")

            val mother = p("mother", "Kavitha Karthik", "Amma", Gender.FEMALE, "1972-07-09", BirthOrder.ELDER, 1L, city = "Chennai", occ = "Professor")
            val matUncle = p("mama", "Arvind Raghavan", "Mama", Gender.MALE, "1975-12-19", BirthOrder.YOUNGER, 2L, city = "Toronto", country = "Canada", occ = "Civil Engineer")
            val matAunt = p("chithi", "Priya Nair", "Chithi", Gender.FEMALE, "1978-05-30", BirthOrder.YOUNGER, 3L, city = "Kochi", occ = "Pediatrician")

            val spouse = p("spouse", "Ananya Karthik", "Anu", Gender.FEMALE, "1996-10-11", city = "Chennai", occ = "Product Designer")
            val siblingSister = p("sister", "Divya Karthik", "Divi", Gender.FEMALE, "1998-02-26", BirthOrder.YOUNGER, 2L, city = "London", country = "UK", occ = "Data Scientist")
            val arjun = p("arjun", "Arjun Raghavan", "Arju", Gender.MALE, "1993-08-15", BirthOrder.ELDER, 1L, city = "London", country = "UK", occ = "Aerospace Engineer")

            val people = listOf(
                patGrandpa, patGrandma, matGrandpa, matGrandma,
                father, elderUncle, patAunt,
                mother, matUncle, matAunt,
                spouse, siblingSister, arjun
            )

            fun rel(
                suffix: String,
                a: String,
                b: String,
                type: RelationshipType,
                bio: BiologicalStatus = BiologicalStatus.BIOLOGICAL,
                part: PartnershipStatus = PartnershipStatus.NONE,
                fwd: String = "",
                inv: String = "",
                sym: Boolean = false,
                cat: String = "",
                color: EdgeColorToken = EdgeColorToken.GOLD,
                line: EdgeLineStyle = EdgeLineStyle.SOLID,
            ) = Relationship(
                id = "rel_${prefix}_$suffix",
                spaceId = space.id,
                ownerId = uid,
                memberUids = members,
                personAId = a,
                personBId = b,
                relationshipType = type.name,
                biologicalStatus = bio.name,
                partnershipStatus = part.name,
                customForwardLabel = fwd,
                customInverseLabel = inv,
                symmetric = sym,
                customCategory = cat,
                customColorToken = color.name,
                customLineStyle = line.name,
                updatedBy = uid
            )

            val rels = listOf(
                rel("r1", patGrandpa.id, patGrandma.id, RelationshipType.PARTNERSHIP, part = PartnershipStatus.MARRIED),
                rel("r2", patGrandpa.id, father.id, RelationshipType.PARENT_CHILD),
                rel("r3", patGrandma.id, father.id, RelationshipType.PARENT_CHILD),
                rel("r4", patGrandpa.id, elderUncle.id, RelationshipType.PARENT_CHILD),
                rel("r5", patGrandma.id, elderUncle.id, RelationshipType.PARENT_CHILD),
                rel("r6", patGrandpa.id, patAunt.id, RelationshipType.PARENT_CHILD),
                rel("r7", patGrandma.id, patAunt.id, RelationshipType.PARENT_CHILD),

                rel("r8", matGrandpa.id, matGrandma.id, RelationshipType.PARTNERSHIP, part = PartnershipStatus.MARRIED),
                rel("r9", matGrandpa.id, mother.id, RelationshipType.PARENT_CHILD),
                rel("r10", matGrandma.id, mother.id, RelationshipType.PARENT_CHILD),
                rel("r11", matGrandpa.id, matUncle.id, RelationshipType.PARENT_CHILD),
                rel("r12", matGrandma.id, matUncle.id, RelationshipType.PARENT_CHILD),
                rel("r13", matGrandpa.id, matAunt.id, RelationshipType.PARENT_CHILD),
                rel("r14", matGrandma.id, matAunt.id, RelationshipType.PARENT_CHILD),

                rel("r15", father.id, mother.id, RelationshipType.PARTNERSHIP, part = PartnershipStatus.MARRIED),
                rel("r16", father.id, selfId, RelationshipType.PARENT_CHILD),
                rel("r17", mother.id, selfId, RelationshipType.PARENT_CHILD),
                rel("r18", father.id, siblingSister.id, RelationshipType.PARENT_CHILD),
                rel("r19", mother.id, siblingSister.id, RelationshipType.PARENT_CHILD),

                rel("r20", selfId, spouse.id, RelationshipType.PARTNERSHIP, part = PartnershipStatus.MARRIED),

                rel("r21", matUncle.id, arjun.id, RelationshipType.PARENT_CHILD),
                rel("r22", arjun.id, siblingSister.id, RelationshipType.PARTNERSHIP, part = PartnershipStatus.MARRIED),
                rel(
                    "r23",
                    arjun.id,
                    selfId,
                    RelationshipType.CUSTOM,
                    bio = BiologicalStatus.SOCIAL,
                    fwd = "Childhood Mentor",
                    inv = "Mentee",
                    sym = false,
                    cat = "Community & Mentorship",
                    color = EdgeColorToken.PURPLE,
                    line = EdgeLineStyle.DASHED
                )
            )

            val paternalTree = FamilyTree(
                id = "tree_${prefix}_paternal",
                spaceId = space.id,
                ownerId = uid,
                memberUids = members,
                treeName = "Father's Family (Sundaram Branch)",
                description = "Paternal grandparents, Periyappa, Athai, and descendants",
                branchCategory = "PATERNAL",
                referencePersonId = selfId,
                rootPersonIds = listOf(patGrandpa.id, patGrandma.id),
                personIds = listOf(patGrandpa.id, patGrandma.id, father.id, elderUncle.id, patAunt.id, mother.id, selfId, siblingSister.id, spouse.id),
                updatedBy = uid
            )
            val maternalTree = FamilyTree(
                id = "tree_${prefix}_maternal",
                spaceId = space.id,
                ownerId = uid,
                memberUids = members,
                treeName = "Mother's Family (Raghavan Branch)",
                description = "Maternal grandparents, Mama, Chithi, and cross-cousin Arjun",
                branchCategory = "MATERNAL",
                referencePersonId = selfId,
                rootPersonIds = listOf(matGrandpa.id, matGrandma.id),
                personIds = listOf(matGrandpa.id, matGrandma.id, mother.id, father.id, matUncle.id, matAunt.id, selfId, siblingSister.id, arjun.id),
                updatedBy = uid
            )
            val inLawTree = FamilyTree(
                id = "tree_${prefix}_spouse",
                spaceId = space.id,
                ownerId = uid,
                memberUids = members,
                treeName = "Spouse & In-Laws Branch",
                description = "Marriage connections linking London, Toronto, and Chennai",
                branchCategory = "IN_LAWS",
                referencePersonId = selfId,
                rootPersonIds = listOf(selfId, spouse.id),
                personIds = listOf(selfId, spouse.id, siblingSister.id, arjun.id),
                updatedBy = uid
            )

            if (isGuestUid(uid)) {
                val updatedSelf = (selfPerson ?: Person(id = selfId, spaceId = space.id, ownerId = uid, memberUids = members, fullName = "Me (Guest)"))
                    .copy(birthDate = "1995-04-21", birthOrder = BirthOrder.ELDER.name, birthOrderRank = 1L)
                dao.upsertPersons((people + updatedSelf).map { CachedPersonEntity.fromDomain(it) })
                dao.upsertRelationships(rels.map { CachedRelationshipEntity.fromDomain(it) })
                dao.upsertTrees(listOf(paternalTree, maternalTree, inLawTree).map { CachedTreeEntity.fromDomain(it) })
            } else {
                people.forEach { person ->
                    db.collection("spaces").document(space.id).collection("persons").document(person.id)
                        .set(person.toCreateMap()).await()
                }
                db.collection("spaces").document(space.id).collection("persons").document(selfId)
                    .update(
                        mapOf(
                            "birthDate" to "1995-04-21",
                            "birthOrder" to BirthOrder.ELDER.name,
                            "birthOrderRank" to 1L,
                            "updatedBy" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                rels.forEach { r ->
                    db.collection("spaces").document(space.id).collection("relationships").document(r.id)
                        .set(r.toCreateMap()).await()
                }
                listOf(paternalTree, maternalTree, inLawTree).forEach { t ->
                    db.collection("spaces").document(space.id).collection("trees").document(t.id)
                        .set(t.toCreateMap()).await()
                }
            }

            saveCustomTemplate(
                space = space,
                uid = uid,
                templateName = "Family Mentor / Elder Guide",
                forwardLabel = "Family Mentor",
                inverseLabel = "Mentee",
                symmetric = false,
                categoryTag = "Community",
                colorToken = EdgeColorToken.PURPLE,
                lineStyle = EdgeLineStyle.DASHED
            )

            saveCustomCallingName(
                space = space,
                uid = uid,
                targetType = CallingNameTargetType.PERSON,
                targetId = elderUncle.id,
                languageCode = "ta",
                callingName = "பெரியப்பா (Periyappa)",
                transliteration = "Periyappa",
                pronunciation = "pe-ri-yap-paa",
                familyTradition = "Sundaram Family Elder Respect",
                preferred = true
            )

            saveEvent(space, uid, father.id, "Appa's Birthday", EventType.BIRTHDAY, "1968-03-14", "Asia/Kolkata", "Annual family dinner in Chennai", true)
            saveEvent(space, uid, selfId, "Wedding Anniversary", EventType.WEDDING_ANNIVERSARY, "2022-11-24", "Asia/Kolkata", "Celebration with both branches", true)
            saveMemory(
                space = space,
                uid = uid,
                title = "Madurai Summer Courtyard Reunion",
                description = "Three generations gathered under the mango tree with Thatha, Paati, Periyappa, and Mama visiting from Toronto.",
                memoryType = MemoryType.STORY,
                eventDate = "2024-05-18",
                mediaUri = "",
                linkedPersonIds = listOf(patGrandpa.id, patGrandma.id, father.id, mother.id, matUncle.id, arjun.id, selfId)
            )

            Result.success(Unit)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            handleFirestoreError(e, OperationType.WRITE, "spaces/${space.id}/seed")
            Result.failure(e)
        }
    }

    // --- Local Wi-Fi & Hotspot LAN Sync Bridge (All 10 Collections) ---

    suspend fun exportFullLanSnapshot(
        deviceId: String,
        deviceName: String,
    ): LanSyncSnapshot = withContext(Dispatchers.IO) {
        LanSyncSnapshot(
            schemaVersion = LanSyncJson.PROTOCOL_VERSION,
            app = LanSyncJson.APP_NAME,
            deviceId = deviceId,
            deviceName = deviceName,
            exportedAtMillis = System.currentTimeMillis(),
            spaces = dao.getAllSpaces().map { it.toDomain().toLanDto() },
            trees = dao.getAllTrees().map { it.toDomain().toLanDto() },
            persons = dao.getAllPersons().map { it.toDomain().toLanDto() },
            privateContacts = dao.getAllPrivateContacts().map { it.toDomain().toLanDto() },
            relationships = dao.getAllRelationships().map { it.toDomain().toLanDto() },
            customTemplates = dao.getAllCustomTemplates().map { it.toDomain().toLanDto() },
            callingNames = dao.getAllCallingNames().map { it.toDomain().toLanDto() },
            events = dao.getAllEvents().map { it.toDomain().toLanDto() },
            memories = dao.getAllMemories().map { it.toDomain().toLanDto() },
            lendingRecords = dao.getAllLendingRecords().map { it.toDomain().toLanDto() },
        )
    }

    /**
     * Applies a validated, user-approved LAN Sync snapshot into Room immediately across all spaces.
     * When signed into Firebase Cloud (not Guest Mode), also attempts a best-effort cloud push
     * for records owned/accessible by [activeUid] without failing the local sync if offline.
     */
    suspend fun applyLanSnapshot(
        snapshot: LanSyncSnapshot,
        activeUid: String,
        isGuestMode: Boolean,
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val fallbackOwner = activeUid.ifBlank { GUEST_UID }
            val spaces = snapshot.spaces.mapNotNull { it.toDomainSafe(fallbackOwner) }
            val trees = snapshot.trees.mapNotNull { it.toDomainSafe(fallbackOwner) }
            val persons = snapshot.persons.mapNotNull { it.toDomainSafe(fallbackOwner) }
            val contacts = snapshot.privateContacts.mapNotNull { it.toDomainSafe(fallbackOwner) }
            val rels = snapshot.relationships.mapNotNull { it.toDomainSafe(fallbackOwner) }
            val templates = snapshot.customTemplates.mapNotNull { it.toDomainSafe(fallbackOwner) }
            val callingNames = snapshot.callingNames.mapNotNull { it.toDomainSafe(fallbackOwner) }
            val events = snapshot.events.mapNotNull { it.toDomainSafe(fallbackOwner) }
            val memories = snapshot.memories.mapNotNull { it.toDomainSafe(fallbackOwner) }
            val lending = snapshot.lendingRecords.mapNotNull { it.toDomainSafe(fallbackOwner) }

            // Re-encrypt sensitive fields locally via Cached*Entity.fromDomain(...)
            if (spaces.isNotEmpty()) dao.upsertSpaces(spaces.map { CachedSpaceEntity.fromDomain(it) })
            if (trees.isNotEmpty()) dao.upsertTrees(trees.map { CachedTreeEntity.fromDomain(it) })
            if (persons.isNotEmpty()) dao.upsertPersons(persons.map { CachedPersonEntity.fromDomain(it) })
            if (contacts.isNotEmpty()) dao.upsertPrivateContacts(contacts.map { CachedPrivateContactEntity.fromDomain(it) })
            if (rels.isNotEmpty()) dao.upsertRelationships(rels.map { CachedRelationshipEntity.fromDomain(it) })
            if (templates.isNotEmpty()) dao.upsertCustomTemplates(templates.map { CachedCustomTemplateEntity.fromDomain(it) })
            if (callingNames.isNotEmpty()) dao.upsertCallingNames(callingNames.map { CachedCallingNameEntity.fromDomain(it) })
            if (events.isNotEmpty()) dao.upsertEvents(events.map { CachedEventEntity.fromDomain(it) })
            if (memories.isNotEmpty()) dao.upsertMemories(memories.map { CachedMemoryEntity.fromDomain(it) })
            if (lending.isNotEmpty()) dao.upsertLendingRecords(lending.map { CachedLendingRecordEntity.fromDomain(it) })

            val appliedCount = spaces.size + trees.size + persons.size + contacts.size +
                rels.size + templates.size + callingNames.size + events.size + memories.size + lending.size

            // Best-effort bridge to Firebase Cloud when signed in (never blocks/fails local LAN apply)
            if (!isGuestMode && activeUid.isNotBlank() && !isGuestUid(activeUid)) {
                cacheScope.launch {
                    pushLanSnapshotToCloudBestEffort(
                        uid = activeUid,
                        spaces = spaces,
                        trees = trees,
                        persons = persons,
                        contacts = contacts,
                        rels = rels,
                        templates = templates,
                        callingNames = callingNames,
                        events = events,
                        memories = memories,
                        lending = lending
                    )
                }
            }

            Result.success(appliedCount)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            Result.failure(e)
        }
    }

    private suspend fun pushLanSnapshotToCloudBestEffort(
        uid: String,
        spaces: List<FamilySpace>,
        trees: List<FamilyTree>,
        persons: List<Person>,
        contacts: List<PersonPrivateContact>,
        rels: List<Relationship>,
        templates: List<CustomRelationTemplate>,
        callingNames: List<CustomCallingName>,
        events: List<FamilyEvent>,
        memories: List<FamilyMemory>,
        lending: List<LendingRecord>,
    ) {
        try {
            val writableSpaceIds = mutableSetOf<String>()
            for (s in spaces) {
                if (s.ownerId == uid || uid in s.memberUids) {
                    val normalizedSpace = s.copy(
                        ownerId = if (s.ownerId == GUEST_UID) uid else s.ownerId,
                        memberUids = (s.memberUids.filterNot { isGuestUid(it) } + uid).distinct()
                    )
                    writableSpaceIds.add(normalizedSpace.id)
                    runCatching {
                        db.collection("spaces").document(normalizedSpace.id)
                            .set(normalizedSpace.toCreateMap()).await()
                    }
                }
            }
            for (spaceId in writableSpaceIds) {
                val spaceRef = db.collection("spaces").document(spaceId)
                trees.filter { it.spaceId == spaceId }.forEach { t ->
                    val norm = t.copy(
                        ownerId = if (t.ownerId == GUEST_UID) uid else t.ownerId,
                        memberUids = (t.memberUids.filterNot { isGuestUid(it) } + uid).distinct(),
                        updatedBy = uid
                    )
                    runCatching { spaceRef.collection("trees").document(norm.id).set(norm.toCreateMap()).await() }
                }
                persons.filter { it.spaceId == spaceId }.forEach { p ->
                    val norm = p.copy(
                        ownerId = if (p.ownerId == GUEST_UID) uid else p.ownerId,
                        memberUids = (p.memberUids.filterNot { isGuestUid(it) } + uid).distinct(),
                        updatedBy = uid
                    )
                    runCatching { spaceRef.collection("persons").document(norm.id).set(norm.toCreateMap()).await() }
                }
                contacts.filter { it.spaceId == spaceId && (it.ownerId == uid || isGuestUid(it.ownerId)) }.forEach { c ->
                    val norm = c.copy(ownerId = uid)
                    runCatching { spaceRef.collection("privateContacts").document(norm.personId).set(norm.toCreateMap()).await() }
                }
                rels.filter { it.spaceId == spaceId }.forEach { r ->
                    val norm = r.copy(
                        ownerId = if (r.ownerId == GUEST_UID) uid else r.ownerId,
                        memberUids = (r.memberUids.filterNot { isGuestUid(it) } + uid).distinct(),
                        updatedBy = uid
                    )
                    runCatching { spaceRef.collection("relationships").document(norm.id).set(norm.toCreateMap()).await() }
                }
                templates.filter { it.spaceId == spaceId }.forEach { t ->
                    val norm = t.copy(
                        ownerId = if (t.ownerId == GUEST_UID) uid else t.ownerId,
                        memberUids = (t.memberUids.filterNot { isGuestUid(it) } + uid).distinct()
                    )
                    runCatching { spaceRef.collection("customTemplates").document(norm.id).set(norm.toCreateMap()).await() }
                }
                callingNames.filter { it.spaceId == spaceId }.forEach { c ->
                    val norm = c.copy(
                        ownerId = if (c.ownerId == GUEST_UID) uid else c.ownerId,
                        memberUids = (c.memberUids.filterNot { isGuestUid(it) } + uid).distinct()
                    )
                    runCatching { spaceRef.collection("callingNames").document(norm.id).set(norm.toCreateMap()).await() }
                }
                events.filter { it.spaceId == spaceId }.forEach { e ->
                    val norm = e.copy(
                        ownerId = if (e.ownerId == GUEST_UID) uid else e.ownerId,
                        memberUids = (e.memberUids.filterNot { isGuestUid(it) } + uid).distinct()
                    )
                    runCatching { spaceRef.collection("events").document(norm.id).set(norm.toCreateMap()).await() }
                }
                memories.filter { it.spaceId == spaceId }.forEach { m ->
                    val norm = m.copy(
                        ownerId = if (m.ownerId == GUEST_UID) uid else m.ownerId,
                        memberUids = (m.memberUids.filterNot { isGuestUid(it) } + uid).distinct()
                    )
                    runCatching { spaceRef.collection("memories").document(norm.id).set(norm.toCreateMap()).await() }
                }
                lending.filter { it.spaceId == spaceId }.forEach { l ->
                    val norm = l.copy(
                        ownerId = if (l.ownerId == GUEST_UID) uid else l.ownerId,
                        memberUids = (l.memberUids.filterNot { isGuestUid(it) } + uid).distinct(),
                        updatedBy = uid
                    )
                    runCatching { spaceRef.collection("lendingItems").document(norm.id).set(norm.toCreateMap()).await() }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Best-effort cloud bridge skipped: ${e.message}")
        }
    }

    private suspend fun queueIfOffline(
        error: Exception,
        spaceId: String,
        collection: String,
        docId: String,
        opType: String,
        summary: String,
        baseVersion: Long,
    ) {
        val ffe = error as? FirebaseFirestoreException
        if (ffe?.code == FirebaseFirestoreException.Code.UNAVAILABLE || ffe?.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED) {
            dao.upsertPendingMutation(
                PendingMutationEntity(
                    id = "mut_${UUID.randomUUID().toString().take(8)}",
                    spaceId = spaceId,
                    collectionName = collection,
                    docId = docId,
                    opType = opType,
                    summary = summary,
                    baseVersion = baseVersion,
                    createdAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

}
