package com.example

import com.example.domain.engine.RelationshipGraphEngine
import com.example.domain.model.BiologicalStatus
import com.example.domain.model.BirthOrder
import com.example.domain.model.FamilyTree
import com.example.domain.model.Gender
import com.example.domain.model.KinshipKey
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RelationshipGraphEngineTest {

    private fun person(
        id: String,
        name: String,
        gender: Gender,
        birthDate: String = "",
        order: BirthOrder = BirthOrder.UNKNOWN,
        hidden: Boolean = false,
    ) = Person(
        id = id,
        fullName = name,
        gender = gender.name,
        birthDate = birthDate,
        birthOrder = order.name,
        hiddenFromGuests = hidden
    )

    private fun parentChild(id: String, parent: String, child: String, bio: BiologicalStatus = BiologicalStatus.BIOLOGICAL) =
        Relationship(
            id = id,
            personAId = parent,
            personBId = child,
            relationshipType = RelationshipType.PARENT_CHILD.name,
            biologicalStatus = bio.name
        )

    private fun spouse(id: String, a: String, b: String, status: PartnershipStatus = PartnershipStatus.MARRIED) =
        Relationship(
            id = id,
            personAId = a,
            personBId = b,
            relationshipType = RelationshipType.PARTNERSHIP.name,
            partnershipStatus = status.name
        )

    @Test
    fun `all 18 deterministic kinship and edge-case scenarios resolve accurately`() {
        val patGpa = person("pgpa", "Sundaram", Gender.MALE, "1938")
        val patGma = person("pgma", "Meenakshi", Gender.FEMALE, "1943")
        val matGpa = person("mgpa", "Raghavan", Gender.MALE, "1940")
        val matGma = person("mgma", "Lakshmi", Gender.FEMALE, "1945")

        val father = person("father", "Karthik", Gender.MALE, "1968-03-14", BirthOrder.YOUNGER)
        val elderUncle = person("periyappa", "Venkatesh", Gender.MALE, "1964", BirthOrder.ELDER)
        val youngerUncle = person("chithappa", "Bala", Gender.MALE, "1970", BirthOrder.YOUNGER)
        val patAunt = person("athai", "Revathi", Gender.FEMALE, "1972")

        val mother = person("mother", "Kavitha", Gender.FEMALE, "1972-07-09", BirthOrder.ELDER)
        val matUncle = person("mama", "Arvind", Gender.MALE, "1975", BirthOrder.YOUNGER)
        val matUncleWife = person("mami", "Deepa", Gender.FEMALE, "1977")
        val matAunt = person("chithi", "Priya", Gender.FEMALE, "1978", BirthOrder.YOUNGER)

        val self = person("self", "Aarav", Gender.MALE, "1995-04-21", BirthOrder.ELDER)
        val sister = person("sister", "Divya", Gender.FEMALE, "1998", BirthOrder.YOUNGER)
        val spouse = person("spouse", "Ananya", Gender.FEMALE, "1996")
        val spouseElderBro = person("sbro", "Vikram", Gender.MALE, "1992", BirthOrder.ELDER)

        val halfSibling = person("half", "Rohan", Gender.MALE, "2004")
        val stepParent = person("stepm", "Neha", Gender.FEMALE, "1975")
        val adoptiveSon = person("adson", "Kiran", Gender.MALE, "2018")
        val exSpouse = person("ex", "Mira", Gender.FEMALE, "1995")
        val cousinParallel = person("pcousin", "Siddharth", Gender.MALE, "1994")
        val crossCousinAndBil = person("arjun", "Arjun", Gender.MALE, "1993")
        val sibFallbackA = person("sfa", "Manoj", Gender.MALE, "1990", BirthOrder.ELDER)
        val sibFallbackB = person("sfb", "Sanjay", Gender.MALE, "1994", BirthOrder.YOUNGER)

        val hiddenParent = person("hparent", "Secret Link", Gender.MALE, "1965", hidden = true)
        val hiddenDescendant = person("hchild", "Hidden Cousin", Gender.FEMALE, "1997")

        val people = listOf(
            patGpa, patGma, matGpa, matGma,
            father, elderUncle, youngerUncle, patAunt,
            mother, matUncle, matUncleWife, matAunt,
            self, sister, spouse, spouseElderBro,
            halfSibling, stepParent, adoptiveSon, exSpouse,
            cousinParallel, crossCousinAndBil, sibFallbackA, sibFallbackB,
            hiddenParent, hiddenDescendant
        )

        val rels = listOf(
            parentChild("1", patGpa.id, father.id),
            parentChild("2", patGpa.id, elderUncle.id),
            parentChild("3", patGpa.id, youngerUncle.id),
            parentChild("4", patGpa.id, patAunt.id),
            parentChild("5", patGma.id, father.id),

            parentChild("6", matGpa.id, mother.id),
            parentChild("7", matGpa.id, matUncle.id),
            parentChild("8", matGpa.id, matAunt.id),
            parentChild("9", matGma.id, mother.id),

            parentChild("10", father.id, self.id),
            parentChild("11", mother.id, self.id),
            parentChild("12", father.id, sister.id),
            parentChild("13", mother.id, sister.id),

            // Half-sibling sharing father + stepmother
            spouse("14", father.id, stepParent.id),
            parentChild("15", father.id, halfSibling.id),
            parentChild("16", stepParent.id, halfSibling.id),

            // Adoptive child + ex-spouse
            parentChild("17", self.id, adoptiveSon.id, BiologicalStatus.ADOPTIVE),
            spouse("18", self.id, exSpouse.id, PartnershipStatus.DIVORCED),

            // Spouse + spouse's elder brother
            spouse("19", self.id, spouse.id),
            parentChild("20", matGpa.id, spouseElderBro.id).copy(personAId = "f_inlaw"), // handled below
            spouse("21", matUncle.id, matUncleWife.id),

            // Parallel & Cross cousins + Arjun ALSO Brother-in-law & Custom Mentor!
            parentChild("22", elderUncle.id, cousinParallel.id),
            parentChild("23", matUncle.id, crossCousinAndBil.id),
            spouse("24", crossCousinAndBil.id, sister.id),
            Relationship(
                id = "25",
                personAId = crossCousinAndBil.id,
                personBId = self.id,
                relationshipType = RelationshipType.CUSTOM.name,
                biologicalStatus = BiologicalStatus.SOCIAL.name,
                customForwardLabel = "Childhood Mentor",
                customInverseLabel = "Mentee",
                symmetric = false
            ),

            // Direct sibling fallback when parents unknown
            Relationship(
                id = "26",
                personAId = sibFallbackA.id,
                personBId = sibFallbackB.id,
                relationshipType = RelationshipType.SIBLING_FALLBACK.name
            ),

            // Hidden intermediate relative
            parentChild("27", matGpa.id, hiddenParent.id),
            parentChild("28", hiddenParent.id, hiddenDescendant.id)
        )

        // 1. Paternal Elder Uncle
        val rElderUncle = RelationshipGraphEngine.findAllRelationships(self.id, elderUncle.id, people, rels)
        assertTrue(rElderUncle.any { it.kinshipKey == KinshipKey.PATERNAL_ELDER_UNCLE })

        // 2. Paternal Younger Uncle
        val rYoungerUncle = RelationshipGraphEngine.findAllRelationships(self.id, youngerUncle.id, people, rels)
        assertTrue(rYoungerUncle.any { it.kinshipKey == KinshipKey.PATERNAL_YOUNGER_UNCLE })

        // 3. Maternal Uncle & Aunt (younger)
        val rMatUncle = RelationshipGraphEngine.findAllRelationships(self.id, matUncle.id, people, rels)
        assertTrue(rMatUncle.any { it.kinshipKey == KinshipKey.MATERNAL_UNCLE })
        val rMatAunt = RelationshipGraphEngine.findAllRelationships(self.id, matAunt.id, people, rels)
        assertTrue(rMatAunt.any { it.kinshipKey == KinshipKey.MATERNAL_YOUNGER_AUNT })

        // 4. Maternal Uncle's Wife
        val rMami = RelationshipGraphEngine.findAllRelationships(self.id, matUncleWife.id, people, rels)
        assertTrue(rMami.any { it.kinshipKey == KinshipKey.MATERNAL_UNCLE_WIFE })

        // 5. Paternal & Maternal Grandparents
        assertEquals(KinshipKey.PATERNAL_GRANDFATHER, RelationshipGraphEngine.findAllRelationships(self.id, patGpa.id, people, rels).first().kinshipKey)
        assertEquals(KinshipKey.MATERNAL_GRANDMOTHER, RelationshipGraphEngine.findAllRelationships(self.id, matGma.id, people, rels).first().kinshipKey)

        // 6. Sibling birth order (younger sister)
        assertTrue(RelationshipGraphEngine.findAllRelationships(self.id, sister.id, people, rels).any { it.kinshipKey == KinshipKey.YOUNGER_SISTER })

        // 7. Half-sibling
        assertTrue(RelationshipGraphEngine.findAllRelationships(self.id, halfSibling.id, people, rels).any { it.kinshipKey == KinshipKey.HALF_BROTHER })

        // 8. Step-parent
        assertTrue(RelationshipGraphEngine.findAllRelationships(self.id, stepParent.id, people, rels).any { it.kinshipKey == KinshipKey.STEP_MOTHER })

        // 9. Adoptive child
        assertTrue(RelationshipGraphEngine.findAllRelationships(self.id, adoptiveSon.id, people, rels).any { it.kinshipKey == KinshipKey.ADOPTIVE_SON })

        // 10. Divorced ex-spouse
        assertTrue(RelationshipGraphEngine.findAllRelationships(self.id, exSpouse.id, people, rels).any { it.kinshipKey == KinshipKey.FORMER_WIFE })

        // 11. Paternal Parallel Cousin
        assertTrue(RelationshipGraphEngine.findAllRelationships(self.id, cousinParallel.id, people, rels).any { it.kinshipKey == KinshipKey.PATERNAL_PARALLEL_COUSIN_MALE })

        // 12. MULTIPLE RELATION NAMES FOR ONE PERSON (Arjun = Cross-Cousin + Brother-in-Law + Mentee/Custom)!
        val arjunRelations = RelationshipGraphEngine.findAllRelationships(self.id, crossCousinAndBil.id, people, rels)
        assertTrue("Expected at least 3 distinct relations for Arjun, got ${arjunRelations.map { it.displayTitle }}", arjunRelations.size >= 3)
        assertTrue(arjunRelations.any { it.kinshipKey == KinshipKey.CROSS_COUSIN_MALE })
        assertTrue(arjunRelations.any { it.kinshipKey == KinshipKey.BROTHER_IN_LAW })
        assertTrue(arjunRelations.any { it.kinshipKey == KinshipKey.CUSTOM && it.displayTitle == "Mentee" })

        // 13. Direct sibling fallback
        val fb = RelationshipGraphEngine.findAllRelationships(sibFallbackA.id, sibFallbackB.id, people, rels)
        assertTrue(fb.any { it.kinshipKey == KinshipKey.YOUNGER_BROTHER })

        // 14. Reference person switching flips perspective
        val revElder = RelationshipGraphEngine.findAllRelationships(sister.id, self.id, people, rels)
        assertTrue(revElder.any { it.kinshipKey == KinshipKey.ELDER_BROTHER })

        // 15. Hidden relative guard blocks non-visible paths
        val hiddenGuestView = RelationshipGraphEngine.findAllRelationships(self.id, hiddenDescendant.id, people, rels, includeHidden = false)
        assertEquals(KinshipKey.NO_VISIBLE_CONNECTION, hiddenGuestView.first().kinshipKey)

        // 16. Cycle prevention blocks making self parent of patGpa
        assertTrue(RelationshipGraphEngine.wouldCreateParentCycle(rels, self.id, patGpa.id))
        assertFalse(RelationshipGraphEngine.wouldCreateParentCycle(rels, patGpa.id, adoptiveSon.id))

        // 17. Duplicate detection
        val dups = RelationshipGraphEngine.findPotentialDuplicates(people, "Karthik", "1968-03-14")
        assertTrue(dups.any { it.id == father.id })

        // 18. Safe deletion impact preview
        val trees = listOf(FamilyTree(id = "t1", treeName = "Main", personIds = listOf(father.id, self.id)))
        val preview = RelationshipGraphEngine.previewPersonDeletion(father.id, people, rels, trees)
        assertNotNull(preview)
        assertTrue(preview!!.affectedRelationships.isNotEmpty())
        assertTrue(preview.affectedTrees.isNotEmpty())
    }

    @Test
    fun `multi-hop family chains resolve to clear relation names instead of Extended Relative`() {
        val ramaswamy = person("ramaswamy", "Ramaswamy", Gender.MALE)
        val nallaSivam = person("nalla", "Nalla Sivam", Gender.MALE)
        val santhi = person("santhi", "Santhi", Gender.FEMALE)
        val selvi = person("selvi", "Selvi", Gender.FEMALE)
        val chandru = person("chandru", "Chandru", Gender.MALE)
        val harshini = person("harshini", "Harshini", Gender.FEMALE)
        val nithya = person("nithya", "Nithya", Gender.FEMALE)

        // Additional multi-hop relatives: Harshini's parents & sister & sister's husband, Nithya's husband
        val sundar = person("sundar", "Sundar", Gender.MALE)
        val meena = person("meena", "Meena", Gender.FEMALE)
        val kavya = person("kavya", "Kavya", Gender.FEMALE)
        val karthik = person("karthik", "Karthik", Gender.MALE)
        val arun = person("arun", "Arun", Gender.MALE)

        val people = listOf(
            ramaswamy, nallaSivam, santhi, selvi, chandru, harshini, nithya,
            sundar, meena, kavya, karthik, arun
        )

        val rels = listOf(
            // Ramaswamy -> daughters Santhi & Selvi
            parentChild("r1", ramaswamy.id, santhi.id),
            parentChild("r2", ramaswamy.id, selvi.id),
            // Nalla Sivam <-> Santhi married; only Nalla Sivam -> Chandru recorded directly
            spouse("r3", nallaSivam.id, santhi.id),
            parentChild("r4", nallaSivam.id, chandru.id),
            // Chandru <-> Harshini
            spouse("r5", chandru.id, harshini.id),
            // Selvi -> Nithya -> husband Arun
            parentChild("r6", selvi.id, nithya.id),
            spouse("r7", nithya.id, arun.id),
            // Harshini's parents (Sundar & Meena), sister Kavya, and co-brother Karthik
            parentChild("r8", sundar.id, harshini.id),
            parentChild("r9", meena.id, harshini.id),
            parentChild("r10", sundar.id, kavya.id),
            spouse("r11", kavya.id, karthik.id)
        )

        // Screenshot scenario 1: Chandru -> Nithya (5-hop via father's wife = mother)
        val chandruToNithya = RelationshipGraphEngine.findAllRelationships(chandru.id, nithya.id, people, rels)
        assertTrue(
            "Expected Maternal Cousin (Female), got ${chandruToNithya.map { it.kinshipKey to it.displayTitle }}",
            chandruToNithya.any { it.kinshipKey == KinshipKey.MATERNAL_PARALLEL_COUSIN_FEMALE }
        )
        assertFalse(chandruToNithya.any { it.displayTitle.contains("Extended Relative", ignoreCase = true) })

        // Chandru -> Selvi (maternal aunt via father's wife = mother)
        val chandruToSelvi = RelationshipGraphEngine.findAllRelationships(chandru.id, selvi.id, people, rels)
        assertTrue(
            "Expected MATERNAL_AUNT, got ${chandruToSelvi.map { it.kinshipKey to it.displayTitle }}",
            chandruToSelvi.any { it.kinshipKey == KinshipKey.MATERNAL_AUNT }
        )

        // Screenshot scenario 2: Ramaswamy -> Harshini (Grandson's Wife = Granddaughter-in-Law)
        val ramaswamyToHarshini = RelationshipGraphEngine.findAllRelationships(ramaswamy.id, harshini.id, people, rels)
        assertTrue(
            "Expected GRANDDAUGHTER_IN_LAW, got ${ramaswamyToHarshini.map { it.kinshipKey to it.displayTitle }}",
            ramaswamyToHarshini.any { it.kinshipKey == KinshipKey.GRANDDAUGHTER_IN_LAW }
        )
        assertFalse(ramaswamyToHarshini.any { it.displayTitle.contains("Extended Relative", ignoreCase = true) })

        // Co-parent-in-law: Nalla Sivam -> Sundar (male) and Nalla Sivam -> Meena (female)
        val coFatherInLaw = RelationshipGraphEngine.findAllRelationships(nallaSivam.id, sundar.id, people, rels)
        assertTrue(
            "Expected CO_FATHER_IN_LAW, got ${coFatherInLaw.map { it.kinshipKey to it.displayTitle }}",
            coFatherInLaw.any { it.kinshipKey == KinshipKey.CO_FATHER_IN_LAW }
        )
        val coMotherInLaw = RelationshipGraphEngine.findAllRelationships(nallaSivam.id, meena.id, people, rels)
        assertTrue(
            "Expected CO_MOTHER_IN_LAW, got ${coMotherInLaw.map { it.kinshipKey to it.displayTitle }}",
            coMotherInLaw.any { it.kinshipKey == KinshipKey.CO_MOTHER_IN_LAW }
        )

        // Child's spouse's sister: Nalla Sivam -> Kavya
        val childSpouseSister = RelationshipGraphEngine.findAllRelationships(nallaSivam.id, kavya.id, people, rels)
        assertTrue(
            "Expected CHILD_SPOUSE_SISTER, got ${childSpouseSister.map { it.kinshipKey to it.displayTitle }}",
            childSpouseSister.any { it.kinshipKey == KinshipKey.CHILD_SPOUSE_SISTER }
        )

        // Co-brother: Chandru -> Karthik (wife's sister's husband)
        val coBrother = RelationshipGraphEngine.findAllRelationships(chandru.id, karthik.id, people, rels)
        assertTrue(
            "Expected CO_BROTHER, got ${coBrother.map { it.kinshipKey to it.displayTitle }}",
            coBrother.any { it.kinshipKey == KinshipKey.CO_BROTHER }
        )

        // Cousin-in-law: Chandru -> Arun (maternal cousin Nithya's husband)
        val cousinInLaw = RelationshipGraphEngine.findAllRelationships(chandru.id, arun.id, people, rels)
        assertTrue(
            "Expected COUSIN_IN_LAW_MALE, got ${cousinInLaw.map { it.kinshipKey to it.displayTitle }}",
            cousinInLaw.any { it.kinshipKey == KinshipKey.COUSIN_IN_LAW_MALE }
        )

        // Batch resolution matches single-target resolution
        val batch = RelationshipGraphEngine.findAllRelationshipsBatch(
            fromPersonId = nallaSivam.id,
            targetPersonIds = people.map { it.id },
            allPersons = people,
            allRelationships = rels
        )
        assertEquals(KinshipKey.CO_FATHER_IN_LAW, batch[sundar.id]?.firstOrNull()?.kinshipKey)
        assertEquals(KinshipKey.CO_MOTHER_IN_LAW, batch[meena.id]?.firstOrNull()?.kinshipKey)

        // No connected pair in this 12-person multi-generational graph should ever fall back to "Extended Relative"
        for (a in people) {
            val allFromA = RelationshipGraphEngine.findAllRelationshipsBatch(
                fromPersonId = a.id,
                targetPersonIds = people.map { it.id },
                allPersons = people,
                allRelationships = rels
            )
            for (b in people) {
                if (a.id == b.id) continue
                val res = allFromA[b.id].orEmpty()
                assertFalse(
                    "Unexpected generic 'Extended Relative' between ${a.fullName} and ${b.fullName}: ${res.map { it.displayTitle }}",
                    res.any { it.displayTitle.contains("Extended Relative", ignoreCase = true) }
                )
            }
        }
    }

    @Test
    fun `foster and guardian relations use gender-specific male and female wording`() {
        val self = person("self", "Aarav", Gender.MALE)
        val fosterSon = person("fson", "Dev", Gender.MALE)
        val fosterDaughter = person("fdau", "Diya", Gender.FEMALE)
        val guardianMan = person("gm", "Ramesh", Gender.MALE)
        val guardianWoman = person("gw", "Sita", Gender.FEMALE)

        val people = listOf(self, fosterSon, fosterDaughter, guardianMan, guardianWoman)
        val rels = listOf(
            parentChild("r1", self.id, fosterSon.id, BiologicalStatus.FOSTER),
            parentChild("r2", self.id, fosterDaughter.id, BiologicalStatus.FOSTER),
            Relationship(
                id = "r3",
                personAId = guardianMan.id,
                personBId = self.id,
                relationshipType = RelationshipType.GUARDIANSHIP.name
            ),
            Relationship(
                id = "r4",
                personAId = guardianWoman.id,
                personBId = self.id,
                relationshipType = RelationshipType.GUARDIANSHIP.name
            )
        )

        assertEquals(
            KinshipKey.FOSTER_SON,
            RelationshipGraphEngine.findAllRelationships(self.id, fosterSon.id, people, rels).first().kinshipKey
        )
        assertEquals(
            KinshipKey.FOSTER_DAUGHTER,
            RelationshipGraphEngine.findAllRelationships(self.id, fosterDaughter.id, people, rels).first().kinshipKey
        )
        assertEquals(
            KinshipKey.GUARDIAN_MALE,
            RelationshipGraphEngine.findAllRelationships(self.id, guardianMan.id, people, rels).first().kinshipKey
        )
        assertEquals(
            KinshipKey.GUARDIAN_FEMALE,
            RelationshipGraphEngine.findAllRelationships(self.id, guardianWoman.id, people, rels).first().kinshipKey
        )
    }

    @Test
    fun `every connected link including 8-hop chains, custom links, and unknown genders resolves a named relation`() {
        val p1 = person("p1", "Aarav", Gender.MALE)
        val p2 = person("p2", "Vikram", Gender.MALE)
        val p3 = person("p3", "Meera", Gender.FEMALE)
        val p4 = person("p4", "Suresh", Gender.MALE)
        val p5 = person("p5", "Priya", Gender.FEMALE)
        val p6 = person("p6", "Karthik", Gender.MALE)
        val p7 = person("p7", "Divya", Gender.FEMALE)
        val p8 = person("p8", "Alex", Gender.UNKNOWN)
        val p9 = person("p9", "Rhea", Gender.FEMALE)
        val isolated = person("p10", "Unlinked Person", Gender.FEMALE)

        val people = listOf(p1, p2, p3, p4, p5, p6, p7, p8, p9, isolated)
        val rels = listOf(
            parentChild("r1", p1.id, p2.id),
            spouse("r2", p2.id, p3.id),
            parentChild("r3", p4.id, p3.id),
            parentChild("r4", p4.id, p5.id),
            spouse("r5", p5.id, p6.id),
            parentChild("r6", p6.id, p7.id),
            Relationship(
                id = "r7",
                personAId = p7.id,
                personBId = p8.id,
                relationshipType = RelationshipType.CUSTOM.name,
                biologicalStatus = BiologicalStatus.SOCIAL.name,
                customForwardLabel = "Mentor",
                customInverseLabel = "Mentee",
                symmetric = false
            ),
            parentChild("r8", p8.id, p9.id)
        )

        // 8-hop target beyond maxDepth = 6 must still resolve a named relation via BFS fallback
        val batch = RelationshipGraphEngine.findAllRelationshipsBatch(
            fromPersonId = p1.id,
            targetPersonIds = people.map { it.id },
            allPersons = people,
            allRelationships = rels
        )

        for (target in listOf(p2, p3, p4, p5, p6, p7, p8, p9)) {
            val resolved = batch[target.id].orEmpty()
            assertTrue("Expected non-empty relation for ${target.fullName}", resolved.isNotEmpty())
            val first = resolved.first()
            assertTrue(
                "Expected connected link ${target.fullName} not to be NO_VISIBLE_CONNECTION",
                first.kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION
            )
            assertTrue("Expected non-blank displayTitle for ${target.fullName}", first.displayTitle.isNotBlank())
            assertFalse(
                "Expected descriptive name instead of Extended Relative for ${target.fullName}, got ${first.displayTitle}",
                first.displayTitle.contains("Extended Relative", ignoreCase = true)
            )
        }

        // Single-pair query must also resolve the 8-hop chain and custom/unknown-gender link
        val deepSingle = RelationshipGraphEngine.findAllRelationships(p1.id, p9.id, people, rels)
        assertTrue(deepSingle.isNotEmpty())
        assertTrue(deepSingle.first().kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION)
        assertTrue(deepSingle.first().displayTitle.isNotBlank())

        // Direct custom + parent link for unknown gender resolves neutral descriptive label
        val unknownParentToChild = RelationshipGraphEngine.findAllRelationships(p8.id, p9.id, people, rels)
        assertEquals(KinshipKey.DAUGHTER, unknownParentToChild.first().kinshipKey)
        val childToUnknownParent = RelationshipGraphEngine.findAllRelationships(p9.id, p8.id, people, rels)
        assertTrue(childToUnknownParent.first().displayTitle.isNotBlank())
        assertTrue(childToUnknownParent.first().kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION)

        // Truly disconnected node still reports NO_VISIBLE_CONNECTION
        assertEquals(KinshipKey.NO_VISIBLE_CONNECTION, batch[isolated.id]?.firstOrNull()?.kinshipKey)
    }

    @Test
    fun `summarizeRelationshipsByTitleDescending lists created relationships sorted by highest count first`() {
        val ref = person("me", "Me", Gender.MALE, "2000-01-01")
        val f1 = person("f1", "Kavi", Gender.MALE, "2000-05-01")
        val f2 = person("f2", "Arun", Gender.MALE, "1999-03-01")
        val f3 = person("f3", "Bala", Gender.MALE, "2001-07-01")
        val dad = person("dad", "Manickam", Gender.MALE, "1970-01-01")
        val mom = person("mom", "Vanitha", Gender.FEMALE, "1975-01-01")
        val sis = person("sis", "Lithuna", Gender.FEMALE, "2005-01-01")
        val isolated = person("iso", "Stranger", Gender.MALE, "1990-01-01")

        val people = listOf(ref, f1, f2, f3, dad, mom, sis, isolated)
        val rels = listOf(
            parentChild("pc1", dad.id, ref.id),
            parentChild("pc2", mom.id, ref.id),
            parentChild("pc3", dad.id, sis.id),
            parentChild("pc4", mom.id, sis.id),
            Relationship(
                id = "c1",
                personAId = ref.id,
                personBId = f1.id,
                relationshipType = RelationshipType.CUSTOM.name,
                biologicalStatus = BiologicalStatus.SOCIAL.name,
                customForwardLabel = "Best Friend",
                customInverseLabel = "Best Friend",
                symmetric = true
            ),
            Relationship(
                id = "c2",
                personAId = ref.id,
                personBId = f2.id,
                relationshipType = RelationshipType.CUSTOM.name,
                biologicalStatus = BiologicalStatus.SOCIAL.name,
                customForwardLabel = "Friend",
                customInverseLabel = "Friend",
                symmetric = true
            ),
            Relationship(
                id = "c3",
                personAId = ref.id,
                personBId = f3.id,
                relationshipType = RelationshipType.CUSTOM.name,
                biologicalStatus = BiologicalStatus.SOCIAL.name,
                customForwardLabel = "Friend",
                customInverseLabel = "Friend",
                symmetric = true
            )
        )

        val batch = RelationshipGraphEngine.findAllRelationshipsBatch(
            fromPersonId = ref.id,
            targetPersonIds = people.map { it.id },
            allPersons = people,
            allRelationships = rels
        )
        val groups = RelationshipGraphEngine.summarizeRelationshipsByTitleDescending(
            referencePersonId = ref.id,
            persons = people,
            relationsByPersonId = batch
        )

        assertTrue(groups.isNotEmpty())
        // "Friend" has count 2 so it must rank strictly ahead of count-1 entries
        assertEquals("Friend", groups.first().title)
        assertEquals(2, groups.first().matches.size)
        // Counts must be non-increasing from top to bottom
        for (i in 0 until groups.size - 1) {
            assertTrue(groups[i].matches.size >= groups[i + 1].matches.size)
        }
        // Custom links such as "Best Friend" must appear; Self and disconnected Stranger must not
        assertTrue(groups.any { it.title == "Best Friend" && it.matches.size == 1 && it.matches.first().first.id == f1.id })
        assertFalse(groups.any { group -> group.matches.any { it.first.id == ref.id || it.first.id == isolated.id } })
    }
}

