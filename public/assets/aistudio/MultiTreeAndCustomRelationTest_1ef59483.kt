package com.example

import com.example.domain.engine.RelationshipGraphEngine
import com.example.domain.model.BiologicalStatus
import com.example.domain.model.EdgeColorToken
import com.example.domain.model.EdgeLineStyle
import com.example.domain.model.FamilyTree
import com.example.domain.model.Gender
import com.example.domain.model.KinshipKey
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MultiTreeAndCustomRelationTest {

    @Test
    fun `custom directional relationship resolves forward and inverse labels properly`() {
        val mentor = Person(id = "p1", fullName = "Meera", gender = Gender.FEMALE.name)
        val mentee = Person(id = "p2", fullName = "Kavin", gender = Gender.MALE.name)
        val customRel = Relationship(
            id = "c1",
            personAId = mentor.id,
            personBId = mentee.id,
            relationshipType = RelationshipType.CUSTOM.name,
            biologicalStatus = BiologicalStatus.SOCIAL.name,
            customForwardLabel = "Godmother",
            customInverseLabel = "Godson",
            symmetric = false,
            customColorToken = EdgeColorToken.PURPLE.name,
            customLineStyle = EdgeLineStyle.DASHED.name
        )

        val fromMentorToMentee = RelationshipGraphEngine.findAllRelationships(
            fromPersonId = mentor.id,
            toPersonId = mentee.id,
            allPersons = listOf(mentor, mentee),
            allRelationships = listOf(customRel)
        )
        assertEquals(1, fromMentorToMentee.size)
        assertEquals(KinshipKey.CUSTOM, fromMentorToMentee.first().kinshipKey)
        assertEquals("Godmother", fromMentorToMentee.first().displayTitle)
        assertEquals(EdgeColorToken.PURPLE, fromMentorToMentee.first().customColorToken)
        assertEquals(EdgeLineStyle.DASHED, fromMentorToMentee.first().customLineStyle)

        val fromMenteeToMentor = RelationshipGraphEngine.findAllRelationships(
            fromPersonId = mentee.id,
            toPersonId = mentor.id,
            allPersons = listOf(mentor, mentee),
            allRelationships = listOf(customRel)
        )
        assertEquals("Godson", fromMenteeToMentor.first().displayTitle)
    }

    @Test
    fun `custom symmetric relationship returns identical label both ways`() {
        val a = Person(id = "p1", fullName = "Anand", gender = Gender.MALE.name)
        val b = Person(id = "p2", fullName = "Bala", gender = Gender.MALE.name)
        val symRel = Relationship(
            id = "c2",
            personAId = a.id,
            personBId = b.id,
            relationshipType = RelationshipType.CUSTOM.name,
            biologicalStatus = BiologicalStatus.CEREMONIAL.name,
            customForwardLabel = "Rakhi Brother",
            customInverseLabel = "Rakhi Brother",
            symmetric = true
        )

        val ab = RelationshipGraphEngine.findAllRelationships(a.id, b.id, listOf(a, b), listOf(symRel))
        val ba = RelationshipGraphEngine.findAllRelationships(b.id, a.id, listOf(a, b), listOf(symRel))
        assertEquals("Rakhi Brother", ab.first().displayTitle)
        assertEquals("Rakhi Brother", ba.first().displayTitle)
    }

    @Test
    fun `multiple family trees reference shared personId without duplicating profiles`() {
        val sharedSelf = Person(id = "self_1", fullName = "Divya", gender = Gender.FEMALE.name)
        val fatherTree = FamilyTree(
            id = "tree_pat",
            treeName = "Father's Family",
            branchCategory = "PATERNAL",
            personIds = listOf("self_1", "pat_1")
        )
        val motherTree = FamilyTree(
            id = "tree_mat",
            treeName = "Mother's Family",
            branchCategory = "MATERNAL",
            personIds = listOf("self_1", "mat_1")
        )
        assertTrue(sharedSelf.id in fatherTree.personIds)
        assertTrue(sharedSelf.id in motherTree.personIds)
        val mergedDistinct = (fatherTree.personIds + motherTree.personIds).distinct()
        assertEquals(3, mergedDistinct.size)
    }
}
