package com.example

import com.example.domain.engine.CoupleGroupingHelper
import com.example.domain.engine.FamilyGraphLayoutHelper
import com.example.domain.engine.RelationshipGraphEngine
import com.example.domain.model.FamilySpace
import com.example.domain.model.KinshipKey
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import com.example.domain.model.SpaceHelper
import com.example.domain.model.SpaceKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlternateSpaceAndNoConnectionTest {

    @Test
    fun `space helper classifies and sorts primary space before multiple alternate spaces`() {
        val primary = FamilySpace(id = "space_main", spaceName = "My Family")
        val guestPrimary = FamilySpace(id = "space_guest_local", spaceName = "Guest Family Space (Local)")
        val altZ = FamilySpace(id = "space_alt_z", spaceName = "Work Circle")
        val altA = FamilySpace(id = "space_guest_alt_123", spaceName = "College Friends")

        assertFalse(SpaceHelper.isAlternateSpace(primary))
        assertFalse(SpaceHelper.isAlternateSpace(guestPrimary))
        assertTrue(SpaceHelper.isAlternateSpace(altZ))
        assertTrue(SpaceHelper.isAlternateSpace(altA))
        assertEquals(SpaceKind.FAMILY, SpaceHelper.spaceKind(primary))
        assertEquals(SpaceKind.ALTERNATE, SpaceHelper.spaceKind(altZ))
        assertEquals(SpaceKind.ALTERNATE, SpaceHelper.spaceKind(altA))

        val sorted = SpaceHelper.sortSpaces(
            spaces = listOf(altZ, altA, primary),
            defaultSpaceId = "space_main"
        )
        assertEquals(listOf("space_main", "space_guest_alt_123", "space_alt_z"), sorted.map { it.id })
    }

    @Test
    fun `buildBlockAwareRows wraps unconnected friend blocks into balanced grid rows`() {
        val friends = (1..5).map { idx -> Person(id = "f$idx", fullName = "Friend $idx") }
        val displayUnits = CoupleGroupingHelper.buildDisplayUnits(
            persons = friends,
            relationships = emptyList(),
            referencePersonId = "f1"
        )
        val levels = FamilyGraphLayoutHelper.computeGenerationLevels(friends, emptyList(), "f1")

        val rows = FamilyGraphLayoutHelper.buildBlockAwareRows(
            displayUnits = displayUnits,
            relationships = emptyList(),
            levels = levels,
            maxIsolatedPerRow = 3
        )

        assertEquals(5, displayUnits.size)
        assertEquals(2, rows.size)
        assertEquals(3, rows[0].size)
        assertEquals(2, rows[1].size)
    }

    @Test
    fun `buildBlockAwareRows keeps 4 isolated blocks balanced 2x2 and preserves connected generation rows`() {
        val parentA = Person(id = "pa", fullName = "Parent A")
        val parentB = Person(id = "pb", fullName = "Parent B")
        val childA = Person(id = "ca", fullName = "Child A")
        val childB = Person(id = "cb", fullName = "Child Spouse")
        val isolated = (1..4).map { idx -> Person(id = "iso$idx", fullName = "Friend $idx") }
        val allPersons = listOf(parentA, parentB, childA, childB) + isolated
        val rels = listOf(
            Relationship(
                id = "m1",
                personAId = parentA.id,
                personBId = parentB.id,
                relationshipType = RelationshipType.PARTNERSHIP.name
            ),
            Relationship(
                id = "pc1",
                personAId = parentA.id,
                personBId = childA.id,
                relationshipType = RelationshipType.PARENT_CHILD.name
            ),
            Relationship(
                id = "m2",
                personAId = childA.id,
                personBId = childB.id,
                relationshipType = RelationshipType.PARTNERSHIP.name
            )
        )
        val displayUnits = CoupleGroupingHelper.buildDisplayUnits(allPersons, rels, parentA.id)
        val levels = FamilyGraphLayoutHelper.computeGenerationLevels(allPersons, rels, parentA.id)

        val rows = FamilyGraphLayoutHelper.buildBlockAwareRows(
            displayUnits = displayUnits,
            relationships = rels,
            levels = levels,
            maxIsolatedPerRow = 3
        )

        // Row 0: Parent couple block, Row 1: Child couple block, Rows 2..3: 4 isolated blocks wrapped 2 + 2
        assertEquals(4, rows.size)
        assertTrue(rows[0].flatMap { it.members }.map { it.id }.containsAll(listOf("pa", "pb")))
        assertTrue(rows[1].flatMap { it.members }.map { it.id }.containsAll(listOf("ca", "cb")))
        assertEquals(2, rows[2].size)
        assertEquals(2, rows[3].size)
    }

    @Test
    fun `unconnected blocks report NO_VISIBLE_CONNECTION until explicitly linked`() {
        val me = Person(id = "me", fullName = "Me")
        val friendA = Person(id = "fa", fullName = "Karthik")
        val distantB = Person(id = "db", fullName = "Meena")
        val persons = listOf(me, friendA, distantB)

        val unlinked = RelationshipGraphEngine.findAllRelationships(
            fromPersonId = me.id,
            toPersonId = friendA.id,
            allPersons = persons,
            allRelationships = emptyList()
        )
        assertEquals(1, unlinked.size)
        assertEquals(KinshipKey.NO_VISIBLE_CONNECTION, unlinked.first().kinshipKey)

        val linkedRels = listOf(
            Relationship(
                id = "rel_friend",
                personAId = me.id,
                personBId = friendA.id,
                relationshipType = RelationshipType.CUSTOM.name,
                customForwardLabel = "Best Friend",
                customInverseLabel = "Best Friend",
                symmetric = true,
                customCategory = "Friends"
            )
        )
        val linkedResult = RelationshipGraphEngine.findAllRelationships(
            fromPersonId = me.id,
            toPersonId = friendA.id,
            allPersons = persons,
            allRelationships = linkedRels
        )
        assertTrue(linkedResult.any { it.displayTitle == "Best Friend" })

        val stillUnlinked = RelationshipGraphEngine.findAllRelationships(
            fromPersonId = me.id,
            toPersonId = distantB.id,
            allPersons = persons,
            allRelationships = linkedRels
        )
        assertEquals(listOf(KinshipKey.NO_VISIBLE_CONNECTION), stillUnlinked.map { it.kinshipKey })
    }

    @Test
    fun `buildAroundMainLayoutPlan puts central connected hub in center and friends around it`() {
        val me = Person(id = "me", fullName = "Me (Guest)")
        val f1 = Person(id = "f1", fullName = "Kabilan")
        val f2 = Person(id = "f2", fullName = "Nakeerth")
        val f3 = Person(id = "f3", fullName = "Srikanth")
        val persons = listOf(me, f1, f2, f3)
        val rels = listOf(
            Relationship(id = "r1", personAId = me.id, personBId = f1.id, relationshipType = RelationshipType.CUSTOM.name, customForwardLabel = "Best Friend"),
            Relationship(id = "r2", personAId = me.id, personBId = f2.id, relationshipType = RelationshipType.CUSTOM.name, customForwardLabel = "Best Friend"),
            Relationship(id = "r3", personAId = me.id, personBId = f3.id, relationshipType = RelationshipType.CUSTOM.name, customForwardLabel = "Best Friend")
        )
        val units = CoupleGroupingHelper.buildDisplayUnits(persons, rels, me.id)
        val levels = FamilyGraphLayoutHelper.computeGenerationLevels(persons, rels, me.id)

        val plan = FamilyGraphLayoutHelper.buildAroundMainLayoutPlan(
            displayUnits = units,
            relationships = rels,
            levels = levels,
            referencePersonId = me.id
        )

        assertTrue(plan.useRadialAroundMain)
        assertEquals("me", plan.centerUnit?.unitId)
        assertEquals(setOf("f1", "f2", "f3"), plan.surroundingUnits.map { it.unitId }.toSet())
    }

    @Test
    fun `buildAroundMainLayoutPlan keeps multi-generation tree vertical and isolates flanking pool`() {
        val pa = Person(id = "pa", fullName = "Parent A")
        val pb = Person(id = "pb", fullName = "Parent B")
        val child = Person(id = "ca", fullName = "Child A")
        val childSpouse = Person(id = "cb", fullName = "Child Spouse")
        val iso1 = Person(id = "iso1", fullName = "Friend 1")
        val iso2 = Person(id = "iso2", fullName = "Friend 2")
        val all = listOf(pa, pb, child, childSpouse, iso1, iso2)
        val rels = listOf(
            Relationship(id = "m1", personAId = "pa", personBId = "pb", relationshipType = RelationshipType.PARTNERSHIP.name),
            Relationship(id = "pc1", personAId = "pa", personBId = "ca", relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "m2", personAId = "ca", personBId = "cb", relationshipType = RelationshipType.PARTNERSHIP.name)
        )
        val units = CoupleGroupingHelper.buildDisplayUnits(all, rels, "pa")
        val levels = FamilyGraphLayoutHelper.computeGenerationLevels(all, rels, "pa")

        val plan = FamilyGraphLayoutHelper.buildAroundMainLayoutPlan(
            displayUnits = units,
            relationships = rels,
            levels = levels,
            referencePersonId = "pa"
        )

        assertFalse(plan.useRadialAroundMain)
        assertEquals(2, plan.connectedGenerationRows.size)
        assertEquals(setOf("iso1", "iso2"), plan.isolatedUnits.map { it.unitId }.toSet())
    }
}

