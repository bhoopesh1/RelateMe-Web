package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.core.LocalCryptoHelper
import com.example.core.SecuritySanitizer
import com.example.domain.model.CustomCallingName
import com.example.domain.model.CustomRelationTemplate
import com.example.domain.model.FamilyEvent
import com.example.domain.model.FamilyMemory
import com.example.domain.model.FamilySpace
import com.example.domain.model.FamilyTree
import com.example.domain.model.LendingRecord
import com.example.domain.model.Person
import com.example.domain.model.PersonPrivateContact
import com.example.domain.model.Relationship

@Entity(tableName = "cached_spaces")
data class CachedSpaceEntity(
    @PrimaryKey val id: String,
    val ownerId: String,
    val spaceName: String,
    val selfPersonId: String,
    val memberUidsJoined: String,
) {
    fun toDomain() = FamilySpace(
        id = id,
        ownerId = ownerId,
        spaceName = spaceName,
        selfPersonId = selfPersonId,
        memberUids = memberUidsJoined.split("|").filter { it.isNotBlank() }
    )

    companion object {
        fun fromDomain(s: FamilySpace) = CachedSpaceEntity(
            id = s.id,
            ownerId = s.ownerId,
            spaceName = s.spaceName,
            selfPersonId = s.selfPersonId,
            memberUidsJoined = s.memberUids.joinToString("|")
        )
    }
}

@Entity(tableName = "cached_trees")
data class CachedTreeEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val ownerId: String,
    val memberUidsJoined: String,
    val treeName: String,
    val description: String,
    val branchCategory: String,
    val referencePersonId: String,
    val parentTreeId: String = "",
    val anchorPersonId: String = "",
    val rootPersonIdsJoined: String,
    val personIdsJoined: String,
    val archived: Boolean,
    val approvalRequired: Boolean,
    val version: Long,
    val updatedBy: String,
) {
    fun toDomain() = FamilyTree(
        id = id,
        spaceId = spaceId,
        ownerId = ownerId,
        memberUids = memberUidsJoined.split("|").filter { it.isNotBlank() },
        treeName = treeName,
        description = description,
        branchCategory = branchCategory,
        referencePersonId = referencePersonId,
        parentTreeId = parentTreeId,
        anchorPersonId = anchorPersonId,
        rootPersonIds = rootPersonIdsJoined.split("|").filter { it.isNotBlank() },
        personIds = personIdsJoined.split("|").filter { it.isNotBlank() },
        archived = archived,
        approvalRequired = approvalRequired,
        version = version,
        updatedBy = updatedBy
    )

    companion object {
        fun fromDomain(t: FamilyTree) = CachedTreeEntity(
            id = t.id,
            spaceId = t.spaceId,
            ownerId = t.ownerId,
            memberUidsJoined = t.memberUids.joinToString("|"),
            treeName = t.treeName,
            description = t.description,
            branchCategory = t.branchCategory,
            referencePersonId = t.referencePersonId,
            parentTreeId = t.parentTreeId,
            anchorPersonId = t.anchorPersonId,
            rootPersonIdsJoined = t.rootPersonIds.joinToString("|"),
            personIdsJoined = t.personIds.joinToString("|"),
            archived = t.archived,
            approvalRequired = t.approvalRequired,
            version = t.version,
            updatedBy = t.updatedBy
        )
    }
}

@Entity(tableName = "cached_persons")
data class CachedPersonEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val ownerId: String,
    val memberUidsJoined: String,
    val fullName: String,
    val nickname: String,
    val gender: String,
    val birthDate: String,
    val deathDate: String,
    val age: String = "",
    val birthOrder: String,
    val birthOrderRank: Long,
    val living: Boolean,
    val photoUri: String,
    val country: String,
    val state: String = "",
    val district: String = "",
    val city: String,
    val place: String = "",
    val occupation: String,
    val languagesJoined: String,
    val notes: String,
    val hiddenFromGuests: Boolean,
    val version: Long,
    val updatedBy: String,
) {
    fun toDomain() = Person(
        id = id,
        spaceId = spaceId,
        ownerId = ownerId,
        memberUids = memberUidsJoined.split("|").filter { it.isNotBlank() },
        fullName = fullName,
        nickname = nickname,
        gender = gender,
        birthDate = LocalCryptoHelper.decrypt(birthDate),
        deathDate = LocalCryptoHelper.decrypt(deathDate),
        age = LocalCryptoHelper.decrypt(age),
        birthOrder = birthOrder,
        birthOrderRank = birthOrderRank,
        living = living,
        photoUri = photoUri,
        country = country,
        state = state,
        district = district,
        city = city,
        place = LocalCryptoHelper.decrypt(place),
        occupation = occupation,
        languagesSpoken = languagesJoined.split("|").filter { it.isNotBlank() },
        notes = LocalCryptoHelper.decrypt(notes),
        hiddenFromGuests = hiddenFromGuests,
        version = version,
        updatedBy = updatedBy
    )

    companion object {
        fun fromDomain(p: Person) = CachedPersonEntity(
            id = p.id,
            spaceId = p.spaceId,
            ownerId = p.ownerId,
            memberUidsJoined = p.memberUids.joinToString("|"),
            fullName = p.fullName,
            nickname = p.nickname,
            gender = p.gender,
            birthDate = LocalCryptoHelper.encrypt(SecuritySanitizer.sanitizeText(p.birthDate, 32, allowNewlines = false)),
            deathDate = LocalCryptoHelper.encrypt(SecuritySanitizer.sanitizeText(p.deathDate, 32, allowNewlines = false)),
            age = LocalCryptoHelper.encrypt(SecuritySanitizer.sanitizeText(p.age, 32, allowNewlines = false)),
            birthOrder = p.birthOrder,
            birthOrderRank = p.birthOrderRank,
            living = p.living,
            photoUri = p.photoUri,
            country = p.country,
            state = p.state,
            district = p.district,
            city = p.city,
            place = LocalCryptoHelper.encrypt(SecuritySanitizer.sanitizeText(p.place, 120, allowNewlines = false)),
            occupation = p.occupation,
            languagesJoined = p.languagesSpoken.joinToString("|"),
            notes = LocalCryptoHelper.encrypt(SecuritySanitizer.sanitizeText(p.notes, 2000)),
            hiddenFromGuests = p.hiddenFromGuests,
            version = p.version,
            updatedBy = p.updatedBy
        )
    }
}

@Entity(tableName = "cached_private_contacts")
data class CachedPrivateContactEntity(
    @PrimaryKey val personId: String,
    val spaceId: String,
    val ownerId: String,
    val phone: String,
    val email: String,
    val privateNotes: String,
) {
    fun toDomain() = PersonPrivateContact(
        id = personId,
        spaceId = spaceId,
        ownerId = ownerId,
        personId = personId,
        phone = LocalCryptoHelper.decrypt(phone),
        email = LocalCryptoHelper.decrypt(email),
        privateNotes = LocalCryptoHelper.decrypt(privateNotes)
    )

    companion object {
        fun fromDomain(c: PersonPrivateContact) = CachedPrivateContactEntity(
            personId = c.personId,
            spaceId = c.spaceId,
            ownerId = c.ownerId,
            phone = LocalCryptoHelper.encrypt(SecuritySanitizer.sanitizeText(c.phone, 40, allowNewlines = false)),
            email = LocalCryptoHelper.encrypt(SecuritySanitizer.sanitizeText(c.email, 160, allowNewlines = false)),
            privateNotes = LocalCryptoHelper.encrypt(SecuritySanitizer.sanitizeText(c.privateNotes, 2000))
        )
    }
}

@Entity(tableName = "cached_relationships")
data class CachedRelationshipEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val ownerId: String,
    val memberUidsJoined: String,
    val personAId: String,
    val personBId: String,
    val relationshipType: String,
    val biologicalStatus: String,
    val partnershipStatus: String,
    val startDate: String,
    val endDate: String,
    val customForwardLabel: String,
    val customInverseLabel: String,
    val symmetric: Boolean,
    val customCategory: String,
    val customColorToken: String,
    val customLineStyle: String,
    val customTemplateId: String,
    val notes: String,
    val version: Long,
    val updatedBy: String,
) {
    fun toDomain() = Relationship(
        id = id,
        spaceId = spaceId,
        ownerId = ownerId,
        memberUids = memberUidsJoined.split("|").filter { it.isNotBlank() },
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

    companion object {
        fun fromDomain(r: Relationship) = CachedRelationshipEntity(
            id = r.id,
            spaceId = r.spaceId,
            ownerId = r.ownerId,
            memberUidsJoined = r.memberUids.joinToString("|"),
            personAId = r.personAId,
            personBId = r.personBId,
            relationshipType = r.relationshipType,
            biologicalStatus = r.biologicalStatus,
            partnershipStatus = r.partnershipStatus,
            startDate = r.startDate,
            endDate = r.endDate,
            customForwardLabel = r.customForwardLabel,
            customInverseLabel = r.customInverseLabel,
            symmetric = r.symmetric,
            customCategory = r.customCategory,
            customColorToken = r.customColorToken,
            customLineStyle = r.customLineStyle,
            customTemplateId = r.customTemplateId,
            notes = r.notes,
            version = r.version,
            updatedBy = r.updatedBy
        )
    }
}

@Entity(tableName = "cached_custom_templates")
data class CachedCustomTemplateEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val ownerId: String,
    val memberUidsJoined: String,
    val templateName: String,
    val forwardLabel: String,
    val inverseLabel: String,
    val symmetric: Boolean,
    val categoryTag: String,
    val colorToken: String,
    val lineStyle: String,
) {
    fun toDomain() = CustomRelationTemplate(
        id = id,
        spaceId = spaceId,
        ownerId = ownerId,
        memberUids = memberUidsJoined.split("|").filter { it.isNotBlank() },
        templateName = templateName,
        forwardLabel = forwardLabel,
        inverseLabel = inverseLabel,
        symmetric = symmetric,
        categoryTag = categoryTag,
        colorToken = colorToken,
        lineStyle = lineStyle
    )

    companion object {
        fun fromDomain(t: CustomRelationTemplate) = CachedCustomTemplateEntity(
            id = t.id,
            spaceId = t.spaceId,
            ownerId = t.ownerId,
            memberUidsJoined = t.memberUids.joinToString("|"),
            templateName = t.templateName,
            forwardLabel = t.forwardLabel,
            inverseLabel = t.inverseLabel,
            symmetric = t.symmetric,
            categoryTag = t.categoryTag,
            colorToken = t.colorToken,
            lineStyle = t.lineStyle
        )
    }
}

@Entity(tableName = "cached_calling_names")
data class CachedCallingNameEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val ownerId: String,
    val memberUidsJoined: String,
    val targetType: String,
    val targetId: String,
    val languageCode: String,
    val callingName: String,
    val transliteration: String,
    val pronunciation: String,
    val familyTradition: String,
    val preferred: Boolean,
) {
    fun toDomain() = CustomCallingName(
        id = id,
        spaceId = spaceId,
        ownerId = ownerId,
        memberUids = memberUidsJoined.split("|").filter { it.isNotBlank() },
        targetType = targetType,
        targetId = targetId,
        languageCode = languageCode,
        callingName = callingName,
        transliteration = transliteration,
        pronunciation = pronunciation,
        familyTradition = familyTradition,
        preferred = preferred
    )

    companion object {
        fun fromDomain(c: CustomCallingName) = CachedCallingNameEntity(
            id = c.id,
            spaceId = c.spaceId,
            ownerId = c.ownerId,
            memberUidsJoined = c.memberUids.joinToString("|"),
            targetType = c.targetType,
            targetId = c.targetId,
            languageCode = c.languageCode,
            callingName = c.callingName,
            transliteration = c.transliteration,
            pronunciation = c.pronunciation,
            familyTradition = c.familyTradition,
            preferred = c.preferred
        )
    }
}

@Entity(tableName = "cached_events")
data class CachedEventEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val ownerId: String,
    val memberUidsJoined: String,
    val personId: String,
    val title: String,
    val eventType: String,
    val eventDate: String,
    val timezoneId: String,
    val description: String,
    val reminderEnabled: Boolean,
) {
    fun toDomain() = FamilyEvent(
        id = id,
        spaceId = spaceId,
        ownerId = ownerId,
        memberUids = memberUidsJoined.split("|").filter { it.isNotBlank() },
        personId = personId,
        title = title,
        eventType = eventType,
        eventDate = eventDate,
        timezoneId = timezoneId,
        description = description,
        reminderEnabled = reminderEnabled
    )

    companion object {
        fun fromDomain(e: FamilyEvent) = CachedEventEntity(
            id = e.id,
            spaceId = e.spaceId,
            ownerId = e.ownerId,
            memberUidsJoined = e.memberUids.joinToString("|"),
            personId = e.personId,
            title = e.title,
            eventType = e.eventType,
            eventDate = e.eventDate,
            timezoneId = e.timezoneId,
            description = e.description,
            reminderEnabled = e.reminderEnabled
        )
    }
}

@Entity(tableName = "cached_memories")
data class CachedMemoryEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val ownerId: String,
    val memberUidsJoined: String,
    val title: String,
    val description: String,
    val memoryType: String,
    val eventDate: String,
    val mediaUri: String,
    val voiceNoteUri: String,
    val linkedPersonIdsJoined: String,
    val createdAtMillis: Long = 0L,
) {
    fun toDomain() = FamilyMemory(
        id = id,
        spaceId = spaceId,
        ownerId = ownerId,
        memberUids = memberUidsJoined.split("|").filter { it.isNotBlank() },
        title = title,
        description = LocalCryptoHelper.decrypt(description),
        memoryType = memoryType,
        eventDate = eventDate,
        mediaUri = LocalCryptoHelper.decrypt(mediaUri),
        voiceNoteUri = LocalCryptoHelper.decrypt(voiceNoteUri),
        linkedPersonIds = linkedPersonIdsJoined.split("|").filter { it.isNotBlank() },
        createdAtMillis = createdAtMillis
    )

    companion object {
        fun fromDomain(m: FamilyMemory) = CachedMemoryEntity(
            id = m.id,
            spaceId = m.spaceId,
            ownerId = m.ownerId,
            memberUidsJoined = m.memberUids.joinToString("|"),
            title = m.title,
            description = LocalCryptoHelper.encrypt(SecuritySanitizer.sanitizeText(m.description, 4000)),
            memoryType = m.memoryType,
            eventDate = m.eventDate,
            mediaUri = LocalCryptoHelper.encrypt(SecuritySanitizer.sanitizeMediaUri(m.mediaUri)),
            voiceNoteUri = LocalCryptoHelper.encrypt(SecuritySanitizer.sanitizeText(m.voiceNoteUri, 1000, allowNewlines = false)),
            linkedPersonIdsJoined = m.linkedPersonIds.joinToString("|"),
            createdAtMillis = m.effectiveSortMillis
        )
    }
}

@Entity(tableName = "cached_lending_records")
data class CachedLendingRecordEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val ownerId: String,
    val memberUidsJoined: String,
    val personId: String,
    val personNameSnapshot: String,
    val direction: String,
    val itemName: String,
    val notes: String,
    val givenOrTakenDate: String,
    val returnDate: String,
    val returned: Boolean,
    val version: Long,
    val updatedBy: String,
) {
    fun toDomain() = LendingRecord(
        id = id,
        spaceId = spaceId,
        ownerId = ownerId,
        memberUids = memberUidsJoined.split("|").filter { it.isNotBlank() },
        personId = personId,
        personNameSnapshot = personNameSnapshot,
        direction = direction,
        itemName = itemName,
        notes = LocalCryptoHelper.decrypt(notes),
        givenOrTakenDate = givenOrTakenDate,
        returnDate = returnDate,
        returned = returned,
        version = version,
        updatedBy = updatedBy
    )

    companion object {
        fun fromDomain(r: LendingRecord) = CachedLendingRecordEntity(
            id = r.id,
            spaceId = r.spaceId,
            ownerId = r.ownerId,
            memberUidsJoined = r.memberUids.joinToString("|"),
            personId = r.personId,
            personNameSnapshot = r.personNameSnapshot,
            direction = r.direction,
            itemName = r.itemName,
            notes = LocalCryptoHelper.encrypt(SecuritySanitizer.sanitizeText(r.notes, 1000)),
            givenOrTakenDate = r.givenOrTakenDate,
            returnDate = r.returnDate,
            returned = r.returned,
            version = r.version,
            updatedBy = r.updatedBy
        )
    }
}

@Entity(tableName = "pending_mutations")
data class PendingMutationEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val collectionName: String,
    val docId: String,
    val opType: String, // "UPSERT" or "DELETE"
    val summary: String,
    val baseVersion: Long,
    val createdAtMillis: Long,
)

@Entity(tableName = "sync_conflicts")
data class SyncConflictEntity(
    @PrimaryKey val id: String,
    val spaceId: String,
    val entityType: String,
    val entityId: String,
    val entityTitle: String,
    val localSummary: String,
    val remoteSummary: String,
    val baseVersion: Long,
    val remoteVersion: Long,
    val detectedAtMillis: Long,
)
