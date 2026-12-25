package com.example

import com.example.domain.engine.LendingFilter
import com.example.domain.engine.LendingTrackerHelper
import com.example.domain.model.AppDateFormat
import com.example.domain.model.LendingDirection
import com.example.domain.model.LendingRecord
import com.example.domain.model.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LendingTrackerHelperTest {

    @Test
    fun `sortByReturnDate orders earliest returning date first and undated last`() {
        val later = LendingRecord(id = "r3", itemName = "Car", returnDate = "2026-12-20")
        val earliest = LendingRecord(id = "r1", itemName = "Pen", returnDate = "2026-12-05")
        val middleDmy = LendingRecord(id = "r2", itemName = "Bag", returnDate = "12/12/2026")
        val undated = LendingRecord(id = "r4", itemName = "Solder", returnDate = "")

        val sorted = LendingTrackerHelper.sortByReturnDate(listOf(later, undated, middleDmy, earliest))

        assertEquals(listOf("r1", "r2", "r3", "r4"), sorted.map { it.id })
    }

    @Test
    fun `filterRecords filters by direction, status, and person or item search`() {
        val arun = Person(
            id = "p1",
            fullName = "Arun Kumar",
            nickname = "AK",
            city = "Madurai",
            district = "Madurai"
        )
        val meena = Person(
            id = "p2",
            fullName = "Meena Devi",
            city = "Coimbatore",
            district = "Coimbatore"
        )
        val personMap = mapOf(arun.id to arun, meena.id to meena)

        val lentPen = LendingRecord(
            id = "1",
            personId = "p1",
            personNameSnapshot = "Arun Kumar",
            direction = LendingDirection.LENT.name,
            itemName = "Pen",
            givenOrTakenDate = "2026-12-01",
            returnDate = "2026-12-10",
            returned = false
        )
        val borrowedSolder = LendingRecord(
            id = "2",
            personId = "p2",
            personNameSnapshot = "Meena Devi",
            direction = LendingDirection.BORROWED.name,
            itemName = "Solder",
            givenOrTakenDate = "2026-11-28",
            returnDate = "2026-12-04",
            returned = false
        )
        val returnedMoney = LendingRecord(
            id = "3",
            personId = "p1",
            personNameSnapshot = "Arun Kumar",
            direction = LendingDirection.LENT.name,
            itemName = "Money",
            givenOrTakenDate = "2026-11-10",
            returnDate = "2026-11-20",
            returned = true
        )

        val all = listOf(lentPen, borrowedSolder, returnedMoney)

        assertEquals(
            listOf("2", "1"),
            LendingTrackerHelper.filterRecords(all, LendingFilter.ACTIVE, "", personMap).map { it.id }
        )
        assertEquals(
            listOf("3", "1"),
            LendingTrackerHelper.filterRecords(all, LendingFilter.LENT, "", personMap).map { it.id }
        )
        assertEquals(
            listOf("2"),
            LendingTrackerHelper.filterRecords(all, LendingFilter.BORROWED, "", personMap).map { it.id }
        )
        assertEquals(
            listOf("3"),
            LendingTrackerHelper.filterRecords(all, LendingFilter.RETURNED, "", personMap).map { it.id }
        )
        assertEquals(
            listOf("2"),
            LendingTrackerHelper.filterRecords(
                all,
                LendingFilter.ALL,
                "Coimbatore",
                personMap,
                dateFormat = AppDateFormat.DD_MM_YYYY
            ).map { it.id }
        )
        assertEquals(
            listOf("1"),
            LendingTrackerHelper.filterRecords(
                all,
                LendingFilter.ALL,
                "10/12/2026",
                personMap,
                dateFormat = AppDateFormat.DD_MM_YYYY
            ).map { it.id }
        )
    }

    @Test
    fun `searchPersons matches fullName, nickname, city, and district and hides all when requireQuery is true`() {
        val p1 = Person(id = "p1", fullName = "Senthil Nathan", district = "Thanjavur")
        val p2 = Person(id = "p2", fullName = "Anitha Raj", nickname = "Ani", city = "Salem")
        val p3 = Person(id = "p3", fullName = "Karthik", occupation = "Electrician")
        val p4 = Person(id = "p4", fullName = "Chandru")
        val p5 = Person(id = "p5", fullName = "Prakash Cholan")
        val p6 = Person(id = "p6", fullName = "Meenakshi", nickname = "Meena")
        val persons = listOf(p1, p2, p3, p4, p5, p6)

        assertEquals(listOf("p1"), LendingTrackerHelper.searchPersons(persons, "thanjavur").map { it.id })
        assertEquals(listOf("p2"), LendingTrackerHelper.searchPersons(persons, "ani").map { it.id })
        assertEquals(listOf("p2"), LendingTrackerHelper.searchPersons(persons, "salem").map { it.id })
        assertEquals(listOf("p3"), LendingTrackerHelper.searchPersons(persons, "electric").map { it.id })
        assertEquals(emptyList<String>(), LendingTrackerHelper.searchPersons(persons, "", requireQuery = true).map { it.id })
        assertEquals(emptyList<String>(), LendingTrackerHelper.searchPersons(persons, "   ", requireQuery = true).map { it.id })

        // Letter-by-letter prefix ("c" / "ch"): startsWith ("Chandru") ranks before second-word prefix ("Prakash Cholan")
        assertEquals(
            listOf("p4", "p5"),
            LendingTrackerHelper.searchPersons(persons, "ch", requireQuery = true).map { it.id }
        )
        assertEquals(
            listOf("p4"),
            LendingTrackerHelper.searchPersons(persons, "cha", requireQuery = true).map { it.id }
        )
    }

    @Test
    fun `computeReturnBadge classifies overdue, today, tomorrow, soon, future, and returned`() {
        val ref = Triple(2026, 12, 5)

        val overdue = LendingTrackerHelper.computeReturnBadge(
            LendingRecord(id = "1", returnDate = "2026-12-03", returned = false),
            ref
        )
        assertTrue(overdue.isOverdue)
        assertEquals("Overdue 2d", overdue.label)

        val today = LendingTrackerHelper.computeReturnBadge(
            LendingRecord(id = "2", returnDate = "2026-12-05", returned = false),
            ref
        )
        assertTrue(today.isDueSoon)
        assertFalse(today.isOverdue)
        assertEquals("Due today", today.label)

        val tomorrow = LendingTrackerHelper.computeReturnBadge(
            LendingRecord(id = "3", returnDate = "2026-12-06", returned = false),
            ref
        )
        assertTrue(tomorrow.isDueSoon)
        assertEquals("Due tomorrow", tomorrow.label)

        val future = LendingTrackerHelper.computeReturnBadge(
            LendingRecord(id = "4", returnDate = "2026-12-20", returned = false),
            ref
        )
        assertFalse(future.isDueSoon)
        assertFalse(future.isOverdue)
        assertEquals("In 15d", future.label)

        val done = LendingTrackerHelper.computeReturnBadge(
            LendingRecord(id = "5", returnDate = "2026-12-01", returned = true),
            ref
        )
        assertTrue(done.isReturned)
        assertFalse(done.isOverdue)
        assertEquals("Returned ✓", done.label)
    }
}
