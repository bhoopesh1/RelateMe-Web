package com.example

import com.example.domain.engine.MilestoneEventsHelper
import com.example.domain.engine.MilestoneFilter
import com.example.domain.model.EventType
import com.example.domain.model.FamilyEvent
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MilestoneEventsHelperTest {

    @Test
    fun `buildMilestones derives birthday, married anniversary, and death remembrance automatically`() {
        val alice = Person(id = "p1", fullName = "Alice", birthDate = "1985-04-12", living = true)
        val bob = Person(id = "p2", fullName = "Bob", birthDate = "1983-09-01", living = true)
        val grandfather = Person(
            id = "p3",
            fullName = "Grandpa Ram",
            birthDate = "1940-01-10",
            living = false,
            deathDate = "2020-11-15"
        )
        val divorcedSpouse = Person(id = "p4", fullName = "Claire", living = true)
        val livingNoDeathDate = Person(id = "p5", fullName = "Dan", living = false, deathDate = "")

        val relationships = listOf(
            Relationship(
                id = "r_married",
                personAId = "p1",
                personBId = "p2",
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name,
                startDate = "2012-06-20"
            ),
            Relationship(
                id = "r_divorced",
                personAId = "p2",
                personBId = "p4",
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.DIVORCED.name,
                startDate = "2005-03-03"
            ),
            Relationship(
                id = "r_married_nodate",
                personAId = "p3",
                personBId = "p5",
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name,
                startDate = ""
            )
        )

        val manualEvent = FamilyEvent(
            id = "evt_custom",
            personId = "p1",
            title = "Family Reunion",
            eventType = EventType.FAMILY_FUNCTION.name,
            eventDate = "2026-08-10"
        )

        val items = MilestoneEventsHelper.buildMilestones(
            persons = listOf(alice, bob, grandfather, divorcedSpouse, livingNoDeathDate),
            relationships = relationships,
            events = listOf(manualEvent)
        )

        // 3 birthdays (p1, p2, p3) + 1 married anniversary (r_married only) + 1 death remembrance (p3 only) + 1 manual event = 6
        assertEquals(6, items.size)

        val birthdays = MilestoneEventsHelper.filterMilestones(items, MilestoneFilter.BIRTHDAYS)
        assertEquals(3, birthdays.size)
        assertTrue(birthdays.all { it.isAutoDerived })

        val anniversaries = MilestoneEventsHelper.filterMilestones(items, MilestoneFilter.ANNIVERSARIES)
        assertEquals(1, anniversaries.size)
        assertEquals("Alice & Bob Anniversary", anniversaries.first().title)
        assertEquals("2012-06-20", anniversaries.first().dateText)

        val remembrances = MilestoneEventsHelper.filterMilestones(items, MilestoneFilter.REMEMBRANCE)
        assertEquals(1, remembrances.size)
        assertEquals("Grandpa Ram Remembrance Day", remembrances.first().title)
        assertEquals("2020-11-15", remembrances.first().dateText)

        val scheduled = MilestoneEventsHelper.filterMilestones(items, MilestoneFilter.SCHEDULED)
        assertEquals(1, scheduled.size)
        assertFalse(scheduled.first().isAutoDerived)
        assertEquals("Family Reunion", scheduled.first().title)
    }

    @Test
    fun `buildMilestones avoids duplicating identical manually scheduled birthday or anniversary`() {
        val alice = Person(id = "p1", fullName = "Alice", birthDate = "1985-04-12", living = true)
        val bob = Person(id = "p2", fullName = "Bob", living = true)
        val rel = Relationship(
            id = "r1",
            personAId = "p1",
            personBId = "p2",
            relationshipType = RelationshipType.PARTNERSHIP.name,
            partnershipStatus = PartnershipStatus.MARRIED.name,
            startDate = "2012-06-20"
        )
        val manualBirthday = FamilyEvent(
            id = "e1",
            personId = "p1",
            title = "Alice Birthday Party",
            eventType = EventType.BIRTHDAY.name,
            eventDate = "1985-04-12"
        )
        val manualAnniv = FamilyEvent(
            id = "e2",
            personId = "p1",
            title = "Silver Dinner",
            eventType = EventType.WEDDING_ANNIVERSARY.name,
            eventDate = "2012-06-20"
        )

        val items = MilestoneEventsHelper.buildMilestones(
            persons = listOf(alice, bob),
            relationships = listOf(rel),
            events = listOf(manualBirthday, manualAnniv)
        )

        assertEquals(2, items.size)
        assertTrue(items.none { it.isAutoDerived })
    }

    @Test
    fun `vitalDatesByPersonId extracts formatted birthdays and married anniversaries for blocks`() {
        val alice = Person(id = "p1", fullName = "Alice", birthDate = "1994-05-14", living = true)
        val bob = Person(id = "p2", fullName = "Bob", birthDate = "", living = true)
        val claire = Person(id = "p3", fullName = "Claire", birthDate = "08-22", living = true)
        val relationships = listOf(
            Relationship(
                id = "r_married",
                personAId = "p1",
                personBId = "p2",
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name,
                startDate = "2018-06-12"
            ),
            Relationship(
                id = "r_divorced",
                personAId = "p2",
                personBId = "p3",
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.DIVORCED.name,
                startDate = "2010-01-05"
            )
        )
        val scheduledBobBirthday = FamilyEvent(
            id = "e_bob_bday",
            personId = "p2",
            title = "Bob Birthday",
            eventType = EventType.BIRTHDAY.name,
            eventDate = "1992-11-03"
        )

        val vitals = MilestoneEventsHelper.vitalDatesByPersonId(
            persons = listOf(alice, bob, claire),
            relationships = relationships,
            events = listOf(scheduledBobBirthday)
        )

        assertEquals("14 May 1994", vitals["p1"]?.birthday)
        assertEquals("12 Jun 2018", vitals["p1"]?.anniversary)
        assertEquals("3 Nov 1992", vitals["p2"]?.birthday)
        assertEquals("12 Jun 2018", vitals["p2"]?.anniversary)
        assertEquals("22 Aug", vitals["p3"]?.birthday)
        assertEquals(null, vitals["p3"]?.anniversary)
    }

    @Test
    fun `formatCompactDisplayDate handles ISO dates, month-day, and custom strings`() {
        assertEquals("14 May 1994", MilestoneEventsHelper.formatCompactDisplayDate("1994-05-14"))
        assertEquals("7 Jan", MilestoneEventsHelper.formatCompactDisplayDate("01-07"))
        assertEquals("May 1990", MilestoneEventsHelper.formatCompactDisplayDate("  May 1990  "))
        assertEquals("", MilestoneEventsHelper.formatCompactDisplayDate("   "))
    }

    @Test
    fun `buildMilestones orders upcoming birthdays from today at the top`() {
        val janPerson = Person(id = "p_jan", fullName = "Vanitha", birthDate = "1988-01-01", living = true)
        val decPerson = Person(id = "p_dec", fullName = "Arun", birthDate = "1995-12-05", living = true)
        val mayPerson = Person(id = "p_may", fullName = "Lithuna", birthDate = "2010-05-13", living = true)
        val novPerson = Person(id = "p_nov", fullName = "Kiran", birthDate = "1990-11-28", living = true)

        val sorted = MilestoneEventsHelper.buildMilestones(
            persons = listOf(janPerson, decPerson, mayPerson, novPerson),
            relationships = emptyList(),
            events = emptyList(),
            referenceMonthDay = 12 to 1
        )

        assertEquals(
            listOf("Arun's Birthday", "Vanitha's Birthday", "Lithuna's Birthday", "Kiran's Birthday"),
            sorted.map { it.title }
        )
        assertEquals(4, sorted.first().daysUntilNext)
    }

    @Test
    fun `edited manual event reflects updated title, type, date, and reminder in milestone items`() {
        val alice = Person(id = "p1", fullName = "Alice", living = true)
        val original = FamilyEvent(
            id = "evt_edit",
            personId = alice.id,
            title = "Temple Visit",
            eventType = EventType.CUSTOM.name,
            eventDate = "2026-06-15",
            timezoneId = "Asia/Kolkata",
            description = "Morning puja",
            reminderEnabled = false
        )
        val edited = original.copy(
            title = "Grand Family Reunion",
            eventType = EventType.FAMILY_FUNCTION.name,
            eventDate = "2026-12-28",
            description = "Venue updated to Madurai",
            reminderEnabled = true
        )

        val updatedMilestones = MilestoneEventsHelper.buildMilestones(
            persons = listOf(alice),
            relationships = emptyList(),
            events = listOf(edited)
        )

        assertEquals(1, updatedMilestones.size)
        val item = updatedMilestones.first()
        assertEquals("Grand Family Reunion", item.title)
        assertEquals(EventType.FAMILY_FUNCTION, item.eventType)
        assertEquals("2026-12-28", item.dateText)
        assertTrue(item.manualEvent?.reminderEnabled == true)
        assertTrue(item.subtitle.contains("Madurai"))
    }
}
