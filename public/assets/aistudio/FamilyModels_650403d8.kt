package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val primaryLanguage: String = "en",
    val secondaryLanguage: String = "ta",
    val comparisonLanguages: List<String> = listOf("hi", "te", "ml", "kn"),
    val countryCode: String = "IN",
    val regionCode: String = "IN-TN",
    val themeMode: String = ThemeMode.SYSTEM.name,
    val rtlPreviewEnabled: Boolean = false,
    val defaultSpaceId: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "displayName" to displayName.take(100),
        "primaryLanguage" to primaryLanguage,
        "secondaryLanguage" to secondaryLanguage,
        "comparisonLanguages" to comparisonLanguages.take(15),
        "countryCode" to countryCode,
        "regionCode" to regionCode,
        "themeMode" to themeMode,
        "rtlPreviewEnabled" to rtlPreviewEnabled,
        "defaultSpaceId" to defaultSpaceId,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FamilySpace(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val spaceName: String = "My Family Space",
    val selfPersonId: String = "",
    val memberUids: List<String> = emptyList(),
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "ownerId" to ownerId,
        "spaceName" to spaceName.take(120),
        "selfPersonId" to selfPersonId,
        "memberUids" to memberUids.distinct().take(25),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

object SpaceHelper {
    const val CLOUD_ALT_PREFIX = "space_alt_"
    const val GUEST_ALT_PREFIX = "space_guest_alt_"

    fun isAlternateSpaceId(spaceId: String): Boolean =
        spaceId.startsWith(CLOUD_ALT_PREFIX) || spaceId.startsWith(GUEST_ALT_PREFIX)

    fun isAlternateSpace(space: FamilySpace?): Boolean =
        space != null && isAlternateSpaceId(space.id)

    fun spaceKind(space: FamilySpace?): SpaceKind =
        if (isAlternateSpace(space)) SpaceKind.ALTERNATE else SpaceKind.FAMILY

    fun sortSpaces(spaces: List<FamilySpace>, defaultSpaceId: String = ""): List<FamilySpace> =
        spaces.sortedWith(
            compareBy<FamilySpace> { isAlternateSpace(it) }
                .thenByDescending { it.id == defaultSpaceId }
                .thenBy { it.spaceName.lowercase() }
        )
}

@Keep
@IgnoreExtraProperties
data class FamilyTree(
    @DocumentId val id: String = "",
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
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "spaceId" to spaceId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.distinct().take(25),
        "treeName" to treeName.take(120),
        "description" to description.take(500),
        "branchCategory" to branchCategory.take(64),
        "referencePersonId" to referencePersonId,
        "parentTreeId" to parentTreeId.take(128),
        "anchorPersonId" to anchorPersonId.take(128),
        "rootPersonIds" to rootPersonIds.distinct().take(50),
        "personIds" to personIds.distinct().take(500),
        "archived" to archived,
        "approvalRequired" to approvalRequired,
        "version" to version,
        "updatedBy" to updatedBy,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Person(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val fullName: String = "",
    val nickname: String = "",
    val gender: String = Gender.UNKNOWN.name,
    val birthDate: String = "",
    val deathDate: String = "",
    val age: String = "",
    val birthOrder: String = BirthOrder.UNKNOWN.name,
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
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val genderEnum: Gender get() = Gender.safeValueOf(gender)
    val birthOrderEnum: BirthOrder get() = BirthOrder.safeValueOf(birthOrder)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "spaceId" to spaceId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.distinct().take(25),
        "fullName" to fullName.take(140),
        "nickname" to nickname.take(100),
        "gender" to gender,
        "birthDate" to birthDate.take(32),
        "deathDate" to deathDate.take(32),
        "age" to age.take(32),
        "birthOrder" to birthOrder,
        "birthOrderRank" to birthOrderRank.coerceIn(0L, 100L),
        "living" to living,
        "photoUri" to photoUri.take(1000),
        "country" to country.take(100),
        "state" to state.take(100),
        "district" to district.take(100),
        "city" to city.take(100),
        "place" to place.take(120),
        "occupation" to occupation.take(120),
        "languagesSpoken" to languagesSpoken.take(25),
        "notes" to notes.take(2000),
        "hiddenFromGuests" to hiddenFromGuests,
        "version" to version,
        "updatedBy" to updatedBy,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class PersonPrivateContact(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val personId: String = "",
    val phone: String = "",
    val email: String = "",
    val privateNotes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "spaceId" to spaceId,
        "ownerId" to ownerId,
        "personId" to personId,
        "phone" to phone.take(40),
        "email" to email.take(160),
        "privateNotes" to privateNotes.take(2000),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Relationship(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val personAId: String = "",
    val personBId: String = "",
    val relationshipType: String = RelationshipType.PARENT_CHILD.name,
    val biologicalStatus: String = BiologicalStatus.BIOLOGICAL.name,
    val partnershipStatus: String = PartnershipStatus.NONE.name,
    val startDate: String = "",
    val endDate: String = "",
    val customForwardLabel: String = "",
    val customInverseLabel: String = "",
    val symmetric: Boolean = false,
    val customCategory: String = "",
    val customColorToken: String = EdgeColorToken.GOLD.name,
    val customLineStyle: String = EdgeLineStyle.DASHED.name,
    val customTemplateId: String = "",
    val notes: String = "",
    val version: Long = 1L,
    val updatedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val typeEnum: RelationshipType get() = RelationshipType.safeValueOf(relationshipType)
    val bioEnum: BiologicalStatus get() = BiologicalStatus.safeValueOf(biologicalStatus)
    val partnershipEnum: PartnershipStatus get() = PartnershipStatus.safeValueOf(partnershipStatus)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "spaceId" to spaceId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.distinct().take(25),
        "personAId" to personAId,
        "personBId" to personBId,
        "relationshipType" to relationshipType,
        "biologicalStatus" to biologicalStatus,
        "partnershipStatus" to partnershipStatus,
        "startDate" to startDate.take(32),
        "endDate" to endDate.take(32),
        "customForwardLabel" to customForwardLabel.take(100),
        "customInverseLabel" to customInverseLabel.take(100),
        "symmetric" to symmetric,
        "customCategory" to customCategory.take(64),
        "customColorToken" to customColorToken,
        "customLineStyle" to customLineStyle,
        "customTemplateId" to customTemplateId,
        "notes" to notes.take(1000),
        "version" to version,
        "updatedBy" to updatedBy,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CustomRelationTemplate(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val templateName: String = "",
    val forwardLabel: String = "",
    val inverseLabel: String = "",
    val symmetric: Boolean = false,
    val categoryTag: String = "Custom",
    val colorToken: String = EdgeColorToken.GOLD.name,
    val lineStyle: String = EdgeLineStyle.DASHED.name,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "spaceId" to spaceId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.distinct().take(25),
        "templateName" to templateName.take(100),
        "forwardLabel" to forwardLabel.take(100),
        "inverseLabel" to inverseLabel.take(100),
        "symmetric" to symmetric,
        "categoryTag" to categoryTag.take(64),
        "colorToken" to colorToken,
        "lineStyle" to lineStyle,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class CustomCallingName(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val targetType: String = CallingNameTargetType.PERSON.name,
    val targetId: String = "",
    val languageCode: String = "ta",
    val callingName: String = "",
    val transliteration: String = "",
    val pronunciation: String = "",
    val familyTradition: String = "",
    val preferred: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "spaceId" to spaceId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.distinct().take(25),
        "targetType" to targetType,
        "targetId" to targetId,
        "languageCode" to languageCode,
        "callingName" to callingName.take(120),
        "transliteration" to transliteration.take(120),
        "pronunciation" to pronunciation.take(120),
        "familyTradition" to familyTradition.take(120),
        "preferred" to preferred,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FamilyEvent(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val personId: String = "",
    val title: String = "",
    val eventType: String = EventType.BIRTHDAY.name,
    val eventDate: String = "",
    val timezoneId: String = "UTC",
    val description: String = "",
    val reminderEnabled: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "spaceId" to spaceId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.distinct().take(25),
        "personId" to personId,
        "title" to title.take(140),
        "eventType" to eventType,
        "eventDate" to eventDate.take(32),
        "timezoneId" to timezoneId.take(64),
        "description" to description.take(1000),
        "reminderEnabled" to reminderEnabled,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FamilyMemory(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val title: String = "",
    val description: String = "",
    val memoryType: String = MemoryType.STORY.name,
    val eventDate: String = "",
    val mediaUri: String = "",
    val voiceNoteUri: String = "",
    val linkedPersonIds: List<String> = emptyList(),
    @get:Exclude val createdAtMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    @get:Exclude
    val effectiveSortMillis: Long
        get() = createdAtMillis.takeIf { it > 0L } ?: createdAt?.toDate()?.time ?: 0L

    fun toCreateMap(): Map<String, Any> = mapOf(
        "spaceId" to spaceId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.distinct().take(25),
        "title" to title.take(160),
        "description" to description.take(4000),
        "memoryType" to memoryType,
        "eventDate" to eventDate.take(32),
        "mediaUri" to mediaUri.take(1000),
        "voiceNoteUri" to voiceNoteUri.take(1000),
        "linkedPersonIds" to linkedPersonIds.distinct().take(50),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class LendingRecord(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val personId: String = "",
    val personNameSnapshot: String = "",
    val direction: String = LendingDirection.LENT.name,
    val itemName: String = "",
    val notes: String = "",
    val givenOrTakenDate: String = "",
    val returnDate: String = "",
    val returned: Boolean = false,
    val version: Long = 1L,
    val updatedBy: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    val directionEnum: LendingDirection get() = LendingDirection.safeValueOf(direction)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "spaceId" to spaceId,
        "ownerId" to ownerId,
        "memberUids" to memberUids.distinct().take(25),
        "personId" to personId.take(128),
        "personNameSnapshot" to personNameSnapshot.take(140),
        "direction" to direction,
        "itemName" to itemName.take(160),
        "notes" to notes.take(1000),
        "givenOrTakenDate" to givenOrTakenDate.take(32),
        "returnDate" to returnDate.take(32),
        "returned" to returned,
        "version" to version,
        "updatedBy" to updatedBy,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class Invitation(
    @DocumentId val id: String = "",
    val spaceId: String = "",
    val treeId: String = "",
    val ownerId: String = "",
    val role: String = "VIEWER",
    val tokenHash: String = "",
    val targetEmail: String = "",
    val status: String = "PENDING",
    val expiresAtMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "spaceId" to spaceId,
        "treeId" to treeId,
        "ownerId" to ownerId,
        "role" to role,
        "tokenHash" to tokenHash,
        "targetEmail" to targetEmail.take(160),
        "status" to status,
        "expiresAtMillis" to expiresAtMillis,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
