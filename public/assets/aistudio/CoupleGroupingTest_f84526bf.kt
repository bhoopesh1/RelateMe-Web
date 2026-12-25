package com.example

import com.example.domain.engine.CoupleGroupingHelper
import com.example.domain.engine.FamilyBlockKind
import com.example.domain.engine.FamilyDisplayUnit
import com.example.domain.engine.GraphOverlapHelper
import com.example.domain.engine.UnitWorldBounds
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CoupleGroupingTest {

    @Test
    fun `unmarried child stays inside parents single family block`() {
        val self = Person(id = "p_self", fullName = "Ananya")
        val spouse = Person(id = "p_spouse", fullName = "Vikram")
        val child = Person(id = "p_child", fullName = "Riya")

        val marriage = Relationship(
            id = "rel_m1",
            personAId = self.id,
            personBId = spouse.id,
            relationshipType = RelationshipType.PARTNERSHIP.name,
            partnershipStatus = PartnershipStatus.MARRIED.name
        )
        val parentChild = Relationship(
            id = "rel_pc1",
            personAId = self.id,
            personBId = child.id,
            relationshipType = RelationshipType.PARENT_CHILD.name
        )

        val units = CoupleGroupingHelper.buildDisplayUnits(
            persons = listOf(self, spouse, child),
            relationships = listOf(marriage, parentChild),
            referencePersonId = self.id
        )

        assertEquals(1, units.size)
        val block = units[0] as FamilyDisplayUnit.FamilyBlock
        assertTrue(block.isMarriedUnit)
        assertEquals("couple_rel_m1", block.unitId)
        assertEquals(self.id, block.headPartnerA.id)
        assertEquals(spouse.id, block.headPartnerB?.id)
        assertEquals(listOf(child.id), block.unmarriedDependents.map { it.id })
        assertEquals(listOf(self.id, spouse.id, child.id), block.members.map { it.id })
    }

    @Test
    fun `getting married creates a separate family block while unmarried sibling remains in parents block`() {
        val father = Person(id = "p_father", fullName = "Karthik")
        val mother = Person(id = "p_mother", fullName = "Kavitha")
        val marriedChild = Person(id = "p_c1", fullName = "Arjun")
        val childSpouse = Person(id = "p_s1", fullName = "Divya")
        val unmarriedSibling = Person(id = "p_c2", fullName = "Meera")

        val parentMarriage = Relationship(
            id = "rel_pm",
            personAId = father.id,
            personBId = mother.id,
            relationshipType = RelationshipType.PARTNERSHIP.name,
            partnershipStatus = PartnershipStatus.MARRIED.name
        )
        val child1Link = Relationship(
            id = "rel_pc1",
            personAId = father.id,
            personBId = marriedChild.id,
            relationshipType = RelationshipType.PARENT_CHILD.name
        )
        val child2Link = Relationship(
            id = "rel_pc2",
            personAId = father.id,
            personBId = unmarriedSibling.id,
            relationshipType = RelationshipType.PARENT_CHILD.name
        )
        val childMarriage = Relationship(
            id = "rel_cm",
            personAId = marriedChild.id,
            personBId = childSpouse.id,
            relationshipType = RelationshipType.PARTNERSHIP.name,
            partnershipStatus = PartnershipStatus.MARRIED.name
        )

        val units = CoupleGroupingHelper.buildDisplayUnits(
            persons = listOf(father, mother, marriedChild, childSpouse, unmarriedSibling),
            relationships = listOf(parentMarriage, child1Link, child2Link, childMarriage),
            referencePersonId = father.id
        )

        assertEquals(2, units.size)
        val parentBlock = units[0] as FamilyDisplayUnit.FamilyBlock
        assertEquals(listOf(father.id, mother.id, unmarriedSibling.id), parentBlock.members.map { it.id })

        val marriedChildBlock = units[1] as FamilyDisplayUnit.FamilyBlock
        assertEquals(listOf(marriedChild.id, childSpouse.id), marriedChildBlock.members.map { it.id })
    }

    @Test
    fun `unmarried siblings without parents form one family block until one marries`() {
        val sibA = Person(id = "p_a", fullName = "Ravi")
        val sibB = Person(id = "p_b", fullName = "Priya")
        val sibLink = Relationship(
            id = "rel_sib",
            personAId = sibA.id,
            personBId = sibB.id,
            relationshipType = RelationshipType.SIBLING_FALLBACK.name
        )

        val unmarriedUnits = CoupleGroupingHelper.buildDisplayUnits(
            persons = listOf(sibA, sibB),
            relationships = listOf(sibLink),
            referencePersonId = sibA.id
        )
        assertEquals(1, unmarriedUnits.size)
        val familyBlock = unmarriedUnits[0] as FamilyDisplayUnit.FamilyBlock
        assertFalse(familyBlock.isMarriedUnit)
        assertEquals(listOf(sibA.id, sibB.id), familyBlock.members.map { it.id })

        // Now sibB gets married -> sibB moves into a separate married FamilyBlock
        val partnerB = Person(id = "p_pb", fullName = "Suresh")
        val marriageB = Relationship(
            id = "rel_mb",
            personAId = sibB.id,
            personBId = partnerB.id,
            relationshipType = RelationshipType.PARTNERSHIP.name,
            partnershipStatus = PartnershipStatus.MARRIED.name
        )
        val afterMarriageUnits = CoupleGroupingHelper.buildDisplayUnits(
            persons = listOf(sibA, sibB, partnerB),
            relationships = listOf(sibLink, marriageB),
            referencePersonId = sibA.id
        )
        assertEquals(2, afterMarriageUnits.size)
        assertTrue(afterMarriageUnits[0] is FamilyDisplayUnit.Single)
        assertEquals(sibA.id, (afterMarriageUnits[0] as FamilyDisplayUnit.Single).person.id)
        val newMarriedBlock = afterMarriageUnits[1] as FamilyDisplayUnit.FamilyBlock
        assertEquals(listOf(sibB.id, partnerB.id), newMarriedBlock.members.map { it.id })
    }

    @Test
    fun `divorced partnerships remain separate blocks`() {
        val a = Person(id = "p1", fullName = "Aarav")
        val b = Person(id = "p2", fullName = "Meera")

        val divorced = Relationship(
            id = "rel_div",
            personAId = a.id,
            personBId = b.id,
            relationshipType = RelationshipType.PARTNERSHIP.name,
            partnershipStatus = PartnershipStatus.DIVORCED.name
        )

        val units = CoupleGroupingHelper.buildDisplayUnits(listOf(a, b), listOf(divorced))
        assertEquals(2, units.size)
        assertTrue(units.all { it is FamilyDisplayUnit.Single })
    }

    @Test
    fun `unitIdForPerson maps all family members to unified block until block is split`() {
        val a = Person(id = "p1", fullName = "Karthik")
        val b = Person(id = "p2", fullName = "Divya")
        val c = Person(id = "p3", fullName = "Aarav")
        val marriage = Relationship(
            id = "rel_m2",
            personAId = a.id,
            personBId = b.id,
            relationshipType = RelationshipType.PARTNERSHIP.name,
            partnershipStatus = PartnershipStatus.MARRIED.name
        )
        val parentChild = Relationship(
            id = "rel_pc",
            personAId = a.id,
            personBId = c.id,
            relationshipType = RelationshipType.PARENT_CHILD.name
        )

        val units = CoupleGroupingHelper.buildDisplayUnits(listOf(a, b, c), listOf(marriage, parentChild))

        // Merged state: all members route to unified family block unitId
        assertEquals("couple_rel_m2", CoupleGroupingHelper.unitIdForPerson(a.id, units, emptySet()))
        assertEquals("couple_rel_m2", CoupleGroupingHelper.unitIdForPerson(b.id, units, emptySet()))
        assertEquals("couple_rel_m2", CoupleGroupingHelper.unitIdForPerson(c.id, units, emptySet()))

        // Split state: each member routes to their individual person id for split viewing
        val splitSet = setOf("couple_rel_m2")
        assertEquals(a.id, CoupleGroupingHelper.unitIdForPerson(a.id, units, splitSet))
        assertEquals(b.id, CoupleGroupingHelper.unitIdForPerson(b.id, units, splitSet))
        assertEquals(c.id, CoupleGroupingHelper.unitIdForPerson(c.id, units, splitSet))
    }

    @Test
    fun `father family block only lists direct unmarried children of that family`() {
        val grandpa = Person(id = "p_gp", fullName = "Sundaram")
        val father = Person(id = "p_father", fullName = "Karthik")
        val mother = Person(id = "p_mother", fullName = "Kavitha")
        val uncle = Person(id = "p_uncle", fullName = "Venkatesh")
        val fatherChild = Person(id = "p_child", fullName = "Meera")
        val otherMother = Person(id = "p_other_mom", fullName = "Nandini")
        val halfChildFromOtherFamily = Person(id = "p_half_child", fullName = "Rohan")

        val rels = listOf(
            Relationship(id = "r1", personAId = grandpa.id, personBId = father.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "r2", personAId = grandpa.id, personBId = uncle.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "r3", personAId = father.id, personBId = uncle.id, relationshipType = RelationshipType.SIBLING_FALLBACK.name),
            Relationship(
                id = "r4",
                personAId = father.id,
                personBId = mother.id,
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name
            ),
            Relationship(id = "r5", personAId = father.id, personBId = fatherChild.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "r6", personAId = mother.id, personBId = fatherChild.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            // Half-sibling belongs to Father & otherMother -> must NOT appear inside Father & Mother's block
            Relationship(id = "r7", personAId = father.id, personBId = halfChildFromOtherFamily.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "r8", personAId = otherMother.id, personBId = halfChildFromOtherFamily.id, relationshipType = RelationshipType.PARENT_CHILD.name),
        )

        val units = CoupleGroupingHelper.buildDisplayUnits(
            persons = listOf(grandpa, father, mother, uncle, fatherChild, otherMother, halfChildFromOtherFamily),
            relationships = rels,
            referencePersonId = fatherChild.id
        )

        val fatherBlock = units.filterIsInstance<FamilyDisplayUnit.FamilyBlock>()
            .first { it.contains(father.id) }
        assertEquals(FamilyBlockKind.MARRIED_NUCLEAR_FAMILY, fatherBlock.blockKind)
        assertEquals(listOf(fatherChild.id), fatherBlock.unmarriedDependents.map { it.id })
        assertFalse(fatherBlock.contains(uncle.id))
        assertFalse(fatherBlock.contains(grandpa.id))
        assertFalse(fatherBlock.contains(halfChildFromOtherFamily.id))

        val otherMotherBlock = units.filterIsInstance<FamilyDisplayUnit.FamilyBlock>()
            .first { it.contains(otherMother.id) }
        assertEquals(FamilyBlockKind.SINGLE_PARENT_FAMILY, otherMotherBlock.blockKind)
        assertEquals(listOf(halfChildFromOtherFamily.id), otherMotherBlock.unmarriedDependents.map { it.id })
    }

    @Test
    fun `opening a family block pushes overlapping neighboring blocks away without moving pinned block`() {
        val openedCenter = UnitWorldBounds(
            unitId = "block_center",
            centerX = 500f,
            centerY = 500f,
            relMinX = -300f,
            relMaxX = 300f,
            relMinY = -220f,
            relMaxY = 220f
        )
        val rightNeighbor = UnitWorldBounds(
            unitId = "neighbor_right",
            centerX = 760f,
            centerY = 500f,
            relMinX = -150f,
            relMaxX = 150f,
            relMinY = -70f,
            relMaxY = 70f
        )
        val bottomNeighbor = UnitWorldBounds(
            unitId = "neighbor_bottom",
            centerX = 500f,
            centerY = 740f,
            relMinX = -150f,
            relMaxX = 150f,
            relMinY = -70f,
            relMaxY = 70f
        )

        val units = listOf(openedCenter, rightNeighbor, bottomNeighbor)
        assertTrue(
            GraphOverlapHelper.hasAnyOverlap(
                units = units,
                positions = units.associate { it.unitId to (it.centerX to it.centerY) },
                minGapPx = 30f
            )
        )

        val resolved = GraphOverlapHelper.resolveOverlaps(
            units = units,
            pinnedUnitId = openedCenter.unitId,
            minGapPx = 30f
        )

        // Pinned center block stayed fixed
        assertEquals(500f, resolved.getValue(openedCenter.unitId).first, 0.01f)
        assertEquals(500f, resolved.getValue(openedCenter.unitId).second, 0.01f)

        // Neighboring blocks were pushed away cleanly with zero overlap remaining
        assertTrue(resolved.getValue(rightNeighbor.unitId).first > rightNeighbor.centerX)
        assertTrue(resolved.getValue(bottomNeighbor.unitId).second > bottomNeighbor.centerY)
        assertFalse(GraphOverlapHelper.hasAnyOverlap(units, resolved, minGapPx = 30f))
    }

    @Test
    fun `multiple open family blocks resolve chain collisions cleanly`() {
        val blocks = listOf(
            UnitWorldBounds("b1", 400f, 400f, -260f, 260f, -200f, 200f),
            UnitWorldBounds("b2", 600f, 410f, -260f, 260f, -200f, 200f),
            UnitWorldBounds("b3", 950f, 420f, -150f, 150f, -90f, 90f),
            UnitWorldBounds("b4", 410f, 650f, -180f, 180f, -90f, 90f)
        )

        val resolved = GraphOverlapHelper.resolveOverlaps(
            units = blocks,
            pinnedUnitId = "b2",
            minGapPx = 28f
        )

        assertFalse(GraphOverlapHelper.hasAnyOverlap(blocks, resolved, minGapPx = 28f))
    }

    @Test
    fun `children inside family block sort by birthOrderRank and nextSuggestedChildOrder increments`() {
        val father = Person(id = "f1", fullName = "Ramesh")
        val mother = Person(id = "m1", fullName = "Lakshmi")
        val secondChild = Person(id = "c2", fullName = "Kiran", birthOrderRank = 2L)
        val thirdChild = Person(id = "c3", fullName = "Sneha", birthOrderRank = 3L)
        val firstChild = Person(id = "c1", fullName = "Asha", birthOrderRank = 1L)

        val rels = listOf(
            Relationship(
                id = "mar",
                personAId = father.id,
                personBId = mother.id,
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name
            ),
            Relationship(id = "pc2", personAId = father.id, personBId = secondChild.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "pc3", personAId = father.id, personBId = thirdChild.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "pc1", personAId = father.id, personBId = firstChild.id, relationshipType = RelationshipType.PARENT_CHILD.name)
        )

        val persons = listOf(father, mother, secondChild, thirdChild, firstChild)
        val units = CoupleGroupingHelper.buildDisplayUnits(persons, rels, referencePersonId = father.id)
        val block = units.single() as FamilyDisplayUnit.FamilyBlock

        assertEquals(listOf("c1", "c2", "c3"), block.unmarriedDependents.map { it.id })
        assertEquals(4L, CoupleGroupingHelper.nextSuggestedChildOrder(father.id, "CHILD_OF", persons, rels))
        assertEquals("1st Child", CoupleGroupingHelper.formatOrdinalChildOrder(1L))
        assertEquals("2nd Child", CoupleGroupingHelper.formatOrdinalChildOrder(2L))
        assertEquals("3rd Child", CoupleGroupingHelper.formatOrdinalChildOrder(3L))
        assertEquals("4th Child", CoupleGroupingHelper.formatOrdinalChildOrder(4L))
    }

    @Test
    fun `children and sibling households order from first-born to last-born by birthDate`() {
        val father = Person(id = "f1", fullName = "Ramesh", birthDate = "1965-02-10")
        val mother = Person(id = "m1", fullName = "Lakshmi", birthDate = "1968-07-21")
        val youngest = Person(id = "c3", fullName = "Zara", birthDate = "2002-11-05")
        val eldest = Person(id = "c1", fullName = "Kabir", birthDate = "1994-03-18")
        val middle = Person(id = "c2", fullName = "Ananya", birthDate = "1998-08-09")

        val rels = listOf(
            Relationship(
                id = "mar",
                personAId = father.id,
                personBId = mother.id,
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name
            ),
            Relationship(id = "pc3", personAId = father.id, personBId = youngest.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "pc1", personAId = father.id, personBId = eldest.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "pc2", personAId = father.id, personBId = middle.id, relationshipType = RelationshipType.PARENT_CHILD.name)
        )

        val units = CoupleGroupingHelper.buildDisplayUnits(
            persons = listOf(father, mother, youngest, eldest, middle),
            relationships = rels,
            referencePersonId = father.id
        )
        val block = units.single() as FamilyDisplayUnit.FamilyBlock
        assertEquals(listOf("c1", "c2", "c3"), block.unmarriedDependents.map { it.id })

        // Also test SIBLING_HOUSEHOLD without parents orders eldest -> youngest even if younger listed first
        val sibUnits = CoupleGroupingHelper.buildDisplayUnits(
            persons = listOf(youngest, middle, eldest),
            relationships = listOf(
                Relationship(id = "s1", personAId = youngest.id, personBId = middle.id, relationshipType = RelationshipType.SIBLING_FALLBACK.name),
                Relationship(id = "s2", personAId = middle.id, personBId = eldest.id, relationshipType = RelationshipType.SIBLING_FALLBACK.name)
            ),
            referencePersonId = youngest.id
        )
        val sibBlock = sibUnits.single() as FamilyDisplayUnit.FamilyBlock
        assertEquals(FamilyBlockKind.SIBLING_HOUSEHOLD, sibBlock.blockKind)
        assertEquals(listOf("c1", "c2", "c3"), sibBlock.members.map { it.id })
    }

    @Test
    fun `sortSiblingsByBirthOrder handles mixed birthDate and birthOrderRank deterministically`() {
        val c3 = Person(id = "c3", fullName = "Third", birthDate = "2001-04-01", birthOrderRank = 3L)
        val c1 = Person(id = "c1", fullName = "First", birthOrderRank = 1L)
        val c2 = Person(id = "c2", fullName = "Second", birthDate = "1997-06-12", birthOrderRank = 2L)
        val undated = Person(id = "c4", fullName = "Unknown")

        val sorted = CoupleGroupingHelper.sortSiblingsByBirthOrder(listOf(undated, c3, c1, c2))
        assertEquals(listOf("c1", "c2", "c3", "c4"), sorted.map { it.id })
    }
}
