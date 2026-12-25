package com.example.domain.engine

import com.example.domain.model.FamilyTree
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType

/**
 * Resolves repeated/duplicate names across the workspace:
 * 1. If repeated people belong to distinct family trees/branches, appends the distinguishing
 *    family/branch name in parentheses, e.g. "Ramaswamy (Paternal Family)".
 * 2. If they belong to the same family/branch (or branches don't distinguish them), appends the
 *    wife/husband (spouse) name in parentheses, e.g. "Ramaswamy (Lakshmi)".
 * 3. Falls back cleanly to parent/nickname/birth-order qualifiers if unmarried or still tied.
 */
object PersonDisambiguationHelper {

    fun buildDisplayNameMap(
        persons: List<Person>,
        relationships: List<Relationship>,
        trees: List<FamilyTree>,
    ): Map<String, String> {
        if (persons.isEmpty()) return emptyMap()

        val personById = persons.associateBy { it.id }
        val activeTrees = trees.filter { !it.archived }

        // Precompute primary spouse name for each person (prefer active marriage, then any partnership)
        val spouseNameByPersonId = mutableMapOf<String, String>()
        val partnerships = relationships.filter { it.typeEnum == RelationshipType.PARTNERSHIP }
            .sortedByDescending { CoupleGroupingHelper.isActiveMarriage(it) }
        for (rel in partnerships) {
            if (rel.personAId !in spouseNameByPersonId) {
                personById[rel.personBId]?.fullName?.takeIf { it.isNotBlank() }?.let {
                    spouseNameByPersonId[rel.personAId] = it
                }
            }
            if (rel.personBId !in spouseNameByPersonId) {
                personById[rel.personAId]?.fullName?.takeIf { it.isNotBlank() }?.let {
                    spouseNameByPersonId[rel.personBId] = it
                }
            }
        }

        // Precompute parent summary for unmarried tie-breaking
        val parentNamesByPersonId = mutableMapOf<String, String>()
        relationships.filter { it.typeEnum == RelationshipType.PARENT_CHILD }.forEach { rel ->
            if (rel.personBId !in parentNamesByPersonId) {
                personById[rel.personAId]?.fullName?.takeIf { it.isNotBlank() }?.let {
                    parentNamesByPersonId[rel.personBId] = it
                }
            }
        }

        val groupsByNormalizedName = persons.groupBy { it.fullName.trim().lowercase() }
        val result = LinkedHashMap<String, String>(persons.size)

        groupsByNormalizedName.values.forEach { group ->
            if (group.size <= 1) {
                group.forEach { p -> result[p.id] = p.fullName }
                return@forEach
            }

            // Trees containing each member of the repeated-name group
            val treesByPerson: Map<String, List<FamilyTree>> = group.associate { p ->
                p.id to activeTrees.filter { p.id in it.personIds }
            }
            // Trees shared by ALL members of this duplicate group are NOT distinguishing on their own
            val commonTreeIds = group
                .map { p -> treesByPerson[p.id].orEmpty().map { it.id }.toSet() }
                .reduceOrNull { acc, set -> acc intersect set }
                ?: emptySet()

            val distinguishingTreeByPerson: Map<String, String?> = group.associate { p ->
                val uniqueTree = treesByPerson[p.id]
                    .orEmpty()
                    .firstOrNull { it.id !in commonTreeIds }
                p.id to uniqueTree?.treeName?.takeIf { it.isNotBlank() }
            }

            // Check whether distinct family/branch names genuinely separate members of the group
            val treeLabels = group.mapNotNull { distinguishingTreeByPerson[it.id]?.lowercase() }
            val treesSeparateGroup = treeLabels.size == group.size && treeLabels.toSet().size == group.size

            // Build candidate disambiguated names
            val candidates = group.associate { p ->
                val spouseName = spouseNameByPersonId[p.id]
                val branchName = distinguishingTreeByPerson[p.id]
                val qualifier = when {
                    treesSeparateGroup && branchName != null -> branchName
                    !spouseName.isNullOrBlank() -> spouseName
                    !branchName.isNullOrBlank() -> branchName
                    !parentNamesByPersonId[p.id].isNullOrBlank() -> "child of ${parentNamesByPersonId[p.id]}"
                    p.nickname.isNotBlank() -> "\"${p.nickname}\""
                    p.birthOrderRank > 0L -> "#${p.birthOrderRank}"
                    p.birthDate.isNotBlank() -> DateFormatHelper.extractYear(p.birthDate)?.toString() ?: p.birthDate.take(4)
                    else -> null
                }
                p.id to if (qualifier != null) "${p.fullName} ($qualifier)" else p.fullName
            }.toMutableMap()

            // Secondary pass: if any two candidates still collide (e.g. same branch & same spouse or no spouse),
            // append spouse / parent / birth order / city / short index so every entry is distinct.
            val counts = candidates.values.groupingBy { it }.eachCount()
            group.forEachIndexed { idx, p ->
                val currentLabel = candidates[p.id] ?: p.fullName
                if ((counts[currentLabel] ?: 0) > 1) {
                    val extra = listOfNotNull(
                        spouseNameByPersonId[p.id]?.takeIf { !currentLabel.contains(it, ignoreCase = true) },
                        distinguishingTreeByPerson[p.id]?.takeIf { !currentLabel.contains(it, ignoreCase = true) },
                        parentNamesByPersonId[p.id]?.let { "child of $it" }?.takeIf { !currentLabel.contains(it, ignoreCase = true) },
                        p.nickname.takeIf { it.isNotBlank() },
                        p.city.takeIf { it.isNotBlank() },
                        p.birthOrderRank.takeIf { it > 0L }?.let { "#$it" }
                    ).firstOrNull() ?: "#${idx + 1}"
                    candidates[p.id] = "$currentLabel [$extra]"
                }
            }

            result.putAll(candidates)
        }

        return result
    }
}
