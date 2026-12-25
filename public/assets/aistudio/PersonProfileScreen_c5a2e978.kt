package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PersonPin
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.domain.engine.CoupleGroupingHelper
import com.example.domain.engine.DateFormatHelper
import com.example.domain.engine.PersonMemoriesHelper
import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.i18n.CallingNameResolver
import com.example.domain.i18n.CloseOneRecord
import com.example.domain.model.BiologicalStatus
import com.example.domain.model.CallingNameTargetType
import com.example.domain.model.DeletionImpactPreview
import com.example.domain.model.FamilyMemory
import com.example.domain.model.FamilyTree
import com.example.domain.model.Gender
import com.example.domain.model.KinshipKey
import com.example.domain.model.MemoryEmotionColor
import com.example.domain.model.MemoryType
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import com.example.domain.model.ResolvedRelation
import com.example.ui.components.AvatarBadge
import com.example.ui.components.CloseOneAddEditDialog
import com.example.ui.components.CloseOneDetailDialog
import com.example.ui.components.CustomizePairRelationDialog
import com.example.ui.components.PersonMemoryFolderDialog
import com.example.ui.components.PersonProfileMemoryFolderCard
import com.example.ui.components.RelationNameStackBlock
import com.example.ui.theme.DeceasedAccent
import com.example.ui.theme.DeceasedContainer
import com.example.ui.theme.DeceasedSurface
import com.example.ui.theme.LivingAccent
import com.example.ui.theme.LivingContainer
import com.example.ui.theme.LivingSurface
import com.example.ui.theme.LocalAdaptiveScreenMetrics
import com.example.ui.theme.LocalAppDateFormat
import com.example.ui.theme.SageTeal
import com.example.ui.theme.SageTealSoft
import com.example.ui.theme.responsiveDialogModifier
import com.example.ui.viewmodel.WorkspaceData

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonProfileScreen(
    person: Person,
    data: WorkspaceData,
    onBack: () -> Unit,
    onEditPerson: (Person) -> Unit,
    onSetAsReference: (String) -> Unit,
    onAddAnotherRelation: (String) -> Unit,
    onAddDirectRelative: (targetPersonId: String, defaultRole: String) -> Unit = { _, _ -> },
    onUpdateBirthOrderRank: (Person, Long) -> Unit = { _, _ -> },
    onCreateNewFamilyTreeForPerson: (Person) -> Unit = {},
    onEditTreeDetails: (FamilyTree) -> Unit = {},
    onViewPersonTree: (treeId: String?, personId: String) -> Unit = { _, _ -> },
    onOpenPerson: (String) -> Unit = {},
    onEditRelationship: (Relationship) -> Unit = {},
    onDeleteRelationship: (String) -> Unit,
    onLinkToTree: (FamilyTree, String) -> Unit,
    onPreviewDeletion: (String) -> DeletionImpactPreview?,
    onConfirmDeletePerson: (String) -> Unit,
    defaultCallingLanguage: String = "ta",
    onSaveCustomCallingName: (CallingNameTargetType, String, String, String, String, String, String) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteCustomCallingName: (String) -> Unit = {},
    onSaveCloseOne: (
        ownerPersonId: String,
        existingEntryId: String?,
        relativeName: String,
        relationType: String,
        note: String,
        birthDate: String,
        phone: String,
        location: String,
        occupation: String,
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onUpdatePersonPhoto: (Person, String) -> Unit = { _, _ -> },
    onSavePersonMemory: (
        title: String,
        description: String,
        memoryType: MemoryType,
        eventDate: String,
        mediaUri: String,
        linkedPersonIds: List<String>,
        emotionColor: MemoryEmotionColor,
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onUpdatePersonMemory: (
        existing: FamilyMemory,
        title: String,
        description: String,
        memoryType: MemoryType,
        eventDate: String,
        mediaUri: String,
        emotionColor: MemoryEmotionColor,
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteMemory: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val dateFormat = LocalAppDateFormat.current
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onUpdatePersonPhoto(person, uri.toString())
        }
    }

    var deletionPreview by remember { mutableStateOf<DeletionImpactPreview?>(null) }
    var showLinkTreeDialog by remember { mutableStateOf(false) }
    var showEditChildOrderDialog by remember { mutableStateOf(false) }
    var customizingRelation by remember { mutableStateOf<ResolvedRelation?>(null) }
    var showCloseOneDialog by remember { mutableStateOf(false) }
    var editingCloseOne by remember { mutableStateOf<CloseOneRecord?>(null) }
    var viewingCloseOne by remember { mutableStateOf<CloseOneRecord?>(null) }
    var showRemovePhotoConfirm by remember { mutableStateOf(false) }
    var pendingDeleteCloseOne by remember { mutableStateOf<CloseOneRecord?>(null) }
    var pendingDeleteRelationship by remember { mutableStateOf<Pair<Relationship, String>?>(null) }
    var showMemoryFolderDialog by remember { mutableStateOf(false) }
    var folderInitialEmotionColor by remember { mutableStateOf(MemoryEmotionColor.NONE) }

    val relations = remember(person.id, data.relationsByPersonId) {
        data.relationsByPersonId[person.id].orEmpty()
    }
    val callingPairs = remember(person.id, data.callingNamesByPersonId) {
        data.callingNamesByPersonId[person.id].orEmpty()
    }
    val closeOnes = remember(person.id, data.callingNames) {
        CallingNameResolver.closeOnesForPerson(person.id, data.callingNames)
    }
    val privateContact = remember(person.id, data.privateContacts) {
        data.privateContacts.firstOrNull { it.personId == person.id }
    }
    val memberTrees = remember(person.id, data.trees) {
        data.trees.filter { person.id in it.personIds }
    }
    val unlinkedTrees = remember(person.id, data.trees) {
        data.trees.filter { !it.archived && person.id !in it.personIds }
    }
    val personMap = remember(data.persons) { data.persons.associateBy { it.id } }
    val directEdges = remember(person.id, data.relationships, personMap) {
        val raw = data.relationships.filter { it.personAId == person.id || it.personBId == person.id }
        fun edgeCategory(rel: Relationship): Int = when (rel.typeEnum) {
            RelationshipType.PARENT_CHILD -> if (rel.personBId == person.id) 0 else 3
            RelationshipType.PARTNERSHIP -> 1
            RelationshipType.SIBLING_FALLBACK -> 2
            RelationshipType.GUARDIANSHIP -> 4
            RelationshipType.CUSTOM -> 5
        }
        raw.groupBy { edgeCategory(it) }
            .toSortedMap()
            .values
            .flatMap { bucket ->
                CoupleGroupingHelper.sortByPersonBirthOrder(
                    items = bucket,
                    personSelector = { rel ->
                        val otherId = if (rel.personAId == person.id) rel.personBId else rel.personAId
                        personMap[otherId]
                    }
                )
            }
    }
    val marriedSpouseEdge = remember(directEdges) {
        directEdges.firstOrNull {
            it.typeEnum == RelationshipType.PARTNERSHIP && it.partnershipEnum == PartnershipStatus.MARRIED
        }
    }
    val marriedSpouseName = remember(marriedSpouseEdge, person.id, personMap, data.displayNameByPersonId) {
        val edge = marriedSpouseEdge ?: return@remember ""
        val partnerId = if (edge.personAId == person.id) edge.personBId else edge.personAId
        personMap[partnerId]?.let { PersonNameDisambiguator.displayName(it, data.displayNameByPersonId) }.orEmpty()
    }
    val linkedMemories = remember(person.id, data.memories) {
        PersonMemoriesHelper.memoriesForPerson(person.id, data.memories)
    }
    val linkedEvents = remember(person.id, data.events) {
        data.events.filter { it.personId == person.id }
    }

    val personDisplayName = PersonNameDisambiguator.displayName(person, data.displayNameByPersonId)
    val refDisplayName = data.referencePerson?.let {
        PersonNameDisambiguator.displayName(it, data.displayNameByPersonId)
    } ?: "You"

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(personDisplayName, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("profile_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { onEditPerson(person) }, modifier = Modifier.testTag("profile_edit_button")) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit relative")
                    }
                    IconButton(
                        onClick = { deletionPreview = onPreviewDeletion(person.id) },
                        modifier = Modifier.testTag("profile_delete_button")
                    ) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete relative", tint = MaterialTheme.colorScheme.error)
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Profile Card
                item {
                    val heroContainer = if (person.living) LivingSurface else DeceasedSurface
                    val heroBorder = if (person.living) LivingAccent.copy(alpha = 0.55f) else DeceasedAccent.copy(alpha = 0.55f)
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = heroContainer),
                        border = BorderStroke(1.2.dp, heroBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                AvatarBadge(person = person, size = 68.dp)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = personDisplayName,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (person.birthOrderRank > 0L) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.testTag("profile_birth_order_badge")
                                            ) {
                                                Text(
                                                    text = "#${person.birthOrderRank}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                    if (person.nickname.isNotBlank()) {
                                        Text(
                                            text = "Known as \"${person.nickname}\"",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    val statusParts = listOfNotNull(
                                        person.genderEnum.displayLabel,
                                        CoupleGroupingHelper.formatOrdinalChildOrder(person.birthOrderRank).takeIf { it.isNotBlank() }
                                            ?: person.birthOrderEnum.takeIf { it.name != "UNKNOWN" }?.let { "${it.displayLabel} sibling order" }
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (statusParts.isNotEmpty()) {
                                            Text(
                                                text = statusParts.joinToString(" • "),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            color = if (person.living) LivingContainer else DeceasedContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = if (person.living) "Alive" else "Deceased",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (person.living) LivingAccent else DeceasedAccent,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            val displayAgeLabel = com.example.domain.engine.AgeCalculationHelper.formatPersonAgeLabel(
                                birthDate = person.birthDate,
                                deathDate = person.deathDate,
                                living = person.living,
                                manualAge = person.age,
                                dateFormat = dateFormat
                            )
                            val bioFacts = listOfNotNull(
                                displayAgeLabel.takeIf { it.isNotBlank() }?.let { "Age: $it" },
                                person.birthDate.takeIf { it.isNotBlank() }?.let { "Born: ${DateFormatHelper.formatDate(it, dateFormat)}" },
                                person.deathDate.takeIf { it.isNotBlank() }?.let { "Passed: ${DateFormatHelper.formatDate(it, dateFormat)}" },
                                listOf(person.place, person.city, person.district, person.state, person.country).filter { it.isNotBlank() }.joinToString(", ").takeIf { it.isNotBlank() }?.let { "Location: $it" },
                                person.occupation.takeIf { it.isNotBlank() }?.let { "Role: $it" }
                            )
                            if (bioFacts.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    bioFacts.forEach { fact ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = fact,
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (person.notes.isNotBlank()) {
                                Text(text = person.notes, style = MaterialTheme.typography.bodyMedium)
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (data.referencePerson?.id != person.id) {
                                    OutlinedButton(
                                        onClick = { onSetAsReference(person.id) },
                                        modifier = Modifier.testTag("set_reference_person_button")
                                    ) {
                                        Icon(Icons.Filled.PersonPin, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("View Family as ${person.fullName.substringBefore(" ")}")
                                    }
                                }
                                if (person.photoUri.isNotBlank()) {
                                    AssistChip(
                                        onClick = {
                                            photoPickerLauncher.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        },
                                        label = { Text("Change Photo") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.PhotoCamera, contentDescription = "Change Photo", modifier = Modifier.size(16.dp))
                                        },
                                        modifier = Modifier.testTag("profile_change_photo_button")
                                    )
                                    AssistChip(
                                        onClick = { showRemovePhotoConfirm = true },
                                        label = { Text("Remove Photo") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove Photo", modifier = Modifier.size(16.dp))
                                        },
                                        modifier = Modifier.testTag("profile_remove_photo_button")
                                    )
                                }
                                if (!person.living && person.deathDate.isBlank()) {
                                    AssistChip(
                                        onClick = { onEditPerson(person) },
                                        label = { Text("Add Death Date (optional)") },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Edit, contentDescription = "Add Death Date", modifier = Modifier.size(14.dp))
                                        },
                                        modifier = Modifier.testTag("profile_add_death_date_button")
                                    )
                                }
                            }
                        }
                    }
                }

                // Complete Person Details Card (all saved details + quick Edit & Child Order access)
                item {
                    val birthOrderSummary = buildString {
                        if (person.birthOrderRank > 0L) {
                            append("#${person.birthOrderRank} (${CoupleGroupingHelper.formatOrdinalChildOrder(person.birthOrderRank)})")
                        } else {
                            append("Order not assigned")
                        }
                        if (person.birthOrderEnum != com.example.domain.model.BirthOrder.UNKNOWN) {
                            append(" • ${person.birthOrderEnum.displayLabel}")
                        }
                    }
                    val detailRows = buildList {
                        add("Full Name" to person.fullName)
                        if (person.nickname.isNotBlank()) add("Nickname" to person.nickname)
                        add("Gender" to person.genderEnum.displayLabel)
                        add("Status" to if (person.living) "Alive" else "Deceased")
                        add("Birth Order" to birthOrderSummary)
                        val computedOrRangedAge = com.example.domain.engine.AgeCalculationHelper.formatPersonAgeLabel(
                            birthDate = person.birthDate,
                            deathDate = person.deathDate,
                            living = person.living,
                            manualAge = person.age,
                            dateFormat = dateFormat
                        )
                        if (computedOrRangedAge.isNotBlank()) {
                            add("Age" to computedOrRangedAge)
                        }
                        if (person.birthDate.isNotBlank()) {
                            add("Birth Date" to DateFormatHelper.formatDate(person.birthDate, dateFormat))
                        }
                        if (!person.living && person.deathDate.isNotBlank()) {
                            add("Death Date" to DateFormatHelper.formatDate(person.deathDate, dateFormat))
                        }
                        if (marriedSpouseEdge != null && marriedSpouseEdge.startDate.isNotBlank()) {
                            val annivFormatted = DateFormatHelper.formatDate(marriedSpouseEdge.startDate, dateFormat)
                            val annivDisplay = if (marriedSpouseName.isNotBlank()) {
                                "$annivFormatted (with $marriedSpouseName)"
                            } else {
                                annivFormatted
                            }
                            add("Anniversary" to annivDisplay)
                        } else if (marriedSpouseName.isNotBlank()) {
                            add("Spouse" to marriedSpouseName)
                        }
                        if (person.place.isNotBlank()) add("Place" to person.place)
                        if (person.city.isNotBlank()) add("City" to person.city)
                        if (person.district.isNotBlank()) add("District" to person.district)
                        if (person.state.isNotBlank()) add("State" to person.state)
                        if (person.country.isNotBlank()) add("Country" to person.country)
                        if (person.occupation.isNotBlank()) add("Occupation / Role" to person.occupation)
                        if (person.notes.isNotBlank()) add("Bio / Notes" to person.notes)
                        if (privateContact != null) {
                            if (privateContact.phone.isNotBlank()) add("Phone (private)" to privateContact.phone)
                            if (privateContact.email.isNotBlank()) add("Email (private)" to privateContact.email)
                            if (privateContact.privateNotes.isNotBlank()) add("Private Notes" to privateContact.privateNotes)
                        }
                        add("Visibility" to if (person.hiddenFromGuests) "Hidden from guests" else "Visible to family")
                    }

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.testTag("profile_details_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Person Details",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "All saved information for ${person.fullName.substringBefore(" ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedButton(
                                        onClick = { showEditChildOrderDialog = true },
                                        modifier = Modifier.testTag("profile_edit_child_order_button")
                                    ) {
                                        Text(if (person.birthOrderRank > 0L) "#${person.birthOrderRank}" else "Order")
                                    }
                                    OutlinedButton(
                                        onClick = { onEditPerson(person) },
                                        modifier = Modifier.testTag("profile_details_edit_button")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Edit")
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                detailRows.forEach { (label, value) ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.width(120.dp)
                                        )
                                        Text(
                                            text = value,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Direct Add Relative Card (add Child, Parent, Spouse, Sibling directly from this profile)
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Add Relative for $personDisplayName",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Create a new profile directly linked to ${person.fullName.substringBefore(" ")} and add them to your tree.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { onAddDirectRelative(person.id, "CHILD_OF") },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_add_relative_button")
                            ) {
                                Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Add New Relative")
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf(
                                    Triple("CHILD_OF", "+ Child", "profile_quick_add_child"),
                                    Triple("PARENT_OF", "+ Parent", "profile_quick_add_parent"),
                                    Triple("SPOUSE_OF", "+ Spouse", "profile_quick_add_spouse"),
                                    Triple("SIBLING_OF", "+ Sibling", "profile_quick_add_sibling"),
                                    Triple("CUSTOM_FRIEND", "+ Friend", "profile_quick_add_friend"),
                                    Triple("CUSTOM_BEST_FRIEND", "+ Best Friend", "profile_quick_add_best_friend"),
                                    Triple("CUSTOM_KNOWN_PERSON", "+ Known Person", "profile_quick_add_known_person"),
                                    Triple("CUSTOM_KNOWN_RELATIVE", "+ Known Relative", "profile_quick_add_known_relative")
                                ).forEach { (roleCode, label, tag) ->
                                    AssistChip(
                                        onClick = { onAddDirectRelative(person.id, roleCode) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag(tag)
                                    )
                                }
                            }
                        }
                    }
                }

                // Person's Special Memories Folder with Green / Blue / Red Head Coloring & Search
                item(key = "special_memories_folder_card") {
                    val shortName = person.fullName.substringBefore(" ").ifBlank { personDisplayName }
                    PersonProfileMemoryFolderCard(
                        personShortName = shortName,
                        personMemories = linkedMemories,
                        onOpenFolder = { initialEmotion ->
                            folderInitialEmotionColor = initialEmotion
                            showMemoryFolderDialog = true
                        }
                    )
                }

                // Close Ones (inline relatives/contacts for this person without creating a separate tree block)
                item {
                    val shortName = person.fullName.substringBefore(" ").ifBlank { personDisplayName }
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, SageTeal.copy(alpha = 0.45f)),
                        modifier = Modifier.testTag("profile_close_ones_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        Icons.Filled.Diversity3,
                                        contentDescription = null,
                                        tint = SageTeal,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Close Ones (${closeOnes.size})",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Relatives, friends, or known contacts for $shortName without creating a separate tree block",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            if (closeOnes.isEmpty()) {
                                Surface(
                                    color = SageTealSoft.copy(alpha = 0.45f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "No close ones added yet. Tap Add New One below to record their name and relation to $shortName.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    closeOnes.forEach { entry ->
                                        val initials = entry.relativeName
                                            .split(" ")
                                            .filter { it.isNotBlank() }
                                            .take(2)
                                            .joinToString("") { it.first().uppercase() }
                                            .ifBlank { "?" }
                                        val summaryParts = listOfNotNull(
                                            entry.birthDate.takeIf { it.isNotBlank() }?.let {
                                                "Born ${DateFormatHelper.formatDate(it, dateFormat)}"
                                            },
                                            entry.location.takeIf { it.isNotBlank() },
                                            entry.occupation.takeIf { it.isNotBlank() },
                                            entry.phone.takeIf { it.isNotBlank() },
                                            entry.note.takeIf { it.isNotBlank() }
                                        )
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, SageTeal.copy(alpha = 0.25f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable { viewingCloseOne = entry }
                                                .testTag("close_one_item_${entry.id}")
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                                            ) {
                                                Surface(
                                                    color = SageTealSoft,
                                                    shape = CircleShape,
                                                    modifier = Modifier.size(38.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Text(
                                                            text = initials,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            fontWeight = FontWeight.Bold,
                                                            color = SageTeal
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = entry.relativeName,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Text(
                                                        text = "$shortName's ${entry.relationType}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Medium,
                                                        color = SageTeal
                                                    )
                                                    Text(
                                                        text = if (summaryParts.isNotEmpty()) {
                                                            summaryParts.joinToString(" • ")
                                                        } else {
                                                            "Tap to view or add details"
                                                        },
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    IconButton(
                                                        onClick = {
                                                            editingCloseOne = entry
                                                            showCloseOneDialog = true
                                                        },
                                                        modifier = Modifier.testTag("edit_close_one_${entry.id}")
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.Edit,
                                                            contentDescription = "Edit ${entry.relativeName}",
                                                            tint = MaterialTheme.colorScheme.primary
                                                        )
                                                    }
                                                    IconButton(
                                                        onClick = { pendingDeleteCloseOne = entry },
                                                        modifier = Modifier.testTag("delete_close_one_${entry.id}")
                                                    ) {
                                                        Icon(
                                                            Icons.Filled.DeleteOutline,
                                                            contentDescription = "Remove ${entry.relativeName}",
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    editingCloseOne = null
                                    showCloseOneDialog = true
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_add_close_one_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add New One")
                            }
                        }
                    }
                }

                // ALL Active Relationship Names & Calling Names (Stacked Down Below)
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "Relationship Names to $refDisplayName",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (person.id == data.referencePerson?.id) {
                                            "Reference profile for viewing relationships"
                                        } else {
                                            "How $personDisplayName relates to $refDisplayName • Customize each link below"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            RelationNameStackBlock(
                                relations = relations,
                                callingPairs = callingPairs,
                                compact = false,
                                viewerName = refDisplayName,
                                targetName = personDisplayName,
                                onCustomizeRelation = if (data.referencePerson != null && data.referencePerson.id != person.id) {
                                    { rel -> customizingRelation = rel }
                                } else null,
                                onEditDirectLink = { relId ->
                                    data.relationships.firstOrNull { it.id == relId }?.let(onEditRelationship)
                                }
                            )

                            OutlinedButton(
                                onClick = { onAddAnotherRelation(person.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("profile_add_another_relation_button")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Another / Custom Relation")
                            }
                        }
                    }
                }

                // Tree Memberships (Zero-Duplicate Multi-Tree + Create New & View Tree Actions)
                item {
                    val personSubTrees = remember(person.id, data.trees) {
                        com.example.domain.engine.TreeConnectivityHelper.subTreesForPerson(
                            personId = person.id,
                            trees = data.trees,
                            includeArchived = false
                        )
                    }
                    val preferredPersonTree = memberTrees.firstOrNull {
                        it.referencePersonId == person.id || it.treeName.contains(person.fullName, ignoreCase = true)
                    } ?: memberTrees.firstOrNull()

                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Family Trees & Branches (${memberTrees.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (unlinkedTrees.isNotEmpty()) {
                                    AssistChip(
                                        onClick = { showLinkTreeDialog = true },
                                        label = { Text("Link to Tree") },
                                        leadingIcon = { Icon(Icons.Filled.AccountTree, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        modifier = Modifier.testTag("profile_link_existing_tree_button")
                                    )
                                }
                            }
                            if (memberTrees.isEmpty()) {
                                Text("Not attached to a named branch yet.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    memberTrees.forEach { t ->
                                        val parentName = data.trees.firstOrNull { it.id == t.parentTreeId }?.treeName
                                        val chipLabel = if (parentName != null) {
                                            "${t.treeName} (Sub-Tree)"
                                        } else {
                                            t.treeName
                                        }
                                        AssistChip(
                                            onClick = { onViewPersonTree(t.id, person.id) },
                                            label = { Text(chipLabel) },
                                            leadingIcon = {
                                                Icon(
                                                    Icons.Filled.AccountTree,
                                                    contentDescription = "Open ${t.treeName}",
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            },
                                            modifier = Modifier.testTag("profile_tree_chip_${t.id}")
                                        )
                                    }
                                }
                                if (personSubTrees.isNotEmpty()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Sub-Trees anchored on ${person.fullName.substringBefore(" ")} (${personSubTrees.size}): " +
                                                personSubTrees.joinToString(", ") { it.treeName },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }
                                val treesWithDesc = memberTrees.filter { it.description.isNotBlank() }
                                if (treesWithDesc.isNotEmpty()) {
                                    treesWithDesc.forEach { t ->
                                        Text(
                                            text = "${t.treeName}: ${t.description}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                preferredPersonTree?.let { targetTree ->
                                    TextButton(
                                        onClick = { onEditTreeDetails(targetTree) },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("profile_edit_tree_info_button")
                                    ) {
                                        Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            if (targetTree.description.isBlank()) {
                                                "Add Description to \"${targetTree.treeName}\""
                                            } else {
                                                "Edit \"${targetTree.treeName}\" Info"
                                            }
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onCreateNewFamilyTreeForPerson(person) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_create_family_tree_button")
                                ) {
                                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (memberTrees.isNotEmpty()) "New Sub-Tree" else "New Family Tree", maxLines = 1)
                                }
                                Button(
                                    onClick = { onViewPersonTree(preferredPersonTree?.id, person.id) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("profile_view_family_tree_button")
                                ) {
                                    Icon(Icons.Filled.AccountTree, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("View Family Tree", maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // Direct Stored Connections
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Direct Connections (${directEdges.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                AssistChip(
                                    onClick = { onAddDirectRelative(person.id, "CHILD_OF") },
                                    label = { Text("Add Relative") },
                                    leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                    modifier = Modifier.testTag("profile_connections_add_relative_button")
                                )
                            }
                            if (directEdges.isEmpty()) {
                                Text("No direct stored links yet. Use Add Relative above to create and connect family members.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                directEdges.forEach { rel ->
                                    val otherId = if (rel.personAId == person.id) rel.personBId else rel.personAId
                                    val otherPerson = personMap[otherId]
                                    val otherName = otherPerson?.let {
                                        PersonNameDisambiguator.displayName(it, data.displayNameByPersonId)
                                    } ?: "Relative"
                                    val otherGender = otherPerson?.genderEnum ?: Gender.UNKNOWN
                                    val bioPrefix = when (rel.bioEnum) {
                                        BiologicalStatus.ADOPTIVE -> "Adoptive "
                                        BiologicalStatus.STEP -> "Step-"
                                        BiologicalStatus.FOSTER -> "Foster "
                                        else -> ""
                                    }
                                    val baseLabel = when (rel.typeEnum) {
                                        RelationshipType.PARENT_CHILD -> {
                                            if (rel.personAId == person.id) {
                                                // otherPerson is child
                                                bioPrefix + when (otherGender) {
                                                    Gender.MALE -> "Son"
                                                    Gender.FEMALE -> "Daughter"
                                                    else -> "Child"
                                                }
                                            } else {
                                                // otherPerson is parent
                                                bioPrefix + when (otherGender) {
                                                    Gender.MALE -> "Father"
                                                    Gender.FEMALE -> "Mother"
                                                    else -> "Parent"
                                                }
                                            }
                                        }
                                        RelationshipType.PARTNERSHIP -> {
                                            val pPrefix = when (rel.partnershipEnum) {
                                                PartnershipStatus.DIVORCED -> "Former "
                                                PartnershipStatus.SEPARATED -> "Separated "
                                                PartnershipStatus.WIDOWED -> "Late "
                                                else -> ""
                                            }
                                            pPrefix + when (otherGender) {
                                                Gender.MALE -> "Husband"
                                                Gender.FEMALE -> "Wife"
                                                else -> "Spouse"
                                            }
                                        }
                                        RelationshipType.SIBLING_FALLBACK -> {
                                            val sMod = if (rel.bioEnum == BiologicalStatus.STEP) "Step-" else ""
                                            sMod + when (otherGender) {
                                                Gender.MALE -> "Brother"
                                                Gender.FEMALE -> "Sister"
                                                else -> "Sibling"
                                            }
                                        }
                                        RelationshipType.GUARDIANSHIP -> {
                                            if (rel.personAId == person.id) {
                                                when (otherGender) {
                                                    Gender.MALE -> "Male Ward"
                                                    Gender.FEMALE -> "Female Ward"
                                                    else -> "Ward"
                                                }
                                            } else {
                                                when (otherGender) {
                                                    Gender.MALE -> "Male Guardian"
                                                    Gender.FEMALE -> "Female Guardian"
                                                    else -> "Guardian"
                                                }
                                            }
                                        }
                                        RelationshipType.CUSTOM -> {
                                            val rawLabel = if (rel.personAId == person.id) {
                                                rel.customForwardLabel
                                            } else {
                                                rel.customInverseLabel.ifBlank { rel.customForwardLabel }
                                            }
                                            rawLabel.ifBlank { "Custom Relation" }
                                        }
                                    }
                                    val statusParts = buildList {
                                        add(baseLabel)
                                        if (rel.typeEnum == RelationshipType.PARTNERSHIP && rel.partnershipEnum != PartnershipStatus.NONE) {
                                            add(rel.partnershipEnum.displayLabel)
                                        }
                                        if (rel.typeEnum != RelationshipType.CUSTOM && rel.bioEnum != BiologicalStatus.BIOLOGICAL) {
                                            add(rel.bioEnum.displayLabel)
                                        }
                                        if (rel.startDate.isNotBlank()) {
                                            val datePrefix = if (rel.typeEnum == RelationshipType.PARTNERSHIP && rel.partnershipEnum == PartnershipStatus.MARRIED) {
                                                "Married"
                                            } else {
                                                "Since"
                                            }
                                            add("$datePrefix ${DateFormatHelper.formatDate(rel.startDate, dateFormat)}")
                                        }
                                        if (rel.endDate.isNotBlank()) add("Ended ${DateFormatHelper.formatDate(rel.endDate, dateFormat)}")
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onOpenPerson(otherId) }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(otherName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                            val directionText = "$otherName is ${person.fullName.substringBefore(" ")}'s ${statusParts.firstOrNull().orEmpty()}"
                                            val extraStatus = statusParts.drop(1).joinToString(" • ")
                                            Text(
                                                text = if (extraStatus.isNotBlank()) "$directionText • $extraStatus" else directionText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (rel.notes.isNotBlank()) {
                                                Text(
                                                    text = rel.notes,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onEditRelationship(rel) },
                                                modifier = Modifier.testTag("profile_edit_relation_${rel.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Edit,
                                                    contentDescription = "Edit relation status & details",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(
                                                onClick = { pendingDeleteRelationship = rel to otherName },
                                                modifier = Modifier.testTag("profile_delete_relation_${rel.id}")
                                            ) {
                                                Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove link", tint = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Owner-only Private Contact Card
                if (privateContact != null) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text("Private Contact (Owner-Only)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                if (privateContact.phone.isNotBlank()) Text("Phone: ${privateContact.phone}", style = MaterialTheme.typography.bodyMedium)
                                if (privateContact.email.isNotBlank()) Text("Email: ${privateContact.email}", style = MaterialTheme.typography.bodyMedium)
                                if (privateContact.privateNotes.isNotBlank()) Text("Private Notes: ${privateContact.privateNotes}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }

                // Linked Events
                if (linkedEvents.isNotEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Events & Milestones", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                linkedEvents.forEach { evt ->
                                    Text("• ${evt.title} (${DateFormatHelper.formatDate(evt.eventDate, dateFormat)})", style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLinkTreeDialog) {
        val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
        AlertDialog(
            onDismissRequest = { showLinkTreeDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = responsiveDialogModifier(),
            title = { Text("Link $personDisplayName to Tree") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    unlinkedTrees.forEach { tree ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onLinkToTree(tree, person.id)
                                    showLinkTreeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.AccountTree, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(tree.treeName, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showLinkTreeDialog = false }) { Text("Close") } }
        )
    }

    if (showEditChildOrderDialog) {
        var draftRank by remember(person.id, person.birthOrderRank) {
            mutableLongStateOf(person.birthOrderRank)
        }
        val siblingPeers = remember(person.id, data.persons, data.relationships) {
            val parentIds = data.relationships
                .filter { it.typeEnum == RelationshipType.PARENT_CHILD && it.personBId == person.id }
                .map { it.personAId }
                .toSet()
            val peerIds = if (parentIds.isNotEmpty()) {
                data.relationships
                    .filter { it.typeEnum == RelationshipType.PARENT_CHILD && it.personAId in parentIds }
                    .map { it.personBId }
                    .toSet()
            } else emptySet()
            CoupleGroupingHelper.sortSiblingsByBirthOrder(
                data.persons.filter { it.id in peerIds && it.id != person.id }
            )
        }

        val adaptiveMetrics = LocalAdaptiveScreenMetrics.current
        AlertDialog(
            onDismissRequest = { showEditChildOrderDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = responsiveDialogModifier(),
            title = { Text("Edit Child Order • $personDisplayName") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Choose this child's birth order number (#1 = 1st child, #2 = 2nd child, etc.).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = draftRank == 0L,
                            onClick = { draftRank = 0L },
                            label = { Text("None") },
                            modifier = Modifier.testTag("edit_order_chip_none")
                        )
                        (1L..6L).forEach { r ->
                            FilterChip(
                                selected = draftRank == r,
                                onClick = { draftRank = r },
                                label = { Text("#$r") },
                                modifier = Modifier.testTag("edit_order_chip_$r")
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            enabled = draftRank > 0L,
                            onClick = { draftRank = (draftRank - 1L).coerceAtLeast(0L) },
                            modifier = Modifier.testTag("edit_order_dec_button")
                        ) { Text("-") }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = if (draftRank > 0L) {
                                    "#$draftRank • ${CoupleGroupingHelper.formatOrdinalChildOrder(draftRank)}"
                                } else {
                                    "Not assigned"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }
                        OutlinedButton(
                            enabled = draftRank < 99L,
                            onClick = { draftRank = (draftRank + 1L).coerceAtMost(99L) },
                            modifier = Modifier.testTag("edit_order_inc_button")
                        ) { Text("+") }
                    }
                    if (siblingPeers.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Other children in same family:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                siblingPeers.forEach { sib ->
                                    val sibTag = if (sib.birthOrderRank > 0L) "#${sib.birthOrderRank}" else "No #"
                                    val sibLabel = PersonNameDisambiguator.displayName(sib, data.displayNameByPersonId)
                                    Text(
                                        text = "$sibTag • $sibLabel",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateBirthOrderRank(person, draftRank)
                        showEditChildOrderDialog = false
                    },
                    modifier = Modifier.testTag("confirm_edit_child_order_button")
                ) { Text("Save Order") }
            },
            dismissButton = {
                TextButton(onClick = { showEditChildOrderDialog = false }) { Text("Cancel") }
            }
        )
    }

    deletionPreview?.let { preview ->
        val previewName = PersonNameDisambiguator.displayName(preview.person, data.displayNameByPersonId)
        AlertDialog(
            onDismissRequest = { deletionPreview = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = responsiveDialogModifier(),
            title = { Text("Remove $previewName?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = preview.orphanedConnectionsWarning
                            ?: "This will remove $previewName from your space.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Affected relationships: ${preview.affectedRelationships.size} • Affected trees: ${preview.affectedTrees.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onConfirmDeletePerson(preview.person.id)
                        deletionPreview = null
                    }
                ) { Text("Confirm Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deletionPreview = null }) { Text("Cancel") }
            }
        )
    }

    val activeRelToCustomize = customizingRelation
    val refPerson = data.referencePerson
    if (activeRelToCustomize != null && refPerson != null && refPerson.id != person.id) {
        val singleEdgeRel = if (activeRelToCustomize.steps.size == 1) {
            data.relationships.firstOrNull { it.id == activeRelToCustomize.steps.first().relationshipId }
        } else null
        CustomizePairRelationDialog(
            fromPerson = refPerson,
            toPerson = person,
            relation = activeRelToCustomize,
            fromName = refDisplayName,
            toName = personDisplayName,
            initialLang = defaultCallingLanguage,
            customNames = data.callingNames,
            onDismiss = { customizingRelation = null },
            onSaveCustomLabel = onSaveCustomCallingName,
            onDeleteCustomLabel = onDeleteCustomCallingName,
            onEditDirectLink = singleEdgeRel?.let { edge ->
                {
                    customizingRelation = null
                    onEditRelationship(edge)
                }
            }
        )
    }

    viewingCloseOne?.let { selectedCloseOne ->
        val shortName = person.fullName.substringBefore(" ").ifBlank { personDisplayName }
        CloseOneDetailDialog(
            entry = selectedCloseOne,
            ownerShortName = shortName,
            onDismiss = { viewingCloseOne = null },
            onEdit = {
                viewingCloseOne = null
                editingCloseOne = selectedCloseOne
                showCloseOneDialog = true
            }
        )
    }

    if (showCloseOneDialog) {
        val shortName = person.fullName.substringBefore(" ").ifBlank { personDisplayName }
        val currentEdit = editingCloseOne
        CloseOneAddEditDialog(
            personDisplayName = personDisplayName,
            ownerShortName = shortName,
            existingEntry = currentEdit,
            onDismiss = {
                showCloseOneDialog = false
                editingCloseOne = null
            },
            onSave = { relativeName, relationType, noteText, birthDate, phone, location, occupation ->
                onSaveCloseOne(
                    person.id,
                    currentEdit?.id,
                    relativeName,
                    relationType,
                    noteText,
                    birthDate,
                    phone,
                    location,
                    occupation
                )
                showCloseOneDialog = false
                editingCloseOne = null
            }
        )
    }

    if (showRemovePhotoConfirm) {
        com.example.ui.components.ConfirmDeleteDialog(
            title = "Remove Profile Photo?",
            message = "Remove the profile photo for $personDisplayName?",
            confirmLabel = "Remove Photo",
            confirmTestTag = "confirm_remove_photo_button",
            onConfirm = { onUpdatePersonPhoto(person, "") },
            onDismiss = { showRemovePhotoConfirm = false }
        )
    }

    pendingDeleteCloseOne?.let { entry ->
        com.example.ui.components.ConfirmDeleteDialog(
            title = "Remove Close One?",
            message = "Remove ${entry.relativeName} (${entry.relationType}) from close ones?",
            confirmLabel = "Remove",
            confirmTestTag = "confirm_delete_close_one_button",
            onConfirm = { onDeleteCustomCallingName(entry.id) },
            onDismiss = { pendingDeleteCloseOne = null }
        )
    }

    pendingDeleteRelationship?.let { (rel, otherName) ->
        com.example.ui.components.ConfirmDeleteDialog(
            title = "Remove Connection Link?",
            message = "Remove the direct relationship link between $personDisplayName and $otherName?",
            confirmLabel = "Remove Link",
            confirmTestTag = "confirm_delete_relation_button",
            onConfirm = { onDeleteRelationship(rel.id) },
            onDismiss = { pendingDeleteRelationship = null }
        )
    }

    if (showMemoryFolderDialog) {
        val folderRelTitle = if (person.id == data.referencePerson?.id) {
            "Self (Reference)"
        } else {
            relations
                .firstOrNull { it.kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION }
                ?.displayTitle
                ?: "Family Member"
        }
        PersonMemoryFolderDialog(
            person = person,
            displayName = personDisplayName,
            primaryRelationTitle = folderRelTitle,
            personMemories = linkedMemories,
            allPersons = data.persons,
            displayNameByPersonId = data.displayNameByPersonId,
            initialEmotionFilter = folderInitialEmotionColor,
            onSaveMemory = onSavePersonMemory,
            onUpdateMemory = onUpdatePersonMemory,
            onDeleteMemory = onDeleteMemory,
            onDismiss = { showMemoryFolderDialog = false }
        )
    }
}

