package com.example.data.local

import com.example.core.LocalCryptoHelper
import com.example.core.SecuritySanitizer
import com.example.domain.engine.PersonMemoriesHelper
import com.example.domain.engine.RelationshipGraphEngine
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
import com.example.domain.model.FamilyTree
import com.example.domain.model.Gender
import com.example.domain.model.LendingDirection
import com.example.domain.model.LendingRecord
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

@JsonClass(generateAdapter = true)
data class BackupTreeDto(
    val id: String = "",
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
)

@JsonClass(generateAdapter = true)
data class BackupPersonDto(
    val id: String = "",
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
)

@JsonClass(generateAdapter = true)
data class BackupRelationshipDto(
    val id: String = "",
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
)

@JsonClass(generateAdapter = true)
data class BackupCustomTemplateDto(
    val id: String = "",
    val templateName: String = "",
    val forwardLabel: String = "",
    val inverseLabel: String = "",
    val symmetric: Boolean = false,
    val categoryTag: String = "Custom",
    val colorToken: String = "GOLD",
    val lineStyle: String = "DASHED",
)

@JsonClass(generateAdapter = true)
data class BackupCallingNameDto(
    val id: String = "",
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
data class BackupEventDto(
    val id: String = "",
    val personId: String = "",
    val title: String = "",
    val eventType: String = "CUSTOM",
    val eventDate: String = "",
    val timezoneId: String = "UTC",
    val description: String = "",
    val reminderEnabled: Boolean = true,
)

@JsonClass(generateAdapter = true)
data class BackupMemoryDto(
    val id: String = "",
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
data class BackupLendingRecordDto(
    val id: String = "",
    val personId: String = "",
    val personNameSnapshot: String = "",
    val direction: String = "LENT",
    val itemName: String = "",
    val notes: String = "",
    val givenOrTakenDate: String = "",
    val returnDate: String = "",
    val returned: Boolean = false,
)

@JsonClass(generateAdapter = true)
data class BackupDocumentDto(
    val schemaVersion: Int = 1,
    val app: String = "Relate-Me",
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val trees: List<BackupTreeDto> = emptyList(),
    val persons: List<BackupPersonDto> = emptyList(),
    val relationships: List<BackupRelationshipDto> = emptyList(),
    val customTemplates: List<BackupCustomTemplateDto> = emptyList(),
    val callingNames: List<BackupCallingNameDto> = emptyList(),
    val events: List<BackupEventDto> = emptyList(),
    val memories: List<BackupMemoryDto> = emptyList(),
    val lendingRecords: List<BackupLendingRecordDto> = emptyList(),
)

data class BackupPayload(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val trees: List<FamilyTree>,
    val persons: List<Person>,
    val relationships: List<Relationship>,
    val customTemplates: List<CustomRelationTemplate>,
    val callingNames: List<CustomCallingName>,
    val events: List<FamilyEvent>,
    val memories: List<FamilyMemory>,
    val lendingRecords: List<LendingRecord> = emptyList(),
)

data class BackupImportPreview(
    val payload: BackupPayload,
    val duplicatePersonNames: List<String>,
    val newPersonCount: Int,
    val newTreeCount: Int,
    val newRelationshipCount: Int,
)

object BackupManager {

    private const val CURRENT_SCHEMA = 1
    const val MAX_JSON_BYTES = 2_000_000
    const val MAX_LIST_ITEMS = 1000

    private val moshi: Moshi by lazy {
        Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    }

    private val adapter by lazy {
        moshi.adapter(BackupDocumentDto::class.java).indent("  ")
    }

    fun exportToJson(
        trees: List<FamilyTree>,
        persons: List<Person>,
        relationships: List<Relationship>,
        customTemplates: List<CustomRelationTemplate>,
        callingNames: List<CustomCallingName>,
        events: List<FamilyEvent>,
        memories: List<FamilyMemory>,
        lendingRecords: List<LendingRecord> = emptyList(),
    ): String {
        val doc = BackupDocumentDto(
            schemaVersion = CURRENT_SCHEMA,
            app = "Relate-Me",
            exportedAtMillis = System.currentTimeMillis(),
            trees = trees.map {
                BackupTreeDto(
                    id = it.id,
                    treeName = it.treeName,
                    description = it.description,
                    branchCategory = it.branchCategory,
                    referencePersonId = it.referencePersonId,
                    parentTreeId = it.parentTreeId,
                    anchorPersonId = it.anchorPersonId,
                    rootPersonIds = it.rootPersonIds,
                    personIds = it.personIds,
                    archived = it.archived,
                    approvalRequired = it.approvalRequired
                )
            },
            persons = persons.map {
                BackupPersonDto(
                    id = it.id,
                    fullName = it.fullName,
                    nickname = it.nickname,
                    gender = it.gender,
                    birthDate = it.birthDate,
                    deathDate = it.deathDate,
                    age = it.age,
                    birthOrder = it.birthOrder,
                    birthOrderRank = it.birthOrderRank,
                    living = it.living,
                    photoUri = it.photoUri,
                    country = it.country,
                    state = it.state,
                    district = it.district,
                    city = it.city,
                    place = it.place,
                    occupation = it.occupation,
                    languagesSpoken = it.languagesSpoken,
                    notes = it.notes,
                    hiddenFromGuests = it.hiddenFromGuests
                )
            },
            relationships = relationships.map {
                BackupRelationshipDto(
                    id = it.id,
                    personAId = it.personAId,
                    personBId = it.personBId,
                    relationshipType = it.relationshipType,
                    biologicalStatus = it.biologicalStatus,
                    partnershipStatus = it.partnershipStatus,
                    startDate = it.startDate,
                    endDate = it.endDate,
                    customForwardLabel = it.customForwardLabel,
                    customInverseLabel = it.customInverseLabel,
                    symmetric = it.symmetric,
                    customCategory = it.customCategory,
                    customColorToken = it.customColorToken,
                    customLineStyle = it.customLineStyle,
                    customTemplateId = it.customTemplateId,
                    notes = it.notes
                )
            },
            customTemplates = customTemplates.map {
                BackupCustomTemplateDto(
                    id = it.id,
                    templateName = it.templateName,
                    forwardLabel = it.forwardLabel,
                    inverseLabel = it.inverseLabel,
                    symmetric = it.symmetric,
                    categoryTag = it.categoryTag,
                    colorToken = it.colorToken,
                    lineStyle = it.lineStyle
                )
            },
            callingNames = callingNames.map {
                BackupCallingNameDto(
                    id = it.id,
                    targetType = it.targetType,
                    targetId = it.targetId,
                    languageCode = it.languageCode,
                    callingName = it.callingName,
                    transliteration = it.transliteration,
                    pronunciation = it.pronunciation,
                    familyTradition = it.familyTradition,
                    preferred = it.preferred
                )
            },
            events = events.map {
                BackupEventDto(
                    id = it.id,
                    personId = it.personId,
                    title = it.title,
                    eventType = it.eventType,
                    eventDate = it.eventDate,
                    timezoneId = it.timezoneId,
                    description = it.description,
                    reminderEnabled = it.reminderEnabled
                )
            },
            memories = memories.map {
                BackupMemoryDto(
                    id = it.id,
                    title = it.title,
                    description = it.description,
                    memoryType = it.memoryType,
                    eventDate = it.eventDate,
                    mediaUri = it.mediaUri,
                    voiceNoteUri = it.voiceNoteUri,
                    linkedPersonIds = it.linkedPersonIds,
                    createdAtMillis = it.effectiveSortMillis
                )
            },
            lendingRecords = lendingRecords.map {
                BackupLendingRecordDto(
                    id = it.id,
                    personId = it.personId,
                    personNameSnapshot = it.personNameSnapshot,
                    direction = it.direction,
                    itemName = it.itemName,
                    notes = it.notes,
                    givenOrTakenDate = it.givenOrTakenDate,
                    returnDate = it.returnDate,
                    returned = it.returned
                )
            }
        )
        return adapter.toJson(doc)
    }

    fun exportEncryptedToJson(
        trees: List<FamilyTree>,
        persons: List<Person>,
        relationships: List<Relationship>,
        customTemplates: List<CustomRelationTemplate>,
        callingNames: List<CustomCallingName>,
        events: List<FamilyEvent>,
        memories: List<FamilyMemory>,
        lendingRecords: List<LendingRecord> = emptyList(),
        passphrase: String,
    ): String {
        val plainJson = exportToJson(
            trees = trees,
            persons = persons,
            relationships = relationships,
            customTemplates = customTemplates,
            callingNames = callingNames,
            events = events,
            memories = memories,
            lendingRecords = lendingRecords
        )
        return LocalCryptoHelper.encryptWithPassphrase(plainJson, passphrase)
    }

    fun parseAndPreviewImport(
        jsonString: String,
        existingPersons: List<Person>,
        passphrase: String = "",
    ): Result<BackupImportPreview> {
        return try {
            if (jsonString.isBlank()) {
                return Result.failure(IllegalArgumentException("Empty or unreadable JSON backup."))
            }
            if (jsonString.toByteArray(Charsets.UTF_8).size > MAX_JSON_BYTES * 2) {
                return Result.failure(IllegalArgumentException("Backup file exceeds maximum allowed size."))
            }
            val decodedJson = if (LocalCryptoHelper.isEncryptedBackupEnvelope(jsonString)) {
                LocalCryptoHelper.decryptWithPassphrase(jsonString, passphrase).getOrElse { err ->
                    return Result.failure(err)
                }
            } else {
                jsonString
            }
            if (decodedJson.toByteArray(Charsets.UTF_8).size > MAX_JSON_BYTES) {
                return Result.failure(IllegalArgumentException("Backup file exceeds maximum allowed size (2 MB)."))
            }
            val doc = adapter.fromJson(decodedJson)
                ?: return Result.failure(IllegalArgumentException("Empty or unreadable JSON backup."))
            if (doc.schemaVersion <= 0 || doc.schemaVersion > CURRENT_SCHEMA) {
                return Result.failure(IllegalArgumentException("Unsupported or missing backup schemaVersion."))
            }
            if (doc.persons.size > MAX_LIST_ITEMS ||
                doc.trees.size > MAX_LIST_ITEMS ||
                doc.relationships.size > MAX_LIST_ITEMS * 2 ||
                doc.memories.size > MAX_LIST_ITEMS ||
                doc.events.size > MAX_LIST_ITEMS
            ) {
                return Result.failure(IllegalArgumentException("Backup contains too many records to import safely in one batch."))
            }

            val trees = doc.trees.take(MAX_LIST_ITEMS).map {
                FamilyTree(
                    id = SecuritySanitizer.sanitizeId(it.id),
                    treeName = SecuritySanitizer.sanitizeText(it.treeName, 120).ifBlank { "Imported Branch" },
                    description = SecuritySanitizer.sanitizeText(it.description, 500),
                    branchCategory = SecuritySanitizer.sanitizeText(it.branchCategory, 64, allowNewlines = false).ifBlank { "CUSTOM" },
                    referencePersonId = SecuritySanitizer.sanitizeId(it.referencePersonId),
                    parentTreeId = SecuritySanitizer.sanitizeId(it.parentTreeId),
                    anchorPersonId = SecuritySanitizer.sanitizeId(it.anchorPersonId),
                    rootPersonIds = it.rootPersonIds.map { id -> SecuritySanitizer.sanitizeId(id) }.filter { id -> id.isNotBlank() }.take(50),
                    personIds = it.personIds.map { id -> SecuritySanitizer.sanitizeId(id) }.filter { id -> id.isNotBlank() }.take(500),
                    archived = it.archived,
                    approvalRequired = it.approvalRequired
                )
            }

            val persons = doc.persons.take(MAX_LIST_ITEMS).map {
                val safeName = SecuritySanitizer.sanitizeText(it.fullName, 140, allowNewlines = false)
                require(safeName.isNotBlank()) { "Every person record in backup must have a non-empty fullName." }
                Person(
                    id = SecuritySanitizer.sanitizeId(it.id),
                    fullName = safeName,
                    nickname = SecuritySanitizer.sanitizeText(it.nickname, 100, allowNewlines = false),
                    gender = Gender.safeValueOf(it.gender).name,
                    birthDate = SecuritySanitizer.sanitizeText(it.birthDate, 32, allowNewlines = false),
                    deathDate = SecuritySanitizer.sanitizeText(it.deathDate, 32, allowNewlines = false),
                    age = com.example.domain.engine.AgeCalculationHelper.sanitizeStoredAgeInput(
                        SecuritySanitizer.sanitizeText(it.age, 32, allowNewlines = false)
                    ),
                    birthOrder = BirthOrder.safeValueOf(it.birthOrder).name,
                    birthOrderRank = it.birthOrderRank.coerceIn(0L, 100L),
                    living = it.living,
                    photoUri = SecuritySanitizer.sanitizeMediaUri(it.photoUri),
                    country = SecuritySanitizer.sanitizeText(it.country, 100, allowNewlines = false),
                    state = SecuritySanitizer.sanitizeText(it.state, 100, allowNewlines = false),
                    district = SecuritySanitizer.sanitizeText(it.district, 100, allowNewlines = false),
                    city = SecuritySanitizer.sanitizeText(it.city, 100, allowNewlines = false),
                    place = SecuritySanitizer.sanitizeText(it.place, 120, allowNewlines = false),
                    occupation = SecuritySanitizer.sanitizeText(it.occupation, 120, allowNewlines = false),
                    languagesSpoken = it.languagesSpoken.map { lang -> SecuritySanitizer.sanitizeText(lang, 32, allowNewlines = false) }.filter { l -> l.isNotBlank() }.take(25),
                    notes = SecuritySanitizer.sanitizeText(it.notes, 2000),
                    hiddenFromGuests = it.hiddenFromGuests
                )
            }

            val rels = doc.relationships.take(MAX_LIST_ITEMS * 2).map {
                Relationship(
                    id = SecuritySanitizer.sanitizeId(it.id),
                    personAId = SecuritySanitizer.sanitizeId(it.personAId),
                    personBId = SecuritySanitizer.sanitizeId(it.personBId),
                    relationshipType = RelationshipType.safeValueOf(it.relationshipType).name,
                    biologicalStatus = BiologicalStatus.safeValueOf(it.biologicalStatus).name,
                    partnershipStatus = PartnershipStatus.safeValueOf(it.partnershipStatus).name,
                    startDate = SecuritySanitizer.sanitizeText(it.startDate, 32, allowNewlines = false),
                    endDate = SecuritySanitizer.sanitizeText(it.endDate, 32, allowNewlines = false),
                    customForwardLabel = SecuritySanitizer.sanitizeText(it.customForwardLabel, 100, allowNewlines = false),
                    customInverseLabel = SecuritySanitizer.sanitizeText(it.customInverseLabel, 100, allowNewlines = false),
                    symmetric = it.symmetric,
                    customCategory = SecuritySanitizer.sanitizeText(it.customCategory, 64, allowNewlines = false),
                    customColorToken = EdgeColorToken.safeValueOf(it.customColorToken).name,
                    customLineStyle = EdgeLineStyle.safeValueOf(it.customLineStyle).name,
                    customTemplateId = SecuritySanitizer.sanitizeId(it.customTemplateId),
                    notes = SecuritySanitizer.sanitizeText(it.notes, 1000)
                )
            }

            val templates = doc.customTemplates.take(MAX_LIST_ITEMS).map {
                CustomRelationTemplate(
                    id = SecuritySanitizer.sanitizeId(it.id),
                    templateName = SecuritySanitizer.sanitizeText(it.templateName, 100, allowNewlines = false).ifBlank { "Custom Relation" },
                    forwardLabel = SecuritySanitizer.sanitizeText(it.forwardLabel, 100, allowNewlines = false).ifBlank { "Connected" },
                    inverseLabel = SecuritySanitizer.sanitizeText(it.inverseLabel, 100, allowNewlines = false).ifBlank { "Connected" },
                    symmetric = it.symmetric,
                    categoryTag = SecuritySanitizer.sanitizeText(it.categoryTag, 64, allowNewlines = false).ifBlank { "Custom" },
                    colorToken = EdgeColorToken.safeValueOf(it.colorToken).name,
                    lineStyle = EdgeLineStyle.safeValueOf(it.lineStyle).name
                )
            }

            val names = doc.callingNames.take(MAX_LIST_ITEMS).map {
                CustomCallingName(
                    id = SecuritySanitizer.sanitizeId(it.id),
                    targetType = CallingNameTargetType.safeValueOf(it.targetType).name,
                    targetId = SecuritySanitizer.sanitizeText(it.targetId, 160, allowNewlines = false),
                    languageCode = SecuritySanitizer.sanitizeText(it.languageCode, 16, allowNewlines = false).ifBlank { "en" },
                    callingName = SecuritySanitizer.sanitizeText(it.callingName, 120, allowNewlines = false),
                    transliteration = SecuritySanitizer.sanitizeText(it.transliteration, 120, allowNewlines = false),
                    pronunciation = SecuritySanitizer.sanitizeText(it.pronunciation, 120, allowNewlines = false),
                    familyTradition = SecuritySanitizer.sanitizeText(it.familyTradition, 120, allowNewlines = false),
                    preferred = it.preferred
                )
            }

            val events = doc.events.take(MAX_LIST_ITEMS).map {
                FamilyEvent(
                    id = SecuritySanitizer.sanitizeId(it.id),
                    personId = SecuritySanitizer.sanitizeId(it.personId),
                    title = SecuritySanitizer.sanitizeText(it.title, 140, allowNewlines = false).ifBlank { "Family Event" },
                    eventType = EventType.safeValueOf(it.eventType).name,
                    eventDate = SecuritySanitizer.sanitizeText(it.eventDate, 32, allowNewlines = false).ifBlank { "2000-01-01" },
                    timezoneId = SecuritySanitizer.sanitizeText(it.timezoneId, 64, allowNewlines = false).ifBlank { "UTC" },
                    description = SecuritySanitizer.sanitizeText(it.description, 1000),
                    reminderEnabled = it.reminderEnabled
                )
            }

            val memories = doc.memories.take(MAX_LIST_ITEMS).map {
                val safeDesc = SecuritySanitizer.sanitizeText(it.description, 4000)
                val safeTitle = PersonMemoriesHelper.resolveMemoryTitle(SecuritySanitizer.sanitizeText(it.title, 160, allowNewlines = false), safeDesc)
                    .ifBlank { "Special Memory" }
                val safeVoiceOrTag = PersonMemoriesHelper.encodeEmotionTag(
                    existingVoiceNoteUri = "",
                    emotionColor = PersonMemoriesHelper.emotionColorOf(FamilyMemory(voiceNoteUri = it.voiceNoteUri))
                )
                FamilyMemory(
                    id = SecuritySanitizer.sanitizeId(it.id),
                    title = safeTitle,
                    description = safeDesc,
                    memoryType = com.example.domain.model.MemoryType.safeValueOf(it.memoryType).name,
                    eventDate = SecuritySanitizer.sanitizeText(it.eventDate, 32, allowNewlines = false),
                    mediaUri = SecuritySanitizer.sanitizeMediaUri(it.mediaUri),
                    voiceNoteUri = safeVoiceOrTag,
                    linkedPersonIds = it.linkedPersonIds.map { id -> SecuritySanitizer.sanitizeId(id) }.filter { id -> id.isNotBlank() }.take(50),
                    createdAtMillis = it.createdAtMillis.coerceAtLeast(0L)
                )
            }

            val lending = doc.lendingRecords.take(MAX_LIST_ITEMS).map {
                LendingRecord(
                    id = SecuritySanitizer.sanitizeId(it.id),
                    personId = SecuritySanitizer.sanitizeId(it.personId),
                    personNameSnapshot = SecuritySanitizer.sanitizeText(it.personNameSnapshot, 140, allowNewlines = false),
                    direction = LendingDirection.safeValueOf(it.direction).name,
                    itemName = SecuritySanitizer.sanitizeText(it.itemName, 160, allowNewlines = false).ifBlank { "Item" },
                    notes = SecuritySanitizer.sanitizeText(it.notes, 1000),
                    givenOrTakenDate = SecuritySanitizer.sanitizeText(it.givenOrTakenDate, 32, allowNewlines = false),
                    returnDate = SecuritySanitizer.sanitizeText(it.returnDate, 32, allowNewlines = false),
                    returned = it.returned
                )
            }

            val duplicateNames = persons.mapNotNull { candidate ->
                val matches = RelationshipGraphEngine.findPotentialDuplicates(
                    existingPersons,
                    candidate.fullName,
                    candidate.birthDate
                )
                if (matches.isNotEmpty()) candidate.fullName else null
            }.distinct()

            val payload = BackupPayload(
                schemaVersion = doc.schemaVersion,
                exportedAtMillis = doc.exportedAtMillis,
                trees = trees,
                persons = persons,
                relationships = rels,
                customTemplates = templates,
                callingNames = names,
                events = events,
                memories = memories,
                lendingRecords = lending
            )

            Result.success(
                BackupImportPreview(
                    payload = payload,
                    duplicatePersonNames = duplicateNames,
                    newPersonCount = persons.size,
                    newTreeCount = trees.size,
                    newRelationshipCount = rels.size
                )
            )
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("Invalid backup JSON: ${e.message ?: "malformed structure"}"))
        }
    }
}
