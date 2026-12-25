package com.example.domain.engine

import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType

/**
 * Deterministic generation-level & row-ordering engine for Traditional Tree layouts.
 *
 * Fixes three structural issues:
 * 1. Prioritizes real structural kinship edges (PARENT_CHILD, PARTNERSHIP, SIBLING_FALLBACK)
 *    before secondary links (GUARDIANSHIP, CUSTOM), so custom edges never flatten true parent->child rows.
 * 2. Lays out disconnected branches/components hierarchically instead of dumping them all onto row 0.
 * 3. Orders display units within each generation row using a parent barycenter heuristic to minimize
 *    crossed branch lines.
 */
object FamilyGraphLayoutHelper {

    fun computeGenerationLevels(
        persons: List<Person>,
        relationships: List<Relationship>,
        referencePersonId: String?,
    ): Map<String, Int> {
        val levels = mutableMapOf<String, Int>()
        if (persons.isEmpty()) return levels

        val personIds = persons.map { it.id }.toSet()
        val structuralRels = relationships.filter {
            it.personAId in personIds &&
                it.personBId in personIds &&
                it.personAId != it.personBId &&
                (it.typeEnum == RelationshipType.PARENT_CHILD ||
                    it.typeEnum == RelationshipType.PARTNERSHIP ||
                    it.typeEnum == RelationshipType.SIBLING_FALLBACK)
        }
        val secondaryRels = relationships.filter {
            it.personAId in personIds &&
                it.personBId in personIds &&
                it.personAId != it.personBId &&
                (it.typeEnum == RelationshipType.GUARDIANSHIP ||
                    it.typeEnum == RelationshipType.CUSTOM)
        }

        // Pre-index structural adjacency once so BFS runs in O(V + E) instead of scanning all edges per node.
        val structuralNeighbors = HashMap<String, MutableList<Pair<String, Int>>>(persons.size)
        val hasParents = HashSet<String>()
        val hasChildren = HashSet<String>()
        structuralRels.forEach { rel ->
            when (rel.typeEnum) {
                RelationshipType.PARENT_CHILD -> {
                    hasParents.add(rel.personBId)
                    hasChildren.add(rel.personAId)
                    structuralNeighbors.getOrPut(rel.personAId) { mutableListOf() }.add(rel.personBId to 1)
                    structuralNeighbors.getOrPut(rel.personBId) { mutableListOf() }.add(rel.personAId to -1)
                }
                RelationshipType.PARTNERSHIP, RelationshipType.SIBLING_FALLBACK -> {
                    structuralNeighbors.getOrPut(rel.personAId) { mutableListOf() }.add(rel.personBId to 0)
                    structuralNeighbors.getOrPut(rel.personBId) { mutableListOf() }.add(rel.personAId to 0)
                }
                else -> Unit
            }
        }

        fun bfsStructuralComponent(seedId: String, seedLevel: Int): Map<String, Int> {
            val local = mutableMapOf(seedId to seedLevel)
            val queue = ArrayDeque<String>().apply { add(seedId) }
            while (queue.isNotEmpty()) {
                val curr = queue.removeFirst()
                val lvl = local[curr] ?: seedLevel
                structuralNeighbors[curr].orEmpty().forEach { (nextId, delta) ->
                    if (nextId !in local && nextId !in levels) {
                        local[nextId] = lvl + delta
                        queue.add(nextId)
                    }
                }
            }
            return local
        }

        // 1. Primary component anchored on referencePersonId (or eldest root if ref null)
        val primaryStart = referencePersonId?.takeIf { it in personIds }
            ?: persons.firstOrNull { it.id !in hasParents && it.id in hasChildren }?.id
            ?: persons.first().id
        levels.putAll(bfsStructuralComponent(primaryStart, 0))

        // 2. Any components connected only via GUARDIANSHIP / CUSTOM expand from visited neighbors
        var expandedBridge = true
        while (expandedBridge) {
            expandedBridge = false
            for (rel in secondaryRels) {
                val deltaAtoB = if (rel.typeEnum == RelationshipType.GUARDIANSHIP) 1 else 0
                if (rel.personAId in levels && rel.personBId !in levels) {
                    val anchorLvl = (levels[rel.personAId] ?: 0) + deltaAtoB
                    levels.putAll(bfsStructuralComponent(rel.personBId, anchorLvl))
                    expandedBridge = true
                } else if (rel.personBId in levels && rel.personAId !in levels) {
                    val anchorLvl = (levels[rel.personBId] ?: 0) - deltaAtoB
                    levels.putAll(bfsStructuralComponent(rel.personAId, anchorLvl))
                    expandedBridge = true
                }
            }
        }

        // 3. Disconnected structural components preserve their own top-to-bottom generations
        val mainMinLevel = levels.values.minOrNull() ?: 0
        for (p in persons) {
            if (p.id in levels) continue
            val seed = bfsStructuralComponent(p.id, 0)
            val topInComponent = seed.keys
                .firstOrNull { it !in hasParents && it in hasChildren }
                ?: p.id
            val comp = if (topInComponent == p.id) seed else bfsStructuralComponent(topInComponent, 0)
            val compMin = comp.values.minOrNull() ?: 0
            val compMax = comp.values.maxOrNull() ?: 0
            val targetTop = if (compMax - compMin >= 1 && mainMinLevel < 0) mainMinLevel else 0
            val shift = targetTop - compMin
            comp.forEach { (id, l) -> levels[id] = l + shift }
        }

        persons.forEach { if (it.id !in levels) levels[it.id] = 0 }
        return levels
    }

    private fun unitRepresentativePerson(
        unit: FamilyDisplayUnit,
        upperPersonIds: Set<String>,
        parentsByChild: Map<String, Set<String>>,
    ): Person = when (unit) {
        is FamilyDisplayUnit.Single -> unit.person
        is FamilyDisplayUnit.FamilyBlock -> {
            if (upperPersonIds.isNotEmpty()) {
                val branchChild = unit.members.firstOrNull { member ->
                    parentsByChild[member.id]?.any { it in upperPersonIds } == true
                }
                if (branchChild != null) return branchChild
            }
            if (unit.blockKind == FamilyBlockKind.SIBLING_HOUSEHOLD) {
                CoupleGroupingHelper.sortSiblingsByBirthOrder(unit.members).firstOrNull() ?: unit.headPartnerA
            } else {
                unit.headPartnerA
            }
        }
    }

    private fun sortUnitsInRowByBirthOrder(
        units: List<FamilyDisplayUnit>,
        upperPersonIds: Set<String>,
        parentsByChild: Map<String, Set<String>>,
        originalOrder: Map<String, Int>,
    ): List<FamilyDisplayUnit> {
        if (units.size <= 1) return units
        val fallbackByUnit = units.associateWith { originalOrder[it.unitId] ?: Int.MAX_VALUE }
        return CoupleGroupingHelper.sortByPersonBirthOrder(
            items = units,
            personSelector = { unit -> unitRepresentativePerson(unit, upperPersonIds, parentsByChild) },
            fallbackIndexByItem = fallbackByUnit
        )
    }

    /**
     * Groups display units into sorted generation rows, ordering units inside each row
     * by the average X-slot of connected upper-row units (barycenter) to reduce line crossings,
     * and strictly sorting units sharing the same parent alignment from first-born to last-born left-to-right.
     */
    fun buildOrderedGenerationRows(
        displayUnits: List<FamilyDisplayUnit>,
        relationships: List<Relationship>,
        levels: Map<String, Int>,
    ): List<Pair<Int, List<FamilyDisplayUnit>>> {
        if (displayUnits.isEmpty()) return emptyList()

        val unitIdByPersonId = buildMap {
            displayUnits.forEach { unit ->
                unit.members.forEach { put(it.id, unit.unitId) }
            }
        }
        val originalOrder = displayUnits.mapIndexed { idx, u -> u.unitId to idx }.toMap()

        val rawByLevel = displayUnits.groupBy { unit ->
            when (unit) {
                is FamilyDisplayUnit.Single -> levels[unit.person.id] ?: 0
                is FamilyDisplayUnit.FamilyBlock -> {
                    val aLevel = levels[unit.headPartnerA.id] ?: 0
                    val bLevel = unit.headPartnerB?.let { levels[it.id] }
                    if (bLevel != null) minOf(aLevel, bLevel) else aLevel
                }
            }
        }.toSortedMap()

        val neighborsByUnit = mutableMapOf<String, MutableSet<String>>()
        val parentsByChild = mutableMapOf<String, MutableSet<String>>()
        relationships.forEach { rel ->
            if (rel.typeEnum == RelationshipType.PARENT_CHILD) {
                parentsByChild.getOrPut(rel.personBId) { mutableSetOf() }.add(rel.personAId)
            }
            val uA = unitIdByPersonId[rel.personAId] ?: return@forEach
            val uB = unitIdByPersonId[rel.personBId] ?: return@forEach
            if (uA != uB) {
                neighborsByUnit.getOrPut(uA) { mutableSetOf() }.add(uB)
                neighborsByUnit.getOrPut(uB) { mutableSetOf() }.add(uA)
            }
        }

        val placedXSlot = mutableMapOf<String, Double>()
        val placedPersonIds = mutableSetOf<String>()
        val result = mutableListOf<Pair<Int, List<FamilyDisplayUnit>>>()

        rawByLevel.forEach { (lvl, rowUnits) ->
            val ordered = if (placedXSlot.isEmpty()) {
                sortUnitsInRowByBirthOrder(
                    units = rowUnits,
                    upperPersonIds = emptySet(),
                    parentsByChild = parentsByChild,
                    originalOrder = originalOrder
                )
            } else {
                val connectedBuckets = sortedMapOf<Double, MutableList<FamilyDisplayUnit>>()
                val unconnectedUnits = mutableListOf<FamilyDisplayUnit>()

                rowUnits.forEach { unit ->
                    val upperPositions = neighborsByUnit[unit.unitId]
                        .orEmpty()
                        .mapNotNull { placedXSlot[it] }
                    if (upperPositions.isNotEmpty()) {
                        val avg = (upperPositions.average() * 10_000.0).toLong() / 10_000.0
                        connectedBuckets.getOrPut(avg) { mutableListOf() }.add(unit)
                    } else {
                        unconnectedUnits.add(unit)
                    }
                }

                buildList {
                    connectedBuckets.values.forEach { bucket ->
                        addAll(
                            sortUnitsInRowByBirthOrder(
                                units = bucket,
                                upperPersonIds = placedPersonIds,
                                parentsByChild = parentsByChild,
                                originalOrder = originalOrder
                            )
                        )
                    }
                    if (unconnectedUnits.isNotEmpty()) {
                        addAll(
                            sortUnitsInRowByBirthOrder(
                                units = unconnectedUnits,
                                upperPersonIds = emptySet(),
                                parentsByChild = parentsByChild,
                                originalOrder = originalOrder
                            )
                        )
                    }
                }
            }
            ordered.forEachIndexed { idx, unit ->
                placedXSlot[unit.unitId] = idx.toDouble()
                unit.members.forEach { placedPersonIds.add(it.id) }
            }
            result.add(lvl to ordered)
        }

        return result
    }

    /**
     * Wraps completely unconnected (isolated) display units into balanced multi-row block grids
     * (at most [maxIsolatedPerRow] blocks per visual row) while keeping all connected generation
     * rows untouched. Used when displaying friends / custom distant relatives with "No Direct Connection".
     */
    fun buildBlockAwareRows(
        displayUnits: List<FamilyDisplayUnit>,
        relationships: List<Relationship>,
        levels: Map<String, Int>,
        maxIsolatedPerRow: Int = 3,
    ): List<List<FamilyDisplayUnit>> {
        val baseRows = buildOrderedGenerationRows(displayUnits, relationships, levels)
        if (baseRows.isEmpty()) return emptyList()

        val unitIdByPersonId = buildMap {
            displayUnits.forEach { unit ->
                unit.members.forEach { put(it.id, unit.unitId) }
            }
        }
        val connectedUnitIds = mutableSetOf<String>()
        relationships.forEach { rel ->
            val uA = unitIdByPersonId[rel.personAId] ?: return@forEach
            val uB = unitIdByPersonId[rel.personBId] ?: return@forEach
            if (uA != uB) {
                connectedUnitIds.add(uA)
                connectedUnitIds.add(uB)
            }
        }

        val visualRows = mutableListOf<List<FamilyDisplayUnit>>()
        val isolatedPool = mutableListOf<FamilyDisplayUnit>()

        baseRows.forEach { (_, rowUnits) ->
            val connected = rowUnits.filter { it.unitId in connectedUnitIds }
            val isolated = rowUnits.filter { it.unitId !in connectedUnitIds }
            if (connected.isNotEmpty()) {
                visualRows.add(connected)
            }
            isolatedPool.addAll(isolated)
        }

        if (isolatedPool.isNotEmpty()) {
            val safeMax = maxIsolatedPerRow.coerceAtLeast(1)
            if (isolatedPool.size <= safeMax) {
                visualRows.add(isolatedPool)
            } else {
                val chunkSize = if (isolatedPool.size == 4) 2 else safeMax
                isolatedPool.chunked(chunkSize).forEach { chunk ->
                    visualRows.add(chunk)
                }
            }
        }

        return visualRows
    }

    data class BlockAroundPlan(
        val useRadialAroundMain: Boolean,
        val centerUnit: FamilyDisplayUnit?,
        val surroundingUnits: List<FamilyDisplayUnit>,
        val connectedGenerationRows: List<List<FamilyDisplayUnit>>,
        val isolatedUnits: List<FamilyDisplayUnit>,
    )

    /**
     * Picks the primary anchor block: highest number of cross-unit connections,
     * breaking ties by whether the unit contains [referencePersonId], then input order.
     */
    fun selectMainConnectedUnit(
        displayUnits: List<FamilyDisplayUnit>,
        relationships: List<Relationship>,
        referencePersonId: String?,
    ): FamilyDisplayUnit? {
        if (displayUnits.isEmpty()) return null
        val unitIdByPersonId = buildMap {
            displayUnits.forEach { unit ->
                unit.members.forEach { put(it.id, unit.unitId) }
            }
        }
        val degreeByUnitId = mutableMapOf<String, Int>()
        relationships.forEach { rel ->
            val uA = unitIdByPersonId[rel.personAId] ?: return@forEach
            val uB = unitIdByPersonId[rel.personBId] ?: return@forEach
            if (uA != uB) {
                degreeByUnitId[uA] = (degreeByUnitId[uA] ?: 0) + 1
                degreeByUnitId[uB] = (degreeByUnitId[uB] ?: 0) + 1
            }
        }
        val containsRef: (FamilyDisplayUnit) -> Boolean = { unit ->
            referencePersonId != null && unit.members.any { it.id == referencePersonId }
        }
        return displayUnits.maxWithOrNull(
            compareBy<FamilyDisplayUnit>(
                { degreeByUnitId[it.unitId] ?: 0 },
                { if (containsRef(it)) 1 else 0 },
                { -displayUnits.indexOf(it) }
            )
        )
    }

    /**
     * Plans a neat "blocks around the main connected one" arrangement:
     * - When the connected graph spans <= 1 generation level (e.g., friends/colleagues/custom links
     *   or isolated blocks), uses a centered radial plan with the main connected unit at the center
     *   and all remaining blocks arranged symmetrically around it in first-born to last-born order.
     * - When the connected graph spans >= 2 vertical generations, preserves the top-to-bottom tree
     *   rows for connected units and separates isolated blocks to flank the connected tree cleanly.
     */
    fun buildAroundMainLayoutPlan(
        displayUnits: List<FamilyDisplayUnit>,
        relationships: List<Relationship>,
        levels: Map<String, Int>,
        referencePersonId: String?,
    ): BlockAroundPlan {
        if (displayUnits.isEmpty()) {
            return BlockAroundPlan(
                useRadialAroundMain = false,
                centerUnit = null,
                surroundingUnits = emptyList(),
                connectedGenerationRows = emptyList(),
                isolatedUnits = emptyList()
            )
        }
        val originalOrder = displayUnits.mapIndexed { idx, u -> u.unitId to idx }.toMap()
        val baseRows = buildOrderedGenerationRows(displayUnits, relationships, levels)
        val unitIdByPersonId = buildMap {
            displayUnits.forEach { unit ->
                unit.members.forEach { put(it.id, unit.unitId) }
            }
        }
        val connectedUnitIds = mutableSetOf<String>()
        relationships.forEach { rel ->
            val uA = unitIdByPersonId[rel.personAId] ?: return@forEach
            val uB = unitIdByPersonId[rel.personBId] ?: return@forEach
            if (uA != uB) {
                connectedUnitIds.add(uA)
                connectedUnitIds.add(uB)
            }
        }

        val connectedRows = mutableListOf<List<FamilyDisplayUnit>>()
        val isolatedPool = mutableListOf<FamilyDisplayUnit>()
        baseRows.forEach { (_, rowUnits) ->
            val connected = rowUnits.filter { it.unitId in connectedUnitIds }
            val isolated = rowUnits.filter { it.unitId !in connectedUnitIds }
            if (connected.isNotEmpty()) connectedRows.add(connected)
            isolatedPool.addAll(isolated)
        }

        val sortedIsolated = sortUnitsInRowByBirthOrder(
            units = isolatedPool,
            upperPersonIds = emptySet(),
            parentsByChild = emptyMap(),
            originalOrder = originalOrder
        )

        val mainUnit = selectMainConnectedUnit(displayUnits, relationships, referencePersonId)
        val useRadial = connectedRows.size <= 1
        val surrounding = if (useRadial && mainUnit != null) {
            sortUnitsInRowByBirthOrder(
                units = displayUnits.filter { it.unitId != mainUnit.unitId },
                upperPersonIds = emptySet(),
                parentsByChild = emptyMap(),
                originalOrder = originalOrder
            )
        } else {
            emptyList()
        }

        return BlockAroundPlan(
            useRadialAroundMain = useRadial,
            centerUnit = mainUnit,
            surroundingUnits = surrounding,
            connectedGenerationRows = connectedRows,
            isolatedUnits = sortedIsolated
        )
    }
}

