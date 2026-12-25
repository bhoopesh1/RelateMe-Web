package com.example.domain.engine

import com.example.data.local.CachedMemoryEntity
import com.example.domain.model.FamilyMemory
import com.example.domain.model.MemoryEmotionColor
import com.example.domain.model.MemoryGroupBy
import com.example.domain.model.MemoryType
import org.junit.Assert.assertEquals
import org.junit.Test

class PersonMemoriesHelperTest {

    @Test
    fun `adding newer memory pushes older memories below regardless of eventDate`() {
        val older = FamilyMemory(
            id = "mem_1",
            title = "College Graduation",
            description = "Proud family moment",
            eventDate = "2024-06-15",
            linkedPersonIds = listOf("p_arjun"),
            createdAtMillis = 1_000L
        )
        val newerWithEarlierEventDate = FamilyMemory(
            id = "mem_2",
            title = "Childhood Bicycle Trip",
            description = "Remembering an older childhood memory just written today",
            eventDate = "2008-03-10",
            linkedPersonIds = listOf("p_arjun"),
            createdAtMillis = 2_000L
        )
        val newest = FamilyMemory(
            id = "mem_3",
            title = "Sunday Filter Coffee",
            description = "Quick afternoon memory",
            eventDate = "2024-06-15",
            linkedPersonIds = listOf("p_arjun"),
            createdAtMillis = 3_000L
        )
        val otherPersonMem = FamilyMemory(
            id = "mem_4",
            title = "Someone Else",
            eventDate = "2026-01-01",
            linkedPersonIds = listOf("p_other"),
            createdAtMillis = 9_999L
        )

        val folder = PersonMemoriesHelper.memoriesForPerson(
            personId = "p_arjun",
            allMemories = listOf(older, otherPersonMem, newerWithEarlierEventDate, newest)
        )

        assertEquals(listOf("mem_3", "mem_2", "mem_1"), folder.map { it.id })
    }

    @Test
    fun `emotion tag encodes and parses Green Blue Red cleanly while preserving existing voiceNoteUri`() {
        val encodedGreen = PersonMemoriesHelper.encodeEmotionTag("content://audio/note_1", MemoryEmotionColor.GREEN)
        val memGreen = FamilyMemory(id = "g1", title = "Peaceful Walk", voiceNoteUri = encodedGreen)
        assertEquals(MemoryEmotionColor.GREEN, PersonMemoriesHelper.emotionColorOf(memGreen))

        val recoloredRed = PersonMemoriesHelper.encodeEmotionTag(encodedGreen, MemoryEmotionColor.RED)
        val memRed = memGreen.copy(voiceNoteUri = recoloredRed)
        assertEquals(MemoryEmotionColor.RED, PersonMemoriesHelper.emotionColorOf(memRed))
        assertEquals("content://audio/note_1|emotion:RED", recoloredRed)

        val cleared = PersonMemoriesHelper.encodeEmotionTag(recoloredRed, MemoryEmotionColor.NONE)
        assertEquals("content://audio/note_1", cleared)
        assertEquals(MemoryEmotionColor.NONE, PersonMemoriesHelper.emotionColorOf(memRed.copy(voiceNoteUri = cleared)))
    }

    @Test
    fun `filterPersonMemories and emotionCounts filter by Green Blue Red and search query`() {
        val greenMem = FamilyMemory(
            id = "m_green",
            title = "Temple Sunrise",
            description = "Peaceful morning together",
            voiceNoteUri = PersonMemoriesHelper.encodeEmotionTag("", MemoryEmotionColor.GREEN),
            linkedPersonIds = listOf("p1"),
            createdAtMillis = 300L
        )
        val blueMem = FamilyMemory(
            id = "m_blue",
            title = "Rainy Train Ride",
            description = "Deep talk near the window",
            voiceNoteUri = PersonMemoriesHelper.encodeEmotionTag("", MemoryEmotionColor.BLUE),
            linkedPersonIds = listOf("p1"),
            createdAtMillis = 200L
        )
        val redMem = FamilyMemory(
            id = "m_red",
            title = "Wedding Anniversary Surprise",
            description = "Exciting family celebration",
            voiceNoteUri = PersonMemoriesHelper.encodeEmotionTag("", MemoryEmotionColor.RED),
            linkedPersonIds = listOf("p1"),
            createdAtMillis = 100L
        )

        val all = PersonMemoriesHelper.memoriesForPerson("p1", listOf(redMem, blueMem, greenMem))
        val counts = PersonMemoriesHelper.emotionCounts(all)
        assertEquals(1, counts[MemoryEmotionColor.GREEN])
        assertEquals(1, counts[MemoryEmotionColor.BLUE])
        assertEquals(1, counts[MemoryEmotionColor.RED])

        assertEquals(listOf("m_blue"), PersonMemoriesHelper.filterPersonMemories(all, "", MemoryEmotionColor.BLUE).map { it.id })
        assertEquals(listOf("m_red"), PersonMemoriesHelper.filterPersonMemories(all, "surprise", MemoryEmotionColor.RED).map { it.id })
        assertEquals(emptyList<String>(), PersonMemoriesHelper.filterPersonMemories(all, "sunrise", MemoryEmotionColor.RED).map { it.id })
        assertEquals(listOf("m_green"), PersonMemoriesHelper.filterPersonMemories(all, "sunrise", MemoryEmotionColor.NONE).map { it.id })
    }

    @Test
    fun `CachedMemoryEntity round-trips createdAtMillis and emotion color faithfully`() {
        val domain = FamilyMemory(
            id = "mem_cache",
            spaceId = "space_1",
            ownerId = "u1",
            title = "Festival Dinner",
            description = "Everyone gathered together",
            eventDate = "2026-11-01",
            voiceNoteUri = PersonMemoriesHelper.encodeEmotionTag("", MemoryEmotionColor.BLUE),
            linkedPersonIds = listOf("p1", "p2"),
            createdAtMillis = 1790000123456L
        )

        val restored = CachedMemoryEntity.fromDomain(domain).toDomain()

        assertEquals(1790000123456L, restored.createdAtMillis)
        assertEquals(MemoryEmotionColor.BLUE, PersonMemoriesHelper.emotionColorOf(restored))
        assertEquals(listOf("p1", "p2"), restored.linkedPersonIds)
        assertEquals("Festival Dinner", restored.title)
    }

    @Test
    fun `resolveMemoryTitle uses explicit title or derives from story`() {
        assertEquals("Ooty Trip", PersonMemoriesHelper.resolveMemoryTitle("  Ooty Trip ", "Long story"))
        assertEquals("Rainy evening chai together", PersonMemoriesHelper.resolveMemoryTitle("", "Rainy evening chai together\nSecond line"))
        assertEquals("", PersonMemoriesHelper.resolveMemoryTitle("   ", "   "))
    }

    @Test
    fun `groupMemories organizes dynamic sub-lists by Emotion, Type, and Period preserving newest-first`() {
        val m1 = FamilyMemory(
            id = "m1",
            title = "Diwali Lights",
            memoryType = MemoryType.EVENT.name,
            eventDate = "2026-11-08",
            voiceNoteUri = PersonMemoriesHelper.encodeEmotionTag("", MemoryEmotionColor.RED),
            linkedPersonIds = listOf("p1"),
            createdAtMillis = 300L
        )
        val m2 = FamilyMemory(
            id = "m2",
            title = "Beach Walk",
            memoryType = MemoryType.STORY.name,
            eventDate = "2026-11-02",
            voiceNoteUri = PersonMemoriesHelper.encodeEmotionTag("", MemoryEmotionColor.GREEN),
            linkedPersonIds = listOf("p1"),
            createdAtMillis = 200L
        )
        val m3 = FamilyMemory(
            id = "m3",
            title = "Pongal Kolam",
            memoryType = MemoryType.EVENT.name,
            eventDate = "2026-01-14",
            voiceNoteUri = PersonMemoriesHelper.encodeEmotionTag("", MemoryEmotionColor.GREEN),
            linkedPersonIds = listOf("p1"),
            createdAtMillis = 100L
        )

        val all = listOf(m3, m2, m1)

        val byColor = PersonMemoriesHelper.groupMemories(all, MemoryGroupBy.EMOTION)
        assertEquals(listOf("Red Moments", "Green Moments"), byColor.map { it.title })
        assertEquals(listOf("m2", "m3"), byColor[1].memories.map { it.id })

        val byType = PersonMemoriesHelper.groupMemories(all, MemoryGroupBy.TYPE)
        assertEquals(listOf("Family Events", "Stories & Notes"), byType.map { it.title })
        assertEquals(listOf("m1", "m3"), byType[0].memories.map { it.id })

        val byPeriod = PersonMemoriesHelper.groupMemories(all, MemoryGroupBy.PERIOD)
        assertEquals(listOf("Nov 2026", "Jan 2026"), byPeriod.map { it.title })
        assertEquals(listOf("m1", "m2"), byPeriod[0].memories.map { it.id })
    }

    @Test
    fun `editing a memory updates emotion color and linkedPersonIds while keeping chronological slot`() {
        val original = FamilyMemory(
            id = "mem_edit",
            spaceId = "space_1",
            ownerId = "u1",
            title = "Summer Beach",
            description = "Initial notes",
            memoryType = MemoryType.STORY.name,
            eventDate = "2026-05-01",
            voiceNoteUri = PersonMemoriesHelper.encodeEmotionTag("", MemoryEmotionColor.GREEN),
            linkedPersonIds = listOf("p1"),
            createdAtMillis = 555_000L
        )
        val edited = original.copy(
            title = "Summer Beach Sunset",
            description = "Full story updated",
            memoryType = MemoryType.PHOTO.name,
            voiceNoteUri = PersonMemoriesHelper.encodeEmotionTag(original.voiceNoteUri, MemoryEmotionColor.BLUE),
            linkedPersonIds = listOf("p1", "p2")
        )

        val restored = CachedMemoryEntity.fromDomain(edited).toDomain()
        assertEquals("Summer Beach Sunset", restored.title)
        assertEquals(MemoryEmotionColor.BLUE, PersonMemoriesHelper.emotionColorOf(restored))
        assertEquals(listOf("p1", "p2"), restored.linkedPersonIds)
        assertEquals(555_000L, restored.createdAtMillis)
    }
}

