package com.example.domain.engine

import com.example.domain.model.BiologicalStatus
import com.example.domain.model.BirthOrder
import com.example.domain.model.DeletionImpactPreview
import com.example.domain.model.EdgeColorToken
import com.example.domain.model.EdgeLineStyle
import com.example.domain.model.FamilyTree
import com.example.domain.model.Gender
import com.example.domain.model.KinshipKey
import com.example.domain.model.KinshipStep
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import com.example.domain.model.ResolvedRelation

/**
 * Pure deterministic graph engine for kinship resolution, cycle detection,
 * privacy-respecting subgraph traversal, and multi-relation path discovery.
 */
object RelationshipGraphEngine {

    private data class TraversalEdge(
        val fromId: String,
        val toId: String,
        val rel: Relationship,
        val kind: EdgeKind,
        val stepLabel: String,
    )

    private enum class EdgeKind {
        UP_PARENT,       // child -> parent
        DOWN_CHILD,      // parent -> child
        SPOUSE,          // active or widowed partnership
        EX_SPOUSE,       // divorced / separated
        SIBLING_DIRECT,  // fallback sibling edge when parents unknown
        GUARDIAN_UP,     // ward -> guardian
        WARD_DOWN,       // guardian -> ward
        CUSTOM_FORWARD,  // personA -> personB
        CUSTOM_INVERSE   // personB -> personA
    }

    /**
     * Prevents circular parent-child loops (e.g. making a descendant an ancestor).
     */
    fun wouldCreateParentCycle(
        relationships: List<Relationship>,
        proposedParentId: String,
        proposedChildId: String,
    ): Boolean {
        if (proposedParentId == proposedChildId) return true
        // If proposedChildId is already an ancestor of proposedParentId, adding parent->child creates a cycle.
        val parentsByChild = mutableMapOf<String, MutableList<String>>()
        relationships.filter { it.typeEnum == RelationshipType.PARENT_CHILD }.forEach { rel ->
            parentsByChild.getOrPut(rel.personBId) { mutableListOf() }.add(rel.personAId)
        }
        val visited = mutableSetOf<String>()
        val queue = ArrayDeque<String>()
        queue.add(proposedParentId)
        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            if (current == proposedChildId) return true
            if (!visited.add(current)) continue
            parentsByChild[current]?.forEach { ancestor ->
                if (!visited.contains(ancestor)) queue.add(ancestor)
            }
        }
        return false
    }

    fun findPotentialDuplicates(
        persons: List<Person>,
        candidateName: String,
        candidateBirthDate: String = "",
    ): List<Person> {
        val normalized = candidateName.trim().lowercase()
        if (normalized.isEmpty()) return emptyList()
        return persons.filter { person ->
            val pName = person.fullName.trim().lowercase()
            val pNick = person.nickname.trim().lowercase()
            val nameSimilar = pName == normalized ||
                pNick == normalized ||
                (normalized.length >= 3 && (pName.contains(normalized) || normalized.contains(pName)))
            val yearCandidate = DateFormatHelper.extractYear(candidateBirthDate)
            val yearPerson = DateFormatHelper.extractYear(person.birthDate)
            val birthMatches = candidateBirthDate.isNotBlank() &&
                person.birthDate.isNotBlank() &&
                yearCandidate != null &&
                yearCandidate == yearPerson
            nameSimilar || birthMatches
        }
    }

    fun previewPersonDeletion(
        personId: String,
        persons: List<Person>,
        relationships: List<Relationship>,
        trees: List<FamilyTree>,
    ): DeletionImpactPreview? {
        val target = persons.firstOrNull { it.id == personId } ?: return null
        val affectedRels = relationships.filter { it.personAId == personId || it.personBId == personId }
        val affectedTrees = trees.filter { personId in it.personIds || personId in it.rootPersonIds || personId == it.referencePersonId }
        val hasParents = affectedRels.any { it.typeEnum == RelationshipType.PARENT_CHILD && it.personBId == personId }
        val hasChildren = affectedRels.any { it.typeEnum == RelationshipType.PARENT_CHILD && it.personAId == personId }
        val warning = when {
            hasParents && hasChildren ->
                "Removing ${target.fullName} will unlink ${affectedRels.size} connection(s) and disconnect ancestors from descendants unless parents/children are re-linked."
            affectedRels.isNotEmpty() ->
                "Removing ${target.fullName} will delete ${affectedRels.size} direct relationship record(s) across ${affectedTrees.size} tree(s)."
            else -> null
        }
        return DeletionImpactPreview(
            person = target,
            affectedRelationships = affectedRels,
            affectedTrees = affectedTrees,
            orphanedConnectionsWarning = warning
        )
    }

    /**
     * Fast single-source batch computation of ALL valid relationship names and paths
     * from [fromPersonId] to every target in [targetPersonIds]. Avoids rebuilding adjacency
     * and traversing the graph N separate times.
     */
    fun findAllRelationshipsBatch(
        fromPersonId: String,
        targetPersonIds: Collection<String>,
        allPersons: List<Person>,
        allRelationships: List<Relationship>,
        includeHidden: Boolean = true,
        maxDepth: Int = 6,
    ): Map<String, List<ResolvedRelation>> {
        val visiblePersons = if (includeHidden) allPersons else allPersons.filter { !it.hiddenFromGuests }
        val personMap = visiblePersons.associateBy { it.id }
        val fromPerson = personMap[fromPersonId]

        val distinctTargets = targetPersonIds.distinct()
        if (fromPerson == null) {
            return distinctTargets.associateWith {
                listOf(
                    ResolvedRelation(
                        kinshipKey = KinshipKey.NO_VISIBLE_CONNECTION,
                        displayTitle = KinshipKey.NO_VISIBLE_CONNECTION.defaultEnglishTitle,
                        chainDescription = "No visible connection",
                        explanation = "One or both profiles are hidden or missing from your visible trees.",
                        steps = emptyList(),
                        missingLinkHint = "Check tree visibility permissions or add the missing relative profile.",
                        priorityScore = 999
                    )
                )
            }
        }

        val visibleRels = allRelationships.filter {
            personMap.containsKey(it.personAId) && personMap.containsKey(it.personBId)
        }
        val adjacency = buildAdjacency(visibleRels, personMap)

        val recordedParentsByChild = mutableMapOf<String, MutableSet<String>>()
        val directSiblingsByPerson = mutableMapOf<String, MutableSet<String>>()
        visibleRels.forEach { rel ->
            when (rel.typeEnum) {
                RelationshipType.PARENT_CHILD ->
                    recordedParentsByChild.getOrPut(rel.personBId) { mutableSetOf() }.add(rel.personAId)
                RelationshipType.SIBLING_FALLBACK -> {
                    directSiblingsByPerson.getOrPut(rel.personAId) { mutableSetOf() }.add(rel.personBId)
                    directSiblingsByPerson.getOrPut(rel.personBId) { mutableSetOf() }.add(rel.personAId)
                }
                else -> {}
            }
        }

        val targetSet = distinctTargets.filter { it != fromPersonId && it in personMap }.toSet()
        val pathsByTarget = mutableMapOf<String, MutableList<List<TraversalEdge>>>()
        val maxPathsPerTarget = 20

        fun isRedundantDetour(prev: TraversalEdge?, next: TraversalEdge): Boolean {
            if (prev == null) return false
            if (prev.kind == EdgeKind.UP_PARENT && next.kind == EdgeKind.SPOUSE) {
                if (next.toId in recordedParentsByChild[prev.fromId].orEmpty()) return true
            }
            if (prev.kind == EdgeKind.SPOUSE && next.kind == EdgeKind.DOWN_CHILD) {
                if (prev.fromId in recordedParentsByChild[next.toId].orEmpty()) return true
            }
            if (prev.kind == EdgeKind.UP_PARENT && next.kind == EdgeKind.SIBLING_DIRECT) {
                if (next.toId in recordedParentsByChild[prev.fromId].orEmpty()) return true
            }
            if (prev.kind == EdgeKind.SIBLING_DIRECT && next.kind == EdgeKind.DOWN_CHILD) {
                if (prev.fromId in recordedParentsByChild[next.toId].orEmpty()) return true
            }
            if (prev.kind == EdgeKind.DOWN_CHILD && next.kind == EdgeKind.SIBLING_DIRECT) {
                if (prev.fromId in recordedParentsByChild[next.toId].orEmpty()) return true
            }
            if (prev.kind == EdgeKind.SIBLING_DIRECT && next.kind == EdgeKind.UP_PARENT) {
                val pA = recordedParentsByChild[prev.fromId].orEmpty()
                val pB = recordedParentsByChild[prev.toId].orEmpty()
                if (next.toId in pA || next.toId in pB) return true
            }
            if (prev.kind == EdgeKind.SIBLING_DIRECT && next.kind == EdgeKind.SIBLING_DIRECT) {
                if (next.toId in directSiblingsByPerson[prev.fromId].orEmpty()) return true
                val pA = recordedParentsByChild[prev.fromId].orEmpty()
                val pB = recordedParentsByChild[next.toId].orEmpty()
                if (pA.intersect(pB).isNotEmpty()) return true
            }
            return false
        }

        if (targetSet.isNotEmpty()) {
            val currentPath = mutableListOf<TraversalEdge>()
            val visited = mutableSetOf(fromPersonId)
            var expansions = 0
            val maxExpansions = 25_000

            fun dfsLimited(currentId: String, depth: Int, limit: Int) {
                if (expansions >= maxExpansions) return
                expansions++
                val prevEdge = currentPath.lastOrNull()
                val edges = adjacency[currentId].orEmpty()
                for (edge in edges) {
                    if (edge.toId in visited) continue
                    if (isRedundantDetour(prevEdge, edge)) continue
                    currentPath.add(edge)
                    if (depth == limit) {
                        if (edge.toId in targetSet) {
                            val list = pathsByTarget.getOrPut(edge.toId) { mutableListOf() }
                            if (list.size < maxPathsPerTarget) {
                                list.add(currentPath.toList())
                            }
                        }
                    } else {
                        visited.add(edge.toId)
                        dfsLimited(edge.toId, depth + 1, limit)
                        visited.remove(edge.toId)
                    }
                    currentPath.removeAt(currentPath.lastIndex)
                }
            }

            // Iterative deepening discovers shortest 1-hop, 2-hop, 3-hop paths before deeper paths
            for (limit in 1..maxDepth) {
                if (expansions >= maxExpansions) break
                dfsLimited(fromPersonId, 1, limit)
            }

            // Guarantee EVERY linked/reachable target gets a relation name even beyond maxDepth or DFS expansion cap
            val missingTargets = targetSet.filter { pathsByTarget[it].isNullOrEmpty() }.toMutableSet()
            if (missingTargets.isNotEmpty()) {
                val bfsVisited = hashSetOf(fromPersonId)
                val parentEdgeByNode = HashMap<String, TraversalEdge>()
                val bfsQueue = ArrayDeque<String>()
                bfsQueue.add(fromPersonId)
                while (bfsQueue.isNotEmpty() && missingTargets.isNotEmpty()) {
                    val cur = bfsQueue.removeFirst()
                    val edges = adjacency[cur].orEmpty()
                    for (edge in edges) {
                        if (bfsVisited.add(edge.toId)) {
                            parentEdgeByNode[edge.toId] = edge
                            if (missingTargets.remove(edge.toId)) {
                                val rev = ArrayList<TraversalEdge>()
                                var cursor = edge.toId
                                while (cursor != fromPersonId) {
                                    val pe = parentEdgeByNode[cursor] ?: break
                                    rev.add(pe)
                                    cursor = pe.fromId
                                }
                                rev.reverse()
                                if (rev.isNotEmpty()) {
                                    pathsByTarget.getOrPut(edge.toId) { mutableListOf() }.add(rev)
                                }
                            }
                            bfsQueue.add(edge.toId)
                        }
                    }
                }
            }
        }

        val hiddenSet = if (!includeHidden) {
            allPersons.filter { it.hiddenFromGuests }.map { it.id }.toSet()
        } else emptySet()

        return distinctTargets.associateWith { toPersonId ->
            if (toPersonId == fromPersonId) {
                return@associateWith listOf(
                    ResolvedRelation(
                        kinshipKey = KinshipKey.SELF,
                        displayTitle = KinshipKey.SELF.defaultEnglishTitle,
                        chainDescription = fromPerson.fullName,
                        explanation = "${fromPerson.fullName} is the current reference person.",
                        steps = emptyList(),
                        priorityScore = 0
                    )
                )
            }
            val toPerson = personMap[toPersonId] ?: return@associateWith listOf(
                ResolvedRelation(
                    kinshipKey = KinshipKey.NO_VISIBLE_CONNECTION,
                    displayTitle = KinshipKey.NO_VISIBLE_CONNECTION.defaultEnglishTitle,
                    chainDescription = "No visible connection",
                    explanation = "One or both profiles are hidden or missing from your visible trees.",
                    steps = emptyList(),
                    missingLinkHint = "Check tree visibility permissions or add the missing relative profile.",
                    priorityScore = 999
                )
            )

            val foundPaths = pathsByTarget[toPersonId].orEmpty()
            if (foundPaths.isEmpty()) {
                val missingHint = if (!includeHidden && toPersonId in hiddenSet) {
                    "No visible connection was found because a linking relative is hidden from guests."
                } else {
                    "No visible connection was found. Add a parent, spouse, or custom link to connect ${fromPerson.fullName} and ${toPerson.fullName}."
                }
                return@associateWith listOf(
                    ResolvedRelation(
                        kinshipKey = KinshipKey.NO_VISIBLE_CONNECTION,
                        displayTitle = KinshipKey.NO_VISIBLE_CONNECTION.defaultEnglishTitle,
                        chainDescription = "${fromPerson.fullName} ? ${toPerson.fullName}",
                        explanation = missingHint,
                        steps = emptyList(),
                        missingLinkHint = missingHint,
                        priorityScore = 999
                    )
                )
            }

            val rawResolved = foundPaths.mapNotNull { path ->
                classifyPath(fromPerson, toPerson, path, personMap, visibleRels)
            }
            val resolved = if (rawResolved.isNotEmpty()) {
                rawResolved
            } else {
                val fallbackPath = foundPaths.first()
                val fallbackSteps = fallbackPath.map { e ->
                    KinshipStep(
                        fromPersonId = e.fromId,
                        toPersonId = e.toId,
                        relationshipId = e.rel.id,
                        stepTitle = e.stepLabel,
                        relationshipType = e.rel.typeEnum,
                        biologicalStatus = e.rel.bioEnum,
                        partnershipStatus = e.rel.partnershipEnum,
                        customLabel = if (e.rel.typeEnum == RelationshipType.CUSTOM) e.stepLabel else ""
                    )
                }
                val fallbackChain = buildString {
                    append(fromPerson.fullName)
                    fallbackPath.forEach { e ->
                        val targetName = personMap[e.toId]?.fullName ?: "Relative"
                        append(" → (${e.stepLabel}) $targetName")
                    }
                }
                listOf(
                    classifyMultiHopPath(
                        from = fromPerson,
                        to = toPerson,
                        path = fallbackPath,
                        personMap = personMap,
                        allRels = visibleRels,
                        chainText = fallbackChain,
                        steps = fallbackSteps
                    )
                )
            }

            resolved
                .sortedWith(compareBy<ResolvedRelation> { it.priorityScore }.thenBy { it.steps.size })
                .distinctBy {
                    if (it.kinshipKey == KinshipKey.CUSTOM || it.kinshipKey == KinshipKey.EXTENDED_RELATIVE) {
                        "${it.kinshipKey.name}|${it.customRelationId ?: ""}|${it.displayTitle}"
                    } else {
                        it.kinshipKey.name
                    }
                }
        }
    }

    /**
     * Computes ALL valid relationship names and paths between two visible people.
     * Supports multiple relation names for one person (e.g. blood + marriage + custom).
     */
    fun findAllRelationships(
        fromPersonId: String,
        toPersonId: String,
        allPersons: List<Person>,
        allRelationships: List<Relationship>,
        includeHidden: Boolean = true,
        maxDepth: Int = 6,
    ): List<ResolvedRelation> {
        return findAllRelationshipsBatch(
            fromPersonId = fromPersonId,
            targetPersonIds = listOf(toPersonId),
            allPersons = allPersons,
            allRelationships = allRelationships,
            includeHidden = includeHidden,
            maxDepth = maxDepth
        )[toPersonId].orEmpty()
    }

    private fun buildAdjacency(
        rels: List<Relationship>,
        personMap: Map<String, Person>,
    ): Map<String, List<TraversalEdge>> {
        val adj = mutableMapOf<String, MutableList<TraversalEdge>>()
        for (rel in rels) {
            val a = personMap[rel.personAId] ?: continue
            val b = personMap[rel.personBId] ?: continue
            when (rel.typeEnum) {
                RelationshipType.PARENT_CHILD -> {
                    val parentRole = when (a.genderEnum) {
                        Gender.MALE -> "Father"
                        Gender.FEMALE -> "Mother"
                        else -> "Parent"
                    }
                    val childRole = when (b.genderEnum) {
                        Gender.MALE -> "Son"
                        Gender.FEMALE -> "Daughter"
                        else -> "Child"
                    }
                    val mod = bioPrefix(rel.bioEnum)
                    adj.getOrPut(a.id) { mutableListOf() }.add(
                        TraversalEdge(a.id, b.id, rel, EdgeKind.DOWN_CHILD, "$mod$childRole")
                    )
                    adj.getOrPut(b.id) { mutableListOf() }.add(
                        TraversalEdge(b.id, a.id, rel, EdgeKind.UP_PARENT, "$mod$parentRole")
                    )
                }

                RelationshipType.PARTNERSHIP -> {
                    val isEnded = rel.partnershipEnum == PartnershipStatus.DIVORCED ||
                        rel.partnershipEnum == PartnershipStatus.SEPARATED
                    val kind = if (isEnded) EdgeKind.EX_SPOUSE else EdgeKind.SPOUSE
                    val prefix = when (rel.partnershipEnum) {
                        PartnershipStatus.DIVORCED -> "Former "
                        PartnershipStatus.SEPARATED -> "Separated "
                        PartnershipStatus.WIDOWED -> "Late "
                        else -> ""
                    }
                    val labelAB = prefix + when (b.genderEnum) {
                        Gender.FEMALE -> "Wife"
                        Gender.MALE -> "Husband"
                        else -> "Spouse"
                    }
                    val labelBA = prefix + when (a.genderEnum) {
                        Gender.FEMALE -> "Wife"
                        Gender.MALE -> "Husband"
                        else -> "Spouse"
                    }
                    adj.getOrPut(a.id) { mutableListOf() }.add(
                        TraversalEdge(a.id, b.id, rel, kind, labelAB)
                    )
                    adj.getOrPut(b.id) { mutableListOf() }.add(
                        TraversalEdge(b.id, a.id, rel, kind, labelBA)
                    )
                }

                RelationshipType.SIBLING_FALLBACK -> {
                    val mod = if (rel.bioEnum == BiologicalStatus.STEP) "Step-"
                    else if (rel.bioEnum == BiologicalStatus.UNKNOWN) ""
                    else ""
                    val labelAB = mod + when (b.genderEnum) {
                        Gender.MALE -> "Brother"
                        Gender.FEMALE -> "Sister"
                        else -> "Sibling"
                    }
                    val labelBA = mod + when (a.genderEnum) {
                        Gender.MALE -> "Brother"
                        Gender.FEMALE -> "Sister"
                        else -> "Sibling"
                    }
                    adj.getOrPut(a.id) { mutableListOf() }.add(
                        TraversalEdge(a.id, b.id, rel, EdgeKind.SIBLING_DIRECT, labelAB)
                    )
                    adj.getOrPut(b.id) { mutableListOf() }.add(
                        TraversalEdge(b.id, a.id, rel, EdgeKind.SIBLING_DIRECT, labelBA)
                    )
                }

                RelationshipType.GUARDIANSHIP -> {
                    adj.getOrPut(a.id) { mutableListOf() }.add(
                        TraversalEdge(a.id, b.id, rel, EdgeKind.WARD_DOWN, "Ward")
                    )
                    adj.getOrPut(b.id) { mutableListOf() }.add(
                        TraversalEdge(b.id, a.id, rel, EdgeKind.GUARDIAN_UP, "Guardian")
                    )
                }

                RelationshipType.CUSTOM -> {
                    val forward = rel.customForwardLabel.ifBlank { "Custom Relation" }
                    val inverse = if (rel.symmetric) forward else rel.customInverseLabel.ifBlank { forward }
                    adj.getOrPut(a.id) { mutableListOf() }.add(
                        TraversalEdge(a.id, b.id, rel, EdgeKind.CUSTOM_FORWARD, forward)
                    )
                    adj.getOrPut(b.id) { mutableListOf() }.add(
                        TraversalEdge(b.id, a.id, rel, EdgeKind.CUSTOM_INVERSE, inverse)
                    )
                }
            }
        }
        return adj
    }

    private fun bioPrefix(status: BiologicalStatus): String = when (status) {
        BiologicalStatus.ADOPTIVE -> "Adoptive "
        BiologicalStatus.STEP -> "Step-"
        BiologicalStatus.FOSTER -> "Foster "
        else -> ""
    }

    private fun classifyPath(
        from: Person,
        to: Person,
        path: List<TraversalEdge>,
        personMap: Map<String, Person>,
        allRels: List<Relationship>,
    ): ResolvedRelation? {
        val steps = path.map { e ->
            KinshipStep(
                fromPersonId = e.fromId,
                toPersonId = e.toId,
                relationshipId = e.rel.id,
                stepTitle = e.stepLabel,
                relationshipType = e.rel.typeEnum,
                biologicalStatus = e.rel.bioEnum,
                partnershipStatus = e.rel.partnershipEnum,
                customLabel = if (e.rel.typeEnum == RelationshipType.CUSTOM) e.stepLabel else ""
            )
        }
        val chainText = buildString {
            append(from.fullName)
            path.forEach { e ->
                val targetName = personMap[e.toId]?.fullName ?: "Relative"
                append(" → (${e.stepLabel}) $targetName")
            }
        }

        // Handle direct 1-hop CUSTOM relationship first
        if (path.size == 1 && (path[0].kind == EdgeKind.CUSTOM_FORWARD || path[0].kind == EdgeKind.CUSTOM_INVERSE)) {
            val e = path[0]
            val label = e.stepLabel
            return ResolvedRelation(
                kinshipKey = KinshipKey.CUSTOM,
                displayTitle = label,
                chainDescription = chainText,
                explanation = "${to.fullName} has a custom relationship ($label) with ${from.fullName}.",
                steps = steps,
                biologicalModifier = e.rel.bioEnum.displayLabel,
                customColorToken = EdgeColorToken.safeValueOf(e.rel.customColorToken),
                customLineStyle = EdgeLineStyle.safeValueOf(e.rel.customLineStyle),
                priorityScore = 25,
                customRelationId = e.rel.id,
                customForwardOrInverseLabel = label
            )
        }

        val kinds = path.map { it.kind }

        // 1-hop direct
        if (path.size == 1) {
            val e = path[0]
            return when (e.kind) {
                EdgeKind.UP_PARENT -> classifyParent(from, to, e, chainText, steps)
                EdgeKind.DOWN_CHILD -> classifyChild(from, to, e, chainText, steps)
                EdgeKind.SPOUSE -> classifySpouse(from, to, e, ended = false, chainText, steps)
                EdgeKind.EX_SPOUSE -> classifySpouse(from, to, e, ended = true, chainText, steps)
                EdgeKind.GUARDIAN_UP -> {
                    val gKey = when (to.genderEnum) {
                        Gender.FEMALE -> KinshipKey.GUARDIAN_FEMALE
                        Gender.MALE -> KinshipKey.GUARDIAN_MALE
                        else -> KinshipKey.GUARDIAN
                    }
                    buildResolved(gKey, chainText, steps, "${to.fullName} is ${from.fullName}'s guardian.", 22)
                }
                EdgeKind.WARD_DOWN -> {
                    val wKey = when (to.genderEnum) {
                        Gender.FEMALE -> KinshipKey.WARD_FEMALE
                        Gender.MALE -> KinshipKey.WARD_MALE
                        else -> KinshipKey.WARD
                    }
                    buildResolved(wKey, chainText, steps, "${to.fullName} is under ${from.fullName}'s guardianship.", 22)
                }
                EdgeKind.SIBLING_DIRECT -> classifyDirectSiblingFallback(from, to, e, chainText, steps)
                else -> null
            }
        }

        // 2-hop patterns
        if (path.size == 2) {
            val k0 = kinds[0]
            val k1 = kinds[1]
            // Siblings via shared parent (UP_PARENT -> DOWN_CHILD)
            if (k0 == EdgeKind.UP_PARENT && k1 == EdgeKind.DOWN_CHILD) {
                return classifySiblingViaParent(from, to, path, chainText, steps, allRels)
            }
            // Grandparent (UP_PARENT -> UP_PARENT)
            if (k0 == EdgeKind.UP_PARENT && k1 == EdgeKind.UP_PARENT) {
                val p = personMap[path[0].toId]
                val isPaternal = p?.genderEnum == Gender.MALE
                val isMaternal = p?.genderEnum == Gender.FEMALE
                val key = when {
                    isPaternal && to.genderEnum == Gender.MALE -> KinshipKey.PATERNAL_GRANDFATHER
                    isPaternal && to.genderEnum == Gender.FEMALE -> KinshipKey.PATERNAL_GRANDMOTHER
                    isMaternal && to.genderEnum == Gender.MALE -> KinshipKey.MATERNAL_GRANDFATHER
                    isMaternal && to.genderEnum == Gender.FEMALE -> KinshipKey.MATERNAL_GRANDMOTHER
                    to.genderEnum == Gender.FEMALE -> KinshipKey.PATERNAL_GRANDMOTHER
                    else -> KinshipKey.PATERNAL_GRANDFATHER
                }
                return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s ${key.defaultEnglishTitle.lowercase()} via ${p?.fullName ?: "parent"}.", 12)
            }
            // Grandchild (DOWN_CHILD -> DOWN_CHILD)
            if (k0 == EdgeKind.DOWN_CHILD && k1 == EdgeKind.DOWN_CHILD) {
                val key = if (to.genderEnum == Gender.FEMALE) KinshipKey.GRANDDAUGHTER else KinshipKey.GRANDSON
                return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s ${key.defaultEnglishTitle.lowercase()}.", 12)
            }
            // Step-parent (UP_PARENT -> SPOUSE) when spouse is NOT already biological parent
            if (k0 == EdgeKind.UP_PARENT && k1 == EdgeKind.SPOUSE) {
                val parentId = path[0].toId
                val isAlreadyParent = allRels.any {
                    it.typeEnum == RelationshipType.PARENT_CHILD && it.personAId == to.id && it.personBId == from.id
                }
                if (isAlreadyParent) return null
                val key = if (to.genderEnum == Gender.FEMALE) KinshipKey.STEP_MOTHER else KinshipKey.STEP_FATHER
                return buildResolved(key, chainText, steps, "${to.fullName} is married to ${from.fullName}'s parent (${personMap[parentId]?.fullName ?: ""}).", 18, bioModifier = "Step")
            }
            // Step-child (SPOUSE -> DOWN_CHILD)
            if (k0 == EdgeKind.SPOUSE && k1 == EdgeKind.DOWN_CHILD) {
                val isAlreadyChild = allRels.any {
                    it.typeEnum == RelationshipType.PARENT_CHILD && it.personAId == from.id && it.personBId == to.id
                }
                if (isAlreadyChild) return null
                val key = if (to.genderEnum == Gender.FEMALE) KinshipKey.STEP_DAUGHTER else KinshipKey.STEP_SON
                return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s spouse's child from another union.", 18, bioModifier = "Step")
            }
            // Parents-in-law (SPOUSE -> UP_PARENT)
            if (k0 == EdgeKind.SPOUSE && k1 == EdgeKind.UP_PARENT) {
                val key = if (to.genderEnum == Gender.FEMALE) KinshipKey.MOTHER_IN_LAW else KinshipKey.FATHER_IN_LAW
                return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s spouse's parent.", 16)
            }
            // Child-in-law (DOWN_CHILD -> SPOUSE)
            if (k0 == EdgeKind.DOWN_CHILD && k1 == EdgeKind.SPOUSE) {
                val key = if (to.genderEnum == Gender.FEMALE) KinshipKey.DAUGHTER_IN_LAW else KinshipKey.SON_IN_LAW
                return buildResolved(key, chainText, steps, "${to.fullName} is married to ${from.fullName}'s child.", 16)
            }
            // Direct sibling fallback + child -> Nephew/Niece
            if (k0 == EdgeKind.SIBLING_DIRECT && k1 == EdgeKind.DOWN_CHILD) {
                val key = if (to.genderEnum == Gender.FEMALE) KinshipKey.NIECE else KinshipKey.NEPHEW
                return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s sibling's child.", 17)
            }
            // Parent + direct sibling fallback -> Uncle/Aunt
            if (k0 == EdgeKind.UP_PARENT && k1 == EdgeKind.SIBLING_DIRECT) {
                val parent = personMap[path[0].toId]
                return classifyUncleOrAunt(from, to, parent, path[1].rel, chainText, steps)
            }
            // Spouse + direct sibling fallback -> Brother/Sister-in-law
            if (k0 == EdgeKind.SPOUSE && k1 == EdgeKind.SIBLING_DIRECT) {
                val spouse = personMap[path[0].toId]
                return classifySpouseSibling(to, spouse, chainText, steps)
            }
            // Direct sibling fallback + Spouse -> Brother/Sister-in-law
            if (k0 == EdgeKind.SIBLING_DIRECT && k1 == EdgeKind.SPOUSE) {
                val key = if (to.genderEnum == Gender.FEMALE) KinshipKey.SISTER_IN_LAW else KinshipKey.BROTHER_IN_LAW
                return buildResolved(key, chainText, steps, "${to.fullName} is married to ${from.fullName}'s sibling.", 17)
            }
            // Direct sibling fallback -> Parent => Parent
            if (k0 == EdgeKind.SIBLING_DIRECT && k1 == EdgeKind.UP_PARENT) {
                return classifyParent(from, to, path[1], chainText, steps)
            }
            // Direct child -> sibling fallback => Child
            if (k0 == EdgeKind.DOWN_CHILD && k1 == EdgeKind.SIBLING_DIRECT) {
                return classifyChild(from, to, path[1], chainText, steps)
            }
            // Sibling -> sibling fallback => Sibling
            if (k0 == EdgeKind.SIBLING_DIRECT && k1 == EdgeKind.SIBLING_DIRECT) {
                return classifyDirectSiblingFallback(from, to, path[1], chainText, steps)
            }
        }

        // 3+ hop paths: normalize active nuclear co-parents & sibling segments, then classify cleanly
        return classifyMultiHopPath(from, to, path, personMap, allRels, chainText, steps)
    }

    private sealed interface KinAtom {
        val fromId: String
        val toId: String
        val tag: String

        data class Parent(override val fromId: String, override val toId: String, val rel: Relationship) : KinAtom {
            override val tag: String = "P"
        }
        data class Child(override val fromId: String, override val toId: String, val rel: Relationship) : KinAtom {
            override val tag: String = "C"
        }
        data class Spouse(override val fromId: String, override val toId: String, val ended: Boolean, val rel: Relationship) : KinAtom {
            override val tag: String = "S"
        }
        data class Sibling(override val fromId: String, override val toId: String, val rel: Relationship) : KinAtom {
            override val tag: String = "SIB"
        }
        data class Guardian(override val fromId: String, override val toId: String) : KinAtom {
            override val tag: String = "G"
        }
        data class Ward(override val fromId: String, override val toId: String) : KinAtom {
            override val tag: String = "W"
        }
        data class Custom(override val fromId: String, override val toId: String, val label: String, val rel: Relationship) : KinAtom {
            override val tag: String = "CUST"
        }
    }

    private fun canBridgeActiveCoParent(
        childId: String,
        recordedParentId: String,
        spouseId: String,
        parentChildRel: Relationship,
        spouseRel: Relationship,
        personMap: Map<String, Person>,
        allRels: List<Relationship>,
    ): Boolean {
        if (parentChildRel.bioEnum == BiologicalStatus.STEP) return false
        if (spouseRel.partnershipEnum == PartnershipStatus.DIVORCED || spouseRel.partnershipEnum == PartnershipStatus.SEPARATED) {
            return false
        }
        val recordedParents = allRels.filter {
            it.typeEnum == RelationshipType.PARENT_CHILD &&
                it.personBId == childId &&
                it.bioEnum != BiologicalStatus.STEP
        }.map { it.personAId }.toSet()
        // Only bridge when the child has at most 1 recorded parent (missing co-parent in nuclear block)
        if (recordedParents.size > 1 || spouseId in recordedParents) return false

        val activeSpousesOfParent = allRels.filter {
            it.typeEnum == RelationshipType.PARTNERSHIP &&
                it.partnershipEnum != PartnershipStatus.DIVORCED &&
                it.partnershipEnum != PartnershipStatus.SEPARATED &&
                (it.personAId == recordedParentId || it.personBId == recordedParentId)
        }
        if (activeSpousesOfParent.size > 1) return false

        val parentGender = personMap[recordedParentId]?.genderEnum ?: Gender.UNKNOWN
        val spouseGender = personMap[spouseId]?.genderEnum ?: Gender.UNKNOWN
        if (parentGender != Gender.UNKNOWN && spouseGender != Gender.UNKNOWN && parentGender == spouseGender) {
            return false
        }
        return true
    }

    private fun reducePathToAtoms(
        path: List<TraversalEdge>,
        personMap: Map<String, Person>,
        allRels: List<Relationship>,
    ): List<KinAtom> {
        val raw = path.map { e ->
            when (e.kind) {
                EdgeKind.UP_PARENT -> KinAtom.Parent(e.fromId, e.toId, e.rel)
                EdgeKind.DOWN_CHILD -> KinAtom.Child(e.fromId, e.toId, e.rel)
                EdgeKind.SPOUSE -> KinAtom.Spouse(e.fromId, e.toId, ended = false, rel = e.rel)
                EdgeKind.EX_SPOUSE -> KinAtom.Spouse(e.fromId, e.toId, ended = true, rel = e.rel)
                EdgeKind.SIBLING_DIRECT -> KinAtom.Sibling(e.fromId, e.toId, e.rel)
                EdgeKind.GUARDIAN_UP -> KinAtom.Guardian(e.fromId, e.toId)
                EdgeKind.WARD_DOWN -> KinAtom.Ward(e.fromId, e.toId)
                EdgeKind.CUSTOM_FORWARD, EdgeKind.CUSTOM_INVERSE -> KinAtom.Custom(e.fromId, e.toId, e.stepLabel, e.rel)
            }
        }.toMutableList()

        // Pass 1: Active-marriage co-parent bridge for 3+ hop chains
        var changed = true
        while (changed) {
            changed = false
            var i = 0
            while (i < raw.size - 1) {
                val cur = raw[i]
                val nxt = raw[i + 1]
                if (cur is KinAtom.Parent && nxt is KinAtom.Spouse && !nxt.ended &&
                    canBridgeActiveCoParent(cur.fromId, cur.toId, nxt.toId, cur.rel, nxt.rel, personMap, allRels)
                ) {
                    raw[i] = KinAtom.Parent(cur.fromId, nxt.toId, cur.rel)
                    raw.removeAt(i + 1)
                    changed = true
                    continue
                }
                if (cur is KinAtom.Spouse && nxt is KinAtom.Child && !cur.ended &&
                    canBridgeActiveCoParent(nxt.toId, nxt.fromId, cur.fromId, nxt.rel, cur.rel, personMap, allRels)
                ) {
                    raw[i] = KinAtom.Child(cur.fromId, nxt.toId, nxt.rel)
                    raw.removeAt(i + 1)
                    changed = true
                    continue
                }
                i++
            }
        }

        // Pass 2: Collapse Parent + Child into Sibling inside multi-hop paths (keeps >2 atom structures crisp)
        if (raw.size >= 3) {
            changed = true
            while (changed && raw.size >= 3) {
                changed = false
                var i = 0
                while (i < raw.size - 1) {
                    val cur = raw[i]
                    val nxt = raw[i + 1]
                    if (cur is KinAtom.Parent && nxt is KinAtom.Child && cur.fromId != nxt.toId) {
                        raw[i] = KinAtom.Sibling(cur.fromId, nxt.toId, nxt.rel)
                        raw.removeAt(i + 1)
                        changed = true
                        break
                    }
                    i++
                }
            }
        }
        return raw
    }

    private fun classifyMultiHopPath(
        from: Person,
        to: Person,
        path: List<TraversalEdge>,
        personMap: Map<String, Person>,
        allRels: List<Relationship>,
        chainText: String,
        steps: List<KinshipStep>,
    ): ResolvedRelation {
        val atoms = reducePathToAtoms(path, personMap, allRels)
        val sig = atoms.map { it.tag }

        fun maleOrFemale(maleKey: KinshipKey, femaleKey: KinshipKey): KinshipKey =
            if (to.genderEnum == Gender.FEMALE) femaleKey else maleKey

        // 1. Direct collapsed 1 or 2-atom patterns (when co-parent bridging reduced raw edges)
        if (sig == listOf("C", "C")) {
            val key = maleOrFemale(KinshipKey.GRANDSON, KinshipKey.GRANDDAUGHTER)
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s ${key.defaultEnglishTitle.lowercase()}.", 12)
        }
        if (sig == listOf("P", "P")) {
            val p = personMap[atoms[0].toId]
            val key = when {
                p?.genderEnum == Gender.FEMALE && to.genderEnum == Gender.FEMALE -> KinshipKey.MATERNAL_GRANDMOTHER
                p?.genderEnum == Gender.FEMALE -> KinshipKey.MATERNAL_GRANDFATHER
                to.genderEnum == Gender.FEMALE -> KinshipKey.PATERNAL_GRANDMOTHER
                else -> KinshipKey.PATERNAL_GRANDFATHER
            }
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s ${key.defaultEnglishTitle.lowercase()}.", 12)
        }
        if (sig == listOf("S", "P")) {
            val key = maleOrFemale(KinshipKey.FATHER_IN_LAW, KinshipKey.MOTHER_IN_LAW)
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s spouse's parent.", 16)
        }
        if (sig == listOf("C", "S")) {
            val key = maleOrFemale(KinshipKey.SON_IN_LAW, KinshipKey.DAUGHTER_IN_LAW)
            return buildResolved(key, chainText, steps, "${to.fullName} is married to ${from.fullName}'s child.", 16)
        }

        // 2. Uncle / Aunt & Great-Uncle / Great-Aunt
        if (sig == listOf("P", "SIB")) {
            val parent = personMap[atoms[0].toId]
            val sibRel = (atoms[1] as KinAtom.Sibling).rel
            return classifyUncleOrAunt(from, to, parent, sibRel, chainText, steps)
        }
        if (sig == listOf("P", "SIB", "S")) {
            val parent = personMap[atoms[0].toId]
            val uncleAunt = personMap[atoms[1].toId]
            val key = classifyUncleAuntSpouse(parent, uncleAunt, to)
            return buildResolved(key, chainText, steps, "${to.fullName} is married to ${from.fullName}'s parent's sibling.", 20)
        }
        if (sig == listOf("P", "P", "SIB")) {
            val key = maleOrFemale(KinshipKey.GREAT_UNCLE, KinshipKey.GREAT_AUNT)
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s grandparent's sibling.", 21)
        }
        if (sig == listOf("P", "P", "SIB", "S")) {
            val uncleAunt = personMap[atoms[2].toId]
            val key = when {
                uncleAunt?.genderEnum == Gender.MALE || to.genderEnum == Gender.FEMALE -> KinshipKey.GREAT_UNCLE_WIFE
                else -> KinshipKey.GREAT_AUNT_HUSBAND
            }
            return buildResolved(key, chainText, steps, "${to.fullName} is married to ${from.fullName}'s grandparent's sibling.", 22)
        }

        // 3. Great-Grandparents & Great-Grandchildren
        if (sig == listOf("P", "P", "P")) {
            val key = maleOrFemale(KinshipKey.GREAT_GRANDFATHER, KinshipKey.GREAT_GRANDMOTHER)
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s ${key.defaultEnglishTitle.lowercase()}.", 19)
        }
        if (sig == listOf("P", "P", "P", "P")) {
            val key = maleOrFemale(KinshipKey.GREAT_GREAT_GRANDFATHER, KinshipKey.GREAT_GREAT_GRANDMOTHER)
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s ${key.defaultEnglishTitle.lowercase()}.", 23)
        }
        if (sig == listOf("C", "C", "C")) {
            val key = maleOrFemale(KinshipKey.GREAT_GRANDSON, KinshipKey.GREAT_GRANDDAUGHTER)
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s ${key.defaultEnglishTitle.lowercase()}.", 19)
        }
        if (sig == listOf("C", "C", "S")) {
            val key = maleOrFemale(KinshipKey.GRANDSON_IN_LAW, KinshipKey.GRANDDAUGHTER_IN_LAW)
            return buildResolved(key, chainText, steps, "${to.fullName} is married to ${from.fullName}'s grandchild.", 20)
        }

        // 4. Cousins & Removed Cousins & Second Cousins
        if (sig == listOf("P", "SIB", "C")) {
            val parent = personMap[atoms[0].toId]
            val uncleAunt = personMap[atoms[1].toId]
            return classifyCousin(from, to, parent, uncleAunt, chainText, steps)
        }
        if (sig == listOf("P", "SIB", "C", "S")) {
            val key = maleOrFemale(KinshipKey.COUSIN_IN_LAW_MALE, KinshipKey.COUSIN_IN_LAW_FEMALE)
            return buildResolved(key, chainText, steps, "${to.fullName} is married to ${from.fullName}'s cousin.", 22)
        }
        if (sig == listOf("P", "SIB", "C", "C")) {
            val key = when (to.genderEnum) {
                Gender.FEMALE -> KinshipKey.FIRST_COUSIN_ONCE_REMOVED_DOWN_FEMALE
                Gender.MALE -> KinshipKey.FIRST_COUSIN_ONCE_REMOVED_DOWN_MALE
                else -> KinshipKey.FIRST_COUSIN_ONCE_REMOVED_DOWN
            }
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s cousin's child.", 22)
        }
        if (sig == listOf("P", "P", "SIB", "C")) {
            val key = when (to.genderEnum) {
                Gender.FEMALE -> KinshipKey.FIRST_COUSIN_ONCE_REMOVED_UP_FEMALE
                Gender.MALE -> KinshipKey.FIRST_COUSIN_ONCE_REMOVED_UP_MALE
                else -> KinshipKey.FIRST_COUSIN_ONCE_REMOVED_UP
            }
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s parent's cousin.", 22)
        }
        if (sig == listOf("P", "P", "SIB", "C", "C")) {
            val key = when (to.genderEnum) {
                Gender.FEMALE -> KinshipKey.SECOND_COUSIN_FEMALE
                Gender.MALE -> KinshipKey.SECOND_COUSIN_MALE
                else -> KinshipKey.SECOND_COUSIN
            }
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s second cousin.", 24)
        }

        // 5. Nephews, Nieces & Descendants
        if (sig == listOf("SIB", "C")) {
            val key = maleOrFemale(KinshipKey.NEPHEW, KinshipKey.NIECE)
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s sibling's child.", 16)
        }
        if (sig == listOf("SIB", "C", "S")) {
            val key = maleOrFemale(KinshipKey.NIECE_HUSBAND, KinshipKey.NEPHEW_WIFE)
            return buildResolved(key, chainText, steps, "${to.fullName} is married to ${from.fullName}'s nephew or niece.", 21)
        }
        if (sig == listOf("SIB", "C", "C")) {
            val key = maleOrFemale(KinshipKey.GRAND_NEPHEW, KinshipKey.GRAND_NIECE)
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s sibling's grandchild.", 22)
        }

        // 6. Sibling & Spouse In-Laws
        if (sig == listOf("S", "SIB")) {
            val spouse = personMap[atoms[0].toId]
            return classifySpouseSibling(to, spouse, chainText, steps)
        }
        if (sig == listOf("SIB", "S")) {
            val key = maleOrFemale(KinshipKey.BROTHER_IN_LAW, KinshipKey.SISTER_IN_LAW)
            return buildResolved(key, chainText, steps, "${to.fullName} is married to ${from.fullName}'s sibling.", 17)
        }
        if (sig == listOf("S", "SIB", "S")) {
            val key = maleOrFemale(KinshipKey.CO_BROTHER, KinshipKey.CO_SISTER)
            return buildResolved(key, chainText, steps, "${to.fullName} is married to ${from.fullName}'s spouse's sibling.", 20)
        }
        if (sig == listOf("S", "SIB", "C")) {
            val key = maleOrFemale(KinshipKey.SPOUSE_NEPHEW, KinshipKey.SPOUSE_NIECE)
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s spouse's sibling's child.", 21)
        }
        if (sig == listOf("S", "P", "P")) {
            val key = maleOrFemale(KinshipKey.SPOUSE_GRANDFATHER, KinshipKey.SPOUSE_GRANDMOTHER)
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s spouse's grandparent.", 21)
        }
        if (sig == listOf("S", "P", "SIB")) {
            val key = maleOrFemale(KinshipKey.SPOUSE_UNCLE, KinshipKey.SPOUSE_AUNT)
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s spouse's parent's sibling.", 22)
        }
        if (sig == listOf("S", "P", "SIB", "C")) {
            val key = when (to.genderEnum) {
                Gender.FEMALE -> KinshipKey.SPOUSE_COUSIN_FEMALE
                Gender.MALE -> KinshipKey.SPOUSE_COUSIN_MALE
                else -> KinshipKey.SPOUSE_COUSIN
            }
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s spouse's cousin.", 23)
        }
        if (sig == listOf("C", "S", "P")) {
            val key = when (to.genderEnum) {
                Gender.FEMALE -> KinshipKey.CO_MOTHER_IN_LAW
                Gender.MALE -> KinshipKey.CO_FATHER_IN_LAW
                else -> KinshipKey.CO_PARENT_IN_LAW
            }
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s child's parent-in-law.", 20)
        }
        if (sig == listOf("C", "S", "SIB")) {
            val key = when (to.genderEnum) {
                Gender.FEMALE -> KinshipKey.CHILD_SPOUSE_SISTER
                Gender.MALE -> KinshipKey.CHILD_SPOUSE_BROTHER
                else -> KinshipKey.CHILD_SPOUSE_SIBLING
            }
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s child's spouse's sibling.", 22)
        }
        if (sig == listOf("SIB", "S", "P")) {
            val key = when (to.genderEnum) {
                Gender.FEMALE -> KinshipKey.SIBLING_MOTHER_IN_LAW
                Gender.MALE -> KinshipKey.SIBLING_FATHER_IN_LAW
                else -> KinshipKey.SIBLING_PARENT_IN_LAW
            }
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s sibling's parent-in-law.", 22)
        }
        if (sig == listOf("SIB", "S", "SIB")) {
            val key = when (to.genderEnum) {
                Gender.FEMALE -> KinshipKey.SIBLING_SPOUSE_SISTER
                Gender.MALE -> KinshipKey.SIBLING_SPOUSE_BROTHER
                else -> KinshipKey.SIBLING_SPOUSE_SIBLING
            }
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s sibling's spouse's sibling.", 23)
        }

        // 7. Step & Sibling-Parent Shortcuts
        if (sig == listOf("P", "S", "C")) {
            val shareBio = sharesAnyParent(from.id, to.id, allRels)
            if (!shareBio) {
                val key = maleOrFemale(KinshipKey.STEP_BROTHER, KinshipKey.STEP_SISTER)
                return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s step-parent's child.", 21, bioModifier = "Step")
            }
        }
        if (sig == listOf("P", "S", "P")) {
            val key = maleOrFemale(KinshipKey.STEP_GRANDFATHER, KinshipKey.STEP_GRANDMOTHER)
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s parent's step-parent.", 22, bioModifier = "Step")
        }
        if (sig == listOf("SIB", "P", "P")) {
            val p = personMap[atoms[1].toId]
            val key = when {
                p?.genderEnum == Gender.FEMALE && to.genderEnum == Gender.FEMALE -> KinshipKey.MATERNAL_GRANDMOTHER
                p?.genderEnum == Gender.FEMALE -> KinshipKey.MATERNAL_GRANDFATHER
                to.genderEnum == Gender.FEMALE -> KinshipKey.PATERNAL_GRANDMOTHER
                else -> KinshipKey.PATERNAL_GRANDFATHER
            }
            return buildResolved(key, chainText, steps, "${to.fullName} is ${from.fullName}'s ${key.defaultEnglishTitle.lowercase()}.", 13)
        }

        // 8. Compositional Clear Descriptive Kinship Fallback (never emits "Extended Relative (N steps)")
        val hasCustom = path.any { it.rel.typeEnum == RelationshipType.CUSTOM }
        val composedTitle = composeClearDescriptiveTitle(atoms, personMap)
        return ResolvedRelation(
            kinshipKey = if (hasCustom) KinshipKey.CUSTOM else KinshipKey.EXTENDED_RELATIVE,
            displayTitle = composedTitle,
            chainDescription = chainText,
            explanation = "${to.fullName} is ${from.fullName}'s $composedTitle.",
            steps = steps,
            priorityScore = 26 + atoms.size,
            customForwardOrInverseLabel = if (hasCustom) composedTitle else null
        )
    }

    private fun composeClearDescriptiveTitle(
        atoms: List<KinAtom>,
        personMap: Map<String, Person>,
    ): String {
        val parts = mutableListOf<String>()
        var i = 0
        while (i < atoms.size) {
            val rem = atoms.subList(i, atoms.size)
            val tags = rem.map { it.tag }
            val (chunkLabel, consumed) = when {
                tags.take(3) == listOf("P", "SIB", "C") -> {
                    val target = personMap[rem[2].toId]
                    val lbl = when (target?.genderEnum) {
                        Gender.FEMALE -> "Cousin (Sister)"
                        Gender.MALE -> "Cousin (Brother)"
                        else -> "Cousin"
                    }
                    lbl to 3
                }
                tags.take(2) == listOf("P", "SIB") -> {
                    val parent = personMap[rem[0].toId]
                    val ua = personMap[rem[1].toId]
                    val matPat = when (parent?.genderEnum) {
                        Gender.FEMALE -> "Maternal"
                        Gender.MALE -> "Paternal"
                        else -> "Parent's"
                    }
                    val role = when (ua?.genderEnum) {
                        Gender.FEMALE -> "Aunt"
                        Gender.MALE -> "Uncle"
                        else -> "Sibling"
                    }
                    "$matPat $role" to 2
                }
                tags.take(3) == listOf("P", "P", "P") -> {
                    val target = personMap[rem[2].toId]
                    when (target?.genderEnum) {
                        Gender.FEMALE -> "Great-Grandmother"
                        Gender.MALE -> "Great-Grandfather"
                        else -> "Great-Grandparent"
                    } to 3
                }
                tags.take(2) == listOf("P", "P") -> {
                    val target = personMap[rem[1].toId]
                    when (target?.genderEnum) {
                        Gender.FEMALE -> "Grandmother"
                        Gender.MALE -> "Grandfather"
                        else -> "Grandparent"
                    } to 2
                }
                tags.take(3) == listOf("C", "C", "C") -> {
                    val target = personMap[rem[2].toId]
                    when (target?.genderEnum) {
                        Gender.FEMALE -> "Great-Granddaughter"
                        Gender.MALE -> "Great-Grandson"
                        else -> "Great-Grandchild"
                    } to 3
                }
                tags.take(2) == listOf("C", "C") -> {
                    val target = personMap[rem[1].toId]
                    when (target?.genderEnum) {
                        Gender.FEMALE -> "Granddaughter"
                        Gender.MALE -> "Grandson"
                        else -> "Grandchild"
                    } to 2
                }
                tags.take(2) == listOf("S", "P") -> {
                    val target = personMap[rem[1].toId]
                    when (target?.genderEnum) {
                        Gender.FEMALE -> "Mother-in-Law"
                        Gender.MALE -> "Father-in-Law"
                        else -> "Parent-in-Law"
                    } to 2
                }
                tags.take(2) == listOf("C", "S") -> {
                    val target = personMap[rem[1].toId]
                    when (target?.genderEnum) {
                        Gender.FEMALE -> "Daughter-in-Law"
                        Gender.MALE -> "Son-in-Law"
                        else -> "Child-in-Law"
                    } to 2
                }
                tags.take(2) == listOf("SIB", "C") -> {
                    val target = personMap[rem[1].toId]
                    when (target?.genderEnum) {
                        Gender.FEMALE -> "Niece"
                        Gender.MALE -> "Nephew"
                        else -> "Sibling's Child"
                    } to 2
                }
                tags.take(2) == listOf("S", "SIB") || tags.take(2) == listOf("SIB", "S") -> {
                    val target = personMap[rem[1].toId]
                    when (target?.genderEnum) {
                        Gender.FEMALE -> "Sister-in-Law"
                        Gender.MALE -> "Brother-in-Law"
                        else -> "Sibling-in-Law"
                    } to 2
                }
                tags.take(2) == listOf("P", "S") -> {
                    val target = personMap[rem[1].toId]
                    when (target?.genderEnum) {
                        Gender.FEMALE -> "Stepmother"
                        Gender.MALE -> "Stepfather"
                        else -> "Step-Parent"
                    } to 2
                }
                tags.take(2) == listOf("S", "C") -> {
                    val target = personMap[rem[1].toId]
                    when (target?.genderEnum) {
                        Gender.FEMALE -> "Stepdaughter"
                        Gender.MALE -> "Stepson"
                        else -> "Stepchild"
                    } to 2
                }
                else -> {
                    val a = rem[0]
                    val target = personMap[a.toId]
                    val singleLabel = when (a) {
                        is KinAtom.Parent -> when (target?.genderEnum) {
                            Gender.FEMALE -> "Mother"
                            Gender.MALE -> "Father"
                            else -> "Parent"
                        }
                        is KinAtom.Child -> when (target?.genderEnum) {
                            Gender.FEMALE -> "Daughter"
                            Gender.MALE -> "Son"
                            else -> "Child"
                        }
                        is KinAtom.Spouse -> {
                            val prefix = if (a.ended) "Former " else ""
                            prefix + when (target?.genderEnum) {
                                Gender.FEMALE -> "Wife"
                                Gender.MALE -> "Husband"
                                else -> "Spouse"
                            }
                        }
                        is KinAtom.Sibling -> when (target?.genderEnum) {
                            Gender.FEMALE -> "Sister"
                            Gender.MALE -> "Brother"
                            else -> "Sibling"
                        }
                        is KinAtom.Guardian -> when (target?.genderEnum) {
                            Gender.FEMALE -> "Female Guardian"
                            Gender.MALE -> "Male Guardian"
                            else -> "Guardian"
                        }
                        is KinAtom.Ward -> when (target?.genderEnum) {
                            Gender.FEMALE -> "Female Ward"
                            Gender.MALE -> "Male Ward"
                            else -> "Ward"
                        }
                        is KinAtom.Custom -> a.label.ifBlank { "Custom Relation" }
                    }
                    singleLabel to 1
                }
            }
            parts.add(chunkLabel)
            i += consumed
        }
        return if (parts.isEmpty()) {
            "Family Relative"
        } else if (parts.size == 1) {
            parts[0]
        } else {
            parts.dropLast(1).joinToString("'s ") + "'s " + parts.last()
        }
    }

    private fun classifyParent(
        from: Person,
        to: Person,
        edge: TraversalEdge,
        chainText: String,
        steps: List<KinshipStep>,
    ): ResolvedRelation {
        val bio = edge.rel.bioEnum
        val key = when (bio) {
            BiologicalStatus.ADOPTIVE -> if (to.genderEnum == Gender.FEMALE) KinshipKey.ADOPTIVE_MOTHER else KinshipKey.ADOPTIVE_FATHER
            BiologicalStatus.FOSTER -> if (to.genderEnum == Gender.FEMALE) KinshipKey.FOSTER_MOTHER else KinshipKey.FOSTER_FATHER
            BiologicalStatus.STEP -> if (to.genderEnum == Gender.FEMALE) KinshipKey.STEP_MOTHER else KinshipKey.STEP_FATHER
            else -> if (to.genderEnum == Gender.FEMALE) KinshipKey.MOTHER else KinshipKey.FATHER
        }
        return buildResolved(
            key = key,
            chainText = chainText,
            steps = steps,
            explanation = "${to.fullName} is ${from.fullName}'s ${key.defaultEnglishTitle.lowercase()} (${bio.displayLabel.lowercase()}).",
            priority = 1,
            bioModifier = if (bio == BiologicalStatus.BIOLOGICAL) "" else bio.displayLabel
        )
    }

    private fun classifyChild(
        from: Person,
        to: Person,
        edge: TraversalEdge,
        chainText: String,
        steps: List<KinshipStep>,
    ): ResolvedRelation {
        val bio = edge.rel.bioEnum
        val key = when (bio) {
            BiologicalStatus.ADOPTIVE -> if (to.genderEnum == Gender.FEMALE) KinshipKey.ADOPTIVE_DAUGHTER else KinshipKey.ADOPTIVE_SON
            BiologicalStatus.FOSTER -> when (to.genderEnum) {
                Gender.FEMALE -> KinshipKey.FOSTER_DAUGHTER
                Gender.MALE -> KinshipKey.FOSTER_SON
                else -> KinshipKey.FOSTER_CHILD
            }
            BiologicalStatus.STEP -> if (to.genderEnum == Gender.FEMALE) KinshipKey.STEP_DAUGHTER else KinshipKey.STEP_SON
            else -> if (to.genderEnum == Gender.FEMALE) KinshipKey.DAUGHTER else KinshipKey.SON
        }
        return buildResolved(
            key = key,
            chainText = chainText,
            steps = steps,
            explanation = "${to.fullName} is ${from.fullName}'s ${key.defaultEnglishTitle.lowercase()} (${bio.displayLabel.lowercase()}).",
            priority = 2,
            bioModifier = if (bio == BiologicalStatus.BIOLOGICAL) "" else bio.displayLabel
        )
    }

    private fun classifySpouse(
        from: Person,
        to: Person,
        edge: TraversalEdge,
        ended: Boolean,
        chainText: String,
        steps: List<KinshipStep>,
    ): ResolvedRelation {
        val key = if (ended) {
            when (to.genderEnum) {
                Gender.MALE -> KinshipKey.FORMER_HUSBAND
                Gender.FEMALE -> KinshipKey.FORMER_WIFE
                else -> KinshipKey.FORMER_SPOUSE
            }
        } else {
            when (to.genderEnum) {
                Gender.MALE -> KinshipKey.HUSBAND
                Gender.FEMALE -> KinshipKey.WIFE
                else -> KinshipKey.SPOUSE
            }
        }
        val statusText = edge.rel.partnershipEnum.displayLabel.lowercase()
        return buildResolved(
            key = key,
            chainText = chainText,
            steps = steps,
            explanation = "${to.fullName} and ${from.fullName} have a $statusText partnership.",
            priority = if (ended) 28 else 3
        )
    }

    private fun classifyDirectSiblingFallback(
        from: Person,
        to: Person,
        edge: TraversalEdge,
        chainText: String,
        steps: List<KinshipStep>,
    ): ResolvedRelation {
        val isHalf = edge.rel.bioEnum == BiologicalStatus.STEP // or marked half
        val elder = determineIsElder(to, from)
        val key = when {
            isHalf -> if (to.genderEnum == Gender.FEMALE) KinshipKey.HALF_SISTER else KinshipKey.HALF_BROTHER
            to.genderEnum == Gender.FEMALE && elder == true -> KinshipKey.ELDER_SISTER
            to.genderEnum == Gender.FEMALE && elder == false -> KinshipKey.YOUNGER_SISTER
            to.genderEnum == Gender.FEMALE -> KinshipKey.SISTER
            elder == true -> KinshipKey.ELDER_BROTHER
            elder == false -> KinshipKey.YOUNGER_BROTHER
            else -> KinshipKey.BROTHER
        }
        return ResolvedRelation(
            kinshipKey = key,
            displayTitle = key.defaultEnglishTitle,
            chainDescription = chainText,
            explanation = "${to.fullName} and ${from.fullName} are linked as siblings without recorded shared parents.",
            steps = steps,
            missingLinkHint = "Parent profiles are not recorded yet; stored as an explicit sibling link.",
            priorityScore = 6,
            needsAgeOrderConfirmation = elder == null
        )
    }

    private fun classifySiblingViaParent(
        from: Person,
        to: Person,
        path: List<TraversalEdge>,
        chainText: String,
        steps: List<KinshipStep>,
        allRels: List<Relationship>,
    ): ResolvedRelation {
        val fromParents = biologicalParentIds(from.id, allRels)
        val toParents = biologicalParentIds(to.id, allRels)
        val sharedParents = fromParents.intersect(toParents)
        val isHalf = fromParents.size >= 2 && toParents.size >= 2 && sharedParents.size == 1
        val isAdoptive = path.any { it.rel.bioEnum == BiologicalStatus.ADOPTIVE }
        val elder = determineIsElder(to, from)

        val key = when {
            isHalf && to.genderEnum == Gender.FEMALE -> KinshipKey.HALF_SISTER
            isHalf -> KinshipKey.HALF_BROTHER
            to.genderEnum == Gender.FEMALE && elder == true -> KinshipKey.ELDER_SISTER
            to.genderEnum == Gender.FEMALE && elder == false -> KinshipKey.YOUNGER_SISTER
            to.genderEnum == Gender.FEMALE -> KinshipKey.SISTER
            elder == true -> KinshipKey.ELDER_BROTHER
            elder == false -> KinshipKey.YOUNGER_BROTHER
            else -> KinshipKey.BROTHER
        }
        val modifier = when {
            isHalf -> "Half-sibling (1 shared parent)"
            isAdoptive -> "Adoptive sibling"
            else -> ""
        }
        return ResolvedRelation(
            kinshipKey = key,
            displayTitle = key.defaultEnglishTitle,
            chainDescription = chainText,
            explanation = if (isHalf) {
                "${to.fullName} and ${from.fullName} share one biological parent, making them half-siblings."
            } else {
                "${to.fullName} and ${from.fullName} share parent(s)."
            },
            steps = steps,
            biologicalModifier = modifier,
            priorityScore = if (isHalf) 8 else 5,
            needsAgeOrderConfirmation = elder == null && !isHalf
        )
    }

    private fun classifyUncleOrAunt(
        from: Person,
        to: Person,
        parent: Person?,
        siblingRel: Relationship,
        chainText: String,
        steps: List<KinshipStep>,
    ): ResolvedRelation {
        val isPaternal = parent?.genderEnum != Gender.FEMALE
        val elder = if (parent != null) determineIsElder(to, parent) else null
        val key = when {
            isPaternal && to.genderEnum == Gender.MALE && elder == true -> KinshipKey.PATERNAL_ELDER_UNCLE
            isPaternal && to.genderEnum == Gender.MALE && elder == false -> KinshipKey.PATERNAL_YOUNGER_UNCLE
            isPaternal && to.genderEnum == Gender.MALE -> KinshipKey.PATERNAL_UNCLE
            isPaternal && to.genderEnum == Gender.FEMALE -> KinshipKey.PATERNAL_AUNT
            !isPaternal && to.genderEnum == Gender.MALE -> KinshipKey.MATERNAL_UNCLE
            !isPaternal && to.genderEnum == Gender.FEMALE && elder == true -> KinshipKey.MATERNAL_ELDER_AUNT
            !isPaternal && to.genderEnum == Gender.FEMALE && elder == false -> KinshipKey.MATERNAL_YOUNGER_AUNT
            !isPaternal && to.genderEnum == Gender.FEMALE -> KinshipKey.MATERNAL_AUNT
            isPaternal -> KinshipKey.PATERNAL_UNCLE
            else -> KinshipKey.MATERNAL_UNCLE
        }
        val needsAge = elder == null && ((isPaternal && to.genderEnum == Gender.MALE) || (!isPaternal && to.genderEnum == Gender.FEMALE))
        return ResolvedRelation(
            kinshipKey = key,
            displayTitle = key.defaultEnglishTitle,
            chainDescription = chainText,
            explanation = "${to.fullName} is ${from.fullName}'s ${key.defaultEnglishTitle.lowercase()} via ${parent?.fullName ?: "parent"}.",
            steps = steps,
            biologicalModifier = if (siblingRel.bioEnum == BiologicalStatus.BIOLOGICAL) "" else siblingRel.bioEnum.displayLabel,
            priorityScore = 13,
            needsAgeOrderConfirmation = needsAge
        )
    }

    private fun classifyUncleAuntSpouse(
        parent: Person?,
        uncleAunt: Person?,
        to: Person,
    ): KinshipKey {
        val isPaternal = parent?.genderEnum != Gender.FEMALE
        return when {
            isPaternal && uncleAunt?.genderEnum == Gender.MALE -> {
                val elder = if (parent != null) determineIsElder(uncleAunt, parent) else null
                when (elder) {
                    true -> KinshipKey.PATERNAL_UNCLE_WIFE_ELDER
                    false -> KinshipKey.PATERNAL_UNCLE_WIFE_YOUNGER
                    null -> KinshipKey.PATERNAL_AUNT
                }
            }
            isPaternal && uncleAunt?.genderEnum == Gender.FEMALE -> KinshipKey.PATERNAL_AUNT_HUSBAND
            !isPaternal && uncleAunt?.genderEnum == Gender.MALE -> KinshipKey.MATERNAL_UNCLE_WIFE
            !isPaternal && uncleAunt?.genderEnum == Gender.FEMALE -> KinshipKey.MATERNAL_AUNT_HUSBAND
            to.genderEnum == Gender.FEMALE -> KinshipKey.PATERNAL_AUNT
            else -> KinshipKey.PATERNAL_UNCLE
        }
    }

    private fun classifyCousin(
        from: Person,
        to: Person,
        parent: Person?,
        uncleAunt: Person?,
        chainText: String,
        steps: List<KinshipStep>,
    ): ResolvedRelation {
        val pGender = parent?.genderEnum ?: Gender.UNKNOWN
        val uGender = uncleAunt?.genderEnum ?: Gender.UNKNOWN
        val key = when {
            pGender == Gender.MALE && uGender == Gender.MALE ->
                if (to.genderEnum == Gender.FEMALE) KinshipKey.PATERNAL_PARALLEL_COUSIN_FEMALE else KinshipKey.PATERNAL_PARALLEL_COUSIN_MALE
            pGender == Gender.FEMALE && uGender == Gender.FEMALE ->
                if (to.genderEnum == Gender.FEMALE) KinshipKey.MATERNAL_PARALLEL_COUSIN_FEMALE else KinshipKey.MATERNAL_PARALLEL_COUSIN_MALE
            (pGender == Gender.MALE && uGender == Gender.FEMALE) || (pGender == Gender.FEMALE && uGender == Gender.MALE) ->
                if (to.genderEnum == Gender.FEMALE) KinshipKey.CROSS_COUSIN_FEMALE else KinshipKey.CROSS_COUSIN_MALE
            else -> when (to.genderEnum) {
                Gender.FEMALE -> KinshipKey.COUSIN_FEMALE
                Gender.MALE -> KinshipKey.COUSIN_MALE
                else -> KinshipKey.COUSIN
            }
        }
        return buildResolved(
            key = key,
            chainText = chainText,
            steps = steps,
            explanation = "${to.fullName} is ${from.fullName}'s ${key.defaultEnglishTitle.lowercase()} (${parent?.fullName ?: "parent"} ↔ ${uncleAunt?.fullName ?: "parent's sibling"}).",
            priority = 15
        )
    }

    private fun classifySpouseSibling(
        to: Person,
        spouse: Person?,
        chainText: String,
        steps: List<KinshipStep>,
    ): ResolvedRelation {
        val elder = if (spouse != null) determineIsElder(to, spouse) else null
        val key = when {
            to.genderEnum == Gender.FEMALE && elder == true -> KinshipKey.SPOUSE_ELDER_SISTER
            to.genderEnum == Gender.FEMALE && elder == false -> KinshipKey.SPOUSE_YOUNGER_SISTER
            to.genderEnum == Gender.FEMALE -> KinshipKey.SISTER_IN_LAW
            to.genderEnum == Gender.MALE && elder == true -> KinshipKey.SPOUSE_ELDER_BROTHER
            to.genderEnum == Gender.MALE && elder == false -> KinshipKey.SPOUSE_YOUNGER_BROTHER
            else -> KinshipKey.BROTHER_IN_LAW
        }
        return ResolvedRelation(
            kinshipKey = key,
            displayTitle = key.defaultEnglishTitle,
            chainDescription = chainText,
            explanation = "${to.fullName} is ${spouse?.fullName ?: "your spouse"}'s sibling.",
            steps = steps,
            priorityScore = 17,
            needsAgeOrderConfirmation = elder == null
        )
    }

    /**
     * Returns true if `candidateElder` is older than `other`, false if younger, null if unknown.
     * Supports partial birth dates (e.g. "1968", "1968-05") AND explicit birthOrder/rank!
     */
    fun determineIsElder(candidateElder: Person, other: Person): Boolean? {
        val yearA = DateFormatHelper.extractYear(candidateElder.birthDate)
        val yearB = DateFormatHelper.extractYear(other.birthDate)
        if (yearA != null && yearB != null && yearA != yearB) {
            return yearA < yearB
        }
        val keyA = DateFormatHelper.chronologicalSortKey(candidateElder.birthDate)
        val keyB = DateFormatHelper.chronologicalSortKey(other.birthDate)
        if (candidateElder.birthDate.isNotBlank() && other.birthDate.isNotBlank() && keyA != keyB) {
            return keyA < keyB
        }
        if (candidateElder.birthOrderRank > 0L && other.birthOrderRank > 0L && candidateElder.birthOrderRank != other.birthOrderRank) {
            return candidateElder.birthOrderRank < other.birthOrderRank
        }
        return when (candidateElder.birthOrderEnum) {
            BirthOrder.ELDER -> true
            BirthOrder.YOUNGER -> false
            BirthOrder.UNKNOWN -> when (other.birthOrderEnum) {
                BirthOrder.ELDER -> false
                BirthOrder.YOUNGER -> true
                BirthOrder.UNKNOWN -> null
            }
        }
    }

    private fun biologicalParentIds(personId: String, rels: List<Relationship>): Set<String> =
        rels.filter {
            it.typeEnum == RelationshipType.PARENT_CHILD &&
                it.personBId == personId &&
                it.bioEnum == BiologicalStatus.BIOLOGICAL
        }.map { it.personAId }.toSet()

    private fun sharesAnyParent(aId: String, bId: String, rels: List<Relationship>): Boolean {
        val pa = rels.filter { it.typeEnum == RelationshipType.PARENT_CHILD && it.personBId == aId }.map { it.personAId }.toSet()
        val pb = rels.filter { it.typeEnum == RelationshipType.PARENT_CHILD && it.personBId == bId }.map { it.personAId }.toSet()
        return pa.intersect(pb).isNotEmpty()
    }

    private fun buildResolved(
        key: KinshipKey,
        chainText: String,
        steps: List<KinshipStep>,
        explanation: String,
        priority: Int,
        bioModifier: String = "",
    ): ResolvedRelation = ResolvedRelation(
        kinshipKey = key,
        displayTitle = key.defaultEnglishTitle,
        chainDescription = chainText,
        explanation = explanation,
        steps = steps,
        biologicalModifier = bioModifier,
        priorityScore = priority
    )

    // --- Smart Discovery Queries grounded strictly in visible data ---

    fun findCousins(
        referencePersonId: String,
        persons: List<Person>,
        relationships: List<Relationship>,
        includeHidden: Boolean = true,
    ): List<Pair<Person, List<ResolvedRelation>>> {
        val cousinKeys = setOf(
            KinshipKey.PATERNAL_PARALLEL_COUSIN_MALE,
            KinshipKey.PATERNAL_PARALLEL_COUSIN_FEMALE,
            KinshipKey.MATERNAL_PARALLEL_COUSIN_MALE,
            KinshipKey.MATERNAL_PARALLEL_COUSIN_FEMALE,
            KinshipKey.CROSS_COUSIN_MALE,
            KinshipKey.CROSS_COUSIN_FEMALE,
            KinshipKey.COUSIN_MALE,
            KinshipKey.COUSIN_FEMALE,
            KinshipKey.COUSIN,
            KinshipKey.FIRST_COUSIN_ONCE_REMOVED_UP_MALE,
            KinshipKey.FIRST_COUSIN_ONCE_REMOVED_UP_FEMALE,
            KinshipKey.FIRST_COUSIN_ONCE_REMOVED_UP,
            KinshipKey.FIRST_COUSIN_ONCE_REMOVED_DOWN_MALE,
            KinshipKey.FIRST_COUSIN_ONCE_REMOVED_DOWN_FEMALE,
            KinshipKey.FIRST_COUSIN_ONCE_REMOVED_DOWN,
            KinshipKey.SECOND_COUSIN_MALE,
            KinshipKey.SECOND_COUSIN_FEMALE,
            KinshipKey.SECOND_COUSIN
        )
        val candidates = persons.filter { it.id != referencePersonId }
        val batch = findAllRelationshipsBatch(referencePersonId, candidates.map { it.id }, persons, relationships, includeHidden)
        return CoupleGroupingHelper.sortByPersonBirthOrder(
            items = candidates.mapNotNull { candidate ->
                val rels = batch[candidate.id].orEmpty()
                if (rels.any { it.kinshipKey in cousinKeys }) candidate to rels else null
            },
            personSelector = { it.first }
        )
    }

    fun findMothersSiblings(
        referencePersonId: String,
        persons: List<Person>,
        relationships: List<Relationship>,
        includeHidden: Boolean = true,
    ): List<Pair<Person, List<ResolvedRelation>>> {
        val targetKeys = setOf(
            KinshipKey.MATERNAL_UNCLE,
            KinshipKey.MATERNAL_ELDER_AUNT,
            KinshipKey.MATERNAL_YOUNGER_AUNT,
            KinshipKey.MATERNAL_AUNT
        )
        val candidates = persons.filter { it.id != referencePersonId }
        val batch = findAllRelationshipsBatch(referencePersonId, candidates.map { it.id }, persons, relationships, includeHidden)
        return CoupleGroupingHelper.sortByPersonBirthOrder(
            items = candidates.mapNotNull { candidate ->
                val rels = batch[candidate.id].orEmpty()
                if (rels.any { it.kinshipKey in targetKeys }) candidate to rels else null
            },
            personSelector = { it.first }
        )
    }

    fun findConnectedThroughAncestor(
        ancestorPersonId: String,
        persons: List<Person>,
        relationships: List<Relationship>,
        includeHidden: Boolean = true,
    ): List<Person> {
        val visiblePersons = if (includeHidden) persons else persons.filter { !it.hiddenFromGuests }
        val map = visiblePersons.associateBy { it.id }
        val childrenMap = mutableMapOf<String, MutableList<String>>()
        relationships.filter {
            it.typeEnum == RelationshipType.PARENT_CHILD &&
                map.containsKey(it.personAId) && map.containsKey(it.personBId)
        }.forEach {
            childrenMap.getOrPut(it.personAId) { mutableListOf() }.add(it.personBId)
        }
        val result = mutableListOf<Person>()
        val visited = mutableSetOf(ancestorPersonId)
        val queue = ArrayDeque<String>()
        queue.add(ancestorPersonId)
        while (queue.isNotEmpty()) {
            val curr = queue.removeFirst()
            childrenMap[curr]?.forEach { childId ->
                if (visited.add(childId)) {
                    map[childId]?.let { result.add(it) }
                    queue.add(childId)
                }
            }
        }
        return result
    }

    data class RelationshipCategoryGroup(
        val title: String,
        val minPriorityScore: Int,
        val matches: List<Pair<Person, ResolvedRelation>>,
    )

    /**
     * Groups all valid relationships relative to [referencePersonId] by relationship display title
     * based on the actual relationships created in the active space, sorted from highest count to lowest.
     */
    fun summarizeRelationshipsByTitleDescending(
        referencePersonId: String?,
        persons: List<Person>,
        relationsByPersonId: Map<String, List<ResolvedRelation>>,
    ): List<RelationshipCategoryGroup> {
        if (referencePersonId.isNullOrBlank() || persons.isEmpty()) return emptyList()
        val entriesByKey = linkedMapOf<String, MutableList<Pair<Person, ResolvedRelation>>>()
        val canonicalTitleByKey = mutableMapOf<String, String>()
        val minPriorityByKey = mutableMapOf<String, Int>()

        persons.forEach { person ->
            if (person.id == referencePersonId) return@forEach
            val rels = relationsByPersonId[person.id].orEmpty()
                .filter {
                    it.kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION &&
                        it.kinshipKey != KinshipKey.SELF &&
                        it.displayTitle.isNotBlank()
                }
            rels.forEach { rel ->
                val cleanTitle = rel.displayTitle.trim()
                val key = cleanTitle.lowercase()
                canonicalTitleByKey.putIfAbsent(key, cleanTitle)
                val prevPrio = minPriorityByKey[key]
                if (prevPrio == null || rel.priorityScore < prevPrio) {
                    minPriorityByKey[key] = rel.priorityScore
                }
                val list = entriesByKey.getOrPut(key) { mutableListOf() }
                if (list.none { it.first.id == person.id }) {
                    list.add(person to rel)
                }
            }
        }

        return entriesByKey.map { (key, pairs) ->
            val sortedMatches = CoupleGroupingHelper.sortByPersonBirthOrder(
                items = pairs,
                personSelector = { it.first }
            )
            RelationshipCategoryGroup(
                title = canonicalTitleByKey[key] ?: key,
                minPriorityScore = minPriorityByKey[key] ?: 999,
                matches = sortedMatches
            )
        }.sortedWith(
            compareByDescending<RelationshipCategoryGroup> { it.matches.size }
                .thenBy { it.minPriorityScore }
                .thenBy { it.title.lowercase() }
        )
    }
}

