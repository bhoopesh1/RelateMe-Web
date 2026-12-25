package com.example

import com.example.domain.engine.RelationshipGraphEngine
import com.example.domain.engine.SiblingAutoLinkPlanner
import com.example.domain.model.BiologicalStatus
import com.example.domain.model.Gender
import com.example.domain.model.KinshipKey
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SiblingAutoLinkTest {

    @Test
    fun `creating sibling when parents exist auto-links to both parents and extended relatives`() {
        val grandpa = Person(id = "gp", fullName = "Sundaram", gender = Gender.MALE.name)
        val father = Person(id = "f", fullName = "Ramesh", gender = Gender.MALE.name, birthDate = "1966")
        val mother = Person(id = "m", fullName = "Lakshmi", gender = Gender.FEMALE.name)
        val self = Person(id = "self", fullName = "Karthik", gender = Gender.MALE.name, birthDate = "1995")
        val uncle = Person(id = "u", fullName = "Suresh", gender = Gender.MALE.name, birthDate = "1962")
        val newSister = Person(id = "sis", fullName = "Neha", gender = Gender.FEMALE.name, birthDate = "1998")

        val baseRels = listOf(
            Relationship(id = "r1", personAId = grandpa.id, personBId = father.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "r2", personAId = grandpa.id, personBId = uncle.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "r3", personAId = father.id, personBId = self.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "r4", personAId = mother.id, personBId = self.id, relationshipType = RelationshipType.PARENT_CHILD.name)
        )

        val plan = SiblingAutoLinkPlanner.planAutoLinks(
            existingRelationships = baseRels,
            personAId = self.id,
            personBId = newSister.id,
            type = RelationshipType.SIBLING_FALLBACK,
            biologicalStatus = BiologicalStatus.BIOLOGICAL
        )

        assertFalse(plan.includePrimaryEdge)
        assertEquals(2, plan.extraEdges.size)
        assertTrue(plan.extraEdges.any { it.personAId == father.id && it.personBId == newSister.id && it.type == RelationshipType.PARENT_CHILD })
        assertTrue(plan.extraEdges.any { it.personAId == mother.id && it.personBId == newSister.id && it.type == RelationshipType.PARENT_CHILD })

        val updatedRels = baseRels + plan.extraEdges.mapIndexed { i, e ->
            Relationship(id = "auto_$i", personAId = e.personAId, personBId = e.personBId, relationshipType = e.type.name, biologicalStatus = e.biologicalStatus.name)
        }
        val allPersons = listOf(grandpa, father, mother, self, uncle, newSister)

        val sisToFather = RelationshipGraphEngine.findAllRelationships(newSister.id, father.id, allPersons, updatedRels)
        val sisToGrandpa = RelationshipGraphEngine.findAllRelationships(newSister.id, grandpa.id, allPersons, updatedRels)
        val sisToUncle = RelationshipGraphEngine.findAllRelationships(newSister.id, uncle.id, allPersons, updatedRels)
        val sisToSelf = RelationshipGraphEngine.findAllRelationships(newSister.id, self.id, allPersons, updatedRels)

        assertEquals(KinshipKey.FATHER, sisToFather.first().kinshipKey)
        assertEquals(KinshipKey.PATERNAL_GRANDFATHER, sisToGrandpa.first().kinshipKey)
        assertEquals(KinshipKey.PATERNAL_ELDER_UNCLE, sisToUncle.first().kinshipKey)
        assertEquals(KinshipKey.ELDER_BROTHER, sisToSelf.first().kinshipKey)
    }

    @Test
    fun `creating sibling without parents connects across existing fallback siblings`() {
        val self = Person(id = "self", fullName = "Self")
        val sib1 = Person(id = "s1", fullName = "Sib1")
        val sib2 = Person(id = "s2", fullName = "Sib2")

        val baseRels = listOf(
            Relationship(id = "r1", personAId = self.id, personBId = sib1.id, relationshipType = RelationshipType.SIBLING_FALLBACK.name)
        )

        val plan = SiblingAutoLinkPlanner.planAutoLinks(
            existingRelationships = baseRels,
            personAId = self.id,
            personBId = sib2.id,
            type = RelationshipType.SIBLING_FALLBACK,
            biologicalStatus = BiologicalStatus.BIOLOGICAL
        )

        assertTrue(plan.includePrimaryEdge)
        assertEquals(1, plan.extraEdges.size)
        assertEquals(sib1.id, plan.extraEdges.first().personAId)
        assertEquals(sib2.id, plan.extraEdges.first().personBId)
        assertEquals(RelationshipType.SIBLING_FALLBACK, plan.extraEdges.first().type)
    }

    @Test
    fun `adding parent later propagates parent link to existing fallback siblings`() {
        val self = Person(id = "self", fullName = "Self")
        val sib1 = Person(id = "s1", fullName = "Sibling")
        val mother = Person(id = "m", fullName = "Mother", gender = Gender.FEMALE.name)

        val baseRels = listOf(
            Relationship(id = "r1", personAId = self.id, personBId = sib1.id, relationshipType = RelationshipType.SIBLING_FALLBACK.name)
        )

        val plan = SiblingAutoLinkPlanner.planAutoLinks(
            existingRelationships = baseRels,
            personAId = mother.id,
            personBId = self.id,
            type = RelationshipType.PARENT_CHILD,
            biologicalStatus = BiologicalStatus.BIOLOGICAL
        )

        assertTrue(plan.includePrimaryEdge)
        assertEquals(1, plan.extraEdges.size)
        assertEquals(mother.id, plan.extraEdges.first().personAId)
        assertEquals(sib1.id, plan.extraEdges.first().personBId)
        assertEquals(RelationshipType.PARENT_CHILD, plan.extraEdges.first().type)
    }

    @Test
    fun `step sibling does not auto-link to non-shared biological parents`() {
        val father = Person(id = "f", fullName = "Father")
        val self = Person(id = "self", fullName = "Self")
        val stepBro = Person(id = "step", fullName = "StepBro")

        val baseRels = listOf(
            Relationship(id = "r1", personAId = father.id, personBId = self.id, relationshipType = RelationshipType.PARENT_CHILD.name)
        )

        val plan = SiblingAutoLinkPlanner.planAutoLinks(
            existingRelationships = baseRels,
            personAId = self.id,
            personBId = stepBro.id,
            type = RelationshipType.SIBLING_FALLBACK,
            biologicalStatus = BiologicalStatus.STEP
        )

        assertTrue(plan.includePrimaryEdge)
        assertTrue(plan.extraEdges.isEmpty())
    }
}
