package com.example.domain.engine

import com.example.domain.model.BiologicalStatus
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType

data class PlannedAutoEdge(
    val personAId: String,
    val personBId: String,
    val type: RelationshipType,
    val biologicalStatus: BiologicalStatus,
)

data class SiblingAutoLinkPlan(
    val extraEdges: List<PlannedAutoEdge>,
    val includePrimaryEdge: Boolean,
)

/**
 * Automatically expands sibling and parent-child additions so creating a sibling
 * links directly to known parents and propagates across sibling groups.
 */
object SiblingAutoLinkPlanner {

    fun planAutoLinks(
        existingRelationships: List<Relationship>,
        personAId: String,
        personBId: String,
        type: RelationshipType,
        biologicalStatus: BiologicalStatus,
    ): SiblingAutoLinkPlan {
        if (personAId == personBId) {
            return SiblingAutoLinkPlan(emptyList(), includePrimaryEdge = false)
        }

        val planned = mutableListOf<PlannedAutoEdge>()
        val workingRels = existingRelationships.toMutableList()

        fun hasParentChild(parentId: String, childId: String): Boolean =
            workingRels.any {
                it.typeEnum == RelationshipType.PARENT_CHILD &&
                    it.personAId == parentId &&
                    it.personBId == childId
            }

        fun hasFallbackSibling(id1: String, id2: String): Boolean =
            workingRels.any {
                it.typeEnum == RelationshipType.SIBLING_FALLBACK &&
                    ((it.personAId == id1 && it.personBId == id2) ||
                        (it.personAId == id2 && it.personBId == id1))
            }

        fun addPlannedEdge(aId: String, bId: String, edgeType: RelationshipType, bio: BiologicalStatus) {
            if (aId == bId) return
            if (edgeType == RelationshipType.PARENT_CHILD) {
                if (hasParentChild(aId, bId)) return
                if (RelationshipGraphEngine.wouldCreateParentCycle(workingRels, aId, bId)) return
            } else if (edgeType == RelationshipType.SIBLING_FALLBACK) {
                if (hasFallbackSibling(aId, bId)) return
            }
            val edge = PlannedAutoEdge(aId, bId, edgeType, bio)
            planned.add(edge)
            workingRels.add(
                Relationship(
                    id = "planned_${planned.size}",
                    personAId = aId,
                    personBId = bId,
                    relationshipType = edgeType.name,
                    biologicalStatus = bio.name
                )
            )
        }

        fun effectiveBio(primary: BiologicalStatus, fallback: BiologicalStatus): BiologicalStatus =
            if (primary != BiologicalStatus.UNKNOWN) primary else fallback

        fun parentIdsOf(personId: String): Set<String> =
            workingRels.filter {
                it.typeEnum == RelationshipType.PARENT_CHILD && it.personBId == personId
            }.map { it.personAId }.toSet()

        fun fallbackSiblingsOf(personId: String): List<Pair<String, BiologicalStatus>> =
            existingRelationships.mapNotNull { rel ->
                if (rel.typeEnum != RelationshipType.SIBLING_FALLBACK) return@mapNotNull null
                when (personId) {
                    rel.personAId -> rel.personBId to rel.bioEnum
                    rel.personBId -> rel.personAId to rel.bioEnum
                    else -> null
                }
            }

        return when (type) {
            RelationshipType.SIBLING_FALLBACK -> {
                val parentsOfA = existingRelationships.filter {
                    it.typeEnum == RelationshipType.PARENT_CHILD && it.personBId == personAId
                }
                val parentsOfB = existingRelationships.filter {
                    it.typeEnum == RelationshipType.PARENT_CHILD && it.personBId == personBId
                }
                val fallbackSibsA = fallbackSiblingsOf(personAId)
                val fallbackSibsB = fallbackSiblingsOf(personBId)

                if (biologicalStatus != BiologicalStatus.STEP) {
                    // Connect personB (and non-step fallback siblings) to personA's parents
                    for (pEdge in parentsOfA) {
                        if (pEdge.bioEnum == BiologicalStatus.STEP) continue
                        val linkBio = effectiveBio(biologicalStatus, pEdge.bioEnum)
                        addPlannedEdge(pEdge.personAId, personBId, RelationshipType.PARENT_CHILD, linkBio)
                        for ((sibId, sibBio) in fallbackSibsA + fallbackSibsB) {
                            if (sibBio != BiologicalStatus.STEP && sibId != personAId && sibId != personBId) {
                                addPlannedEdge(pEdge.personAId, sibId, RelationshipType.PARENT_CHILD, effectiveBio(sibBio, pEdge.bioEnum))
                            }
                        }
                    }
                    // Connect personA (and non-step fallback siblings) to personB's parents
                    for (pEdge in parentsOfB) {
                        if (pEdge.bioEnum == BiologicalStatus.STEP) continue
                        val linkBio = effectiveBio(biologicalStatus, pEdge.bioEnum)
                        addPlannedEdge(pEdge.personAId, personAId, RelationshipType.PARENT_CHILD, linkBio)
                        for ((sibId, sibBio) in fallbackSibsA + fallbackSibsB) {
                            if (sibBio != BiologicalStatus.STEP && sibId != personAId && sibId != personBId) {
                                addPlannedEdge(pEdge.personAId, sibId, RelationshipType.PARENT_CHILD, effectiveBio(sibBio, pEdge.bioEnum))
                            }
                        }
                    }
                }

                val shareParentsNow = parentIdsOf(personAId).intersect(parentIdsOf(personBId)).isNotEmpty()
                if (!shareParentsNow) {
                    // Parents unknown (or step-sibling): keep direct sibling link and propagate across fallback siblings
                    if (biologicalStatus != BiologicalStatus.STEP) {
                        for ((sibId, sibBio) in fallbackSibsA) {
                            if (sibBio != BiologicalStatus.STEP && sibId != personBId) {
                                addPlannedEdge(sibId, personBId, RelationshipType.SIBLING_FALLBACK, effectiveBio(biologicalStatus, sibBio))
                            }
                        }
                        for ((sibId, sibBio) in fallbackSibsB) {
                            if (sibBio != BiologicalStatus.STEP && sibId != personAId) {
                                addPlannedEdge(sibId, personAId, RelationshipType.SIBLING_FALLBACK, effectiveBio(biologicalStatus, sibBio))
                            }
                        }
                    }
                    SiblingAutoLinkPlan(
                        extraEdges = planned,
                        includePrimaryEdge = !hasFallbackSibling(personAId, personBId)
                    )
                } else {
                    // Canonical PARENT_CHILD edges now link them cleanly to parents & all extended relations
                    SiblingAutoLinkPlan(
                        extraEdges = planned,
                        includePrimaryEdge = false
                    )
                }
            }

            RelationshipType.PARENT_CHILD -> {
                // When adding a parent to a person who already has fallback siblings, link that parent to the siblings too
                if (biologicalStatus != BiologicalStatus.STEP) {
                    val existingFallbackSibs = fallbackSiblingsOf(personBId)
                    for ((sibId, sibBio) in existingFallbackSibs) {
                        if (sibBio != BiologicalStatus.STEP) {
                            addPlannedEdge(personAId, sibId, RelationshipType.PARENT_CHILD, effectiveBio(biologicalStatus, sibBio))
                        }
                    }
                }
                SiblingAutoLinkPlan(
                    extraEdges = planned,
                    includePrimaryEdge = !hasParentChild(personAId, personBId)
                )
            }

            else -> SiblingAutoLinkPlan(emptyList(), includePrimaryEdge = true)
        }
    }
}
