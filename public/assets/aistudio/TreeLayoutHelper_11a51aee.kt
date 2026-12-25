package com.example.domain.engine

import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType

data class IndirectBridgeEdge(
    val fromPersonId: String,
    val toPersonId: String,
    val stepCount: Int,
    val generationDelta: Int,
    val intermediatePersonIds: List<String>,
)

data class BranchBridgeAnalysis(
    val indirectEdges: List<IndirectBridgeEdge>,
    val missingBridgePersonIds: List<String>,
)

object TreeLayoutHelper {

    /**
     * Discovers shortest full-graph paths connecting separate connected components of a branch subset
     * (e.g. Harshini -> Chandru -> Nalla Sivam -> Santhi -> Ramaswamy when intermediates live in another tree).
     */
    fun analyzeBranchBridges(
        visiblePersons: List<Person>,
        visibleRelationships: List<Relationship>,
        allPersons: List<Person>,
        allRelationships: List<Relationship>,
    ): BranchBridgeAnalysis {
        if (visiblePersons.size <= 1) return BranchBridgeAnalysis(emptyList(), emptyList())
        val visibleIds = visiblePersons.map { it.id }.toSet()

        // 1. Connected components in the currently visible subgraph
        val visibleAdj = mutableMapOf<String, MutableList<String>>()
        visibleRelationships.forEach { rel ->
            if (rel.personAId in visibleIds && rel.personBId in visibleIds) {
                visibleAdj.getOrPut(rel.personAId) { mutableListOf() }.add(rel.personBId)
                visibleAdj.getOrPut(rel.personBId) { mutableListOf() }.add(rel.personAId)
            }
        }

        val componentOf = mutableMapOf<String, Int>()
        var compIdx = 0
        visiblePersons.forEach { p ->
            if (p.id !in componentOf) {
                val queue = ArrayDeque<String>().apply { add(p.id) }
                componentOf[p.id] = compIdx
                while (queue.isNotEmpty()) {
                    val curr = queue.removeFirst()
                    visibleAdj[curr].orEmpty().forEach { nxt ->
                        if (nxt !in componentOf) {
                            componentOf[nxt] = compIdx
                            queue.add(nxt)
                        }
                    }
                }
                compIdx++
            }
        }
        if (compIdx <= 1) return BranchBridgeAnalysis(emptyList(), emptyList())

        // 2. Build full-graph weighted-generation adjacency
        data class Step(val nextId: String, val genDelta: Int)
        val fullPersonIds = allPersons.map { it.id }.toSet()
        val fullAdj = mutableMapOf<String, MutableList<Step>>()
        allRelationships.forEach { rel ->
            if (rel.personAId !in fullPersonIds || rel.personBId !in fullPersonIds) return@forEach
            val (deltaForward, deltaBackward) = when (rel.typeEnum) {
                RelationshipType.PARENT_CHILD -> 1 to -1
                RelationshipType.PARTNERSHIP,
                RelationshipType.SIBLING_FALLBACK,
                RelationshipType.CUSTOM,
                RelationshipType.GUARDIANSHIP -> 0 to 0
            }
            fullAdj.getOrPut(rel.personAId) { mutableListOf() }.add(Step(rel.personBId, deltaForward))
            fullAdj.getOrPut(rel.personBId) { mutableListOf() }.add(Step(rel.personAId, deltaBackward))
        }

        // 3. Find shortest bridges between each pair of disconnected visible components
        data class PathState(
            val nodeId: String,
            val genDelta: Int,
            val intermediateIds: List<String>,
        )

        val candidateEdges = mutableListOf<IndirectBridgeEdge>()
        val seenComponentPairs = mutableSetOf<String>()

        visiblePersons.forEach { start ->
            val startComp = componentOf[start.id] ?: return@forEach
            val visited = mutableSetOf(start.id)
            val queue = ArrayDeque<PathState>().apply {
                add(PathState(start.id, 0, emptyList()))
            }
            while (queue.isNotEmpty()) {
                val curr = queue.removeFirst()
                val steps = curr.intermediateIds.size + if (curr.nodeId == start.id) 0 else 1
                if (steps >= 8) continue
                for (edge in fullAdj[curr.nodeId].orEmpty()) {
                    if (!visited.add(edge.nextId)) continue
                    val nextDelta = curr.genDelta + edge.genDelta
                    if (edge.nextId in visibleIds) {
                        val targetComp = componentOf[edge.nextId] ?: continue
                        if (targetComp != startComp) {
                            val key = "${minOf(startComp, targetComp)}_${maxOf(startComp, targetComp)}"
                            val nextSteps = curr.intermediateIds.size + 1
                            if (seenComponentPairs.add(key)) {
                                candidateEdges.add(
                                    IndirectBridgeEdge(
                                        fromPersonId = start.id,
                                        toPersonId = edge.nextId,
                                        stepCount = nextSteps,
                                        generationDelta = nextDelta,
                                        intermediatePersonIds = curr.intermediateIds
                                    )
                                )
                            }
                        }
                    } else {
                        queue.add(
                            PathState(
                                nodeId = edge.nextId,
                                genDelta = nextDelta,
                                intermediateIds = curr.intermediateIds + edge.nextId
                            )
                        )
                    }
                }
            }
        }

        // Deduplicate & connect components as a minimum-step forest so bridge edges stay clean
        val parent = IntArray(compIdx) { it }
        fun find(x: Int): Int {
            var v = x
            while (parent[v] != v) {
                parent[v] = parent[parent[v]]
                v = parent[v]
            }
            return v
        }

        val chosenEdges = mutableListOf<IndirectBridgeEdge>()
        val missingIds = linkedSetOf<String>()
        candidateEdges.sortedBy { it.stepCount }.forEach { edge ->
            val ca = componentOf[edge.fromPersonId] ?: return@forEach
            val cb = componentOf[edge.toPersonId] ?: return@forEach
            val ra = find(ca)
            val rb = find(cb)
            if (ra != rb) {
                parent[rb] = ra
                chosenEdges.add(edge)
                missingIds.addAll(edge.intermediatePersonIds)
            }
        }

        return BranchBridgeAnalysis(
            indirectEdges = chosenEdges,
            missingBridgePersonIds = missingIds.toList()
        )
    }

    /**
     * Multi-component BFS that assigns generational levels across ALL connected components
     * (never collapsing separate subgraphs onto level 0), incorporating indirect bridge deltas
     * when viewing an isolated branch.
     */
    fun computeGenerationLevels(
        persons: List<Person>,
        relationships: List<Relationship>,
        referencePersonId: String?,
        bridgeEdges: List<IndirectBridgeEdge> = emptyList(),
    ): Map<String, Int> {
        val levels = mutableMapOf<String, Int>()
        if (persons.isEmpty()) return levels

        val orderedStarts = buildList {
            referencePersonId?.let { refId ->
                if (persons.any { it.id == refId }) add(refId)
            }
            persons.forEach { p ->
                if (p.id != referencePersonId) add(p.id)
            }
        }

        data class Neighbor(val id: String, val delta: Int)
        val personIds = persons.map { it.id }.toSet()
        val adj = mutableMapOf<String, MutableList<Neighbor>>()
        relationships.forEach { rel ->
            if (rel.personAId !in personIds || rel.personBId !in personIds) return@forEach
            val (fwd, bwd) = when (rel.typeEnum) {
                RelationshipType.PARENT_CHILD -> 1 to -1
                RelationshipType.PARTNERSHIP,
                RelationshipType.SIBLING_FALLBACK,
                RelationshipType.CUSTOM,
                RelationshipType.GUARDIANSHIP -> 0 to 0
            }
            adj.getOrPut(rel.personAId) { mutableListOf() }.add(Neighbor(rel.personBId, fwd))
            adj.getOrPut(rel.personBId) { mutableListOf() }.add(Neighbor(rel.personAId, bwd))
        }
        bridgeEdges.forEach { b ->
            if (b.fromPersonId in personIds && b.toPersonId in personIds) {
                adj.getOrPut(b.fromPersonId) { mutableListOf() }.add(Neighbor(b.toPersonId, b.generationDelta))
                adj.getOrPut(b.toPersonId) { mutableListOf() }.add(Neighbor(b.fromPersonId, -b.generationDelta))
            }
        }

        orderedStarts.forEach { rootId ->
            if (rootId in levels) return@forEach
            val componentLevels = mutableMapOf<String, Int>()
            componentLevels[rootId] = 0
            val queue = ArrayDeque<String>().apply { add(rootId) }
            while (queue.isNotEmpty()) {
                val curr = queue.removeFirst()
                val lvl = componentLevels[curr] ?: 0
                adj[curr].orEmpty().forEach { nxt ->
                    if (nxt.id !in componentLevels && nxt.id !in levels) {
                        componentLevels[nxt.id] = lvl + nxt.delta
                        queue.add(nxt.id)
                    }
                }
            }
            // Align unreferenced secondary components so their topmost ancestor starts cleanly at min level
            if (rootId != referencePersonId && componentLevels.isNotEmpty()) {
                val minCompLevel = componentLevels.values.minOrNull() ?: 0
                val minExistingLevel = levels.values.minOrNull() ?: 0
                val shift = minExistingLevel - minCompLevel
                componentLevels.forEach { (id, lvl) -> levels[id] = lvl + shift }
            } else {
                levels.putAll(componentLevels)
            }
        }
        return levels
    }

    /**
     * Sorts units within a generation row by average parent/connected X barycenter from previously
     * placed rows, then child birthOrderRank (#1, #2...), then fullName.
     */
    fun sortRowUnitsForNeatTree(
        rowUnits: List<FamilyDisplayUnit>,
        placedUnitX: Map<String, Float>,
        relationships: List<Relationship>,
        unitIdByPersonId: Map<String, String>,
        referencePersonId: String?,
    ): List<FamilyDisplayUnit> {
        fun minBirthOrder(unit: FamilyDisplayUnit): Long {
            val ranks = unit.members.mapNotNull { it.birthOrderRank.takeIf { r -> r > 0L } }
            return ranks.minOrNull() ?: Long.MAX_VALUE
        }

        fun barycenterX(unit: FamilyDisplayUnit): Float {
            val memberSet = unit.members.map { it.id }.toSet()
            val parentXs = mutableListOf<Float>()
            relationships.forEach { rel ->
                if (rel.typeEnum == RelationshipType.PARENT_CHILD && rel.personBId in memberSet) {
                    val parentUnitId = unitIdByPersonId[rel.personAId]
                    val px = parentUnitId?.let { placedUnitX[it] }
                    if (px != null) parentXs.add(px)
                } else if (rel.typeEnum != RelationshipType.PARENT_CHILD) {
                    val otherId = when {
                        rel.personAId in memberSet && rel.personBId !in memberSet -> rel.personBId
                        rel.personBId in memberSet && rel.personAId !in memberSet -> rel.personAId
                        else -> null
                    }
                    val ox = otherId?.let { unitIdByPersonId[it] }?.let { placedUnitX[it] }
                    if (ox != null) parentXs.add(ox)
                }
            }
            return if (parentXs.isNotEmpty()) parentXs.average().toFloat() else Float.MAX_VALUE
        }

        return rowUnits.sortedWith(
            compareBy<FamilyDisplayUnit>(
                { barycenterX(it) },
                { if (referencePersonId != null && it.members.any { m -> m.id == referencePersonId }) 0 else 1 },
                { minBirthOrder(it) },
                { it.members.firstOrNull()?.fullName?.lowercase().orEmpty() }
            )
        )
    }
}
