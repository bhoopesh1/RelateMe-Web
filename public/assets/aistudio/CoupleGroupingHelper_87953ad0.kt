package com.example.domain.engine

import com.example.domain.model.BiologicalStatus
import com.example.domain.model.BirthOrder
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType

enum class FamilyBlockKind {
    MARRIED_COUPLE,
    MARRIED_NUCLEAR_FAMILY,
    SINGLE_PARENT_FAMILY,
    SIBLING_HOUSEHOLD
}

sealed interface FamilyDisplayUnit {
    val unitId: String
    val members: List<Person>

    data class Single(val person: Person) : FamilyDisplayUnit {
        override val unitId: String = person.id
        override val members: List<Person> = listOf(person)
    }

    /**
     * A unified Family Block representing either:
     * - A married couple (+ only their direct unmarried children belonging to that marriage), OR
     * - An unmarried parent (+ only their direct unmarried children), OR
     * - Unmarried childless siblings when parents are not in view.
     *
     * Whenever any person marries, they separate into their own married FamilyBlock.
     * Parents (such as Father) only list the unmarried children of that specific family.
     */
    data class FamilyBlock(
        override val unitId: String,
        val marriageRelationship: Relationship? = null,
        val headPartnerA: Person,
        val headPartnerB: Person? = null,
        val unmarriedDependents: List<Person> = emptyList(),
        val blockKind: FamilyBlockKind = when {
            marriageRelationship != null && headPartnerB != null && unmarriedDependents.isEmpty() ->
                FamilyBlockKind.MARRIED_COUPLE
            marriageRelationship != null && headPartnerB != null ->
                FamilyBlockKind.MARRIED_NUCLEAR_FAMILY
            else -> FamilyBlockKind.SINGLE_PARENT_FAMILY
        },
    ) : FamilyDisplayUnit {
        override val members: List<Person> = buildList {
            add(headPartnerA)
            if (headPartnerB != null && headPartnerB.id != headPartnerA.id) {
                add(headPartnerB)
            }
            unmarriedDependents.forEach { dep ->
                if (none { it.id == dep.id }) add(dep)
            }
        }

        val isMarriedUnit: Boolean
            get() = marriageRelationship != null && headPartnerB != null

        fun contains(personId: String): Boolean = members.any { it.id == personId }
    }
}

object CoupleGroupingHelper {

    fun birthOrderRankPriority(order: BirthOrder): Int = when (order) {
        BirthOrder.ELDER -> 0
        BirthOrder.UNKNOWN -> 1
        BirthOrder.YOUNGER -> 2
    }

    fun birthOrderComparator(
        fallbackIndexByPersonId: Map<String, Int> = emptyMap(),
        prioritizeExplicitRank: Boolean = false,
    ): Comparator<Person> = if (prioritizeExplicitRank) {
        compareBy<Person>(
            { if (it.birthOrderRank > 0L) 0 else 1 },
            { if (it.birthOrderRank > 0L) it.birthOrderRank else Long.MAX_VALUE },
            { DateFormatHelper.chronologicalSortKey(it.birthDate) },
            { birthOrderRankPriority(it.birthOrderEnum) },
            { fallbackIndexByPersonId[it.id] ?: Int.MAX_VALUE },
            { it.fullName.lowercase() }
        )
    } else {
        compareBy<Person>(
            { DateFormatHelper.chronologicalSortKey(it.birthDate) },
            { if (it.birthOrderRank > 0L) 0 else 1 },
            { if (it.birthOrderRank > 0L) it.birthOrderRank else Long.MAX_VALUE },
            { birthOrderRankPriority(it.birthOrderEnum) },
            { fallbackIndexByPersonId[it.id] ?: Int.MAX_VALUE },
            { it.fullName.lowercase() }
        )
    }

    fun sortSiblingsByBirthOrder(
        siblings: List<Person>,
        fallbackIndexByPersonId: Map<String, Int> = emptyMap(),
    ): List<Person> {
        if (siblings.size <= 1) return siblings
        val useRankFirst = siblings.any { it.birthOrderRank > 0L } &&
            siblings.none {
                it.birthOrderRank <= 0L && DateFormatHelper.chronologicalSortKey(it.birthDate) != "9999-99-99"
            }
        return siblings.sortedWith(
            birthOrderComparator(
                fallbackIndexByPersonId = fallbackIndexByPersonId,
                prioritizeExplicitRank = useRankFirst
            )
        )
    }

    fun <T> sortByPersonBirthOrder(
        items: List<T>,
        personSelector: (T) -> Person?,
        fallbackIndexByItem: Map<T, Int> = emptyMap(),
    ): List<T> {
        if (items.size <= 1) return items
        val people = items.mapNotNull(personSelector)
        val useRankFirst = people.any { it.birthOrderRank > 0L } &&
            people.none {
                it.birthOrderRank <= 0L && DateFormatHelper.chronologicalSortKey(it.birthDate) != "9999-99-99"
            }
        return items.sortedWith(
            compareBy<T>(
                {
                    val p = personSelector(it)
                    if (useRankFirst) {
                        if ((p?.birthOrderRank ?: 0L) > 0L) 0 else 1
                    } else 0
                },
                {
                    val p = personSelector(it)
                    if (useRankFirst) {
                        if ((p?.birthOrderRank ?: 0L) > 0L) p!!.birthOrderRank else Long.MAX_VALUE
                    } else 0L
                },
                { personSelector(it)?.let { p -> DateFormatHelper.chronologicalSortKey(p.birthDate) } ?: "9999-99-99" },
                {
                    val p = personSelector(it)
                    if (!useRankFirst && (p?.birthOrderRank ?: 0L) > 0L) 0 else if (!useRankFirst) 1 else 0
                },
                {
                    val p = personSelector(it)
                    if (!useRankFirst) {
                        if ((p?.birthOrderRank ?: 0L) > 0L) p!!.birthOrderRank else Long.MAX_VALUE
                    } else 0L
                },
                { personSelector(it)?.let { p -> birthOrderRankPriority(p.birthOrderEnum) } ?: 1 },
                { fallbackIndexByItem[it] ?: Int.MAX_VALUE },
                { personSelector(it)?.fullName?.lowercase().orEmpty() }
            )
        )
    }

    fun isActiveMarriage(relationship: Relationship): Boolean {
        if (relationship.typeEnum != RelationshipType.PARTNERSHIP) return false
        return relationship.partnershipEnum == PartnershipStatus.MARRIED ||
            relationship.partnershipEnum == PartnershipStatus.NONE
    }

    private sealed interface FamilyOwner {
        data class Married(val unitId: String) : FamilyOwner
        data class SingleParent(val parentId: String) : FamilyOwner
        data class SiblingGroup(val rootPersonId: String) : FamilyOwner
    }

    private data class MarriagePair(
        val unitId: String,
        val relationship: Relationship,
        val partnerA: Person,
        val partnerB: Person,
    )

    fun buildDisplayUnits(
        persons: List<Person>,
        relationships: List<Relationship>,
        referencePersonId: String? = null,
    ): List<FamilyDisplayUnit> {
        if (persons.isEmpty()) return emptyList()

        val personById = persons.associateBy { it.id }
        val indexById = persons.mapIndexed { idx, p -> p.id to idx }.toMap()

        // 1. Identify all active married couples; each active marriage creates a separate married FamilyBlock.
        val candidateMarriages = relationships
            .filter { rel ->
                isActiveMarriage(rel) &&
                    rel.personAId != rel.personBId &&
                    rel.personAId in personById &&
                    rel.personBId in personById
            }
            .sortedWith(
                compareByDescending<Relationship> {
                    it.personAId == referencePersonId || it.personBId == referencePersonId
                }.thenBy {
                    minOf(indexById[it.personAId] ?: Int.MAX_VALUE, indexById[it.personBId] ?: Int.MAX_VALUE)
                }
            )

        val pairedPersonIds = mutableSetOf<String>()
        val pairByUnitId = linkedMapOf<String, MarriagePair>()
        val pairByPersonId = mutableMapOf<String, MarriagePair>()

        for (rel in candidateMarriages) {
            if (rel.personAId in pairedPersonIds || rel.personBId in pairedPersonIds) continue
            val rawA = personById[rel.personAId] ?: continue
            val rawB = personById[rel.personBId] ?: continue

            val (firstPartner, secondPartner) = when {
                rawB.id == referencePersonId -> rawB to rawA
                rawA.id == referencePersonId -> rawA to rawB
                (indexById[rawA.id] ?: 0) <= (indexById[rawB.id] ?: 0) -> rawA to rawB
                else -> rawB to rawA
            }

            val unitId = "couple_${rel.id}"
            val pair = MarriagePair(
                unitId = unitId,
                relationship = rel,
                partnerA = firstPartner,
                partnerB = secondPartner
            )
            pairedPersonIds.add(firstPartner.id)
            pairedPersonIds.add(secondPartner.id)
            pairByUnitId[unitId] = pair
            pairByPersonId[firstPartner.id] = pair
            pairByPersonId[secondPartner.id] = pair
        }

        // 2. Build direct parent <-> child links (visible people only).
        val allParentLinks = relationships.filter { rel ->
            rel.typeEnum == RelationshipType.PARENT_CHILD &&
                rel.personAId != rel.personBId &&
                rel.personAId in personById &&
                rel.personBId in personById
        }
        val visibleChildrenByParent = allParentLinks
            .groupBy { it.personAId }
            .mapValues { (_, rels) -> rels.map { it.personBId }.toSet() }

        val nonStepParentLinksByChild = allParentLinks
            .filter { it.bioEnum != BiologicalStatus.STEP }
            .groupBy { it.personBId }
        val allParentLinksByChild = allParentLinks.groupBy { it.personBId }

        val ownerByPersonId = mutableMapOf<String, FamilyOwner>()

        // Married partners always own their Married block.
        for (person in persons) {
            val pair = pairByPersonId[person.id]
            if (pair != null) {
                ownerByPersonId[person.id] = FamilyOwner.Married(pair.unitId)
            }
        }

        // 3. Assign unmarried individuals (one generation depth: direct parent -> direct unmarried child only).
        for (person in persons) {
            if (person.id in pairedPersonIds) continue

            val hasOwnVisibleChildren = visibleChildrenByParent[person.id]?.isNotEmpty() == true
            if (hasOwnVisibleChildren) {
                // Single/unmarried parent heads their OWN nuclear family with only their own children.
                ownerByPersonId[person.id] = FamilyOwner.SingleParent(person.id)
                continue
            }

            val childParentRels = nonStepParentLinksByChild[person.id]?.takeIf { it.isNotEmpty() }
                ?: allParentLinksByChild[person.id].orEmpty()

            if (childParentRels.isEmpty()) {
                ownerByPersonId[person.id] = FamilyOwner.SiblingGroup(person.id)
                continue
            }

            val parentIds = childParentRels.map { it.personAId }.distinct()

            // Rule: A child belongs to a MarriedCouple ONLY if every recorded non-STEP parent of this child
            // belongs to that couple (i.e., do NOT list children from a different known parent in this couple's family).
            val nonStepParentIds = nonStepParentLinksByChild[person.id]
                .orEmpty()
                .map { it.personAId }
                .distinct()

            val matchingCouple = parentIds
                .mapNotNull { pid -> pairByPersonId[pid] }
                .distinctBy { it.unitId }
                .firstOrNull { pair ->
                    val coupleIds = setOf(pair.partnerA.id, pair.partnerB.id)
                    if (nonStepParentIds.isEmpty()) {
                        parentIds.all { it in coupleIds }
                    } else {
                        nonStepParentIds.any { it in coupleIds } &&
                            nonStepParentIds.all { it in coupleIds }
                    }
                }

            if (matchingCouple != null) {
                ownerByPersonId[person.id] = FamilyOwner.Married(matchingCouple.unitId)
            } else {
                // Pick the single parent belonging to this child's specific family:
                // prefer an unmarried parent (the specific other biological parent when remarried),
                // else referencePerson, else earliest parent in persons.
                val candidates = parentIds.mapNotNull { personById[it] }
                val chosenParent = candidates.firstOrNull { it.id !in pairedPersonIds && it.id == referencePersonId }
                    ?: candidates.firstOrNull { it.id !in pairedPersonIds }
                    ?: candidates.firstOrNull { it.id == referencePersonId }
                    ?: candidates.minByOrNull { indexById[it.id] ?: Int.MAX_VALUE }

                if (chosenParent != null) {
                    val chosenPair = pairByPersonId[chosenParent.id]
                    ownerByPersonId[person.id] = if (chosenPair != null) {
                        FamilyOwner.Married(chosenPair.unitId)
                    } else {
                        FamilyOwner.SingleParent(chosenParent.id)
                    }
                } else {
                    ownerByPersonId[person.id] = FamilyOwner.SiblingGroup(person.id)
                }
            }
        }

        // 4. Unify childless unmarried siblings (SIBLING_FALLBACK, non-STEP) ONLY if neither heads their own parent family.
        val unmarriedSiblingEdges = relationships.filter { rel ->
            rel.typeEnum == RelationshipType.SIBLING_FALLBACK &&
                rel.bioEnum != BiologicalStatus.STEP &&
                rel.personAId != rel.personBId &&
                rel.personAId in personById &&
                rel.personBId in personById &&
                rel.personAId !in pairedPersonIds &&
                rel.personBId !in pairedPersonIds &&
                visibleChildrenByParent[rel.personAId].isNullOrEmpty() &&
                visibleChildrenByParent[rel.personBId].isNullOrEmpty()
        }

        for (rel in unmarriedSiblingEdges) {
            val ownerA = ownerByPersonId[rel.personAId] ?: continue
            val ownerB = ownerByPersonId[rel.personBId] ?: continue
            if (ownerA == ownerB) continue

            when {
                ownerA is FamilyOwner.SiblingGroup && ownerB is FamilyOwner.SiblingGroup -> {
                    val preferredRoot = when {
                        ownerA.rootPersonId == referencePersonId -> ownerA.rootPersonId
                        ownerB.rootPersonId == referencePersonId -> ownerB.rootPersonId
                        (indexById[ownerA.rootPersonId] ?: Int.MAX_VALUE) <=
                            (indexById[ownerB.rootPersonId] ?: Int.MAX_VALUE) -> ownerA.rootPersonId
                        else -> ownerB.rootPersonId
                    }
                    val absorbedRoot = if (preferredRoot == ownerA.rootPersonId) ownerB.rootPersonId else ownerA.rootPersonId
                    ownerByPersonId.entries.forEach { entry ->
                        if (entry.value == FamilyOwner.SiblingGroup(absorbedRoot)) {
                            entry.setValue(FamilyOwner.SiblingGroup(preferredRoot))
                        }
                    }
                }
                (ownerA is FamilyOwner.Married || ownerA is FamilyOwner.SingleParent) && ownerB is FamilyOwner.SiblingGroup -> {
                    ownerByPersonId.entries.forEach { entry ->
                        if (entry.value == ownerB) entry.setValue(ownerA)
                    }
                }
                (ownerB is FamilyOwner.Married || ownerB is FamilyOwner.SingleParent) && ownerA is FamilyOwner.SiblingGroup -> {
                    ownerByPersonId.entries.forEach { entry ->
                        if (entry.value == ownerA) entry.setValue(ownerB)
                    }
                }
            }
        }

        // 5. Assemble display units preserving first-born to last-born birth order.
        val dependentsByOwner = mutableMapOf<FamilyOwner, MutableList<Person>>()
        for (person in persons) {
            val owner = ownerByPersonId[person.id] ?: continue
            dependentsByOwner.getOrPut(owner) { mutableListOf() }.add(person)
        }

        val emittedOwners = mutableSetOf<FamilyOwner>()
        val units = mutableListOf<FamilyDisplayUnit>()

        for (person in persons) {
            val owner = ownerByPersonId[person.id] ?: continue
            if (!emittedOwners.add(owner)) continue

            when (owner) {
                is FamilyOwner.Married -> {
                    val pair = pairByUnitId[owner.unitId] ?: continue
                    val deps = sortSiblingsByBirthOrder(
                        siblings = dependentsByOwner[owner].orEmpty()
                            .filter { it.id != pair.partnerA.id && it.id != pair.partnerB.id },
                        fallbackIndexByPersonId = indexById
                    )
                    units.add(
                        FamilyDisplayUnit.FamilyBlock(
                            unitId = pair.unitId,
                            marriageRelationship = pair.relationship,
                            headPartnerA = pair.partnerA,
                            headPartnerB = pair.partnerB,
                            unmarriedDependents = deps,
                            blockKind = if (deps.isEmpty()) {
                                FamilyBlockKind.MARRIED_COUPLE
                            } else {
                                FamilyBlockKind.MARRIED_NUCLEAR_FAMILY
                            }
                        )
                    )
                }
                is FamilyOwner.SingleParent -> {
                    val parent = personById[owner.parentId] ?: person
                    val children = sortSiblingsByBirthOrder(
                        siblings = dependentsByOwner[owner].orEmpty().filter { it.id != parent.id },
                        fallbackIndexByPersonId = indexById
                    )
                    if (children.isEmpty()) {
                        units.add(FamilyDisplayUnit.Single(parent))
                    } else {
                        units.add(
                            FamilyDisplayUnit.FamilyBlock(
                                unitId = "family_${parent.id}",
                                marriageRelationship = null,
                                headPartnerA = parent,
                                headPartnerB = null,
                                unmarriedDependents = children,
                                blockKind = FamilyBlockKind.SINGLE_PARENT_FAMILY
                            )
                        )
                    }
                }
                is FamilyOwner.SiblingGroup -> {
                    val members = dependentsByOwner[owner].orEmpty()
                    if (members.size <= 1) {
                        units.add(FamilyDisplayUnit.Single(members.firstOrNull() ?: person))
                    } else {
                        val hasAnyBirthData = members.any {
                            it.birthOrderRank > 0L ||
                                DateFormatHelper.chronologicalSortKey(it.birthDate) != "9999-99-99" ||
                                it.birthOrderEnum != com.example.domain.model.BirthOrder.UNKNOWN
                        }
                        val orderedMembers = if (hasAnyBirthData) {
                            sortSiblingsByBirthOrder(members, indexById)
                        } else {
                            val rootHead = personById[owner.rootPersonId] ?: members.first()
                            listOf(rootHead) + members.filter { it.id != rootHead.id }
                        }
                        val head = orderedMembers.first()
                        val siblings = orderedMembers.drop(1)
                        units.add(
                            FamilyDisplayUnit.FamilyBlock(
                                unitId = "family_${head.id}",
                                marriageRelationship = null,
                                headPartnerA = head,
                                headPartnerB = null,
                                unmarriedDependents = siblings,
                                blockKind = FamilyBlockKind.SIBLING_HOUSEHOLD
                            )
                        )
                    }
                }
            }
        }

        return units
    }

    fun unitIdForPerson(
        personId: String,
        units: List<FamilyDisplayUnit>,
        splitUnitIds: Set<String> = emptySet(),
    ): String {
        val block = units.filterIsInstance<FamilyDisplayUnit.FamilyBlock>()
            .firstOrNull { it.contains(personId) }
        return if (block != null && block.unitId !in splitUnitIds && block.marriageRelationship?.id !in splitUnitIds) {
            block.unitId
        } else {
            personId
        }
    }

    fun formatOrdinalChildOrder(rank: Long): String {
        if (rank <= 0L) return ""
        val n = rank.toInt()
        val mod100 = n % 100
        val suffix = if (mod100 in 11..13) "th" else when (n % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
        return "$n$suffix Child"
    }

    fun nextSuggestedChildOrder(
        anchorPersonId: String,
        roleCode: String,
        persons: List<Person>,
        relationships: List<Relationship>,
    ): Long {
        if (anchorPersonId.isBlank()) return 0L
        val personById = persons.associateBy { it.id }
        val siblingOrChildIds: Set<String> = when (roleCode) {
            "CHILD_OF" -> {
                // Children of anchorPersonId (and their active married partner if shared)
                relationships
                    .filter { it.typeEnum == RelationshipType.PARENT_CHILD && it.personAId == anchorPersonId }
                    .map { it.personBId }
                    .toSet()
            }
            "SIBLING_OF" -> {
                val parentIds = relationships
                    .filter { it.typeEnum == RelationshipType.PARENT_CHILD && it.personBId == anchorPersonId }
                    .map { it.personAId }
                    .toSet()
                val viaParents = if (parentIds.isNotEmpty()) {
                    relationships
                        .filter { it.typeEnum == RelationshipType.PARENT_CHILD && it.personAId in parentIds }
                        .map { it.personBId }
                } else emptyList()
                val directSibs = relationships
                    .filter { it.typeEnum == RelationshipType.SIBLING_FALLBACK && (it.personAId == anchorPersonId || it.personBId == anchorPersonId) }
                    .flatMap { listOf(it.personAId, it.personBId) }
                (viaParents + directSibs + anchorPersonId).toSet()
            }
            else -> return 0L
        }
        val existingPeople = siblingOrChildIds.mapNotNull { personById[it] }
        val maxRank = existingPeople.maxOfOrNull { it.birthOrderRank } ?: 0L
        return (maxOf(maxRank, existingPeople.size.toLong()) + 1L).coerceIn(1L, 100L)
    }
}
