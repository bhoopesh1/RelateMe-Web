package com.example.data.lansync

import com.example.core.SecuritySanitizer
import com.example.domain.engine.AgeCalculationHelper
import com.example.domain.engine.PersonMemoriesHelper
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
import com.example.domain.model.LendingDirection
import com.example.domain.model.LendingRecord
import com.example.domain.model.MemoryType
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.PersonPrivateContact
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

object LanSyncJson {
    const val PROTOCOL_VERSION = 1
    const val APP_NAME = "Relate-Me"
    const val DEFAULT_PORT = 8765
    const val WINDOWS_HOTSPOT_URL = "http://192.168.137.1:8765"
    const val MAX_PAYLOAD_BYTES = 10 * 1024 * 1024 // 10 MB

    val moshi: Moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }

    val snapshotAdapter by lazy { moshi.adapter(LanSyncSnapshot::class.java) }
    val statusAdapter by lazy { moshi.adapter(LanSyncStatusResponse::class.java) }
    val pairRequestAdapter by lazy { moshi.adapter(LanSyncPairRequest::class.java) }
    val pairResponseAdapter by lazy { moshi.adapter(LanSyncPairResponse::class.java) }
    val commitRequestAdapter by lazy { moshi.adapter(LanSyncCommitRequest::class.java) }
    val commitResponseAdapter by lazy { moshi.adapter(LanSyncCommitResponse::class.java) }
    val wsEventAdapter by lazy { moshi.adapter(LanSyncWsEvent::class.java) }
    val errorAdapter by lazy { moshi.adapter(LanSyncErrorResponse::class.java) }
    val backupIndexAdapter by lazy { moshi.adapter(PreSyncBackupIndex::class.java) }
}

@JsonClass(generateAdapter = true)
data class LanSyncErrorResponse(
    val error: String = "",
    val code: String = "BAD_REQUEST",
)

@JsonClass(generateAdapter = true)
data class LanSyncStatusResponse(
    val app: String = LanSyncJson.APP_NAME,
    val protocolVersion: Int = LanSyncJson.PROTOCOL_VERSION,
    val deviceId: String = "",
    val deviceName: String = "",
    val hostRole: String = "android",
    val port: Int = LanSyncJson.DEFAULT_PORT,
    val wsPath: String = "/ws/host-sync",
    val pairingRequired: Boolean = true,
    val lastSyncMillis: Long = 0L,
    val timestampMillis: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class LanSyncPairRequest(
    val deviceId: String = "",
    val deviceName: String = "",
    val clientRole: String = "desktop",
)

@JsonClass(generateAdapter = true)
data class LanSyncPairResponse(
    val paired: Boolean = false,
    val deviceId: String = "",
    val deviceName: String = "",
    val protocolVersion: Int = LanSyncJson.PROTOCOL_VERSION,
    val wsPath: String = "/ws/host-sync",
    val serverTimeMillis: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class LanSpaceDto(
    val id: String = "",
    val ownerId: String = "",
    val spaceName: String = "",
    val selfPersonId: String = "",
    val memberUids: List<String> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class LanTreeDto(
    val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val treeName: String = "",
    val description: String = "",
    val branchCategory: String = "CUSTOM",
    val referencePersonId: String = "",
    val parentTreeId: String = "",
    val anchorPersonId: String = "",
    val rootPersonIds: List<String> = emptyList(),
    val personIds: List<String> = emptyList(),
    val archived: Boolean = false,
    val approvalRequired: Boolean = false,
    val version: Long = 1L,
    val updatedBy: String = "",
)

@JsonClass(generateAdapter = true)
data class LanPersonDto(
    val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val fullName: String = "",
    val nickname: String = "",
    val gender: String = "UNKNOWN",
    val birthDate: String = "",
    val deathDate: String = "",
    val age: String = "",
    val birthOrder: String = "UNKNOWN",
    val birthOrderRank: Long = 0L,
    val living: Boolean = true,
    val photoUri: String = "",
    val country: String = "",
    val state: String = "",
    val district: String = "",
    val city: String = "",
    val place: String = "",
    val occupation: String = "",
    val languagesSpoken: List<String> = emptyList(),
    val notes: String = "",
    val hiddenFromGuests: Boolean = false,
    val version: Long = 1L,
    val updatedBy: String = "",
)

@JsonClass(generateAdapter = true)
data class LanPrivateContactDto(
    val personId: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val phone: String = "",
    val email: String = "",
    val privateNotes: String = "",
)

@JsonClass(generateAdapter = true)
data class LanRelationshipDto(
    val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val personAId: String = "",
    val personBId: String = "",
    val relationshipType: String = "CUSTOM",
    val biologicalStatus: String = "UNKNOWN",
    val partnershipStatus: String = "NONE",
    val startDate: String = "",
    val endDate: String = "",
    val customForwardLabel: String = "",
    val customInverseLabel: String = "",
    val symmetric: Boolean = false,
    val customCategory: String = "",
    val customColorToken: String = "GOLD",
    val customLineStyle: String = "DASHED",
    val customTemplateId: String = "",
    val notes: String = "",
    val version: Long = 1L,
    val updatedBy: String = "",
)

@JsonClass(generateAdapter = true)
data class LanCustomTemplateDto(
    val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val templateName: String = "",
    val forwardLabel: String = "",
    val inverseLabel: String = "",
    val symmetric: Boolean = false,
    val categoryTag: String = "Custom",
    val colorToken: String = "GOLD",
    val lineStyle: String = "DASHED",
)

@JsonClass(generateAdapter = true)
data class LanCallingNameDto(
    val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val targetType: String = "PERSON",
    val targetId: String = "",
    val languageCode: String = "en",
    val callingName: String = "",
    val transliteration: String = "",
    val pronunciation: String = "",
    val familyTradition: String = "",
    val preferred: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class LanEventDto(
    val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val personId: String = "",
    val title: String = "",
    val eventType: String = "CUSTOM",
    val eventDate: String = "",
    val timezoneId: String = "UTC",
    val description: String = "",
    val reminderEnabled: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class LanMemoryDto(
    val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val description: String = "",
    val memoryType: String = "STORY",
    val eventDate: String = "",
    val mediaUri: String = "",
    val voiceNoteUri: String = "",
    val linkedPersonIds: List<String> = emptyList(),
    val createdAtMillis: Long = 0L,
)

@JsonClass(generateAdapter = true)
data class LanLendingRecordDto(
    val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val personId: String = "",
    val personNameSnapshot: String = "",
    val direction: String = "LENT",
    val itemName: String = "",
    val notes: String = "",
    val givenOrTakenDate: String = "",
    val returnDate: String = "",
    val returned: Boolean = false,
    val version: Long = 1L,
    val updatedBy: String = "",
)

@JsonClass(generateAdapter = true)
data class LanSyncSnapshot(
    val schemaVersion: Int = LanSyncJson.PROTOCOL_VERSION,
    val app: String = LanSyncJson.APP_NAME,
    val deviceId: String = "",
    val deviceName: String = "",
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val spaces: List<LanSpaceDto> = emptyList(),
    val trees: List<LanTreeDto> = emptyList(),
    val persons: List<LanPersonDto> = emptyList(),
    val privateContacts: List<LanPrivateContactDto> = emptyList(),
    val relationships: List<LanRelationshipDto> = emptyList(),
    val customTemplates: List<LanCustomTemplateDto> = emptyList(),
    val callingNames: List<LanCallingNameDto> = emptyList(),
    val events: List<LanEventDto> = emptyList(),
    val memories: List<LanMemoryDto> = emptyList(),
    val lendingRecords: List<LanLendingRecordDto> = emptyList(),
) {
    val totalRecordCount: Int
        get() = spaces.size + trees.size + persons.size + privateContacts.size +
            relationships.size + customTemplates.size + callingNames.size +
            events.size + memories.size + lendingRecords.size
}

@JsonClass(generateAdapter = true)
data class LanSyncCommitRequest(
    val syncId: String = "",
    val sourceDeviceId: String = "",
    val sourceDeviceName: String = "",
    val committedAtMillis: Long = System.currentTimeMillis(),
    val snapshot: LanSyncSnapshot = LanSyncSnapshot(),
)

@JsonClass(generateAdapter = true)
data class LanSyncCommitResponse(
    val accepted: Boolean = false,
    val syncId: String = "",
    val appliedCount: Int = 0,
    val backupId: String = "",
    val committedAtMillis: Long = System.currentTimeMillis(),
    val message: String = "",
)

@JsonClass(generateAdapter = true)
data class LanSyncWsEvent(
    val type: String = "", // hello, pong, data_changed, sync_requested, sync_committed
    val deviceId: String = "",
    val deviceName: String = "",
    val syncId: String = "",
    val summary: String = "",
    val timestampMillis: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class PreSyncBackupMeta(
    val id: String = "",
    val createdAtMillis: Long = 0L,
    val reason: String = "",
    val recordCount: Int = 0,
    val fileName: String = "",
)

@JsonClass(generateAdapter = true)
data class PreSyncBackupIndex(
    val backups: List<PreSyncBackupMeta> = emptyList(),
)

enum class SyncEntityCategory(val label: String) {
    SPACES("Spaces"),
    TREES("Trees"),
    PEOPLE("People"),
    RELATIONS("Relations"),
    CONTACTS("Contacts"),
    LENDING("Lending"),
    EVENTS("Events"),
    MEMORIES("Memories"),
    TEMPLATES("Templates"),
    CALLING_NAMES("Labels"),
}

enum class SyncDiffKind(val badge: String) {
    ONLY_ON_PHONE("Phone Only"),
    ONLY_ON_DESKTOP("Desktop Only"),
    MODIFIED("Changed"),
}

enum class SyncResolutionChoice(val label: String) {
    KEEP_PHONE("Keep Phone"),
    KEEP_DESKTOP("Keep Desktop"),
    SKIP("Skip"),
}

data class SyncDiffItem(
    val key: String, // "$category:$id"
    val category: SyncEntityCategory,
    val recordId: String,
    val title: String,
    val kind: SyncDiffKind,
    val phoneSummary: String,
    val desktopSummary: String,
    val defaultChoice: SyncResolutionChoice,
)

data class DiscoveredLanPeer(
    val serviceName: String,
    val host: String,
    val port: Int,
) {
    val baseUrl: String get() = "http://$host:$port"
}

enum class LanConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    SYNCING,
    ERROR,
}

data class LanSyncUiState(
    val hostEnabled: Boolean = false,
    val hostRunning: Boolean = false,
    val hostPort: Int = LanSyncJson.DEFAULT_PORT,
    val localIpAddress: String = "",
    val pairingKey: String = "",
    val pairingKeyRevealed: Boolean = false,
    val deviceId: String = "",
    val peerUrlInput: String = LanSyncJson.WINDOWS_HOTSPOT_URL,
    val peerPairingKeyInput: String = "",
    val connectedPeerName: String = "",
    val connectionState: LanConnectionState = LanConnectionState.DISCONNECTED,
    val wsConnected: Boolean = false,
    val discovering: Boolean = false,
    val discoveredPeers: List<DiscoveredLanPeer> = emptyList(),
    val lastSyncMillis: Long = 0L,
    val lastBackupId: String = "",
    val backups: List<PreSyncBackupMeta> = emptyList(),
    val isBusy: Boolean = false,
    val statusMessage: String = "",
    val errorMessage: String = "",
    val remoteSnapshotPending: LanSyncSnapshot? = null,
    val phoneSnapshotPending: LanSyncSnapshot? = null,
    val pendingDiffItems: List<SyncDiffItem> = emptyList(),
    val resolutions: Map<String, SyncResolutionChoice> = emptyMap(),
    val integrityWarnings: List<String> = emptyList(),
    val showMasterReview: Boolean = false,
    val showDashboard: Boolean = false,
    val showRestoreConfirmFor: PreSyncBackupMeta? = null,
) {
    val hostUrl: String
        get() = if (localIpAddress.isNotBlank()) "http://$localIpAddress:$hostPort" else ""
}

// --- Sanitizing Domain <-> DTO Mappers ---

fun FamilySpace.toLanDto() = LanSpaceDto(
    id = id,
    ownerId = ownerId,
    spaceName = spaceName,
    selfPersonId = selfPersonId,
    memberUids = memberUids.distinct().take(25)
)

fun LanSpaceDto.toDomainSafe(fallbackOwnerUid: String): FamilySpace? {
    val safeId = SecuritySanitizer.sanitizeId(id)
    if (safeId.isBlank()) return null
    val safeOwner = SecuritySanitizer.sanitizeId(ownerId).ifBlank { fallbackOwnerUid }
    return FamilySpace(
        id = safeId,
        ownerId = safeOwner,
        spaceName = SecuritySanitizer.sanitizeText(spaceName, 120, allowNewlines = false).ifBlank { "Family Space" },
        selfPersonId = SecuritySanitizer.sanitizeId(selfPersonId),
        memberUids = memberUids.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(25)
            .ifEmpty { listOf(safeOwner) }
    )
}

fun FamilyTree.toLanDto() = LanTreeDto(
    id = id,
    spaceId = spaceId,
    ownerId = ownerId,
    memberUids = memberUids.distinct().take(25),
    treeName = treeName,
    description = description,
    branchCategory = branchCategory,
    referencePersonId = referencePersonId,
    parentTreeId = parentTreeId,
    anchorPersonId = anchorPersonId,
    rootPersonIds = rootPersonIds.distinct().take(50),
    personIds = personIds.distinct().take(500),
    archived = archived,
    approvalRequired = approvalRequired,
    version = version,
    updatedBy = updatedBy
)

fun LanTreeDto.toDomainSafe(fallbackOwnerUid: String): FamilyTree? {
    val safeId = SecuritySanitizer.sanitizeId(id)
    val safeSpaceId = SecuritySanitizer.sanitizeId(spaceId)
    if (safeId.isBlank() || safeSpaceId.isBlank()) return null
    val safeOwner = SecuritySanitizer.sanitizeId(ownerId).ifBlank { fallbackOwnerUid }
    return FamilyTree(
        id = safeId,
        spaceId = safeSpaceId,
        ownerId = safeOwner,
        memberUids = memberUids.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(25)
            .ifEmpty { listOf(safeOwner) },
        treeName = SecuritySanitizer.sanitizeText(treeName, 120, allowNewlines = false).ifBlank { "Synced Branch" },
        description = SecuritySanitizer.sanitizeText(description, 500),
        branchCategory = SecuritySanitizer.sanitizeText(branchCategory, 64, allowNewlines = false).ifBlank { "CUSTOM" },
        referencePersonId = SecuritySanitizer.sanitizeId(referencePersonId),
        parentTreeId = SecuritySanitizer.sanitizeId(parentTreeId),
        anchorPersonId = SecuritySanitizer.sanitizeId(anchorPersonId),
        rootPersonIds = rootPersonIds.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(50),
        personIds = personIds.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(500),
        archived = archived,
        approvalRequired = approvalRequired,
        version = version.coerceAtLeast(1L),
        updatedBy = SecuritySanitizer.sanitizeId(updatedBy).ifBlank { safeOwner }
    )
}

fun Person.toLanDto() = LanPersonDto(
    id = id,
    spaceId = spaceId,
    ownerId = ownerId,
    memberUids = memberUids.distinct().take(25),
    fullName = fullName,
    nickname = nickname,
    gender = gender,
    birthDate = birthDate,
    deathDate = deathDate,
    age = age,
    birthOrder = birthOrder,
    birthOrderRank = birthOrderRank,
    living = living,
    photoUri = photoUri,
    country = country,
    state = state,
    district = district,
    city = city,
    place = place,
    occupation = occupation,
    languagesSpoken = languagesSpoken.take(25),
    notes = notes,
    hiddenFromGuests = hiddenFromGuests,
    version = version,
    updatedBy = updatedBy
)

fun LanPersonDto.toDomainSafe(fallbackOwnerUid: String): Person? {
    val safeId = SecuritySanitizer.sanitizeId(id)
    val safeSpaceId = SecuritySanitizer.sanitizeId(spaceId)
    val safeName = SecuritySanitizer.sanitizeText(fullName, 140, allowNewlines = false)
    if (safeId.isBlank() || safeSpaceId.isBlank() || safeName.isBlank()) return null
    val safeOwner = SecuritySanitizer.sanitizeId(ownerId).ifBlank { fallbackOwnerUid }
    return Person(
        id = safeId,
        spaceId = safeSpaceId,
        ownerId = safeOwner,
        memberUids = memberUids.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(25)
            .ifEmpty { listOf(safeOwner) },
        fullName = safeName,
        nickname = SecuritySanitizer.sanitizeText(nickname, 100, allowNewlines = false),
        gender = Gender.safeValueOf(gender).name,
        birthDate = SecuritySanitizer.sanitizeText(birthDate, 32, allowNewlines = false),
        deathDate = SecuritySanitizer.sanitizeText(deathDate, 32, allowNewlines = false),
        age = AgeCalculationHelper.sanitizeStoredAgeInput(SecuritySanitizer.sanitizeText(age, 32, allowNewlines = false)),
        birthOrder = BirthOrder.safeValueOf(birthOrder).name,
        birthOrderRank = birthOrderRank.coerceIn(0L, 100L),
        living = living,
        photoUri = SecuritySanitizer.sanitizeMediaUri(photoUri),
        country = SecuritySanitizer.sanitizeText(country, 100, allowNewlines = false),
        state = SecuritySanitizer.sanitizeText(state, 100, allowNewlines = false),
        district = SecuritySanitizer.sanitizeText(district, 100, allowNewlines = false),
        city = SecuritySanitizer.sanitizeText(city, 100, allowNewlines = false),
        place = SecuritySanitizer.sanitizeText(place, 120, allowNewlines = false),
        occupation = SecuritySanitizer.sanitizeText(occupation, 120, allowNewlines = false),
        languagesSpoken = languagesSpoken.map { SecuritySanitizer.sanitizeText(it, 32, allowNewlines = false) }
            .filter { it.isNotBlank() }.take(25),
        notes = SecuritySanitizer.sanitizeText(notes, 2000),
        hiddenFromGuests = hiddenFromGuests,
        version = version.coerceAtLeast(1L),
        updatedBy = SecuritySanitizer.sanitizeId(updatedBy).ifBlank { safeOwner }
    )
}

fun PersonPrivateContact.toLanDto() = LanPrivateContactDto(
    personId = personId,
    spaceId = spaceId,
    ownerId = ownerId,
    phone = phone,
    email = email,
    privateNotes = privateNotes
)

fun LanPrivateContactDto.toDomainSafe(fallbackOwnerUid: String): PersonPrivateContact? {
    val safePersonId = SecuritySanitizer.sanitizeId(personId)
    val safeSpaceId = SecuritySanitizer.sanitizeId(spaceId)
    if (safePersonId.isBlank() || safeSpaceId.isBlank()) return null
    val safeOwner = SecuritySanitizer.sanitizeId(ownerId).ifBlank { fallbackOwnerUid }
    return PersonPrivateContact(
        id = safePersonId,
        spaceId = safeSpaceId,
        ownerId = safeOwner,
        personId = safePersonId,
        phone = SecuritySanitizer.sanitizeText(phone, 40, allowNewlines = false),
        email = SecuritySanitizer.sanitizeEmail(email),
        privateNotes = SecuritySanitizer.sanitizeText(privateNotes, 2000)
    )
}

fun Relationship.toLanDto() = LanRelationshipDto(
    id = id,
    spaceId = spaceId,
    ownerId = ownerId,
    memberUids = memberUids.distinct().take(25),
    personAId = personAId,
    personBId = personBId,
    relationshipType = relationshipType,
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
    notes = notes,
    version = version,
    updatedBy = updatedBy
)

fun LanRelationshipDto.toDomainSafe(fallbackOwnerUid: String): Relationship? {
    val safeId = SecuritySanitizer.sanitizeId(id)
    val safeSpaceId = SecuritySanitizer.sanitizeId(spaceId)
    val safeA = SecuritySanitizer.sanitizeId(personAId)
    val safeB = SecuritySanitizer.sanitizeId(personBId)
    if (safeId.isBlank() || safeSpaceId.isBlank() || safeA.isBlank() || safeB.isBlank()) return null
    val safeOwner = SecuritySanitizer.sanitizeId(ownerId).ifBlank { fallbackOwnerUid }
    return Relationship(
        id = safeId,
        spaceId = safeSpaceId,
        ownerId = safeOwner,
        memberUids = memberUids.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(25)
            .ifEmpty { listOf(safeOwner) },
        personAId = safeA,
        personBId = safeB,
        relationshipType = RelationshipType.safeValueOf(relationshipType).name,
        biologicalStatus = BiologicalStatus.safeValueOf(biologicalStatus).name,
        partnershipStatus = PartnershipStatus.safeValueOf(partnershipStatus).name,
        startDate = SecuritySanitizer.sanitizeText(startDate, 32, allowNewlines = false),
        endDate = SecuritySanitizer.sanitizeText(endDate, 32, allowNewlines = false),
        customForwardLabel = SecuritySanitizer.sanitizeText(customForwardLabel, 100, allowNewlines = false),
        customInverseLabel = SecuritySanitizer.sanitizeText(customInverseLabel, 100, allowNewlines = false),
        symmetric = symmetric,
        customCategory = SecuritySanitizer.sanitizeText(customCategory, 64, allowNewlines = false),
        customColorToken = EdgeColorToken.safeValueOf(customColorToken).name,
        customLineStyle = EdgeLineStyle.safeValueOf(customLineStyle).name,
        customTemplateId = SecuritySanitizer.sanitizeId(customTemplateId),
        notes = SecuritySanitizer.sanitizeText(notes, 1000),
        version = version.coerceAtLeast(1L),
        updatedBy = SecuritySanitizer.sanitizeId(updatedBy).ifBlank { safeOwner }
    )
}

fun CustomRelationTemplate.toLanDto() = LanCustomTemplateDto(
    id = id,
    spaceId = spaceId,
    ownerId = ownerId,
    memberUids = memberUids.distinct().take(25),
    templateName = templateName,
    forwardLabel = forwardLabel,
    inverseLabel = inverseLabel,
    symmetric = symmetric,
    categoryTag = categoryTag,
    colorToken = colorToken,
    lineStyle = lineStyle
)

fun LanCustomTemplateDto.toDomainSafe(fallbackOwnerUid: String): CustomRelationTemplate? {
    val safeId = SecuritySanitizer.sanitizeId(id)
    val safeSpaceId = SecuritySanitizer.sanitizeId(spaceId)
    if (safeId.isBlank() || safeSpaceId.isBlank()) return null
    val safeOwner = SecuritySanitizer.sanitizeId(ownerId).ifBlank { fallbackOwnerUid }
    return CustomRelationTemplate(
        id = safeId,
        spaceId = safeSpaceId,
        ownerId = safeOwner,
        memberUids = memberUids.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(25)
            .ifEmpty { listOf(safeOwner) },
        templateName = SecuritySanitizer.sanitizeText(templateName, 100, allowNewlines = false).ifBlank { "Custom Relation" },
        forwardLabel = SecuritySanitizer.sanitizeText(forwardLabel, 100, allowNewlines = false).ifBlank { "Connected" },
        inverseLabel = SecuritySanitizer.sanitizeText(inverseLabel, 100, allowNewlines = false).ifBlank { "Connected" },
        symmetric = symmetric,
        categoryTag = SecuritySanitizer.sanitizeText(categoryTag, 64, allowNewlines = false).ifBlank { "Custom" },
        colorToken = EdgeColorToken.safeValueOf(colorToken).name,
        lineStyle = EdgeLineStyle.safeValueOf(lineStyle).name
    )
}

fun CustomCallingName.toLanDto() = LanCallingNameDto(
    id = id,
    spaceId = spaceId,
    ownerId = ownerId,
    memberUids = memberUids.distinct().take(25),
    targetType = targetType,
    targetId = targetId,
    languageCode = languageCode,
    callingName = callingName,
    transliteration = transliteration,
    pronunciation = pronunciation,
    familyTradition = familyTradition,
    preferred = preferred
)

fun LanCallingNameDto.toDomainSafe(fallbackOwnerUid: String): CustomCallingName? {
    val safeId = SecuritySanitizer.sanitizeId(id)
    val safeSpaceId = SecuritySanitizer.sanitizeId(spaceId)
    if (safeId.isBlank() || safeSpaceId.isBlank()) return null
    val safeOwner = SecuritySanitizer.sanitizeId(ownerId).ifBlank { fallbackOwnerUid }
    return CustomCallingName(
        id = safeId,
        spaceId = safeSpaceId,
        ownerId = safeOwner,
        memberUids = memberUids.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(25)
            .ifEmpty { listOf(safeOwner) },
        targetType = CallingNameTargetType.safeValueOf(targetType).name,
        targetId = SecuritySanitizer.sanitizeText(targetId, 160, allowNewlines = false),
        languageCode = SecuritySanitizer.sanitizeText(languageCode, 16, allowNewlines = false).ifBlank { "en" },
        callingName = SecuritySanitizer.sanitizeText(callingName, 120, allowNewlines = false),
        transliteration = SecuritySanitizer.sanitizeText(transliteration, 120, allowNewlines = false),
        pronunciation = SecuritySanitizer.sanitizeText(pronunciation, 120, allowNewlines = false),
        familyTradition = SecuritySanitizer.sanitizeText(familyTradition, 120, allowNewlines = false),
        preferred = preferred
    )
}

fun FamilyEvent.toLanDto() = LanEventDto(
    id = id,
    spaceId = spaceId,
    ownerId = ownerId,
    memberUids = memberUids.distinct().take(25),
    personId = personId,
    title = title,
    eventType = eventType,
    eventDate = eventDate,
    timezoneId = timezoneId,
    description = description,
    reminderEnabled = reminderEnabled
)

fun LanEventDto.toDomainSafe(fallbackOwnerUid: String): FamilyEvent? {
    val safeId = SecuritySanitizer.sanitizeId(id)
    val safeSpaceId = SecuritySanitizer.sanitizeId(spaceId)
    if (safeId.isBlank() || safeSpaceId.isBlank()) return null
    val safeOwner = SecuritySanitizer.sanitizeId(ownerId).ifBlank { fallbackOwnerUid }
    return FamilyEvent(
        id = safeId,
        spaceId = safeSpaceId,
        ownerId = safeOwner,
        memberUids = memberUids.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(25)
            .ifEmpty { listOf(safeOwner) },
        personId = SecuritySanitizer.sanitizeId(personId),
        title = SecuritySanitizer.sanitizeText(title, 140, allowNewlines = false).ifBlank { "Family Event" },
        eventType = EventType.safeValueOf(eventType).name,
        eventDate = SecuritySanitizer.sanitizeText(eventDate, 32, allowNewlines = false).ifBlank { "2000-01-01" },
        timezoneId = SecuritySanitizer.sanitizeText(timezoneId, 64, allowNewlines = false).ifBlank { "UTC" },
        description = SecuritySanitizer.sanitizeText(description, 1000),
        reminderEnabled = reminderEnabled
    )
}

fun FamilyMemory.toLanDto() = LanMemoryDto(
    id = id,
    spaceId = spaceId,
    ownerId = ownerId,
    memberUids = memberUids.distinct().take(25),
    title = title,
    description = description,
    memoryType = memoryType,
    eventDate = eventDate,
    mediaUri = mediaUri,
    voiceNoteUri = voiceNoteUri,
    linkedPersonIds = linkedPersonIds.distinct().take(50),
    createdAtMillis = effectiveSortMillis
)

fun LanMemoryDto.toDomainSafe(fallbackOwnerUid: String): FamilyMemory? {
    val safeId = SecuritySanitizer.sanitizeId(id)
    val safeSpaceId = SecuritySanitizer.sanitizeId(spaceId)
    if (safeId.isBlank() || safeSpaceId.isBlank()) return null
    val safeOwner = SecuritySanitizer.sanitizeId(ownerId).ifBlank { fallbackOwnerUid }
    val safeDesc = SecuritySanitizer.sanitizeText(description, 4000)
    val safeTitle = PersonMemoriesHelper.resolveMemoryTitle(
        SecuritySanitizer.sanitizeText(title, 160, allowNewlines = false),
        safeDesc
    ).ifBlank { "Special Memory" }
    return FamilyMemory(
        id = safeId,
        spaceId = safeSpaceId,
        ownerId = safeOwner,
        memberUids = memberUids.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(25)
            .ifEmpty { listOf(safeOwner) },
        title = safeTitle,
        description = safeDesc,
        memoryType = MemoryType.safeValueOf(memoryType).name,
        eventDate = SecuritySanitizer.sanitizeText(eventDate, 32, allowNewlines = false),
        mediaUri = SecuritySanitizer.sanitizeMediaUri(mediaUri),
        voiceNoteUri = SecuritySanitizer.sanitizeText(voiceNoteUri, 1000, allowNewlines = false),
        linkedPersonIds = linkedPersonIds.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(50),
        createdAtMillis = createdAtMillis.coerceAtLeast(0L)
    )
}

fun LendingRecord.toLanDto() = LanLendingRecordDto(
    id = id,
    spaceId = spaceId,
    ownerId = ownerId,
    memberUids = memberUids.distinct().take(25),
    personId = personId,
    personNameSnapshot = personNameSnapshot,
    direction = direction,
    itemName = itemName,
    notes = notes,
    givenOrTakenDate = givenOrTakenDate,
    returnDate = returnDate,
    returned = returned,
    version = version,
    updatedBy = updatedBy
)

fun LanLendingRecordDto.toDomainSafe(fallbackOwnerUid: String): LendingRecord? {
    val safeId = SecuritySanitizer.sanitizeId(id)
    val safeSpaceId = SecuritySanitizer.sanitizeId(spaceId)
    if (safeId.isBlank() || safeSpaceId.isBlank()) return null
    val safeOwner = SecuritySanitizer.sanitizeId(ownerId).ifBlank { fallbackOwnerUid }
    return LendingRecord(
        id = safeId,
        spaceId = safeSpaceId,
        ownerId = safeOwner,
        memberUids = memberUids.map { SecuritySanitizer.sanitizeId(it) }.filter { it.isNotBlank() }.distinct().take(25)
            .ifEmpty { listOf(safeOwner) },
        personId = SecuritySanitizer.sanitizeId(personId),
        personNameSnapshot = SecuritySanitizer.sanitizeText(personNameSnapshot, 140, allowNewlines = false),
        direction = LendingDirection.safeValueOf(direction).name,
        itemName = SecuritySanitizer.sanitizeText(itemName, 160, allowNewlines = false).ifBlank { "Item" },
        notes = SecuritySanitizer.sanitizeText(notes, 1000),
        givenOrTakenDate = SecuritySanitizer.sanitizeText(givenOrTakenDate, 32, allowNewlines = false),
        returnDate = SecuritySanitizer.sanitizeText(returnDate, 32, allowNewlines = false),
        returned = returned,
        version = version.coerceAtLeast(1L),
        updatedBy = SecuritySanitizer.sanitizeId(updatedBy).ifBlank { safeOwner }
    )
}
