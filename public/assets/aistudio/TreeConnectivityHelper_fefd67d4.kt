package com.example.domain.engine

import com.example.domain.model.FamilyTree
import com.example.domain.model.Person
import com.example.domain.model.Relationship

data class TreeConnectivityScope(
    val connectedTreeIds: Set<String>,
    val directlyConnectedTreeIds: Set<String>,
    val unconnectedTreeIds: Set<String>,
    val connectedPersonIds: Set<String>,
)

data class PartitionedTrees(
    val primaryImmediateTree: FamilyTree?,
    val otherTrees: List<FamilyTree>,
)

/**
 * Computes which family trees are connected to [activeTree] either by sharing members
 * or by having a direct [Relationship] edge bridging members across trees.
 * Disjoint trees with no connection are isolated in [TreeConnectivityScope.unconnectedTreeIds].
 */
object TreeConnectivityHelper {

    fun isImmediateFamilyTree(tree: FamilyTree): Boolean =
        tree.branchCategory.equals("CORE", ignoreCase = true) ||
            tree.treeName.equals("My Immediate Family", ignoreCase = true)

    fun isSubTree(tree: FamilyTree): Boolean = tree.parentTreeId.isNotBlank()

    fun subTreesForPerson(
        personId: String,
        trees: List<FamilyTree>,
        includeArchived: Boolean = false,
    ): List<FamilyTree> {
        if (personId.isBlank()) return emptyList()
        return trees.filter { tree ->
            (includeArchived || !tree.archived) &&
                tree.parentTreeId.isNotBlank() &&
                (tree.anchorPersonId == personId || (tree.anchorPersonId.isBlank() && tree.referencePersonId == personId))
        }.sortedWith(compareBy<FamilyTree> { it.archived }.thenBy { it.treeName.lowercase() })
    }

    fun subTreesOfTree(
        parentTreeId: String,
        trees: List<FamilyTree>,
        includeArchived: Boolean = false,
    ): List<FamilyTree> {
        if (parentTreeId.isBlank()) return emptyList()
        return trees.filter { tree ->
            (includeArchived || !tree.archived) && tree.parentTreeId == parentTreeId
        }.sortedWith(compareBy<FamilyTree> { it.archived }.thenBy { it.treeName.lowercase() })
    }

    fun resolveParentTree(tree: FamilyTree, trees: List<FamilyTree>): FamilyTree? {
        if (tree.parentTreeId.isBlank()) return null
        return trees.firstOrNull { it.id == tree.parentTreeId }
    }

    fun rootSuperTree(tree: FamilyTree, trees: List<FamilyTree>): FamilyTree? {
        if (tree.parentTreeId.isBlank()) return null
        val visited = mutableSetOf(tree.id)
        var cursor: FamilyTree? = resolveParentTree(tree, trees) ?: return null
        while (cursor != null && cursor.parentTreeId.isNotBlank() && visited.add(cursor.id)) {
            val nextParent = resolveParentTree(cursor, trees) ?: break
            cursor = nextParent
        }
        return cursor
    }

    fun otherSubTreesContextually(
        activeTree: FamilyTree?,
        trees: List<FamilyTree>,
        includeArchived: Boolean = false,
    ): List<FamilyTree> {
        if (activeTree == null) return emptyList()
        val candidates = trees.filter { t ->
            t.id != activeTree.id &&
                t.parentTreeId.isNotBlank() &&
                (includeArchived || !t.archived)
        }
        return candidates.sortedWith(
            compareByDescending<FamilyTree> {
                // Direct siblings under the same parent super tree first
                activeTree.parentTreeId.isNotBlank() && it.parentTreeId == activeTree.parentTreeId
            }
                .thenByDescending {
                    // Nested child sub-trees under the current sub-tree next
                    it.parentTreeId == activeTree.id
                }
                .thenByDescending {
                    // Sub-trees sharing the same anchor person
                    activeTree.anchorPersonId.isNotBlank() && it.anchorPersonId == activeTree.anchorPersonId
                }
                .thenBy { it.archived }
                .thenBy { it.treeName.lowercase() }
        )
    }

    fun membersOfTree(
        tree: FamilyTree?,
        allPersons: List<Person>,
    ): List<Person> {
        if (tree == null) return emptyList()
        val memberIds = (
            tree.personIds +
                tree.rootPersonIds +
                listOfNotNull(tree.referencePersonId.takeIf { it.isNotBlank() })
            ).filter { it.isNotBlank() }.toSet()
        if (memberIds.isEmpty()) return emptyList()
        return allPersons.filter { it.id in memberIds }
    }

    fun validParentTreeOptions(
        targetTreeId: String?,
        allTrees: List<FamilyTree>,
        activeTreeId: String? = null,
        includeArchived: Boolean = false,
    ): List<FamilyTree> {
        val visible = if (includeArchived) allTrees else allTrees.filter { !it.archived }
        val filtered = if (targetTreeId.isNullOrBlank()) {
            visible
        } else {
            val excludedIds = mutableSetOf(targetTreeId)
            var added = true
            while (added) {
                added = false
                visible.forEach { t ->
                    if (t.parentTreeId in excludedIds && excludedIds.add(t.id)) {
                        added = true
                    }
                }
            }
            visible.filter { it.id !in excludedIds }
        }
        return filtered.sortedWith(
            compareBy<FamilyTree> { it.archived }
                .thenByDescending { it.id == activeTreeId }
                .thenByDescending { isImmediateFamilyTree(it) }
                .thenBy { isSubTree(it) }
                .thenBy { it.treeName.lowercase() }
        )
    }

    fun defaultAnchorPersonForParentTree(
        parentTree: FamilyTree?,
        allPersons: List<Person>,
        currentAnchorPersonId: String = "",
    ): String {
        if (parentTree == null) return ""
        val members = membersOfTree(parentTree, allPersons)
        if (members.isEmpty()) return ""
        if (currentAnchorPersonId.isNotBlank() && members.any { it.id == currentAnchorPersonId }) {
            return currentAnchorPersonId
        }
        return members.firstOrNull { it.id == parentTree.referencePersonId }?.id
            ?: members.first().id
    }

    fun candidateParentTreesForPersons(
        personIds: List<String>,
        existingTrees: List<FamilyTree>,
        activeTreeId: String? = null,
        excludeTreeId: String? = null,
    ): List<FamilyTree> {
        val cleanIds = personIds.filter { it.isNotBlank() }.toSet()
        if (cleanIds.isEmpty() || existingTrees.isEmpty()) return emptyList()
        return existingTrees.filter { tree ->
            tree.id != excludeTreeId &&
                (tree.personIds.any { it in cleanIds } ||
                    tree.rootPersonIds.any { it in cleanIds } ||
                    (tree.referencePersonId.isNotBlank() && tree.referencePersonId in cleanIds))
        }.sortedWith(
            compareBy<FamilyTree> { it.archived }
                .thenByDescending { it.id == activeTreeId }
                .thenByDescending { isImmediateFamilyTree(it) }
                .thenBy { isSubTree(it) }
                .thenBy { it.treeName.lowercase() }
        )
    }

    fun resolveAutoSubTreeLink(
        selectedPersonIds: List<String>,
        preferredAnchorPersonId: String? = null,
        existingTrees: List<FamilyTree>,
        activeTreeId: String? = null,
        excludeTreeId: String? = null,
    ): Pair<String, String> {
        val preferred = preferredAnchorPersonId?.takeIf { it.isNotBlank() }
        val orderedPersonIds = (listOfNotNull(preferred) + selectedPersonIds).distinct()
        if (orderedPersonIds.isEmpty()) return "" to ""
        if (preferred != null) {
            val parentForPreferred = candidateParentTreesForPersons(
                personIds = listOf(preferred),
                existingTrees = existingTrees,
                activeTreeId = activeTreeId,
                excludeTreeId = excludeTreeId
            ).firstOrNull()
            if (parentForPreferred != null) {
                return parentForPreferred.id to preferred
            }
        }
        val parentTree = candidateParentTreesForPersons(
            personIds = orderedPersonIds,
            existingTrees = existingTrees,
            activeTreeId = activeTreeId,
            excludeTreeId = excludeTreeId
        ).firstOrNull() ?: return "" to ""

        val anchorPersonId = orderedPersonIds.firstOrNull { pid ->
            pid in parentTree.personIds || pid in parentTree.rootPersonIds || parentTree.referencePersonId == pid
        }.orEmpty()
        return parentTree.id to anchorPersonId
    }

    fun partitionImmediateAndOtherTrees(
        trees: List<FamilyTree>,
        includeArchived: Boolean = false,
        spaceSelfPersonId: String? = null,
    ): PartitionedTrees {
        val visible = if (includeArchived) trees else trees.filter { !it.archived }
        if (visible.isEmpty()) return PartitionedTrees(null, emptyList())
        val primary = visible.firstOrNull { !it.archived && isImmediateFamilyTree(it) && !isSubTree(it) }
            ?: visible.firstOrNull { !it.archived && isImmediateFamilyTree(it) }
            ?: visible.firstOrNull { isImmediateFamilyTree(it) }
            ?: visible.firstOrNull { !spaceSelfPersonId.isNullOrBlank() && it.referencePersonId == spaceSelfPersonId && !isSubTree(it) }
            ?: visible.firstOrNull { !isSubTree(it) }
            ?: visible.first()
        val others = visible
            .filter { it.id != primary.id }
            .sortedWith(compareBy<FamilyTree> { it.archived }.thenBy { it.treeName.lowercase() })
        return PartitionedTrees(primaryImmediateTree = primary, otherTrees = others)
    }

    fun computeScope(
        activeTree: FamilyTree?,
        allTrees: List<FamilyTree>,
        allRelationships: List<Relationship>,
        includeArchived: Boolean = false,
    ): TreeConnectivityScope {
        val candidateTrees = if (includeArchived) allTrees else allTrees.filter { !it.archived }
        if (candidateTrees.isEmpty()) {
            val allRelPersonIds = allRelationships
                .flatMap { listOf(it.personAId, it.personBId) }
                .filter { it.isNotBlank() }
                .toSet()
            return TreeConnectivityScope(
                connectedTreeIds = emptySet(),
                directlyConnectedTreeIds = emptySet(),
                unconnectedTreeIds = emptySet(),
                connectedPersonIds = allRelPersonIds
            )
        }

        val membersByTreeId = candidateTrees.associate { tree ->
            tree.id to (
                tree.personIds +
                    tree.rootPersonIds +
                    listOfNotNull(tree.referencePersonId.takeIf { it.isNotBlank() })
                ).filter { it.isNotBlank() }.toSet()
        }

        val anchorTree = activeTree?.takeIf { candidateTrees.any { c -> c.id == it.id } }
            ?: candidateTrees.first()
        val anchorMembers = membersByTreeId[anchorTree.id].orEmpty()

        // If the active tree has no members yet, don't block search across existing trees.
        if (anchorMembers.isEmpty()) {
            val allIds = candidateTrees.map { it.id }.toSet()
            val allMembers = membersByTreeId.values.flatten().toSet()
            return TreeConnectivityScope(
                connectedTreeIds = allIds,
                directlyConnectedTreeIds = allIds,
                unconnectedTreeIds = emptySet(),
                connectedPersonIds = allMembers
            )
        }

        val relNeighbors = mutableMapOf<String, MutableSet<String>>()
        allRelationships.forEach { rel ->
            if (rel.personAId.isNotBlank() && rel.personBId.isNotBlank()) {
                relNeighbors.getOrPut(rel.personAId) { mutableSetOf() }.add(rel.personBId)
                relNeighbors.getOrPut(rel.personBId) { mutableSetOf() }.add(rel.personAId)
            }
        }

        fun treesShareDirectConnection(t1: FamilyTree, t2: FamilyTree): Boolean {
            if (t1.id == t2.id) return true
            if ((t1.parentTreeId.isNotBlank() && t1.parentTreeId == t2.id) ||
                (t2.parentTreeId.isNotBlank() && t2.parentTreeId == t1.id)
            ) {
                return true
            }
            val m1 = membersByTreeId[t1.id].orEmpty()
            val m2 = membersByTreeId[t2.id].orEmpty()
            if (m1.isEmpty() || m2.isEmpty()) return false
            if (m1.any { it in m2 }) return true
            return m1.any { p1 ->
                relNeighbors[p1].orEmpty().any { neighbor -> neighbor in m2 }
            }
        }

        val treeById = candidateTrees.associateBy { it.id }
        val directlyConnected = candidateTrees
            .filter { treesShareDirectConnection(anchorTree, it) }
            .map { it.id }
            .toSet()

        // Expand across directly connected trees in the same connected family network
        val connectedTreeIds = linkedSetOf(anchorTree.id)
        val queue = ArrayDeque<String>().apply { add(anchorTree.id) }
        while (queue.isNotEmpty()) {
            val currentId = queue.removeFirst()
            val currentTree = treeById[currentId] ?: continue
            candidateTrees.forEach { candidate ->
                if (candidate.id !in connectedTreeIds && treesShareDirectConnection(currentTree, candidate)) {
                    connectedTreeIds.add(candidate.id)
                    queue.add(candidate.id)
                }
            }
        }

        val unconnectedTreeIds = candidateTrees
            .map { it.id }
            .filter { it !in connectedTreeIds }
            .toSet()

        // Collect every person in any connected tree plus any person reachable by relationship edges
        val connectedPersonIds = linkedSetOf<String>()
        connectedTreeIds.forEach { tid ->
            connectedPersonIds.addAll(membersByTreeId[tid].orEmpty())
        }
        val personQueue = ArrayDeque<String>().apply { addAll(connectedPersonIds) }
        while (personQueue.isNotEmpty()) {
            val pid = personQueue.removeFirst()
            relNeighbors[pid].orEmpty().forEach { neighbor ->
                if (connectedPersonIds.add(neighbor)) {
                    personQueue.add(neighbor)
                }
            }
        }

        return TreeConnectivityScope(
            connectedTreeIds = connectedTreeIds,
            directlyConnectedTreeIds = directlyConnected,
            unconnectedTreeIds = unconnectedTreeIds,
            connectedPersonIds = connectedPersonIds
        )
    }
}
