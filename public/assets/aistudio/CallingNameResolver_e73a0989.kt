package com.example.domain.i18n

import com.example.domain.model.CallingNameTargetType
import com.example.domain.model.CustomCallingName
import com.example.domain.model.FamilyTree
import com.example.domain.model.KinshipKey
import com.example.domain.model.Person
import com.example.domain.model.ResolvedRelation
import com.example.domain.model.VerificationStatus

enum class TerminologyLayer(val label: String) {
    CUSTOM("Custom Family Name"),
    REGIONAL("Regional Term"),
    STANDARD("Standard Term"),
    DESCRIPTION("Structural Description")
}

data class ResolvedCallingName(
    val languageCode: String,
    val languageName: String,
    val displayTerm: String,
    val transliteration: String,
    val pronunciation: String,
    val layer: TerminologyLayer,
    val verificationStatus: VerificationStatus,
    val culturalNotes: String = "",
    val customEntryId: String? = null,
    val allOptionsInLanguage: List<String> = emptyList(),
)

data class ScopedCustomEntry(
    val scopeLabel: String,
    val entry: CustomCallingName,
)

data class CloseOneRecord(
    val id: String,
    val ownerPersonId: String,
    val relativeName: String,
    val relationType: String,
    val note: String = "",
    val birthDate: String = "",
    val phone: String = "",
    val location: String = "",
    val occupation: String = "",
)

data class CloseOneDetailsMetadata(
    val birthDate: String = "",
    val phone: String = "",
    val location: String = "",
    val occupation: String = "",
)

object CallingNameResolver {

    fun relationKeySegment(relation: ResolvedRelation): String =
        if (!relation.customRelationId.isNullOrBlank()) "custom_${relation.customRelationId}"
        else relation.kinshipKey.name

    fun pairRelationTargetId(
        fromPersonId: String,
        toPersonId: String,
        relation: ResolvedRelation,
    ): String = "pair:$fromPersonId:$toPersonId:${relationKeySegment(relation)}".take(160)

    fun pairTargetId(fromPersonId: String, toPersonId: String): String =
        "pair:$fromPersonId:$toPersonId".take(160)

    fun pairTitleTargetId(
        fromPersonId: String,
        toPersonId: String,
        relation: ResolvedRelation,
    ): String = "title:$fromPersonId:$toPersonId:${relationKeySegment(relation)}".take(160)

    fun pairAllTitlesTargetId(fromPersonId: String, toPersonId: String): String =
        "title:$fromPersonId:$toPersonId".take(160)

    fun isTitleOverrideTargetId(targetId: String): Boolean =
        targetId.startsWith("title:")

    fun isCloseOneTargetId(targetId: String): Boolean =
        targetId.startsWith("closeone:")

    fun closeOneTargetId(personId: String, entryKey: String): String =
        "closeone:$personId:$entryKey".take(160)

    fun encodeCloseOneDetails(
        birthDate: String = "",
        phone: String = "",
        location: String = "",
        occupation: String = "",
    ): String {
        fun clean(value: String): String =
            value.replace('|', ' ')
                .replace('\n', ' ')
                .replace('\r', ' ')
                .trim()

        val rawFields = listOf(
            "d" to clean(birthDate).take(16),
            "p" to clean(phone).take(24),
            "l" to clean(location).take(40),
            "o" to clean(occupation).take(48)
        ).filter { it.second.isNotEmpty() }
        if (rawFields.isEmpty()) return ""

        val maxLen = 120
        val result = StringBuilder()
        for ((key, value) in rawFields) {
            val prefix = if (result.isEmpty()) "$key=" else "|$key="
            val remaining = maxLen - result.length - prefix.length
            if (remaining <= 0) break
            val clippedValue = value.take(remaining).trimEnd()
            if (clippedValue.isNotEmpty()) {
                result.append(prefix).append(clippedValue)
            }
        }
        return result.toString()
    }

    fun decodeCloseOneDetails(raw: String): CloseOneDetailsMetadata {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return CloseOneDetailsMetadata()
        val hasTaggedFormat = trimmed.split("|").any { segment ->
            segment.startsWith("d=") ||
                segment.startsWith("p=") ||
                segment.startsWith("l=") ||
                segment.startsWith("o=")
        }
        if (!hasTaggedFormat) return CloseOneDetailsMetadata()
        var birthDate = ""
        var phone = ""
        var location = ""
        var occupation = ""
        trimmed.split("|").forEach { segment ->
            val idx = segment.indexOf('=')
            if (idx > 0) {
                val key = segment.substring(0, idx)
                val value = segment.substring(idx + 1).trim()
                when (key) {
                    "d" -> birthDate = value
                    "p" -> phone = value
                    "l" -> location = value
                    "o" -> occupation = value
                }
            }
        }
        return CloseOneDetailsMetadata(
            birthDate = birthDate,
            phone = phone,
            location = location,
            occupation = occupation
        )
    }

    fun closeOnesForPerson(
        personId: String,
        customNames: List<CustomCallingName>,
    ): List<CloseOneRecord> {
        val prefix = "closeone:$personId:"
        return customNames
            .filter {
                it.targetType == CallingNameTargetType.RELATIONSHIP.name &&
                    it.targetId.startsWith(prefix) &&
                    it.callingName.isNotBlank()
            }
            .map { entry ->
                val details = decodeCloseOneDetails(entry.pronunciation)
                CloseOneRecord(
                    id = entry.id,
                    ownerPersonId = personId,
                    relativeName = entry.callingName,
                    relationType = entry.familyTradition.ifBlank { "Close One" },
                    note = entry.transliteration,
                    birthDate = details.birthDate,
                    phone = details.phone,
                    location = details.location,
                    occupation = details.occupation
                )
            }
    }

    /**
     * Applies user-customized relationship display titles for a specific (fromPersonId -> targetPersonId) pair
     * while preserving [ResolvedRelation.autoDetectedTitle] and [ResolvedRelation.customTitleOverrideId].
     */
    fun applyCustomRelationshipTitles(
        fromPersonId: String?,
        targetPersonId: String,
        relations: List<ResolvedRelation>,
        customNames: List<CustomCallingName>,
    ): List<ResolvedRelation> {
        if (fromPersonId.isNullOrBlank() || customNames.isEmpty() || relations.isEmpty()) return relations
        val titleEntries = customNames.filter {
            it.targetType == CallingNameTargetType.RELATIONSHIP.name &&
                isTitleOverrideTargetId(it.targetId) &&
                it.callingName.isNotBlank()
        }
        if (titleEntries.isEmpty()) return relations
        val pairWideKey = pairAllTitlesTargetId(fromPersonId, targetPersonId)
        return relations.map { rel ->
            if (rel.kinshipKey == KinshipKey.NO_VISIBLE_CONNECTION || rel.kinshipKey == KinshipKey.SELF) {
                rel
            } else {
                val exactKey = pairTitleTargetId(fromPersonId, targetPersonId, rel)
                val exactMatches = titleEntries.filter { it.targetId == exactKey }
                val pairMatches = titleEntries.filter { it.targetId == pairWideKey }
                val chosen = (exactMatches.firstOrNull { it.preferred } ?: exactMatches.firstOrNull())
                    ?: (pairMatches.firstOrNull { it.preferred } ?: pairMatches.firstOrNull())
                if (chosen != null) {
                    rel.copy(
                        displayTitle = chosen.callingName,
                        autoDetectedTitle = rel.autoDetectedTitle ?: rel.displayTitle,
                        customTitleOverrideId = chosen.id
                    )
                } else {
                    rel
                }
            }
        }
    }

    /**
     * Lists all custom titles and calling names relevant to a (fromPersonId -> toPersonId) pair
     * so users can inspect, edit, or delete both pair-scoped and legacy person-level overrides.
     */
    fun customEntriesRelevantToPair(
        fromPersonId: String?,
        toPersonId: String,
        relation: ResolvedRelation?,
        customNames: List<CustomCallingName>,
        fromName: String = "From",
        toName: String = "Relative",
    ): List<ScopedCustomEntry> {
        val exactPairId = if (!fromPersonId.isNullOrBlank() && relation != null) {
            pairRelationTargetId(fromPersonId, toPersonId, relation)
        } else null
        val pairId = if (!fromPersonId.isNullOrBlank()) pairTargetId(fromPersonId, toPersonId) else null
        val exactTitleId = if (!fromPersonId.isNullOrBlank() && relation != null) {
            pairTitleTargetId(fromPersonId, toPersonId, relation)
        } else null
        val pairTitleId = if (!fromPersonId.isNullOrBlank()) pairAllTitlesTargetId(fromPersonId, toPersonId) else null

        return customNames.mapNotNull { entry ->
            when {
                entry.targetType == CallingNameTargetType.RELATIONSHIP.name && entry.targetId == exactTitleId ->
                    ScopedCustomEntry("Title ($fromName → $toName • ${relation?.autoDetectedTitle ?: relation?.displayTitle})", entry)
                entry.targetType == CallingNameTargetType.RELATIONSHIP.name && entry.targetId == pairTitleId ->
                    ScopedCustomEntry("Title ($fromName → $toName • All)", entry)
                entry.targetType == CallingNameTargetType.RELATIONSHIP.name && entry.targetId == exactPairId ->
                    ScopedCustomEntry("Calling Name ($fromName → $toName • ${relation?.autoDetectedTitle ?: relation?.displayTitle})", entry)
                entry.targetType == CallingNameTargetType.RELATIONSHIP.name && entry.targetId == pairId ->
                    ScopedCustomEntry("Calling Name ($fromName → $toName • All)", entry)
                entry.targetType == CallingNameTargetType.RELATIONSHIP.name &&
                    relation?.customRelationId != null &&
                    entry.targetId == relation.customRelationId ->
                    ScopedCustomEntry("Custom Link Calling Name", entry)
                entry.targetType == CallingNameTargetType.PERSON.name && entry.targetId == toPersonId ->
                    ScopedCustomEntry("Legacy Global ($toName)", entry)
                else -> null
            }
        }
    }

    /**
     * Resolves calling name for a given relation & target person using strict priority:
     * 1. Pair + relation-specific Custom Calling Name (fromPersonId -> targetPersonId for this relation)
     * 2. Pair-wide Custom Calling Name (fromPersonId -> targetPersonId)
     * 3. Custom edge relationship Calling Name (customRelationId)
     * 4. Legacy person-level Custom Calling Name (only when fromPersonId matches legacyPersonScopeOwnerId or is unspecified)
     * 5. Kinship-key Custom Calling Name
     * 6. Regional Term matching user's regionCode
     * 7. Standard Term for the language
     * 8. Labeled structural description fallback (never modifies the underlying relationship).
     */
    fun resolveForLanguage(
        relation: ResolvedRelation,
        targetPersonId: String,
        languageCode: String,
        regionCode: String,
        customNames: List<CustomCallingName>,
        fromPersonId: String? = null,
        legacyPersonScopeOwnerId: String? = null,
    ): ResolvedCallingName {
        val langInfo = LanguageRegistry.byCode(languageCode)
        val allowLegacyPersonScope = fromPersonId.isNullOrBlank() ||
            legacyPersonScopeOwnerId.isNullOrBlank() ||
            fromPersonId == legacyPersonScopeOwnerId

        val exactPairId = if (!fromPersonId.isNullOrBlank()) pairRelationTargetId(fromPersonId, targetPersonId, relation) else null
        val pairWideId = if (!fromPersonId.isNullOrBlank()) pairTargetId(fromPersonId, targetPersonId) else null

        val langCustoms = customNames.filter {
            it.languageCode.equals(languageCode, ignoreCase = true) &&
                !isTitleOverrideTargetId(it.targetId) &&
                !isCloseOneTargetId(it.targetId)
        }

        val pairRelationCustoms = if (exactPairId != null) {
            langCustoms.filter { it.targetType == CallingNameTargetType.RELATIONSHIP.name && it.targetId == exactPairId }
        } else emptyList()

        val pairWideCustoms = if (pairWideId != null) {
            langCustoms.filter { it.targetType == CallingNameTargetType.RELATIONSHIP.name && it.targetId == pairWideId }
        } else emptyList()

        val edgeCustoms = if (relation.customRelationId != null) {
            langCustoms.filter { it.targetType == CallingNameTargetType.RELATIONSHIP.name && it.targetId == relation.customRelationId }
        } else emptyList()

        val personCustoms = if (allowLegacyPersonScope) {
            langCustoms.filter { it.targetType == CallingNameTargetType.PERSON.name && it.targetId == targetPersonId }
        } else emptyList()

        val kinshipCustoms = langCustoms.filter {
            it.targetType == CallingNameTargetType.KINSHIP_KEY.name && it.targetId == relation.kinshipKey.name
        }

        val matchingCustoms = (pairRelationCustoms + pairWideCustoms + edgeCustoms + personCustoms + kinshipCustoms)
        val preferredCustom = listOf(
            pairRelationCustoms,
            pairWideCustoms,
            edgeCustoms,
            personCustoms,
            kinshipCustoms
        ).firstNotNullOfOrNull { bucket ->
            bucket.firstOrNull { it.preferred } ?: bucket.firstOrNull()
        }

        val catalogEntries = KinshipTerminologyCatalog.entriesFor(relation.kinshipKey, languageCode)
        val regionalEntry = catalogEntries.firstOrNull {
            it.regionCode.equals(regionCode, ignoreCase = true) && it.regionalTerm.isNotBlank()
        }
        val standardEntry = catalogEntries.firstOrNull()

        val customTranslation = if (relation.kinshipKey == KinshipKey.CUSTOM && !relation.customForwardOrInverseLabel.isNullOrBlank()) {
            CustomRelationTranslations.resolve(relation.customForwardOrInverseLabel, langInfo.code)
        } else {
            null
        }

        val allOptions = buildList {
            matchingCustoms.forEach { add("${it.callingName} (Custom)") }
            customTranslation?.term?.takeIf { it.isNotBlank() }?.let { add("$it (Standard)") }
            regionalEntry?.regionalTerm?.takeIf { it.isNotBlank() }?.let { add("$it (Regional)") }
            standardEntry?.standardTerm?.takeIf { it.isNotBlank() }?.let { add("$it (Standard)") }
        }.distinct()

        if (preferredCustom != null) {
            return ResolvedCallingName(
                languageCode = langInfo.code,
                languageName = langInfo.nativeName,
                displayTerm = preferredCustom.callingName,
                transliteration = preferredCustom.transliteration,
                pronunciation = preferredCustom.pronunciation,
                layer = TerminologyLayer.CUSTOM,
                verificationStatus = VerificationStatus.VERIFIED,
                culturalNotes = preferredCustom.familyTradition.ifBlank { "Custom family calling name" },
                customEntryId = preferredCustom.id,
                allOptionsInLanguage = allOptions
            )
        }

        // If custom relationship edge without user override, resolve built-in multilingual preset or fallback label
        if (relation.kinshipKey == KinshipKey.CUSTOM && !relation.customForwardOrInverseLabel.isNullOrBlank()) {
            if (customTranslation != null) {
                return ResolvedCallingName(
                    languageCode = langInfo.code,
                    languageName = langInfo.nativeName,
                    displayTerm = customTranslation.term,
                    transliteration = customTranslation.transliteration,
                    pronunciation = customTranslation.pronunciation,
                    layer = TerminologyLayer.STANDARD,
                    verificationStatus = VerificationStatus.VERIFIED,
                    culturalNotes = "Localized term for ${relation.customForwardOrInverseLabel}",
                    allOptionsInLanguage = (allOptions + relation.customForwardOrInverseLabel).distinct()
                )
            }
            return ResolvedCallingName(
                languageCode = langInfo.code,
                languageName = langInfo.nativeName,
                displayTerm = relation.customForwardOrInverseLabel,
                transliteration = relation.customForwardOrInverseLabel,
                pronunciation = "",
                layer = TerminologyLayer.CUSTOM,
                verificationStatus = VerificationStatus.VERIFIED,
                culturalNotes = "Custom defined relationship",
                allOptionsInLanguage = listOf(relation.customForwardOrInverseLabel)
            )
        }

        if (regionalEntry != null) {
            return ResolvedCallingName(
                languageCode = langInfo.code,
                languageName = langInfo.nativeName,
                displayTerm = regionalEntry.regionalTerm,
                transliteration = regionalEntry.transliteration,
                pronunciation = regionalEntry.pronunciation,
                layer = TerminologyLayer.REGIONAL,
                verificationStatus = regionalEntry.verificationStatus,
                culturalNotes = regionalEntry.culturalNotes,
                allOptionsInLanguage = allOptions
            )
        }

        if (standardEntry != null) {
            return ResolvedCallingName(
                languageCode = langInfo.code,
                languageName = langInfo.nativeName,
                displayTerm = standardEntry.standardTerm,
                transliteration = standardEntry.transliteration,
                pronunciation = standardEntry.pronunciation,
                layer = TerminologyLayer.STANDARD,
                verificationStatus = standardEntry.verificationStatus,
                culturalNotes = standardEntry.culturalNotes,
                allOptionsInLanguage = allOptions
            )
        }

        if (languageCode.equals("en", ignoreCase = true) || relation.kinshipKey == KinshipKey.EXTENDED_RELATIVE) {
            return ResolvedCallingName(
                languageCode = langInfo.code,
                languageName = langInfo.nativeName,
                displayTerm = relation.displayTitle,
                transliteration = relation.displayTitle,
                pronunciation = "",
                layer = if (languageCode.equals("en", ignoreCase = true)) TerminologyLayer.STANDARD else TerminologyLayer.DESCRIPTION,
                verificationStatus = VerificationStatus.COMMUNITY_REVIEW,
                culturalNotes = relation.explanation.ifBlank { relation.chainDescription },
                allOptionsInLanguage = (allOptions + "${relation.displayTitle} (Clear Relation)").distinct()
            )
        }

        return ResolvedCallingName(
            languageCode = langInfo.code,
            languageName = langInfo.nativeName,
            displayTerm = "[Description] ${relation.displayTitle}",
            transliteration = relation.chainDescription,
            pronunciation = "",
            layer = TerminologyLayer.DESCRIPTION,
            verificationStatus = VerificationStatus.UNVERIFIED,
            culturalNotes = "No verified calling term yet in ${langInfo.englishName}; showing structural description.",
            allOptionsInLanguage = allOptions
        )
    }

    /**
     * Collects ALL calling names for a person across languages and custom aliases (stacked down below).
     */
    fun resolveAllCallingNamesForPerson(
        relations: List<ResolvedRelation>,
        personId: String,
        languages: List<String>,
        regionCode: String,
        customNames: List<CustomCallingName>,
        fromPersonId: String? = null,
        legacyPersonScopeOwnerId: String? = null,
    ): List<Pair<ResolvedRelation, List<ResolvedCallingName>>> {
        return relations.map { rel ->
            val resolvedPerLang = languages.distinct().map { lang ->
                resolveForLanguage(
                    relation = rel,
                    targetPersonId = personId,
                    languageCode = lang,
                    regionCode = regionCode,
                    customNames = customNames,
                    fromPersonId = fromPersonId,
                    legacyPersonScopeOwnerId = legacyPersonScopeOwnerId
                )
            }
            rel to resolvedPerLang
        }
    }

    /**
     * Precomputes a single lowercase search corpus string per person ID so interactive search
     * filtering runs in sub-millisecond time without re-evaluating calling rules per keystroke.
     */
    fun buildSearchIndex(
        persons: List<Person>,
        trees: List<FamilyTree>,
        customNames: List<CustomCallingName>,
        relationsByPersonId: Map<String, List<ResolvedRelation>>,
        callingNamesByPersonId: Map<String, List<Pair<ResolvedRelation, List<ResolvedCallingName>>>>,
        activeLanguages: List<String>,
        regionCode: String,
        displayNameByPersonId: Map<String, String> = emptyMap(),
        referencePersonId: String? = null,
        legacyPersonScopeOwnerId: String? = null,
    ): Map<String, String> {
        val treesByPersonId = mutableMapOf<String, MutableList<FamilyTree>>()
        trees.forEach { t ->
            t.personIds.forEach { pid ->
                treesByPersonId.getOrPut(pid) { mutableListOf() }.add(t)
            }
        }
        val langSet = activeLanguages.map { it.lowercase() }.toSet()
        return persons.associate { person ->
            val memberTrees = treesByPersonId[person.id].orEmpty()
            val rels = relationsByPersonId[person.id].orEmpty()
            val customMatches = customNames.filter {
                (it.targetType == CallingNameTargetType.PERSON.name && it.targetId == person.id) ||
                    (it.targetType == CallingNameTargetType.RELATIONSHIP.name &&
                        it.targetId.startsWith("closeone:${person.id}:")) ||
                    (it.targetType == CallingNameTargetType.RELATIONSHIP.name &&
                        !referencePersonId.isNullOrBlank() &&
                        (it.targetId.startsWith("pair:$referencePersonId:${person.id}") ||
                            it.targetId.startsWith("title:$referencePersonId:${person.id}")))
            }
            val precomputedPairs = callingNamesByPersonId[person.id]
            val resolvedTerms = if (precomputedPairs != null) {
                precomputedPairs.flatMap { (_, terms) ->
                    terms.filter { it.languageCode.lowercase() in langSet }
                }
            } else {
                rels.flatMap { rel ->
                    activeLanguages.map { lang ->
                        resolveForLanguage(
                            relation = rel,
                            targetPersonId = person.id,
                            languageCode = lang,
                            regionCode = regionCode,
                            customNames = customNames,
                            fromPersonId = referencePersonId,
                            legacyPersonScopeOwnerId = legacyPersonScopeOwnerId
                        )
                    }
                }
            }
            val corpus = buildString {
                fun appendToken(s: String?) {
                    if (!s.isNullOrBlank()) {
                        append(s.lowercase())
                        append('\n')
                    }
                }
                appendToken(person.fullName)
                appendToken(displayNameByPersonId[person.id])
                appendToken(person.nickname)
                appendToken(person.place)
                appendToken(person.city)
                appendToken(person.district)
                appendToken(person.state)
                appendToken(person.country)
                appendToken(person.age)
                appendToken(
                    com.example.domain.engine.AgeCalculationHelper.formatPersonAgeLabel(
                        birthDate = person.birthDate,
                        deathDate = person.deathDate,
                        living = person.living,
                        manualAge = person.age
                    )
                )
                appendToken(person.occupation)
                memberTrees.forEach {
                    appendToken(it.treeName)
                    appendToken(it.description)
                }
                rels.forEach {
                    appendToken(it.displayTitle)
                    appendToken(it.autoDetectedTitle)
                    appendToken(it.chainDescription)
                }
                customMatches.forEach {
                    appendToken(it.callingName)
                    appendToken(it.transliteration)
                    if (isCloseOneTargetId(it.targetId)) {
                        appendToken(it.familyTradition)
                        val details = decodeCloseOneDetails(it.pronunciation)
                        appendToken(details.birthDate)
                        appendToken(details.phone)
                        appendToken(details.location)
                        appendToken(details.occupation)
                    }
                }
                resolvedTerms.forEach {
                    appendToken(it.displayTerm)
                    appendToken(it.transliteration)
                }
            }
            person.id to corpus
        }
    }

    /**
     * Searches persons across names, nicknames, city, district, state, country, tree names,
     * relationship titles, AND all multilingual calling names (native scripts + transliterations).
     */
    fun searchPersonsMultilingual(
        query: String,
        persons: List<Person>,
        trees: List<FamilyTree>,
        customNames: List<CustomCallingName>,
        relationsByPersonId: Map<String, List<ResolvedRelation>>,
        activeLanguages: List<String>,
        regionCode: String,
        displayNameByPersonId: Map<String, String> = emptyMap(),
        referencePersonId: String? = null,
        legacyPersonScopeOwnerId: String? = null,
    ): List<Person> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return persons
        val index = buildSearchIndex(
            persons = persons,
            trees = trees,
            customNames = customNames,
            relationsByPersonId = relationsByPersonId,
            callingNamesByPersonId = emptyMap(),
            activeLanguages = activeLanguages,
            regionCode = regionCode,
            displayNameByPersonId = displayNameByPersonId,
            referencePersonId = referencePersonId,
            legacyPersonScopeOwnerId = legacyPersonScopeOwnerId
        )
        return persons.filter { person -> index[person.id]?.contains(q) == true }
    }
}
