package com.example.domain.engine

import com.example.domain.model.FamilyTree
import com.example.domain.model.Gender
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType

/**
 * Resolves unique, human-readable display names when multiple people share the same name.
 *
 * Rules:
 * 1. If a person's name is unique across visible members -> plain `fullName` (no brackets).
 * 2. If repeated across different family trees -> `Full Name (Family Name)`.
 * 3. If repeated within the same family -> `Full Name (Wife: Spouse)` or `Full Name (Husband: Spouse)`
 *    (or `Full Name (Family Name • Wife/Husband: Spouse)` when multiple distinct families also appear).
 * 4. If unmarried duplicates share the same family -> falls back to parent/birth order/nickname/year in brackets.
 */
object PersonNameDisambiguator {

    fun buildDisplayNameMap(
        persons: List<Person>,
        trees: List<FamilyTree>,
        relationships: List<Relationship>,
    ): Map<String, String> {
        if (persons.isEmpty()) return emptyMap()

        val personById = persons.associateBy { it.id }
        val nonArchivedTrees = trees.filter { !it.archived }

        // Group people by normalized fullName
        val groupsByName = persons.groupBy { normalizeName(it.fullName) }

        val rawResult = mutableMapOf<String, String>()

        for ((normName, peers) in groupsByName) {
            if (normName.isBlank() || peers.size <= 1) {
                peers.forEach { p -> rawResult[p.id] = p.fullName.trim().ifBlank { p.fullName } }
                continue
            }

            val peerIds = peers.map { it.id }.toSet()

            // For each peer, determine the best family tree name representing them
            val treesByPeerId = peers.associate { peer ->
                val memberTrees = nonArchivedTrees.filter { t ->
                    peer.id in t.personIds || peer.id == t.referencePersonId
                }
                peer.id to memberTrees
            }

            // Prefer trees that do NOT contain every peer in the duplicate group (i.e. distinguishing branch trees),
            // and prioritize trees anchored directly on the person.
            val primaryFamilyByPeerId = peers.associate { peer ->
                val memberTrees = treesByPeerId[peer.id].orEmpty()
                val distinguishingTree = memberTrees.firstOrNull { it.referencePersonId == peer.id }
                    ?: memberTrees.firstOrNull { tree ->
                        !peerIds.all { pid -> pid in tree.personIds || pid == tree.referencePersonId }
                    }
                    ?: memberTrees.firstOrNull()
                peer.id to distinguishingTree?.treeName?.trim()?.takeIf { it.isNotBlank() }
            }

            val familyCounts = primaryFamilyByPeerId.values.filterNotNull().groupingBy { it.lowercase() }.eachCount()
            val distinctFamilyNames = primaryFamilyByPeerId.values.filterNotNull().map { it.lowercase() }.toSet()

            for (peer in peers) {
                val baseName = peer.fullName.trim()
                val famName = primaryFamilyByPeerId[peer.id]
                val famIsUniqueAmongPeers = famName != null && (familyCounts[famName.lowercase()] ?: 0) == 1

                if (famIsUniqueAmongPeers) {
                    rawResult[peer.id] = "$baseName ($famName)"
                    continue
                }

                // Same family (or no distinguishing tree) -> use Wife / Husband in brackets
                val spouseLabel = resolveSpouseBracketLabel(peer, personById, relationships)
                val includeFamPrefix = famName != null && distinctFamilyNames.size > 1
                val bracketDetail = when {
                    spouseLabel != null && includeFamPrefix -> "$famName, $spouseLabel"
                    spouseLabel != null -> spouseLabel
                    else -> resolveFallbackDisambiguator(
                        person = peer,
                        familyName = if (includeFamPrefix) famName else null,
                        personById = personById,
                        relationships = relationships
                    )
                }

                rawResult[peer.id] = if (!bracketDetail.isNullOrBlank()) {
                    "$baseName ($bracketDetail)"
                } else {
                    baseName
                }
            }
        }

        // Final collision guard: if any two people STILL got identical labels (e.g., two unmarried identically named peers),
        // refine with unique differentiator or index.
        val labelCounts = rawResult.values.groupingBy { it }.eachCount()
        if (labelCounts.values.any { it > 1 }) {
            val counters = mutableMapOf<String, Int>()
            persons.forEach { p ->
                val current = rawResult[p.id] ?: p.fullName
                if ((labelCounts[current] ?: 0) > 1) {
                    val idx = (counters[current] ?: 0) + 1
                    counters[current] = idx
                    val extra = p.city.trim().takeIf { it.isNotBlank() }
                        ?: DateFormatHelper.extractYear(p.birthDate)?.toString()
                        ?: "#$idx"
                    rawResult[p.id] = if (current.endsWith(")")) {
                        "${current.dropLast(1)}, $extra)"
                    } else {
                        "$current ($extra)"
                    }
                }
            }
        }

        return rawResult
    }

    fun displayName(person: Person?, displayNameByPersonId: Map<String, String>): String {
        if (person == null) return ""
        return displayNameByPersonId[person.id] ?: person.fullName
    }

    fun displayName(
        personId: String,
        personById: Map<String, Person>,
        displayNameByPersonId: Map<String, String>,
    ): String {
        val p = personById[personId] ?: return ""
        return displayNameByPersonId[personId] ?: p.fullName
    }

    /**
     * Formats `"PartnerA & PartnerB"` concisely without repeating PartnerB's name as `(Wife: PartnerB)`
     * inside a couple header that already lists both spouses together, while preserving family-tree brackets.
     */
    fun formatCoupleTitle(
        partnerA: Person,
        partnerB: Person,
        displayNameByPersonId: Map<String, String>,
    ): String {
        val nameA = stripRedundantSpouseTag(displayName(partnerA, displayNameByPersonId), partnerB.fullName)
        val nameB = stripRedundantSpouseTag(displayName(partnerB, displayNameByPersonId), partnerA.fullName)
        return "$nameA & $nameB"
    }

    private fun stripRedundantSpouseTag(label: String, spouseFullName: String): String {
        val spouseTrimmed = spouseFullName.trim()
        if (spouseTrimmed.isBlank()) return label
        val prefixes = listOf("Wife: $spouseTrimmed", "Husband: $spouseTrimmed", "Spouse: $spouseTrimmed")
        for (p in prefixes) {
            if (label.endsWith(" ($p)")) {
                return label.removeSuffix(" ($p)")
            }
            if (label.contains(", $p)")) {
                return label.replace(", $p)", ")")
            }
        }
        return label
    }

    private fun resolveSpouseBracketLabel(
        person: Person,
        personById: Map<String, Person>,
        relationships: List<Relationship>,
    ): String? {
        val partnerRels = relationships
            .filter { rel ->
                rel.typeEnum == RelationshipType.PARTNERSHIP &&
                    (rel.personAId == person.id || rel.personBId == person.id)
            }
            .sortedByDescending { CoupleGroupingHelper.isActiveMarriage(it) }

        for (rel in partnerRels) {
            val spouseId = if (rel.personAId == person.id) rel.personBId else rel.personAId
            val spouse = personById[spouseId] ?: continue
            val spouseName = spouse.fullName.trim().ifBlank { continue }
            val roleWord = when (spouse.genderEnum) {
                Gender.FEMALE -> "Wife"
                Gender.MALE -> "Husband"
                Gender.UNKNOWN, Gender.NON_BINARY, Gender.OTHER -> when (person.genderEnum) {
                    Gender.MALE -> "Wife"
                    Gender.FEMALE -> "Husband"
                    else -> "Spouse"
                }
            }
            val statusSuffix = when (rel.partnershipEnum) {
                PartnershipStatus.WIDOWED -> " (Late)"
                PartnershipStatus.DIVORCED, PartnershipStatus.SEPARATED -> " (${rel.partnershipEnum.displayLabel})"
                else -> ""
            }
            return "$roleWord: $spouseName$statusSuffix"
        }
        return null
    }

    private fun resolveFallbackDisambiguator(
        person: Person,
        familyName: String?,
        personById: Map<String, Person>,
        relationships: List<Relationship>,
    ): String? {
        val parent = relationships
            .filter { it.typeEnum == RelationshipType.PARENT_CHILD && it.personBId == person.id }
            .mapNotNull { personById[it.personAId] }
            .firstOrNull()

        val parentTag = parent?.let { p ->
            val parentWord = when (p.genderEnum) {
                Gender.MALE -> "Father"
                Gender.FEMALE -> "Mother"
                else -> "Parent"
            }
            "$parentWord: ${p.fullName.trim()}"
        }

        val secondaryTag = person.nickname.trim().takeIf { it.isNotBlank() }?.let { "\"$it\"" }
            ?: person.birthOrderRank.takeIf { it > 0L }?.let { "#$it" }
            ?: DateFormatHelper.extractYear(person.birthDate)?.let { "b. $it" }

        return listOfNotNull(familyName, parentTag ?: secondaryTag)
            .joinToString(", ")
            .takeIf { it.isNotBlank() }
    }

    private fun normalizeName(name: String): String =
        name.trim().replace(Regex("\\s+"), " ").lowercase()
}
