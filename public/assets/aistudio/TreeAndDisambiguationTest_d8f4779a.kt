package com.example

import com.example.domain.engine.CoupleGroupingHelper
import com.example.domain.engine.PersonDisambiguationHelper
import com.example.domain.engine.TreeLayoutHelper
import com.example.domain.model.FamilyTree
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeAndDisambiguationTest {

    @Test
    fun `repeated names in distinct trees show family tree name in brackets`() {
        val r1 = Person(id = "r1", fullName = "Ramaswamy")
        val r2 = Person(id = "r2", fullName = "Ramaswamy")
        val harshini = Person(id = "h1", fullName = "Harshini")

        val paternal = FamilyTree(
            id = "t_pat",
            treeName = "Paternal Family",
            personIds = listOf(r1.id, harshini.id)
        )
        val maternal = FamilyTree(
            id = "t_mat",
            treeName = "Maternal Family",
            personIds = listOf(r2.id)
        )

        val names = PersonDisambiguationHelper.buildDisplayNameMap(
            persons = listOf(r1, r2, harshini),
            relationships = emptyList(),
            trees = listOf(paternal, maternal)
        )

        assertEquals("Ramaswamy (Paternal Family)", names[r1.id])
        assertEquals("Ramaswamy (Maternal Family)", names[r2.id])
        assertEquals("Harshini", names[harshini.id])
    }

    @Test
    fun `repeated names in same family tree show spouse name in brackets`() {
        val r1 = Person(id = "r1", fullName = "Ramaswamy")
        val r2 = Person(id = "r2", fullName = "Ramaswamy")
        val lakshmi = Person(id = "w1", fullName = "Lakshmi")
        val meenakshi = Person(id = "w2", fullName = "Meenakshi")

        val sharedTree = FamilyTree(
            id = "t_main",
            treeName = "My Immediate Family",
            personIds = listOf(r1.id, r2.id, lakshmi.id, meenakshi.id)
        )
        val m1 = Relationship(
            id = "m1",
            personAId = r1.id,
            personBId = lakshmi.id,
            relationshipType = RelationshipType.PARTNERSHIP.name,
            partnershipStatus = PartnershipStatus.MARRIED.name
        )
        val m2 = Relationship(
            id = "m2",
            personAId = r2.id,
            personBId = meenakshi.id,
            relationshipType = RelationshipType.PARTNERSHIP.name,
            partnershipStatus = PartnershipStatus.MARRIED.name
        )

        val names = PersonDisambiguationHelper.buildDisplayNameMap(
            persons = listOf(r1, r2, lakshmi, meenakshi),
            relationships = listOf(m1, m2),
            trees = listOf(sharedTree)
        )

        assertEquals("Ramaswamy (Lakshmi)", names[r1.id])
        assertEquals("Ramaswamy (Meenakshi)", names[r2.id])
        assertEquals("Lakshmi", names[lakshmi.id])
        assertEquals("Meenakshi", names[meenakshi.id])
    }

    @Test
    fun `repeated unmarried names in same family fall back to parent or distinguishing detail`() {
        val parentA = Person(id = "pa", fullName = "Karthik")
        val parentB = Person(id = "pb", fullName = "Chandru")
        val arjun1 = Person(id = "a1", fullName = "Arjun")
        val arjun2 = Person(id = "a2", fullName = "Arjun")

        val rels = listOf(
            Relationship(id = "pc1", personAId = parentA.id, personBId = arjun1.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "pc2", personAId = parentB.id, personBId = arjun2.id, relationshipType = RelationshipType.PARENT_CHILD.name)
        )
        val tree = FamilyTree(
            id = "t_main",
            treeName = "Shared Family",
            personIds = listOf(parentA.id, parentB.id, arjun1.id, arjun2.id)
        )

        val names = PersonDisambiguationHelper.buildDisplayNameMap(
            persons = listOf(parentA, parentB, arjun1, arjun2),
            relationships = rels,
            trees = listOf(tree)
        )

        assertEquals("Arjun (child of Karthik)", names[arjun1.id])
        assertEquals("Arjun (child of Chandru)", names[arjun2.id])
    }

    @Test
    fun `bridge analysis connects isolated branch members through external relatives and preserves generation tiers`() {
        val ramaswamy = Person(id = "ram", fullName = "Ramaswamy")
        val santhi = Person(id = "santhi", fullName = "Santhi")
        val nalla = Person(id = "nalla", fullName = "Nalla Sivam")
        val chandru = Person(id = "chandru", fullName = "Chandru")
        val harshini = Person(id = "harshini", fullName = "Harshini")
        val kavishree = Person(id = "kavi", fullName = "kavishree", birthOrderRank = 2L)

        val allPersons = listOf(ramaswamy, santhi, nalla, chandru, harshini, kavishree)
        val allRels = listOf(
            Relationship(id = "e1", personAId = ramaswamy.id, personBId = santhi.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "e2", personAId = santhi.id, personBId = nalla.id, relationshipType = RelationshipType.PARTNERSHIP.name, partnershipStatus = PartnershipStatus.MARRIED.name),
            Relationship(id = "e3", personAId = nalla.id, personBId = chandru.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "e4", personAId = chandru.id, personBId = harshini.id, relationshipType = RelationshipType.PARTNERSHIP.name, partnershipStatus = PartnershipStatus.MARRIED.name),
            Relationship(id = "e5", personAId = chandru.id, personBId = kavishree.id, relationshipType = RelationshipType.PARENT_CHILD.name)
        )

        val visiblePersons = listOf(harshini, kavishree, ramaswamy)
        val visibleIds = visiblePersons.map { it.id }.toSet()
        val visibleRels = allRels.filter { it.personAId in visibleIds && it.personBId in visibleIds }

        val analysis = TreeLayoutHelper.analyzeBranchBridges(
            visiblePersons = visiblePersons,
            visibleRelationships = visibleRels,
            allPersons = allPersons,
            allRelationships = allRels
        )

        assertTrue(analysis.indirectEdges.size >= 2)
        assertTrue(chandru.id in analysis.missingBridgePersonIds)

        val levels = TreeLayoutHelper.computeGenerationLevels(
            persons = visiblePersons,
            relationships = visibleRels,
            referencePersonId = harshini.id,
            bridgeEdges = analysis.indirectEdges
        )

        assertTrue((levels[ramaswamy.id] ?: 0) < (levels[harshini.id] ?: 0))
        assertTrue((levels[kavishree.id] ?: 0) > (levels[harshini.id] ?: 0))
    }

    @Test
    fun `multi component generation levels keep separate parent child tree hierarchical instead of flat row zero`() {
        val ref = Person(id = "ref", fullName = "Me")
        val grandParent = Person(id = "gp", fullName = "Grandpa")
        val parent = Person(id = "p", fullName = "Father")
        val child = Person(id = "c", fullName = "Son")

        val rels = listOf(
            Relationship(id = "r1", personAId = grandParent.id, personBId = parent.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "r2", personAId = parent.id, personBId = child.id, relationshipType = RelationshipType.PARENT_CHILD.name)
        )

        val levels = TreeLayoutHelper.computeGenerationLevels(
            persons = listOf(ref, grandParent, parent, child),
            relationships = rels,
            referencePersonId = ref.id
        )

        assertEquals(0, levels[ref.id])
        assertEquals(0, levels[grandParent.id])
        assertEquals(1, levels[parent.id])
        assertEquals(2, levels[child.id])
    }

    @Test
    fun `row sorting orders children by parent barycenter and birth order rank`() {
        val parentLeft = Person(id = "pl", fullName = "A")
        val parentRight = Person(id = "pr", fullName = "B")
        val childR = Person(id = "cr", fullName = "RightChild", birthOrderRank = 1L)
        val childL2 = Person(id = "cl2", fullName = "LeftChild2", birthOrderRank = 2L)
        val childL1 = Person(id = "cl1", fullName = "LeftChild1", birthOrderRank = 1L)
        val spouseR = Person(id = "sr", fullName = "SR")
        val spouseL2 = Person(id = "sl2", fullName = "SL2")
        val spouseL1 = Person(id = "sl1", fullName = "SL1")

        val rels = listOf(
            Relationship(id = "x1", personAId = parentLeft.id, personBId = childL2.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "x2", personAId = parentLeft.id, personBId = childL1.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "x3", personAId = parentRight.id, personBId = childR.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "m1", personAId = childL1.id, personBId = spouseL1.id, relationshipType = RelationshipType.PARTNERSHIP.name, partnershipStatus = PartnershipStatus.MARRIED.name),
            Relationship(id = "m2", personAId = childL2.id, personBId = spouseL2.id, relationshipType = RelationshipType.PARTNERSHIP.name, partnershipStatus = PartnershipStatus.MARRIED.name),
            Relationship(id = "m3", personAId = childR.id, personBId = spouseR.id, relationshipType = RelationshipType.PARTNERSHIP.name, partnershipStatus = PartnershipStatus.MARRIED.name)
        )
        val units = CoupleGroupingHelper.buildDisplayUnits(
            persons = listOf(parentLeft, parentRight, childR, childL2, childL1, spouseR, spouseL2, spouseL1),
            relationships = rels,
            referencePersonId = parentLeft.id
        )
        val childUnits = units.filter { it.members.any { m -> m.id in setOf(childR.id, childL2.id, childL1.id) } }
        val unitIdByPerson = units.flatMap { u -> u.members.map { it.id to u.unitId } }.toMap()
        val placedParentX = mapOf(
            unitIdByPerson.getValue(parentLeft.id) to 100f,
            unitIdByPerson.getValue(parentRight.id) to 500f
        )

        val sorted = TreeLayoutHelper.sortRowUnitsForNeatTree(
            rowUnits = childUnits,
            placedUnitX = placedParentX,
            relationships = rels,
            unitIdByPersonId = unitIdByPerson,
            referencePersonId = parentLeft.id
        )

        assertEquals(listOf(childL1.id, childL2.id, childR.id), sorted.map { it.members.first().id })
    }
}
