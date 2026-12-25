package com.example.domain.engine

import com.example.domain.model.FamilyMemory
import com.example.domain.model.MemoryEmotionColor
import com.example.domain.model.MemoryGroupBy
import com.example.domain.model.MemoryType

data class MemoryListSection(
    val key: String,
    val title: String,
    val subtitle: String,
    val emotionAccent: MemoryEmotionColor,
    val memories: List<FamilyMemory>,
)

object PersonMemoriesHelper {

    private const val EMOTION_TAG_PREFIX = "emotion:"

    private val MONTH_ABBREVIATIONS = listOf(
        "Jan", "Feb", "Mar", "Apr", "May", "Jun",
        "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    )

    /**
     * Extracts [MemoryEmotionColor] stored in [FamilyMemory.voiceNoteUri] without adding
     * any extra Firestore schema keys.
     */
    fun emotionColorOf(memory: FamilyMemory): MemoryEmotionColor {
        val raw = memory.voiceNoteUri.trim()
        if (raw.isEmpty()) return MemoryEmotionColor.NONE
        val token = raw.split("|")
            .firstOrNull { it.startsWith(EMOTION_TAG_PREFIX, ignoreCase = true) }
            ?: return MemoryEmotionColor.NONE
        return MemoryEmotionColor.safeValueOf(token.substringAfter(EMOTION_TAG_PREFIX))
    }

    /**
     * Encodes [emotionColor] into the voiceNoteUri metadata slot while preserving any non-emotion URI.
     */
    fun encodeEmotionTag(existingVoiceNoteUri: String, emotionColor: MemoryEmotionColor): String {
        val preservedParts = existingVoiceNoteUri.split("|")
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith(EMOTION_TAG_PREFIX, ignoreCase = true) }
        val updatedParts = if (emotionColor == MemoryEmotionColor.NONE) {
            preservedParts
        } else {
            preservedParts + "$EMOTION_TAG_PREFIX${emotionColor.name}"
        }
        return updatedParts.joinToString("|").take(1000)
    }

    /**
     * Returns all special memories linked to [personId], ordered strictly newest-first
     * so adding a new memory always pushes older memories downward.
     */
    fun memoriesForPerson(
        personId: String,
        allMemories: List<FamilyMemory>,
    ): List<FamilyMemory> {
        if (personId.isBlank() || allMemories.isEmpty()) return emptyList()
        return sortNewestFirst(
            allMemories.filter { mem -> personId in mem.linkedPersonIds }
        )
    }

    /**
     * Filters [personMemories] by optional [emotionFilter] (Green / Blue / Red) and [query] text
     * while preserving newest-first order.
     */
    fun filterPersonMemories(
        personMemories: List<FamilyMemory>,
        query: String,
        emotionFilter: MemoryEmotionColor = MemoryEmotionColor.NONE,
    ): List<FamilyMemory> {
        val cleanQuery = query.trim()
        return personMemories.filter { mem ->
            val matchesColor = emotionFilter == MemoryEmotionColor.NONE || emotionColorOf(mem) == emotionFilter
            if (!matchesColor) return@filter false
            if (cleanQuery.isEmpty()) return@filter true
            mem.title.contains(cleanQuery, ignoreCase = true) ||
                mem.description.contains(cleanQuery, ignoreCase = true) ||
                mem.eventDate.contains(cleanQuery, ignoreCase = true) ||
                MemoryType.safeValueOf(mem.memoryType).displayLabel.contains(cleanQuery, ignoreCase = true) ||
                emotionColorOf(mem).displayLabel.contains(cleanQuery, ignoreCase = true)
        }
    }

    /**
     * Groups [personMemories] into dynamic collapsible sub-lists ("listing of lists") by
     * [MemoryGroupBy] (Emotion Color, Category Type, or Date Period), preserving newest-first order
     * both within each sub-list and across groups.
     */
    fun groupMemories(
        personMemories: List<FamilyMemory>,
        groupBy: MemoryGroupBy,
    ): List<MemoryListSection> {
        if (personMemories.isEmpty()) return emptyList()
        val sorted = sortNewestFirst(personMemories)

        return when (groupBy) {
            MemoryGroupBy.EMOTION -> {
                sorted.groupBy { emotionColorOf(it) }
                    .entries
                    .map { (emotion, items) ->
                        val label = if (emotion == MemoryEmotionColor.NONE) {
                            "General & Untagged"
                        } else {
                            "${emotion.displayLabel} Moments"
                        }
                        val sub = if (emotion == MemoryEmotionColor.NONE) {
                            "Edit a memory to add Green, Blue, or Red"
                        } else {
                            "Filtered under ${emotion.displayLabel} folder head"
                        }
                        MemoryListSection(
                            key = "emotion_${emotion.name}",
                            title = label,
                            subtitle = sub,
                            emotionAccent = emotion,
                            memories = items
                        )
                    }
            }

            MemoryGroupBy.TYPE -> {
                sorted.groupBy { MemoryType.safeValueOf(it.memoryType) }
                    .entries
                    .map { (type, items) ->
                        val dominantEmotion = dominantEmotionFor(items)
                        val title = when (type) {
                            MemoryType.STORY -> "Stories & Notes"
                            MemoryType.PHOTO -> "Photo Albums"
                            MemoryType.TRADITION -> "Family Traditions"
                            MemoryType.EVENT -> "Family Events"
                            MemoryType.VOICE_NOTE -> "Voice Notes"
                        }
                        MemoryListSection(
                            key = "type_${type.name}",
                            title = title,
                            subtitle = "${items.size} ${if (items.size == 1) "entry" else "entries"} • ${type.displayLabel}",
                            emotionAccent = dominantEmotion,
                            memories = items
                        )
                    }
            }

            MemoryGroupBy.PERIOD -> {
                sorted.groupBy { periodBucketKeyAndLabel(it.eventDate) }
                    .entries
                    .map { (bucket, items) ->
                        val (key, label) = bucket
                        MemoryListSection(
                            key = "period_$key",
                            title = label,
                            subtitle = "${items.size} ${if (items.size == 1) "memory" else "memories"}",
                            emotionAccent = dominantEmotionFor(items),
                            memories = items
                        )
                    }
            }
        }
    }

    private fun dominantEmotionFor(items: List<FamilyMemory>): MemoryEmotionColor =
        items.asSequence()
            .map { emotionColorOf(it) }
            .firstOrNull { it != MemoryEmotionColor.NONE }
            ?: MemoryEmotionColor.NONE

    private fun periodBucketKeyAndLabel(rawDate: String): Pair<String, String> {
        val parts = DateFormatHelper.parseDateParts(rawDate)
            ?: return "undated" to "Undated Memories"
        val year = parts.year
        val month = parts.month
        return when {
            year != null && month != null && month in 1..12 -> {
                val monthName = MONTH_ABBREVIATIONS[month - 1]
                "${year}_${month.toString().padStart(2, '0')}" to "$monthName $year"
            }
            year != null -> "$year" to "$year"
            else -> "seasonal" to "Recurring Dates"
        }
    }

    /**
     * Counts memories per selectable emotion color (`GREEN`, `BLUE`, `RED`).
     */
    fun emotionCounts(memories: List<FamilyMemory>): Map<MemoryEmotionColor, Int> {
        if (memories.isEmpty()) return emptyMap()
        val counts = LinkedHashMap<MemoryEmotionColor, Int>(3)
        MemoryEmotionColor.selectableColors.forEach { counts[it] = 0 }
        memories.forEach { mem ->
            val color = emotionColorOf(mem)
            if (color != MemoryEmotionColor.NONE) {
                counts[color] = (counts[color] ?: 0) + 1
            }
        }
        return counts
    }

    /**
     * Sorts memories strictly newest-first by creation timestamp ([FamilyMemory.effectiveSortMillis]),
     * falling back to [FamilyMemory.eventDate] so newly added memories push older ones below.
     */
    fun sortNewestFirst(memories: List<FamilyMemory>): List<FamilyMemory> =
        memories.sortedWith(
            compareByDescending<FamilyMemory> { it.effectiveSortMillis }
                .thenByDescending { it.eventDate }
                .thenByDescending { it.id }
        )

    /**
     * Derives a non-empty Firestore-compliant title when the user writes a memory note
     * without filling in the optional short headline field.
     */
    fun resolveMemoryTitle(rawTitle: String, rawStory: String): String {
        val cleanTitle = rawTitle.trim().take(160)
        if (cleanTitle.isNotBlank()) return cleanTitle
        val firstLine = rawStory.trim().lineSequence().firstOrNull()?.trim().orEmpty()
        if (firstLine.isBlank()) return ""
        return if (firstLine.length <= 56) firstLine else "${firstLine.take(53).trimEnd()}…"
    }
}
