package com.example

import com.example.data.local.BackupManager
import com.example.domain.ai.RelativeDescriptionParser
import com.example.domain.i18n.CallingNameResolver
import com.example.domain.i18n.KinshipTerminologyCatalog
import com.example.domain.i18n.LanguageRegistry
import com.example.domain.i18n.TerminologyLayer
import com.example.domain.model.CallingNameTargetType
import com.example.domain.model.CustomCallingName
import com.example.domain.model.FamilyEvent
import com.example.domain.model.FamilyMemory
import com.example.domain.model.FamilyTree
import com.example.domain.model.Gender
import com.example.domain.model.KinshipKey
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import com.example.domain.model.ResolvedRelation
import com.example.domain.model.VisualMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MultilingualAndBackupTest {

    @Test
    fun `3-layer calling name resolution obeys custom then regional then standard then structural fallback`() {
        val relation = ResolvedRelation(
            kinshipKey = KinshipKey.PATERNAL_YOUNGER_UNCLE,
            displayTitle = "Paternal Uncle (Younger)",
            chainDescription = "Self -> Father -> Younger Brother",
            explanation = "Father's younger brother",
            steps = emptyList()
        )

        // Regional Kongu Tamil term vs Standard Tamil term
        val kongu = CallingNameResolver.resolveForLanguage(relation, "u1", "ta", "IN-TN-KONGU", emptyList())
        assertEquals("சின்னப்பா", kongu.displayTerm)
        assertEquals(TerminologyLayer.REGIONAL, kongu.layer)

        val stdTa = CallingNameResolver.resolveForLanguage(relation, "u1", "ta", "IN-TN", emptyList())
        assertEquals("சித்தப்பா", stdTa.displayTerm)
        assertEquals(TerminologyLayer.STANDARD, stdTa.layer)

        // Custom calling name overrides regional & standard
        val custom = CustomCallingName(
            id = "c1",
            targetType = CallingNameTargetType.PERSON.name,
            targetId = "u1",
            languageCode = "ta",
            callingName = "சித்தப்பா அண்ணன்",
            preferred = true
        )
        val overridden = CallingNameResolver.resolveForLanguage(relation, "u1", "ta", "IN-TN-KONGU", listOf(custom))
        assertEquals("சித்தப்பா அண்ணன்", overridden.displayTerm)
        assertEquals(TerminologyLayer.CUSTOM, overridden.layer)

        // Unseeded language produces labeled structural description without modifying underlying relation
        val fallback = CallingNameResolver.resolveForLanguage(relation, "u1", "ja", "GLOBAL", emptyList())
        assertEquals(TerminologyLayer.DESCRIPTION, fallback.layer)
        assertTrue(fallback.displayTerm.startsWith("[Description]"))
    }

    @Test
    fun `language registry covers 25 languages including rtl and completeness metrics`() {
        assertEquals(25, LanguageRegistry.allLanguages.size)
        assertTrue(LanguageRegistry.isRtlLanguage("ar"))
        assertTrue(LanguageRegistry.isRtlLanguage("ur"))
        assertTrue(KinshipTerminologyCatalog.completenessPercentForLanguage("ta") >= 90)
        assertTrue(KinshipTerminologyCatalog.completenessPercentForLanguage("hi") >= 90)
    }

    @Test
    fun `multilingual search matches native Tamil script`() {
        val uncle = Person(id = "u1", fullName = "Venkatesh", gender = Gender.MALE.name)
        val relMap = mapOf(
            "u1" to listOf(
                ResolvedRelation(
                    kinshipKey = KinshipKey.PATERNAL_ELDER_UNCLE,
                    displayTitle = "Paternal Uncle (Elder)",
                    chainDescription = "Father's Elder Brother",
                    explanation = "",
                    steps = emptyList()
                )
            )
        )
        val matches = CallingNameResolver.searchPersonsMultilingual(
            query = "பெரியப்பா",
            persons = listOf(uncle),
            trees = emptyList(),
            customNames = emptyList(),
            relationsByPersonId = relMap,
            activeLanguages = listOf("en", "ta"),
            regionCode = "IN-TN"
        )
        assertEquals(1, matches.size)
        assertEquals("Venkatesh", matches.first().fullName)
    }

    @Test
    fun `deterministic nl parser builds multi-hop chain without modifying data`() {
        val parser = RelativeDescriptionParser()
        val ref = Person(id = "self", fullName = "Aarav", gender = Gender.MALE.name)
        val proposal = parser.tryDeterministicParse(
            sentence = "He is my father's elder brother's son",
            referencePerson = ref,
            existingPersons = listOf(ref),
            existingRelationships = emptyList()
        )
        assertNotNull(proposal)
        assertEquals(3, proposal!!.newPersons.size)
        assertEquals(3, proposal.proposedEdges.size)
    }

    @Test
    fun `json backup export and import roundtrip detects duplicates`() {
        val p1 = Person(id = "p1", fullName = "Karthik Sundaram", birthDate = "1968-03-14", gender = Gender.MALE.name)
        val p2 = Person(id = "p2", fullName = "Aarav Karthik", birthDate = "1995-04-21", gender = Gender.MALE.name)
        val t1 = FamilyTree(id = "t1", treeName = "Father's Family", personIds = listOf("p1", "p2"))
        val r1 = Relationship(id = "r1", personAId = "p1", personBId = "p2", relationshipType = RelationshipType.PARENT_CHILD.name)
        val evt = FamilyEvent(id = "e1", personId = "p1", title = "Birthday", eventDate = "1968-03-14")
        val mem = FamilyMemory(id = "m1", title = "Reunion", linkedPersonIds = listOf("p1", "p2"))

        val json = BackupManager.exportToJson(listOf(t1), listOf(p1, p2), listOf(r1), emptyList(), emptyList(), listOf(evt), listOf(mem))
        val previewRes = BackupManager.parseAndPreviewImport(json, listOf(p1))
        assertTrue(previewRes.isSuccess)
        val preview = previewRes.getOrThrow()
        assertEquals(1, preview.newTreeCount)
        assertEquals(2, preview.newPersonCount)
        assertEquals(1, preview.newRelationshipCount)
        assertTrue("Karthik Sundaram" in preview.duplicatePersonNames)
    }

    @Test
    fun `primary languages resolve self, cousins, in-laws, and grand-kin without Description prefix`() {
        val primaryLangs = listOf("en", "ta", "hi", "te", "ml", "kn")
        val keys = listOf(
            KinshipKey.SELF to "Self",
            KinshipKey.SON_IN_LAW to "Son-in-Law",
            KinshipKey.DAUGHTER_IN_LAW to "Daughter-in-Law",
            KinshipKey.GRANDSON to "Grandson",
            KinshipKey.GRANDDAUGHTER_IN_LAW to "Granddaughter-in-Law",
            KinshipKey.CO_PARENT_IN_LAW to "Co-Parent-in-Law",
            KinshipKey.CO_FATHER_IN_LAW to "Co-Father-in-Law",
            KinshipKey.CO_MOTHER_IN_LAW to "Co-Mother-in-Law",
            KinshipKey.FOSTER_SON to "Foster Son",
            KinshipKey.FOSTER_DAUGHTER to "Foster Daughter",
            KinshipKey.GUARDIAN_FEMALE to "Guardian (Female)",
            KinshipKey.COUSIN_FEMALE to "Cousin (Sister)",
            KinshipKey.MATERNAL_PARALLEL_COUSIN_FEMALE to "Maternal Cousin (Female)"
        )

        for ((key, title) in keys) {
            val rel = ResolvedRelation(
                kinshipKey = key,
                displayTitle = title,
                chainDescription = "Self -> ...",
                explanation = title,
                steps = emptyList()
            )
            for (lang in primaryLangs) {
                val resolved = CallingNameResolver.resolveForLanguage(rel, "p1", lang, "GLOBAL", emptyList())
                assertTrue(
                    "Expected real term without [Description] for $key in $lang, got ${resolved.displayTerm}",
                    !resolved.displayTerm.startsWith("[Description]")
                )
                assertTrue(resolved.layer != TerminologyLayer.DESCRIPTION)
            }
        }

        // Composed clear description for EXTENDED_RELATIVE must not contain [Description]
        val composed = ResolvedRelation(
            kinshipKey = KinshipKey.EXTENDED_RELATIVE,
            displayTitle = "Cousin's Father-in-Law",
            chainDescription = "Self -> Mother -> Sister -> Daughter -> Husband -> Father",
            explanation = "Composed relation",
            steps = emptyList()
        )
        val composedEn = CallingNameResolver.resolveForLanguage(composed, "p2", "en", "GLOBAL", emptyList())
        val composedTa = CallingNameResolver.resolveForLanguage(composed, "p2", "ta", "GLOBAL", emptyList())
        assertEquals("Cousin's Father-in-Law", composedEn.displayTerm)
        assertEquals("Cousin's Father-in-Law", composedTa.displayTerm)
    }

    @Test
    fun `pair-scoped custom calling names and titles stay isolated per viewer-target pair`() {
        val stepSonRel = ResolvedRelation(
            kinshipKey = KinshipKey.STEP_SON,
            displayTitle = "Stepson",
            chainDescription = "Santhi -> (Husband) Nalla Sivam -> (Son) Chandru",
            explanation = "Husband's son",
            steps = emptyList()
        )
        val crossCousinRel = ResolvedRelation(
            kinshipKey = KinshipKey.CROSS_COUSIN_MALE,
            displayTitle = "Cross-Cousin (Male)",
            chainDescription = "Me -> Aunt -> Son",
            explanation = "Aunt's son",
            steps = emptyList()
        )

        val customEntries = listOf(
            // Legacy PERSON override from owner's perspective
            CustomCallingName(
                id = "legacy_1",
                targetType = CallingNameTargetType.PERSON.name,
                targetId = "chandru",
                languageCode = "ta",
                callingName = "மாமா",
                preferred = true
            ),
            // Pair-specific calling name for Santhi -> Chandru
            CustomCallingName(
                id = "pair_1",
                targetType = CallingNameTargetType.RELATIONSHIP.name,
                targetId = CallingNameResolver.pairRelationTargetId("santhi", "chandru", stepSonRel),
                languageCode = "ta",
                callingName = "மகன்",
                preferred = true
            ),
            // Pair-specific title override for Santhi -> Chandru
            CustomCallingName(
                id = "title_1",
                targetType = CallingNameTargetType.RELATIONSHIP.name,
                targetId = CallingNameResolver.pairTitleTargetId("santhi", "chandru", stepSonRel),
                languageCode = "en",
                callingName = "Son (Raised)",
                preferred = true
            )
        )

        // Legacy PERSON override does not leak into Santhi -> Chandru; pair entry wins instead
        val santhiCallsChandru = CallingNameResolver.resolveForLanguage(
            relation = stepSonRel,
            targetPersonId = "chandru",
            languageCode = "ta",
            regionCode = "IN-TN",
            customNames = customEntries,
            fromPersonId = "santhi",
            legacyPersonScopeOwnerId = "me"
        )
        assertEquals("மகன்", santhiCallsChandru.displayTerm)

        // If pair_1 were absent, legacy_1 still wouldn't leak to Santhi -> Chandru (standard catalog term used)
        val santhiStandard = CallingNameResolver.resolveForLanguage(
            relation = stepSonRel,
            targetPersonId = "chandru",
            languageCode = "ta",
            regionCode = "IN-TN",
            customNames = listOf(customEntries.first()),
            fromPersonId = "santhi",
            legacyPersonScopeOwnerId = "me"
        )
        assertEquals("வளர்ப்பு மகன்", santhiStandard.displayTerm)
        assertEquals(TerminologyLayer.STANDARD, santhiStandard.layer)

        // Legacy override still applies for owner ("me")
        val meCallsChandru = CallingNameResolver.resolveForLanguage(
            relation = crossCousinRel,
            targetPersonId = "chandru",
            languageCode = "ta",
            regionCode = "IN-TN",
            customNames = customEntries,
            fromPersonId = "me",
            legacyPersonScopeOwnerId = "me"
        )
        assertEquals("மாமா", meCallsChandru.displayTerm)

        // Title override applies only to Santhi -> Chandru and preserves autoDetectedTitle
        val titledForSanthi = CallingNameResolver.applyCustomRelationshipTitles(
            fromPersonId = "santhi",
            targetPersonId = "chandru",
            relations = listOf(stepSonRel),
            customNames = customEntries
        ).single()
        assertEquals("Son (Raised)", titledForSanthi.displayTitle)
        assertEquals("Stepson", titledForSanthi.autoDetectedTitle)
        assertEquals("title_1", titledForSanthi.customTitleOverrideId)

        val titledForOther = CallingNameResolver.applyCustomRelationshipTitles(
            fromPersonId = "me",
            targetPersonId = "chandru",
            relations = listOf(crossCousinRel),
            customNames = customEntries
        ).single()
        assertEquals("Cross-Cousin (Male)", titledForOther.displayTitle)
        assertEquals(null, titledForOther.customTitleOverrideId)
    }

    @Test
    fun `close ones entries attach to selected person without affecting calling names`() {
        val pavayii = Person(id = "pavayii", fullName = "Pavayii", gender = Gender.FEMALE.name)
        val wifeRel = ResolvedRelation(
            kinshipKey = KinshipKey.WIFE,
            displayTitle = "Wife",
            chainDescription = "Ramaswamy -> (Wife) Pavayii",
            explanation = "Wife",
            steps = emptyList()
        )
        val closeOneEntry = CustomCallingName(
            id = "co_1",
            targetType = CallingNameTargetType.RELATIONSHIP.name,
            targetId = CallingNameResolver.closeOneTargetId("pavayii", "abc123"),
            languageCode = "en",
            callingName = "Velusamy",
            transliteration = "Salem",
            familyTradition = "Brother",
            preferred = true
        )

        val list = CallingNameResolver.closeOnesForPerson("pavayii", listOf(closeOneEntry))
        assertEquals(1, list.size)
        assertEquals("Velusamy", list.first().relativeName)
        assertEquals("Brother", list.first().relationType)
        assertEquals("Salem", list.first().note)

        // Close One entry does NOT override English calling name for Wife
        val callingEn = CallingNameResolver.resolveForLanguage(
            relation = wifeRel,
            targetPersonId = "pavayii",
            languageCode = "en",
            regionCode = "IN-TN",
            customNames = listOf(closeOneEntry)
        )
        assertEquals("Wife", callingEn.displayTerm)

        // Searching Close One name finds Pavayii
        val matches = CallingNameResolver.searchPersonsMultilingual(
            query = "Velusamy",
            persons = listOf(pavayii),
            trees = emptyList(),
            customNames = listOf(closeOneEntry),
            relationsByPersonId = mapOf("pavayii" to listOf(wifeRel)),
            activeLanguages = listOf("en", "ta"),
            regionCode = "IN-TN"
        )
        assertEquals(listOf(pavayii), matches)
    }

    @Test
    fun `close one metadata encodes DOB and important details within 120 chars and round trips`() {
        val pavayii = Person(id = "pavayii", fullName = "Pavayii", gender = Gender.FEMALE.name)
        val encoded = CallingNameResolver.encodeCloseOneDetails(
            birthDate = "1988-05-14",
            phone = "+91 98765 43210",
            location = "Madurai | Tamil Nadu",
            occupation = "Retired School Teacher & Community Organizer With A Very Long Title Exceeding Normal Size"
        )
        assertTrue(encoded.length <= 120)

        val closeOneEntry = CustomCallingName(
            id = "co_2",
            targetType = CallingNameTargetType.RELATIONSHIP.name,
            targetId = CallingNameResolver.closeOneTargetId("pavayii", "def456"),
            languageCode = "en",
            callingName = "Meenakshi",
            transliteration = "Lives near temple street",
            pronunciation = encoded,
            familyTradition = "Sister",
            preferred = true
        )

        val records = CallingNameResolver.closeOnesForPerson("pavayii", listOf(closeOneEntry))
        assertEquals(1, records.size)
        val record = records.first()
        assertEquals("1988-05-14", record.birthDate)
        assertEquals("+91 98765 43210", record.phone)
        assertEquals("Madurai   Tamil Nadu", record.location)
        assertTrue(record.occupation.startsWith("Retired School Teacher"))
        assertEquals("Lives near temple street", record.note)

        // Searching by Close One's location or DOB finds owner person
        val byLocation = CallingNameResolver.searchPersonsMultilingual(
            query = "Madurai",
            persons = listOf(pavayii),
            trees = emptyList(),
            customNames = listOf(closeOneEntry),
            relationsByPersonId = emptyMap(),
            activeLanguages = listOf("en"),
            regionCode = "IN-TN"
        )
        assertEquals(listOf(pavayii), byLocation)

        // Legacy entries without encoded details keep empty DOB/details cleanly
        val legacyEntry = closeOneEntry.copy(id = "co_legacy", pronunciation = "")
        val legacyRecord = CallingNameResolver.closeOnesForPerson("pavayii", listOf(legacyEntry)).single()
        assertEquals("", legacyRecord.birthDate)
        assertEquals("", legacyRecord.phone)
        assertEquals("", legacyRecord.location)
        assertEquals("", legacyRecord.occupation)
    }

    @Test
    fun `friend best friend known person and known relative translate across all 25 languages`() {
        val customLabels = listOf("Friend", "Best Friend", "Known Person", "Known Relative")
        for (label in customLabels) {
            val rel = ResolvedRelation(
                kinshipKey = KinshipKey.CUSTOM,
                displayTitle = label,
                chainDescription = "Self -> ($label) Target",
                explanation = label,
                steps = emptyList(),
                customForwardOrInverseLabel = label
            )
            for (lang in LanguageRegistry.allLanguages) {
                val resolved = CallingNameResolver.resolveForLanguage(
                    relation = rel,
                    targetPersonId = "p_friend",
                    languageCode = lang.code,
                    regionCode = "GLOBAL",
                    customNames = emptyList()
                )
                assertTrue(
                    "Missing translation for '$label' in ${lang.code}",
                    resolved.displayTerm.isNotBlank() && !resolved.displayTerm.startsWith("[Description]")
                )
                if (lang.code != "en") {
                    assertTrue(
                        "Expected non-English translation for '$label' in ${lang.code}, got '${resolved.displayTerm}'",
                        !resolved.displayTerm.equals(label, ignoreCase = true)
                    )
                }
            }
        }

        val manoj = Person(id = "m1", fullName = "Manoj", gender = Gender.MALE.name)
        val bestFriendRel = ResolvedRelation(
            kinshipKey = KinshipKey.CUSTOM,
            displayTitle = "Best Friend",
            chainDescription = "Me -> (Best Friend) Manoj",
            explanation = "Best Friend",
            steps = emptyList(),
            customForwardOrInverseLabel = "Best Friend"
        )
        val tamilMatches = CallingNameResolver.searchPersonsMultilingual(
            query = "சிறந்த நண்பர்",
            persons = listOf(manoj),
            trees = emptyList(),
            customNames = emptyList(),
            relationsByPersonId = mapOf("m1" to listOf(bestFriendRel)),
            activeLanguages = listOf("en", "ta"),
            regionCode = "IN-TN"
        )
        assertEquals(listOf(manoj), tamilMatches)
    }

    @Test
    fun `district and state persist in backup roundtrip and match search, and deprecated styles fall back safely`() {
        val personWithFullAddress = Person(
            id = "p_loc",
            fullName = "Nithya Kumar",
            age = "53",
            city = "Pollachi",
            district = "Coimbatore",
            state = "Tamil Nadu",
            country = "India",
            place = "Gandhi Nagar"
        )
        val subTree = FamilyTree(
            id = "t_sub",
            treeName = "Nithya Maternal Sub-Tree",
            parentTreeId = "t_root",
            anchorPersonId = "p_loc",
            personIds = listOf("p_loc")
        )
        val json = BackupManager.exportToJson(
            listOf(subTree),
            listOf(personWithFullAddress),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList(),
            emptyList()
        )
        val preview = BackupManager.parseAndPreviewImport(json, emptyList()).getOrThrow()
        val imported = preview.payload.persons.single()
        val importedTree = preview.payload.trees.single()
        assertEquals("53", imported.age)
        assertEquals("Gandhi Nagar", imported.place)
        assertEquals("Pollachi", imported.city)
        assertEquals("Coimbatore", imported.district)
        assertEquals("Tamil Nadu", imported.state)
        assertEquals("India", imported.country)
        assertEquals("t_root", importedTree.parentTreeId)
        assertEquals("p_loc", importedTree.anchorPersonId)

        val districtMatch = CallingNameResolver.searchPersonsMultilingual(
            query = "Coimbatore",
            persons = listOf(imported),
            trees = emptyList(),
            customNames = emptyList(),
            relationsByPersonId = emptyMap(),
            activeLanguages = listOf("en"),
            regionCode = "GLOBAL"
        )
        val stateMatch = CallingNameResolver.searchPersonsMultilingual(
            query = "Tamil Nadu",
            persons = listOf(imported),
            trees = emptyList(),
            customNames = emptyList(),
            relationsByPersonId = emptyMap(),
            activeLanguages = listOf("en"),
            regionCode = "GLOBAL"
        )
        assertEquals(listOf(imported), districtMatch)
        assertEquals(listOf(imported), stateMatch)

        assertEquals(VisualMode.TRADITIONAL_TREE, VisualMode.safeValueOf("CONSTELLATION"))
        assertEquals(VisualMode.TRADITIONAL_TREE, VisualMode.safeValueOf("REAL_TREE"))
        assertEquals(VisualMode.TRADITIONAL_TREE, VisualMode.safeValueOf("PETAL_MANDALA"))
        assertTrue(VisualMode.entries.none {
            it.displayLabel.contains("Constellation", ignoreCase = true) ||
                it.displayLabel.contains("Real Tree", ignoreCase = true) ||
                it.displayLabel.contains("Lotus", ignoreCase = true)
        })
    }
}


