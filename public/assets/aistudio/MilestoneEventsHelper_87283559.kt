package com.example.domain.engine

import com.example.domain.model.AppDateFormat
import com.example.domain.model.EventType
import com.example.domain.model.FamilyEvent
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import java.util.Calendar

enum class MilestoneFilter(val displayLabel: String) {
    ALL("All"),
    BIRTHDAYS("Birthdays"),
    ANNIVERSARIES("Anniversaries"),
    REMEMBRANCE("Death Days"),
    SCHEDULED("Scheduled")
}

data class PersonVitalDates(
    val birthday: String? = null,
    val anniversary: String? = null,
)

data class MilestoneDisplayItem(
    val id: String,
    val title: String,
    val dateText: String,
    val subtitle: String,
    val eventType: EventType,
    val primaryPersonId: String,
    val secondaryPersonId: String? = null,
    val relationshipId: String? = null,
    val isAutoDerived: Boolean,
    val manualEvent: FamilyEvent? = null,
    val daysUntilNext: Int? = null,
)

/**
 * Derives milestone cards (Birthdays, Wedding Anniversaries for Married links, and
 * Death / Remembrance Days for Deceased profiles) alongside manually scheduled [FamilyEvent]s.
 */
object MilestoneEventsHelper {

    fun buildMilestones(
        persons: List<Person>,
        relationships: List<Relationship>,
        events: List<FamilyEvent>,
        displayNameByPersonId: Map<String, String> = emptyMap(),
        referenceMonthDay: Pair<Int, Int> = currentMonthDay(),
        dateFormat: AppDateFormat = AppDateFormat.DD_MM_YYYY,
    ): List<MilestoneDisplayItem> {
        val personMap = persons.associateBy { it.id }
        val result = mutableListOf<MilestoneDisplayItem>()

        // 1. Manually scheduled events
        events.forEach { evt ->
            val rawDate = evt.eventDate.trim()
            result.add(
                MilestoneDisplayItem(
                    id = "manual_${evt.id}",
                    title = evt.title,
                    dateText = rawDate,
                    subtitle = buildString {
                        if (evt.timezoneId.isNotBlank()) append(evt.timezoneId)
                        if (evt.description.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(evt.description.trim())
                        }
                    },
                    eventType = EventType.safeValueOf(evt.eventType),
                    primaryPersonId = evt.personId,
                    isAutoDerived = false,
                    manualEvent = evt,
                    daysUntilNext = daysUntilNextOccurrence(rawDate, referenceMonthDay)
                )
            )
        }

        // 2. Derived Birthdays from Person.birthDate
        persons.forEach { person ->
            val birth = person.birthDate.trim()
            if (birth.isBlank()) return@forEach
            val alreadyScheduled = events.any {
                EventType.safeValueOf(it.eventType) == EventType.BIRTHDAY &&
                    it.personId == person.id &&
                    it.eventDate.trim().equals(birth, ignoreCase = true)
            }
            if (!alreadyScheduled) {
                val name = PersonNameDisambiguator.displayName(person, displayNameByPersonId)
                val formattedBirth = DateFormatHelper.formatDate(birth, dateFormat)
                result.add(
                    MilestoneDisplayItem(
                        id = "auto_birthday_${person.id}",
                        title = "$name's Birthday",
                        dateText = birth,
                        subtitle = if (person.living) "Birthday • Born $formattedBirth" else "Birth Remembrance • Born $formattedBirth",
                        eventType = EventType.BIRTHDAY,
                        primaryPersonId = person.id,
                        isAutoDerived = true,
                        daysUntilNext = daysUntilNextOccurrence(birth, referenceMonthDay)
                    )
                )
            }
        }

        // 3. Derived Wedding Anniversaries from MARRIED partnerships with non-blank startDate
        relationships.forEach { rel ->
            if (rel.typeEnum != RelationshipType.PARTNERSHIP || rel.partnershipEnum != PartnershipStatus.MARRIED) {
                return@forEach
            }
            val marriedDate = rel.startDate.trim()
            if (marriedDate.isBlank()) return@forEach
            val personA = personMap[rel.personAId] ?: return@forEach
            val personB = personMap[rel.personBId] ?: return@forEach
            val alreadyScheduled = events.any {
                EventType.safeValueOf(it.eventType) == EventType.WEDDING_ANNIVERSARY &&
                    (it.personId == personA.id || it.personId == personB.id) &&
                    it.eventDate.trim().equals(marriedDate, ignoreCase = true)
            }
            if (!alreadyScheduled) {
                val nameA = PersonNameDisambiguator.displayName(personA, displayNameByPersonId)
                val nameB = PersonNameDisambiguator.displayName(personB, displayNameByPersonId)
                val formattedMarried = DateFormatHelper.formatDate(marriedDate, dateFormat)
                val subtitle = buildString {
                    append("Wedding Anniversary • Married $formattedMarried")
                    if (rel.notes.isNotBlank()) append(" • ${rel.notes.trim()}")
                }
                result.add(
                    MilestoneDisplayItem(
                        id = "auto_anniversary_${rel.id}",
                        title = "$nameA & $nameB Anniversary",
                        dateText = marriedDate,
                        subtitle = subtitle,
                        eventType = EventType.WEDDING_ANNIVERSARY,
                        primaryPersonId = personA.id,
                        secondaryPersonId = personB.id,
                        relationshipId = rel.id,
                        isAutoDerived = true,
                        daysUntilNext = daysUntilNextOccurrence(marriedDate, referenceMonthDay)
                    )
                )
            }
        }

        // 4. Derived Death / Remembrance Days from Deceased Person.deathDate
        persons.forEach { person ->
            if (person.living) return@forEach
            val death = person.deathDate.trim()
            if (death.isBlank()) return@forEach
            val alreadyScheduled = events.any {
                EventType.safeValueOf(it.eventType) == EventType.DEATH_ANNIVERSARY &&
                    it.personId == person.id &&
                    it.eventDate.trim().equals(death, ignoreCase = true)
            }
            if (!alreadyScheduled) {
                val name = PersonNameDisambiguator.displayName(person, displayNameByPersonId)
                val formattedDeath = DateFormatHelper.formatDate(death, dateFormat)
                result.add(
                    MilestoneDisplayItem(
                        id = "auto_death_${person.id}",
                        title = "$name Remembrance Day",
                        dateText = death,
                        subtitle = "Death Day • Passed $formattedDeath",
                        eventType = EventType.DEATH_ANNIVERSARY,
                        primaryPersonId = person.id,
                        isAutoDerived = true,
                        daysUntilNext = daysUntilNextOccurrence(death, referenceMonthDay)
                    )
                )
            }
        }

        return result.sortedWith(
            compareBy<MilestoneDisplayItem>(
                { it.daysUntilNext ?: Int.MAX_VALUE },
                { monthDaySortKey(it.dateText) },
                { it.dateText },
                { it.title }
            )
        )
    }

    fun filterMilestones(
        items: List<MilestoneDisplayItem>,
        filter: MilestoneFilter,
    ): List<MilestoneDisplayItem> = when (filter) {
        MilestoneFilter.ALL -> items
        MilestoneFilter.BIRTHDAYS -> items.filter { it.eventType == EventType.BIRTHDAY }
        MilestoneFilter.ANNIVERSARIES -> items.filter { it.eventType == EventType.WEDDING_ANNIVERSARY }
        MilestoneFilter.REMEMBRANCE -> items.filter { it.eventType == EventType.DEATH_ANNIVERSARY }
        MilestoneFilter.SCHEDULED -> items.filter { !it.isAutoDerived }
    }

    fun vitalDatesByPersonId(
        persons: List<Person>,
        relationships: List<Relationship>,
        events: List<FamilyEvent> = emptyList(),
    ): Map<String, PersonVitalDates> {
        val scheduledBirthdayByPerson = events
            .filter { EventType.safeValueOf(it.eventType) == EventType.BIRTHDAY && it.eventDate.isNotBlank() }
            .associate { it.personId to it.eventDate.trim() }

        val scheduledAnniversaryByPerson = events
            .filter { EventType.safeValueOf(it.eventType) == EventType.WEDDING_ANNIVERSARY && it.eventDate.isNotBlank() }
            .associate { it.personId to it.eventDate.trim() }

        val relationshipAnniversaryByPerson = mutableMapOf<String, String>()
        relationships.forEach { rel ->
            if (rel.typeEnum == RelationshipType.PARTNERSHIP &&
                rel.partnershipEnum == PartnershipStatus.MARRIED &&
                rel.startDate.trim().isNotBlank()
            ) {
                val formatted = formatCompactDisplayDate(rel.startDate.trim())
                relationshipAnniversaryByPerson.putIfAbsent(rel.personAId, formatted)
                relationshipAnniversaryByPerson.putIfAbsent(rel.personBId, formatted)
            }
        }

        return persons.associate { person ->
            val rawBirth = person.birthDate.trim().ifBlank {
                scheduledBirthdayByPerson[person.id].orEmpty()
            }
            val birth = rawBirth.takeIf { it.isNotBlank() }?.let { formatCompactDisplayDate(it) }
            val anniv = relationshipAnniversaryByPerson[person.id]
                ?: scheduledAnniversaryByPerson[person.id]?.let { formatCompactDisplayDate(it) }
            person.id to PersonVitalDates(birthday = birth, anniversary = anniv)
        }
    }

    fun formatCompactDisplayDate(rawDate: String): String {
        val trimmed = rawDate.trim()
        if (trimmed.isEmpty()) return ""
        val months = listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        val ymd = Regex("""^(\d{4})-(\d{1,2})-(\d{1,2})$""").find(trimmed)
        if (ymd != null) {
            val year = ymd.groupValues[1]
            val monthIdx = ymd.groupValues[2].toIntOrNull()?.minus(1)
            val day = ymd.groupValues[3].toIntOrNull()
            if (monthIdx != null && monthIdx in 0..11 && day != null && day in 1..31) {
                return "$day ${months[monthIdx]} $year"
            }
        }
        val md = Regex("""^(\d{1,2})-(\d{1,2})$""").find(trimmed)
        if (md != null) {
            val monthIdx = md.groupValues[1].toIntOrNull()?.minus(1)
            val day = md.groupValues[2].toIntOrNull()
            if (monthIdx != null && monthIdx in 0..11 && day != null && day in 1..31) {
                return "$day ${months[monthIdx]}"
            }
        }
        return trimmed
    }

    private fun currentMonthDay(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return (cal.get(Calendar.MONTH) + 1) to cal.get(Calendar.DAY_OF_MONTH)
    }

    fun daysUntilNextOccurrence(
        rawDate: String,
        referenceMonthDay: Pair<Int, Int> = currentMonthDay(),
    ): Int? {
        val parts = DateFormatHelper.parseDateParts(rawDate) ?: return null
        val month = parts.month ?: return null
        val day = parts.day ?: if (month == referenceMonthDay.first) referenceMonthDay.second else 1
        val refOrd = cycleDayOfYear(referenceMonthDay.first, referenceMonthDay.second)
        val targetOrd = cycleDayOfYear(month, day)
        val delta = if (targetOrd >= refOrd) targetOrd - refOrd else 366 - (refOrd - targetOrd)
        return if (parts.day == null) delta + 366 else delta
    }

    private fun cycleDayOfYear(month: Int, day: Int): Int {
        val monthLengths = intArrayOf(31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        val m = month.coerceIn(1, 12)
        val d = day.coerceIn(1, monthLengths[m - 1])
        var sum = 0
        for (i in 0 until (m - 1)) {
            sum += monthLengths[i]
        }
        return sum + (d - 1)
    }

    private fun monthDaySortKey(rawDate: String): String {
        val trimmed = rawDate.trim()
        val ymdMatch = Regex("""^\d{4}-(\d{1,2})-(\d{1,2})$""").find(trimmed)
        if (ymdMatch != null) {
            val m = ymdMatch.groupValues[1].padStart(2, '0')
            val d = ymdMatch.groupValues[2].padStart(2, '0')
            return "0-$m-$d"
        }
        val mdMatch = Regex("""^(\d{1,2})-(\d{1,2})$""").find(trimmed)
        if (mdMatch != null) {
            val m = mdMatch.groupValues[1].padStart(2, '0')
            val d = mdMatch.groupValues[2].padStart(2, '0')
            return "0-$m-$d"
        }
        return "1-$trimmed"
    }
}
