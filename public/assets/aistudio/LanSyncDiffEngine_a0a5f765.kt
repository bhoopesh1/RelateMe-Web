package com.example.data.lansync

import com.example.core.LocalCryptoHelper

/**
 * Deterministic canonical SHA-256 diff engine across all 10 Relate-Me collections.
 * Every record that is ONLY_ON_PHONE, ONLY_ON_DESKTOP, or MODIFIED surfaces in Master Review.
 */
object LanSyncDiffEngine {

    fun computeDiff(
        phone: LanSyncSnapshot,
        desktop: LanSyncSnapshot,
    ): List<SyncDiffItem> {
        val items = mutableListOf<SyncDiffItem>()

        diffCollection(
            category = SyncEntityCategory.SPACES,
            phoneMap = phone.spaces.associateBy { it.id },
            desktopMap = desktop.spaces.associateBy { it.id },
            digestOf = ::digestSpace,
            titleOf = { it.spaceName.ifBlank { it.id } },
            summaryOf = { "Owner: ${it.ownerId.ifBlank { "local" }} · Members: ${it.memberUids.size}" },
            out = items
        )
        diffCollection(
            category = SyncEntityCategory.TREES,
            phoneMap = phone.trees.associateBy { it.id },
            desktopMap = desktop.trees.associateBy { it.id },
            digestOf = ::digestTree,
            titleOf = { it.treeName.ifBlank { it.id } },
            summaryOf = {
                val kind = if (it.parentTreeId.isNotBlank()) "Sub-tree" else "Main tree"
                "$kind · ${it.personIds.size} people · v${it.version}"
            },
            out = items
        )
        diffCollection(
            category = SyncEntityCategory.PEOPLE,
            phoneMap = phone.persons.associateBy { it.id },
            desktopMap = desktop.persons.associateBy { it.id },
            digestOf = ::digestPerson,
            titleOf = { it.fullName.ifBlank { it.id } },
            summaryOf = {
                val parts = buildList {
                    if (it.gender != "UNKNOWN") add(it.gender.lowercase().replaceFirstChar(Char::uppercase))
                    if (it.birthDate.isNotBlank()) add("Born ${it.birthDate}")
                    else if (it.age.isNotBlank()) add("Age ${it.age}")
                    if (it.place.isNotBlank()) add(it.place)
                    else if (it.city.isNotBlank()) add(it.city)
                    add(if (it.living) "Living" else "Deceased")
                }
                parts.joinToString(" · ") + " · v${it.version}"
            },
            out = items
        )
        diffCollection(
            category = SyncEntityCategory.RELATIONS,
            phoneMap = phone.relationships.associateBy { it.id },
            desktopMap = desktop.relationships.associateBy { it.id },
            digestOf = ::digestRelationship,
            titleOf = {
                val label = it.customForwardLabel.ifBlank { it.relationshipType.replace('_', ' ') }
                "$label (${it.personAId.takeLast(6)} ↔ ${it.personBId.takeLast(6)})"
            },
            summaryOf = {
                val label = it.customForwardLabel.ifBlank { it.relationshipType.replace('_', ' ') }
                "$label · ${it.partnershipStatus} · v${it.version}"
            },
            out = items
        )
        diffCollection(
            category = SyncEntityCategory.CONTACTS,
            phoneMap = phone.privateContacts.associateBy { "${it.spaceId}:${it.personId}" },
            desktopMap = desktop.privateContacts.associateBy { "${it.spaceId}:${it.personId}" },
            digestOf = ::digestPrivateContact,
            titleOf = { "Contact · ${it.personId.takeLast(8)}" },
            summaryOf = {
                val parts = buildList {
                    if (it.phone.isNotBlank()) add("Phone saved")
                    if (it.email.isNotBlank()) add("Email saved")
                    if (it.privateNotes.isNotBlank()) add("Notes (${it.privateNotes.length} chars)")
                }
                if (parts.isEmpty()) "Empty contact" else parts.joinToString(" · ")
            },
            out = items
        )
        diffCollection(
            category = SyncEntityCategory.LENDING,
            phoneMap = phone.lendingRecords.associateBy { it.id },
            desktopMap = desktop.lendingRecords.associateBy { it.id },
            digestOf = ::digestLending,
            titleOf = { it.itemName.ifBlank { it.id } },
            summaryOf = {
                val state = if (it.returned) "Returned" else "Open"
                "${it.direction} · ${it.personNameSnapshot.ifBlank { "Member" }} · $state · v${it.version}"
            },
            out = items
        )
        diffCollection(
            category = SyncEntityCategory.EVENTS,
            phoneMap = phone.events.associateBy { it.id },
            desktopMap = desktop.events.associateBy { it.id },
            digestOf = ::digestEvent,
            titleOf = { it.title.ifBlank { it.id } },
            summaryOf = { "${it.eventType} · ${it.eventDate}" },
            out = items
        )
        diffCollection(
            category = SyncEntityCategory.MEMORIES,
            phoneMap = phone.memories.associateBy { it.id },
            desktopMap = desktop.memories.associateBy { it.id },
            digestOf = ::digestMemory,
            titleOf = { it.title.ifBlank { it.id } },
            summaryOf = {
                "${it.memoryType} · ${it.eventDate.ifBlank { "Undated" }} · ${it.linkedPersonIds.size} linked"
            },
            out = items
        )
        diffCollection(
            category = SyncEntityCategory.TEMPLATES,
            phoneMap = phone.customTemplates.associateBy { it.id },
            desktopMap = desktop.customTemplates.associateBy { it.id },
            digestOf = ::digestTemplate,
            titleOf = { it.templateName.ifBlank { it.id } },
            summaryOf = { "${it.forwardLabel} / ${it.inverseLabel} · ${it.categoryTag}" },
            out = items
        )
        diffCollection(
            category = SyncEntityCategory.CALLING_NAMES,
            phoneMap = phone.callingNames.associateBy { it.id },
            desktopMap = desktop.callingNames.associateBy { it.id },
            digestOf = ::digestCallingName,
            titleOf = { it.callingName.ifBlank { it.id } },
            summaryOf = { "${it.languageCode.uppercase()} · ${it.targetType} · ${it.familyTradition.ifBlank { "Default" }}" },
            out = items
        )

        return items.sortedWith(
            compareBy<SyncDiffItem> { it.category.ordinal }
                .thenBy { it.kind.ordinal }
                .thenBy { it.title.lowercase() }
        )
    }

    fun defaultResolutionsFor(items: List<SyncDiffItem>): Map<String, SyncResolutionChoice> =
        items.associate { it.key to it.defaultChoice }

    fun buildMergedSnapshot(
        phone: LanSyncSnapshot,
        desktop: LanSyncSnapshot,
        diffItems: List<SyncDiffItem>,
        resolutions: Map<String, SyncResolutionChoice>,
        deviceId: String,
        deviceName: String,
    ): LanSyncSnapshot {
        return LanSyncSnapshot(
            schemaVersion = LanSyncJson.PROTOCOL_VERSION,
            app = LanSyncJson.APP_NAME,
            deviceId = deviceId,
            deviceName = deviceName,
            exportedAtMillis = System.currentTimeMillis(),
            spaces = mergeList(
                SyncEntityCategory.SPACES,
                phone.spaces.associateBy { it.id },
                desktop.spaces.associateBy { it.id },
                resolutions
            ),
            trees = mergeList(
                SyncEntityCategory.TREES,
                phone.trees.associateBy { it.id },
                desktop.trees.associateBy { it.id },
                resolutions
            ),
            persons = mergeList(
                SyncEntityCategory.PEOPLE,
                phone.persons.associateBy { it.id },
                desktop.persons.associateBy { it.id },
                resolutions
            ),
            privateContacts = mergeList(
                SyncEntityCategory.CONTACTS,
                phone.privateContacts.associateBy { "${it.spaceId}:${it.personId}" },
                desktop.privateContacts.associateBy { "${it.spaceId}:${it.personId}" },
                resolutions
            ),
            relationships = mergeList(
                SyncEntityCategory.RELATIONS,
                phone.relationships.associateBy { it.id },
                desktop.relationships.associateBy { it.id },
                resolutions
            ),
            customTemplates = mergeList(
                SyncEntityCategory.TEMPLATES,
                phone.customTemplates.associateBy { it.id },
                desktop.customTemplates.associateBy { it.id },
                resolutions
            ),
            callingNames = mergeList(
                SyncEntityCategory.CALLING_NAMES,
                phone.callingNames.associateBy { it.id },
                desktop.callingNames.associateBy { it.id },
                resolutions
            ),
            events = mergeList(
                SyncEntityCategory.EVENTS,
                phone.events.associateBy { it.id },
                desktop.events.associateBy { it.id },
                resolutions
            ),
            memories = mergeList(
                SyncEntityCategory.MEMORIES,
                phone.memories.associateBy { it.id },
                desktop.memories.associateBy { it.id },
                resolutions
            ),
            lendingRecords = mergeList(
                SyncEntityCategory.LENDING,
                phone.lendingRecords.associateBy { it.id },
                desktop.lendingRecords.associateBy { it.id },
                resolutions
            ),
        ).also {
            // Keep reference to diffItems used for explicit contract clarity
            diffItems.size
        }
    }

    /**
     * Computes non-blocking referential integrity warnings before Commit Sync.
     */
    fun computeIntegrityWarnings(merged: LanSyncSnapshot): List<String> {
        val warnings = mutableListOf<String>()
        val spaceIds = merged.spaces.map { it.id }.toSet()
        val treeIds = merged.trees.map { it.id }.toSet()
        val personIds = merged.persons.map { it.id }.toSet()

        val orphanTrees = merged.trees.count { it.spaceId.isNotBlank() && it.spaceId !in spaceIds }
        if (orphanTrees > 0) warnings.add("$orphanTrees tree(s) reference a space not kept in this merge.")

        val missingParentTrees = merged.trees.count { it.parentTreeId.isNotBlank() && it.parentTreeId !in treeIds }
        if (missingParentTrees > 0) warnings.add("$missingParentTrees sub-tree(s) reference a parent tree not kept in this merge.")

        val orphanPersons = merged.persons.count { it.spaceId.isNotBlank() && it.spaceId !in spaceIds }
        if (orphanPersons > 0) warnings.add("$orphanPersons person record(s) reference a space not kept in this merge.")

        val orphanRelations = merged.relationships.count { it.personAId !in personIds || it.personBId !in personIds }
        if (orphanRelations > 0) warnings.add("$orphanRelations relationship(s) link to a person not kept in this merge.")

        val orphanContacts = merged.privateContacts.count { it.personId !in personIds }
        if (orphanContacts > 0) warnings.add("$orphanContacts private contact(s) belong to a person not kept in this merge.")

        return warnings
    }

    private fun <T> diffCollection(
        category: SyncEntityCategory,
        phoneMap: Map<String, T>,
        desktopMap: Map<String, T>,
        digestOf: (T) -> String,
        titleOf: (T) -> String,
        summaryOf: (T) -> String,
        out: MutableList<SyncDiffItem>,
    ) {
        val allIds = (phoneMap.keys + desktopMap.keys).sorted()
        for (id in allIds) {
            val p = phoneMap[id]
            val d = desktopMap[id]
            when {
                p != null && d == null -> out.add(
                    SyncDiffItem(
                        key = "${category.name}:$id",
                        category = category,
                        recordId = id,
                        title = titleOf(p),
                        kind = SyncDiffKind.ONLY_ON_PHONE,
                        phoneSummary = summaryOf(p),
                        desktopSummary = "Not on desktop",
                        defaultChoice = SyncResolutionChoice.KEEP_PHONE
                    )
                )
                p == null && d != null -> out.add(
                    SyncDiffItem(
                        key = "${category.name}:$id",
                        category = category,
                        recordId = id,
                        title = titleOf(d),
                        kind = SyncDiffKind.ONLY_ON_DESKTOP,
                        phoneSummary = "Not on phone",
                        desktopSummary = summaryOf(d),
                        defaultChoice = SyncResolutionChoice.KEEP_DESKTOP
                    )
                )
                p != null && d != null && digestOf(p) != digestOf(d) -> out.add(
                    SyncDiffItem(
                        key = "${category.name}:$id",
                        category = category,
                        recordId = id,
                        title = titleOf(p).ifBlank { titleOf(d) },
                        kind = SyncDiffKind.MODIFIED,
                        phoneSummary = summaryOf(p),
                        desktopSummary = summaryOf(d),
                        defaultChoice = SyncResolutionChoice.KEEP_PHONE
                    )
                )
            }
        }
    }

    private fun <T> mergeList(
        category: SyncEntityCategory,
        phoneMap: Map<String, T>,
        desktopMap: Map<String, T>,
        resolutions: Map<String, SyncResolutionChoice>,
    ): List<T> {
        val allIds = (phoneMap.keys + desktopMap.keys).sorted()
        val result = mutableListOf<T>()
        for (id in allIds) {
            val key = "${category.name}:$id"
            val p = phoneMap[id]
            val d = desktopMap[id]
            val choice = resolutions[key]
            when {
                choice == SyncResolutionChoice.KEEP_PHONE -> if (p != null) result.add(p)
                choice == SyncResolutionChoice.KEEP_DESKTOP -> if (d != null) result.add(d)
                choice == SyncResolutionChoice.SKIP -> if (p != null) result.add(p) // Leave phone unchanged
                else -> {
                    // Identical record on both devices (or no conflict entry)
                    val kept = p ?: d
                    if (kept != null) result.add(kept)
                }
            }
        }
        return result
    }

    private fun sha(vararg parts: String): String =
        LocalCryptoHelper.sha256Hex(parts.joinToString("\u001F"))

    private fun digestSpace(s: LanSpaceDto) = sha(
        s.id, s.ownerId, s.spaceName, s.selfPersonId,
        s.memberUids.sorted().joinToString(",")
    )

    private fun digestTree(t: LanTreeDto) = sha(
        t.id, t.spaceId, t.ownerId, t.memberUids.sorted().joinToString(","),
        t.treeName, t.description, t.branchCategory, t.referencePersonId,
        t.parentTreeId, t.anchorPersonId,
        t.rootPersonIds.sorted().joinToString(","),
        t.personIds.sorted().joinToString(","),
        t.archived.toString(), t.approvalRequired.toString(),
        t.version.toString(), t.updatedBy
    )

    private fun digestPerson(p: LanPersonDto) = sha(
        p.id, p.spaceId, p.ownerId, p.memberUids.sorted().joinToString(","),
        p.fullName, p.nickname, p.gender, p.birthDate, p.deathDate, p.age,
        p.birthOrder, p.birthOrderRank.toString(), p.living.toString(), p.photoUri,
        p.country, p.state, p.district, p.city, p.place, p.occupation,
        p.languagesSpoken.sorted().joinToString(","),
        p.notes, p.hiddenFromGuests.toString(),
        p.version.toString(), p.updatedBy
    )

    private fun digestPrivateContact(c: LanPrivateContactDto) = sha(
        c.personId, c.spaceId, c.ownerId, c.phone, c.email, c.privateNotes
    )

    private fun digestRelationship(r: LanRelationshipDto) = sha(
        r.id, r.spaceId, r.ownerId, r.memberUids.sorted().joinToString(","),
        r.personAId, r.personBId, r.relationshipType, r.biologicalStatus,
        r.partnershipStatus, r.startDate, r.endDate,
        r.customForwardLabel, r.customInverseLabel, r.symmetric.toString(),
        r.customCategory, r.customColorToken, r.customLineStyle,
        r.customTemplateId, r.notes, r.version.toString(), r.updatedBy
    )

    private fun digestTemplate(t: LanCustomTemplateDto) = sha(
        t.id, t.spaceId, t.ownerId, t.memberUids.sorted().joinToString(","),
        t.templateName, t.forwardLabel, t.inverseLabel, t.symmetric.toString(),
        t.categoryTag, t.colorToken, t.lineStyle
    )

    private fun digestCallingName(c: LanCallingNameDto) = sha(
        c.id, c.spaceId, c.ownerId, c.memberUids.sorted().joinToString(","),
        c.targetType, c.targetId, c.languageCode, c.callingName,
        c.transliteration, c.pronunciation, c.familyTradition, c.preferred.toString()
    )

    private fun digestEvent(e: LanEventDto) = sha(
        e.id, e.spaceId, e.ownerId, e.memberUids.sorted().joinToString(","),
        e.personId, e.title, e.eventType, e.eventDate, e.timezoneId,
        e.description, e.reminderEnabled.toString()
    )

    private fun digestMemory(m: LanMemoryDto) = sha(
        m.id, m.spaceId, m.ownerId, m.memberUids.sorted().joinToString(","),
        m.title, m.description, m.memoryType, m.eventDate, m.mediaUri,
        m.voiceNoteUri, m.linkedPersonIds.sorted().joinToString(",")
    )

    private fun digestLending(l: LanLendingRecordDto) = sha(
        l.id, l.spaceId, l.ownerId, l.memberUids.sorted().joinToString(","),
        l.personId, l.personNameSnapshot, l.direction, l.itemName,
        l.notes, l.givenOrTakenDate, l.returnDate, l.returned.toString(),
        l.version.toString(), l.updatedBy
    )
}
