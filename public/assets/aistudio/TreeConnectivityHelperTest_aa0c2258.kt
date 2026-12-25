package com.example

import com.example.domain.engine.TreeConnectivityHelper
import com.example.domain.i18n.CallingNameResolver
import com.example.domain.model.FamilyTree
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TreeConnectivityHelperTest {

    @Test
    fun `trees bridged by shared member or relationship are connected while disjoint trees stay unconnected`() {
        val me = Person(id = "me", fullName = "Chandru")
        val spouse = Person(id = "sp", fullName = "Harshini")
        val spouseFather = Person(id = "sf", fullName = "Ramaswamy")
        val sharedBridge = Person(id = "br", fullName = "Santhi")
        val cousinInLinkedTree = Person(id = "co", fullName = "Nithya")
        val stranger = Person(id = "st", fullName = "Vikram")
        val strangerChild = Person(id = "stc", fullName = "Aravind")

        val mainTree = FamilyTree(
            id = "t_main",
            treeName = "Immediate Family",
            referencePersonId = me.id,
            personIds = listOf(me.id, spouse.id, sharedBridge.id)
        )
        // Bridged via marriage relationship edge: spouse -> spouseFather
        val inLawTree = FamilyTree(
            id = "t_inlaw",
            treeName = "In-Law Branch",
            personIds = listOf(spouseFather.id)
        )
        // Bridged via shared member: sharedBridge
        val maternalTree = FamilyTree(
            id = "t_mat",
            treeName = "Maternal Branch",
            personIds = listOf(sharedBridge.id, cousinInLinkedTree.id)
        )
        // Completely disconnected tree with no shared member or relationship edge
        val unrelatedTree = FamilyTree(
            id = "t_unrel",
            treeName = "Neighborhood Group",
            personIds = listOf(stranger.id, strangerChild.id)
        )

        val rels = listOf(
            Relationship(
                id = "r_mar",
                personAId = me.id,
                personBId = spouse.id,
                relationshipType = RelationshipType.PARTNERSHIP.name,
                partnershipStatus = PartnershipStatus.MARRIED.name
            ),
            Relationship(
                id = "r_inlaw",
                personAId = spouseFather.id,
                personBId = spouse.id,
                relationshipType = RelationshipType.PARENT_CHILD.name
            ),
            Relationship(
                id = "r_unrel_pc",
                personAId = stranger.id,
                personBId = strangerChild.id,
                relationshipType = RelationshipType.PARENT_CHILD.name
            )
        )

        val scope = TreeConnectivityHelper.computeScope(
            activeTree = mainTree,
            allTrees = listOf(mainTree, inLawTree, maternalTree, unrelatedTree),
            allRelationships = rels
        )

        assertEquals(setOf(mainTree.id, inLawTree.id, maternalTree.id), scope.connectedTreeIds)
        assertEquals(setOf(unrelatedTree.id), scope.unconnectedTreeIds)
        assertTrue(spouseFather.id in scope.connectedPersonIds)
        assertTrue(cousinInLinkedTree.id in scope.connectedPersonIds)
        assertFalse(stranger.id in scope.connectedPersonIds)
        assertFalse(strangerChild.id in scope.connectedPersonIds)
    }

    @Test
    fun `search scoped to connected persons finds cross-tree relatives and excludes disconnected trees`() {
        val me = Person(id = "me", fullName = "Chandru")
        val linkedRelative = Person(id = "lr", fullName = "Ramaswamy", city = "Madurai")
        val unconnectedRelative = Person(id = "ur", fullName = "Ramaswamy", city = "Madurai")

        val treeA = FamilyTree(
            id = "t_a",
            treeName = "Tree A",
            personIds = listOf(me.id)
        )
        val treeB = FamilyTree(
            id = "t_b",
            treeName = "Tree B",
            description = "Paternal lineage",
            personIds = listOf(linkedRelative.id)
        )
        val treeC = FamilyTree(
            id = "t_c",
            treeName = "Tree C",
            description = "Unconnected lineage",
            personIds = listOf(unconnectedRelative.id)
        )

        val bridgeRel = Relationship(
            id = "r_bridge",
            personAId = linkedRelative.id,
            personBId = me.id,
            relationshipType = RelationshipType.PARENT_CHILD.name
        )

        val scope = TreeConnectivityHelper.computeScope(
            activeTree = treeA,
            allTrees = listOf(treeA, treeB, treeC),
            allRelationships = listOf(bridgeRel)
        )

        val allPersons = listOf(me, linkedRelative, unconnectedRelative)
        val connectedPersons = allPersons.filter { it.id in scope.connectedPersonIds }

        val results = CallingNameResolver.searchPersonsMultilingual(
            query = "Ramaswamy",
            persons = connectedPersons,
            trees = listOf(treeA, treeB, treeC),
            customNames = emptyList(),
            relationsByPersonId = emptyMap(),
            activeLanguages = listOf("en"),
            regionCode = "IN"
        )

        assertEquals(listOf(linkedRelative.id), results.map { it.id })
    }

    @Test
    fun `empty active tree does not block searching existing trees`() {
        val alice = Person(id = "a", fullName = "Alice")
        val emptyActive = FamilyTree(id = "t_empty", treeName = "New Tree", personIds = emptyList())
        val existingTree = FamilyTree(id = "t_existing", treeName = "Existing", personIds = listOf(alice.id))

        val scope = TreeConnectivityHelper.computeScope(
            activeTree = emptyActive,
            allTrees = listOf(emptyActive, existingTree),
            allRelationships = emptyList()
        )

        assertEquals(setOf(emptyActive.id, existingTree.id), scope.connectedTreeIds)
        assertTrue(scope.unconnectedTreeIds.isEmpty())
        assertTrue(alice.id in scope.connectedPersonIds)
    }

    @Test
    fun `partitionImmediateAndOtherTrees always puts My Immediate Family first and groups remaining trees`() {
        val harshiniTree = FamilyTree(
            id = "t_harshini",
            treeName = "Harshini",
            branchCategory = "IN_LAW"
        )
        val immediateTree = FamilyTree(
            id = "t_core",
            treeName = "My Immediate Family",
            branchCategory = "CORE"
        )
        val ramaswamyTree = FamilyTree(
            id = "t_rama",
            treeName = "Ramaswamy's father and co Family",
            branchCategory = "EXTENDED"
        )
        val archivedTree = FamilyTree(
            id = "t_archived",
            treeName = "Archived Branch",
            branchCategory = "EXTENDED",
            archived = true
        )

        val defaultPartition = TreeConnectivityHelper.partitionImmediateAndOtherTrees(
            trees = listOf(harshiniTree, ramaswamyTree, immediateTree, archivedTree),
            includeArchived = false
        )

        assertEquals(immediateTree.id, defaultPartition.primaryImmediateTree?.id)
        assertEquals(
            listOf(harshiniTree.id, ramaswamyTree.id),
            defaultPartition.otherTrees.map { it.id }
        )

        val withArchived = TreeConnectivityHelper.partitionImmediateAndOtherTrees(
            trees = listOf(harshiniTree, archivedTree, immediateTree),
            includeArchived = true
        )
        assertEquals(immediateTree.id, withArchived.primaryImmediateTree?.id)
        assertEquals(
            listOf(harshiniTree.id, archivedTree.id),
            withArchived.otherTrees.map { it.id }
        )
    }

    @Test
    fun `partitionImmediateAndOtherTrees falls back to spaceSelfPersonId when immediate tree was renamed`() {
        val alphaTree = FamilyTree(
            id = "t_alpha",
            treeName = "Alpha Branch",
            branchCategory = "EXTENDED",
            referencePersonId = "other"
        )
        val selfTree = FamilyTree(
            id = "t_self",
            treeName = "Chandru Home Branch",
            branchCategory = "EXTENDED",
            referencePersonId = "me_self"
        )

        val partitioned = TreeConnectivityHelper.partitionImmediateAndOtherTrees(
            trees = listOf(alphaTree, selfTree),
            spaceSelfPersonId = "me_self"
        )

        assertEquals(selfTree.id, partitioned.primaryImmediateTree?.id)
        assertEquals(listOf(alphaTree.id), partitioned.otherTrees.map { it.id })
    }

    @Test
    fun `person can anchor multiple sub-trees and auto-linking binds new trees to parent tree`() {
        val ramaswamy = Person(id = "rama", fullName = "Ramaswamy")
        val kavin = Person(id = "kavin", fullName = "Kavin")
        val mainTree = FamilyTree(
            id = "t_main",
            treeName = "My Immediate Family",
            branchCategory = "CORE",
            referencePersonId = "me",
            personIds = listOf("me", ramaswamy.id, kavin.id)
        )
        val subTree1 = FamilyTree(
            id = "t_sub1",
            treeName = "Ramaswamy Business Lineage",
            parentTreeId = mainTree.id,
            anchorPersonId = ramaswamy.id,
            personIds = listOf(ramaswamy.id)
        )
        val subTree2 = FamilyTree(
            id = "t_sub2",
            treeName = "Ramaswamy Maternal Side",
            parentTreeId = mainTree.id,
            anchorPersonId = ramaswamy.id,
            personIds = listOf(ramaswamy.id)
        )
        val standaloneTree = FamilyTree(
            id = "t_other",
            treeName = "College Friends",
            personIds = listOf("friend_1")
        )

        val ramaSubTrees = TreeConnectivityHelper.subTreesForPerson(
            personId = ramaswamy.id,
            trees = listOf(mainTree, subTree1, subTree2, standaloneTree)
        )
        assertEquals(listOf(subTree1.id, subTree2.id), ramaSubTrees.map { it.id })
        assertTrue(TreeConnectivityHelper.subTreesForPerson(kavin.id, listOf(mainTree, subTree1, subTree2)).isEmpty())

        val (autoParentId, autoAnchorId) = TreeConnectivityHelper.resolveAutoSubTreeLink(
            selectedPersonIds = listOf(kavin.id),
            preferredAnchorPersonId = kavin.id,
            existingTrees = listOf(mainTree, subTree1, standaloneTree),
            activeTreeId = mainTree.id
        )
        assertEquals(mainTree.id, autoParentId)
        assertEquals(kavin.id, autoAnchorId)

        // Sub-tree stays directly connected in connectivity scope via parentTreeId
        val isolatedChildSubTree = FamilyTree(
            id = "t_sub_isolated",
            treeName = "Child Sub-Tree",
            parentTreeId = mainTree.id,
            anchorPersonId = ramaswamy.id,
            personIds = listOf("extra_person")
        )
        val scope = TreeConnectivityHelper.computeScope(
            activeTree = mainTree,
            allTrees = listOf(mainTree, isolatedChildSubTree, standaloneTree),
            allRelationships = emptyList()
        )
        assertTrue(isolatedChildSubTree.id in scope.connectedTreeIds)
        assertTrue(isolatedChildSubTree.id in scope.directlyConnectedTreeIds)
        assertFalse(standaloneTree.id in scope.connectedTreeIds)
    }

    @Test
    fun `sub-tree anchor person candidates strictly follow the selected parent tree and prevent cycles`() {
        val me = Person(id = "me", fullName = "Chandru")
        val rama = Person(id = "rama", fullName = "Ramaswamy")
        val harshini = Person(id = "harsh", fullName = "Harshini")
        val velusamy = Person(id = "velu", fullName = "Velusamy")
        val outsider = Person(id = "out", fullName = "Vikram")

        val mainTree = FamilyTree(
            id = "t_main",
            treeName = "My Immediate Family",
            branchCategory = "CORE",
            referencePersonId = me.id,
            personIds = listOf(me.id, rama.id)
        )
        val inLawTree = FamilyTree(
            id = "t_inlaw",
            treeName = "In-Laws",
            branchCategory = "IN_LAWS",
            referencePersonId = harshini.id,
            personIds = listOf(harshini.id, velusamy.id)
        )
        val childSubTree = FamilyTree(
            id = "t_child_sub",
            treeName = "Rama Branch",
            parentTreeId = mainTree.id,
            anchorPersonId = rama.id,
            personIds = listOf(rama.id)
        )
        val grandchildSubTree = FamilyTree(
            id = "t_grandchild_sub",
            treeName = "Rama Deep Branch",
            parentTreeId = childSubTree.id,
            anchorPersonId = rama.id,
            personIds = listOf(rama.id)
        )

        val allPersons = listOf(me, rama, harshini, velusamy, outsider)
        val allTrees = listOf(mainTree, inLawTree, childSubTree, grandchildSubTree)

        // Anchor candidates depend strictly on selected parent tree
        assertEquals(
            listOf(me.id, rama.id),
            TreeConnectivityHelper.membersOfTree(mainTree, allPersons).map { it.id }
        )
        assertEquals(
            listOf(harshini.id, velusamy.id),
            TreeConnectivityHelper.membersOfTree(inLawTree, allPersons).map { it.id }
        )

        // Switching parent tree from mainTree -> inLawTree replaces stale anchor with Harshini
        assertEquals(
            harshini.id,
            TreeConnectivityHelper.defaultAnchorPersonForParentTree(
                parentTree = inLawTree,
                allPersons = allPersons,
                currentAnchorPersonId = rama.id
            )
        )
        // Keeping valid anchor within selected parent tree preserves rama
        assertEquals(
            rama.id,
            TreeConnectivityHelper.defaultAnchorPersonForParentTree(
                parentTree = mainTree,
                allPersons = allPersons,
                currentAnchorPersonId = rama.id
            )
        )

        // Cycle prevention: mainTree cannot pick childSubTree or grandchildSubTree as its parent
        val mainParentOptions = TreeConnectivityHelper.validParentTreeOptions(
            targetTreeId = mainTree.id,
            allTrees = allTrees
        ).map { it.id }
        assertEquals(listOf(inLawTree.id), mainParentOptions)
    }

    @Test
    fun `when inside a sub-tree, rootSuperTree and otherSubTreesContextually prioritize super and sibling sub-trees cleanly`() {
        val superTree = FamilyTree(
            id = "t_super",
            treeName = "My Immediate Family",
            branchCategory = "CORE",
            personIds = listOf("me", "p1", "p2")
        )
        val currentSubTree = FamilyTree(
            id = "t_sub_current",
            treeName = "Rama Branch",
            parentTreeId = superTree.id,
            anchorPersonId = "p1",
            personIds = listOf("p1")
        )
        val nestedChildSubTree = FamilyTree(
            id = "t_sub_child",
            treeName = "Rama Business Sub-Tree",
            parentTreeId = currentSubTree.id,
            anchorPersonId = "p1",
            personIds = listOf("p1")
        )
        val siblingSubTree = FamilyTree(
            id = "t_sub_sibling",
            treeName = "Kavin Branch",
            parentTreeId = superTree.id,
            anchorPersonId = "p2",
            personIds = listOf("p2")
        )
        val otherSuperTree = FamilyTree(
            id = "t_other_super",
            treeName = "In-Laws Super",
            personIds = listOf("p3")
        )
        val unrelatedSubTree = FamilyTree(
            id = "t_sub_unrelated",
            treeName = "In-Law Cousin Sub",
            parentTreeId = otherSuperTree.id,
            anchorPersonId = "p3",
            personIds = listOf("p3")
        )
        val archivedSibling = FamilyTree(
            id = "t_sub_archived",
            treeName = "Archived Branch",
            parentTreeId = superTree.id,
            anchorPersonId = "p1",
            archived = true
        )

        val allTrees = listOf(
            superTree,
            currentSubTree,
            nestedChildSubTree,
            siblingSubTree,
            otherSuperTree,
            unrelatedSubTree,
            archivedSibling
        )

        assertEquals(superTree.id, TreeConnectivityHelper.resolveParentTree(currentSubTree, allTrees)?.id)
        assertEquals(superTree.id, TreeConnectivityHelper.rootSuperTree(nestedChildSubTree, allTrees)?.id)

        // Ordered: sibling sub-tree first, then child sub-tree, then unrelated sub-tree (excluding active + archived)
        val contextual = TreeConnectivityHelper.otherSubTreesContextually(currentSubTree, allTrees)
        assertEquals(
            listOf(siblingSubTree.id, nestedChildSubTree.id, unrelatedSubTree.id),
            contextual.map { it.id }
        )

        // Cycle safety check for rootSuperTree
        val cyclicA = FamilyTree(id = "c_a", treeName = "Cyclic A", parentTreeId = "c_b")
        val cyclicB = FamilyTree(id = "c_b", treeName = "Cyclic B", parentTreeId = "c_a")
        val rootCyclic = TreeConnectivityHelper.rootSuperTree(cyclicA, listOf(cyclicA, cyclicB))
        assertTrue(rootCyclic != null)
    }
}

