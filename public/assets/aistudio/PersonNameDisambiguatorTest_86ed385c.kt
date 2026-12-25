package com.example

import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.model.FamilyTree
import com.example.domain.model.Gender
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PersonNameDisambiguatorTest {

    @Test
    fun `unique names stay plain without brackets`() {
        val p1 = Person(id = "p1", fullName = "Arjun Rao")
        val p2 = Person(id = "p2", fullName = "Kavitha Devi")
        val tree = FamilyTree(id = "t1", treeName = "Main Family", personIds = listOf("p1", "p2"))

        val map = PersonNameDisambiguator.buildDisplayNameMap(
            persons = listOf(p1, p2),
            trees = listOf(tree),
            relationships = emptyList()
        )

        assertEquals("Arjun Rao", map["p1"])
        assertEquals("Kavitha Devi", map["p2"])
    }

    @Test
    fun `repeated names across different family trees show family name in brackets`() {
        val karthik1 = Person(id = "p1", fullName = "Karthik", gender = Gender.MALE.name)
        val karthik2 = Person(id = "p2", fullName = "Karthik", gender = Gender.MALE.name)

        val treeA = FamilyTree(id = "t1", treeName = "Sundaram Family", personIds = listOf("p1"))
        val treeB = FamilyTree(id = "t2", treeName = "Madurai Branch", personIds = listOf("p2"))

        val map = PersonNameDisambiguator.buildDisplayNameMap(
            persons = listOf(karthik1, karthik2),
            trees = listOf(treeA, treeB),
            relationships = emptyList()
        )

        assertEquals("Karthik (Sundaram Family)", map["p1"])
        assertEquals("Karthik (Madurai Branch)", map["p2"])
    }

    @Test
    fun `repeated names within same family show wife or husband in brackets`() {
        val ram1 = Person(id = "p1", fullName = "Ramesh", gender = Gender.MALE.name)
        val ram2 = Person(id = "p2", fullName = "Ramesh", gender = Gender.MALE.name)
        val wife1 = Person(id = "w1", fullName = "Lakshmi", gender = Gender.FEMALE.name)
        val wife2 = Person(id = "w2", fullName = "Meena", gender = Gender.FEMALE.name)

        val tree = FamilyTree(
            id = "t1",
            treeName = "Our Family",
            personIds = listOf("p1", "p2", "w1", "w2")
        )
        val rels = listOf(
            Relationship(
                id = "m1",
                personAId = ram1.id,
                personBId = wife1.id,
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name
            ),
            Relationship(
                id = "m2",
                personAId = ram2.id,
                personBId = wife2.id,
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name
            )
        )

        val map = PersonNameDisambiguator.buildDisplayNameMap(
            persons = listOf(ram1, ram2, wife1, wife2),
            trees = listOf(tree),
            relationships = rels
        )

        assertEquals("Ramesh (Wife: Lakshmi)", map["p1"])
        assertEquals("Ramesh (Wife: Meena)", map["p2"])
        assertEquals("Lakshmi", map["w1"])
        assertEquals("Meena", map["w2"])
    }

    @Test
    fun `repeated female names infer husband when spouse gender unknown`() {
        val priya1 = Person(id = "f1", fullName = "Priya", gender = Gender.FEMALE.name)
        val priya2 = Person(id = "f2", fullName = "Priya", gender = Gender.FEMALE.name)
        val h1 = Person(id = "h1", fullName = "Chandru", gender = Gender.UNKNOWN.name)
        val h2 = Person(id = "h2", fullName = "Suresh", gender = Gender.MALE.name)

        val tree = FamilyTree(id = "t1", treeName = "Main", personIds = listOf("f1", "f2", "h1", "h2"))
        val rels = listOf(
            Relationship(
                id = "m1",
                personAId = h1.id,
                personBId = priya1.id,
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name
            ),
            Relationship(
                id = "m2",
                personAId = h2.id,
                personBId = priya2.id,
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.WIDOWED.name
            )
        )

        val map = PersonNameDisambiguator.buildDisplayNameMap(
            persons = listOf(priya1, priya2, h1, h2),
            trees = listOf(tree),
            relationships = rels
        )

        assertEquals("Priya (Husband: Chandru)", map["f1"])
        assertEquals("Priya (Husband: Suresh (Late))", map["f2"])
    }

    @Test
    fun `mixed three-person duplicate group distinguishes branch tree and shared tree couples`() {
        val s1 = Person(id = "s1", fullName = "Santhi", gender = Gender.FEMALE.name)
        val s2 = Person(id = "s2", fullName = "Santhi", gender = Gender.FEMALE.name)
        val s3 = Person(id = "s3", fullName = "Santhi", gender = Gender.FEMALE.name)
        val h1 = Person(id = "h1", fullName = "Nalla Sivam", gender = Gender.MALE.name)
        val h2 = Person(id = "h2", fullName = "Murugan", gender = Gender.MALE.name)

        val sharedTree = FamilyTree(
            id = "t_main",
            treeName = "Ramaswamy Tree",
            personIds = listOf("s1", "s2", "h1", "h2")
        )
        val externalTree = FamilyTree(
            id = "t_ext",
            treeName = "Coimbatore Side",
            personIds = listOf("s3")
        )
        val rels = listOf(
            Relationship(
                id = "m1",
                personAId = s1.id,
                personBId = h1.id,
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name
            ),
            Relationship(
                id = "m2",
                personAId = s2.id,
                personBId = h2.id,
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name
            )
        )

        val map = PersonNameDisambiguator.buildDisplayNameMap(
            persons = listOf(s1, s2, s3, h1, h2),
            trees = listOf(sharedTree, externalTree),
            relationships = rels
        )

        assertEquals("Santhi (Coimbatore Side)", map["s3"])
        assertTrue(map["s1"].orEmpty().contains("Husband: Nalla Sivam"))
        assertTrue(map["s2"].orEmpty().contains("Husband: Murugan"))
    }

    @Test
    fun `unmarried same-family duplicates stay distinct via parent or fallback guard`() {
        val parentA = Person(id = "pa", fullName = "Raja", gender = Gender.MALE.name)
        val parentB = Person(id = "pb", fullName = "Siva", gender = Gender.MALE.name)
        val child1 = Person(id = "c1", fullName = "Anand", gender = Gender.MALE.name)
        val child2 = Person(id = "c2", fullName = "Anand", gender = Gender.MALE.name)
        val child3 = Person(id = "c3", fullName = "Anand", gender = Gender.MALE.name)

        val tree = FamilyTree(id = "t1", treeName = "Main", personIds = listOf("pa", "pb", "c1", "c2", "c3"))
        val rels = listOf(
            Relationship(id = "r1", personAId = parentA.id, personBId = child1.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "r2", personAId = parentB.id, personBId = child2.id, relationshipType = RelationshipType.PARENT_CHILD.name),
            Relationship(id = "r3", personAId = parentB.id, personBId = child3.id, relationshipType = RelationshipType.PARENT_CHILD.name)
        )

        val map = PersonNameDisambiguator.buildDisplayNameMap(
            persons = listOf(parentA, parentB, child1, child2, child3),
            trees = listOf(tree),
            relationships = rels
        )

        assertEquals("Anand (Father: Raja)", map["c1"])
        assertNotEquals(map["c2"], map["c3"])
    }

    @Test
    fun `formatCoupleTitle strips redundant spouse bracket when both partners are shown together`() {
        val ram1 = Person(id = "p1", fullName = "Ramesh", gender = Gender.MALE.name)
        val ram2 = Person(id = "p2", fullName = "Ramesh", gender = Gender.MALE.name)
        val wife1 = Person(id = "w1", fullName = "Lakshmi", gender = Gender.FEMALE.name)
        val wife2 = Person(id = "w2", fullName = "Meena", gender = Gender.FEMALE.name)
        val tree = FamilyTree(id = "t1", treeName = "Main", personIds = listOf("p1", "p2", "w1", "w2"))
        val rels = listOf(
            Relationship(
                id = "m1",
                personAId = ram1.id,
                personBId = wife1.id,
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name
            ),
            Relationship(
                id = "m2",
                personAId = ram2.id,
                personBId = wife2.id,
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name
            )
        )

        val map = PersonNameDisambiguator.buildDisplayNameMap(
            persons = listOf(ram1, ram2, wife1, wife2),
            trees = listOf(tree),
            relationships = rels
        )

        val coupleTitle = PersonNameDisambiguator.formatCoupleTitle(ram1, wife1, map)
        assertEquals("Ramesh & Lakshmi", coupleTitle)
        assertFalse(coupleTitle.contains("Wife: Lakshmi"))
    }
}
