package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import com.example.core.SecuritySanitizer
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CallMerge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Diversity3
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LabelImportant
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInFull
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.domain.engine.DateFormatHelper
import com.example.domain.engine.FamilyBlockKind
import com.example.domain.engine.FamilyDisplayUnit
import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.engine.TreeConnectivityHelper
import com.example.domain.i18n.CallingNameResolver
import com.example.domain.i18n.LanguageRegistry
import com.example.domain.i18n.ResolvedCallingName
import com.example.domain.model.CallingNameTargetType
import com.example.domain.model.CustomCallingName
import com.example.domain.model.FamilySpace
import com.example.domain.model.FamilyTree
import com.example.domain.model.Gender
import com.example.domain.model.KinshipKey
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.ResolvedRelation
import com.example.domain.model.SpaceHelper
import com.example.domain.model.SpaceKind
import com.example.domain.model.VerificationStatus
import com.example.ui.theme.DeceasedAccent
import com.example.ui.theme.DeceasedContainer
import com.example.ui.theme.DeceasedSurface
import com.example.ui.theme.HeritageNavy
import com.example.ui.theme.LocalAdaptiveScreenMetrics
import com.example.ui.theme.responsiveDialogModifier
import com.example.ui.theme.HeritageNavyContainer
import com.example.ui.theme.LivingAccent
import com.example.ui.theme.LivingContainer
import com.example.ui.theme.LivingSurface
import com.example.ui.theme.LocalAppDateFormat
import com.example.ui.theme.RoseCoral
import com.example.ui.theme.SageTeal
import com.example.ui.theme.SageTealSoft
import com.example.ui.theme.VioletPlum
import com.example.ui.theme.WarmGold
import com.example.ui.theme.WarmGoldSoft

@Composable
fun AvatarBadge(
    person: Person,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier,
) {
    val bgColor = if (person.living) LivingContainer else DeceasedContainer
    val fgColor = if (person.living) LivingAccent else DeceasedAccent
    val initials = remember(person.fullName) {
        person.fullName
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "?" }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        val safePhotoUri = remember(person.photoUri) { SecuritySanitizer.sanitizeMediaUri(person.photoUri) }
        if (safePhotoUri.isNotBlank()) {
            val context = LocalContext.current
            val photoRequest = remember(safePhotoUri, context) {
                ImageRequest.Builder(context)
                    .data(safePhotoUri)
                    .crossfade(true)
                    .size(192)
                    .build()
            }
            AsyncImage(
                model = photoRequest,
                contentDescription = "Photo of ${person.fullName}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = fgColor
            )
        }
    }
}

@Composable
fun VerificationBadge(status: VerificationStatus, modifier: Modifier = Modifier) {
    val (bg, fg, icon) = when (status) {
        VerificationStatus.VERIFIED -> Triple(SageTealSoft, SageTeal, Icons.Filled.CheckCircle)
        VerificationStatus.COMMUNITY_REVIEW -> Triple(WarmGoldSoft, WarmGold, Icons.Filled.VerifiedUser)
        VerificationStatus.UNVERIFIED -> Triple(
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Filled.HelpOutline
        )
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = status.displayLabel, tint = fg, modifier = Modifier.size(14.dp))
            Text(
                text = status.displayLabel,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                maxLines = 1
            )
        }
    }
}

/**
 * Displays ALL active relationship names and multilingual calling names for one person
 * stacked sequentially DOWN BELOW their name/header, so dual/multiple relations (e.g.
 * Cross-Cousin + Brother-in-Law + Childhood Mentor) are never collapsed or hidden.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RelationNameStackBlock(
    relations: List<ResolvedRelation>,
    callingPairs: List<Pair<ResolvedRelation, List<ResolvedCallingName>>>,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
    viewerName: String = "",
    targetName: String = "",
    onCustomizeRelation: ((ResolvedRelation) -> Unit)? = null,
    onEditDirectLink: ((String) -> Unit)? = null,
) {
    val activeRelations = relations.filter { it.kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION }
    if (activeRelations.isEmpty()) {
        val hint = relations.firstOrNull()?.missingLinkHint
            ?: "Kept as standalone blocks with no direct link line."
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = modifier
                .fillMaxWidth()
                .testTag("no_direct_connection_notice")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "No Direct Connection",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!compact) {
                    Text(
                        text = hint,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp)
    ) {
        if (activeRelations.size > 1) {
            Surface(
                color = WarmGoldSoft,
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Filled.Diversity3,
                        contentDescription = null,
                        tint = WarmGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "${activeRelations.size} relationship names",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = WarmGold
                    )
                }
            }
        }

        val visibleList = activeRelations
        visibleList.forEachIndexed { idx, rel ->
            val accentColor = rel.customColorToken?.let { Color(it.hex) }
                ?: if (rel.kinshipKey == KinshipKey.CUSTOM) VioletPlum
                else if (idx == 0) HeritageNavy
                else SageTeal

            val matchingCalling = callingPairs.firstOrNull { it.first == rel }?.second.orEmpty()

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (rel.kinshipKey == KinshipKey.CUSTOM) Icons.Filled.LabelImportant else Icons.Filled.Link,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${idx + 1}. ${rel.displayTitle}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (rel.autoDetectedTitle != null) {
                            Surface(
                                color = WarmGoldSoft,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "Custom",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = WarmGold,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (rel.biologicalModifier.isNotBlank()) {
                            Surface(
                                color = HeritageNavyContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = rel.biologicalModifier,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HeritageNavy,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    if (!compact && viewerName.isNotBlank() && targetName.isNotBlank() && rel.kinshipKey != KinshipKey.SELF) {
                        Text(
                            text = "$targetName is $viewerName's ${rel.displayTitle}" +
                                (rel.autoDetectedTitle?.let { " (auto: $it)" } ?: ""),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = accentColor
                        )
                    } else if (rel.autoDetectedTitle != null) {
                        Text(
                            text = "Auto-detected: ${rel.autoDetectedTitle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (!compact || activeRelations.size <= 3) {
                        Text(
                            text = rel.chainDescription,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (compact) 2 else 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (matchingCalling.isNotEmpty()) {
                        val shownTerms = if (compact) matchingCalling.take(2) else matchingCalling
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            shownTerms.forEach { cn ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Text(
                                        text = "${cn.languageName}: ${cn.displayTerm}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }

                    if (!compact && (onCustomizeRelation != null || (rel.steps.size == 1 && onEditDirectLink != null))) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            if (onCustomizeRelation != null && rel.kinshipKey != KinshipKey.SELF) {
                                AssistChip(
                                    onClick = { onCustomizeRelation(rel) },
                                    label = {
                                        Text(
                                            if (rel.autoDetectedTitle != null) "Edit Custom Label" else "Customize",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Edit,
                                            contentDescription = "Customize relationship with ${targetName.ifBlank { "relative" }}",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("customize_relation_${idx}")
                                )
                            }
                            if (rel.steps.size == 1 && onEditDirectLink != null) {
                                AssistChip(
                                    onClick = { onEditDirectLink(rel.steps.first().relationshipId) },
                                    label = { Text("Edit Direct Link", style = MaterialTheme.typography.labelSmall) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.Link,
                                            contentDescription = "Edit direct link details",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    modifier = Modifier.testTag("edit_direct_link_${idx}")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomizePairRelationDialog(
    fromPerson: Person,
    toPerson: Person,
    relation: ResolvedRelation,
    fromName: String,
    toName: String,
    initialLang: String,
    customNames: List<CustomCallingName>,
    onDismiss: () -> Unit,
    onSaveCustomLabel: (
        targetType: CallingNameTargetType,
        targetId: String,
        languageCode: String,
        callingName: String,
        transliteration: String,
        pronunciation: String,
        familyTradition: String,
    ) -> Unit,
    onDeleteCustomLabel: (String) -> Unit,
    onEditDirectLink: (() -> Unit)? = null,
) {
    val baseTitle = relation.autoDetectedTitle ?: relation.displayTitle
    val exactTitleId = CallingNameResolver.pairTitleTargetId(fromPerson.id, toPerson.id, relation)
    val pairAllTitleId = CallingNameResolver.pairAllTitlesTargetId(fromPerson.id, toPerson.id)
    val exactPairCallingId = CallingNameResolver.pairRelationTargetId(fromPerson.id, toPerson.id, relation)
    val pairAllCallingId = CallingNameResolver.pairTargetId(fromPerson.id, toPerson.id)

    val existingExactTitle = customNames.firstOrNull {
        it.targetType == CallingNameTargetType.RELATIONSHIP.name && it.targetId == exactTitleId
    }
    val existingPairTitle = customNames.firstOrNull {
        it.targetType == CallingNameTargetType.RELATIONSHIP.name && it.targetId == pairAllTitleId
    }
    val activeTitleEntry = existingExactTitle ?: existingPairTitle

    var customTitleText by remember(fromPerson.id, toPerson.id, relation.kinshipKey, activeTitleEntry?.id) {
        mutableStateOf(activeTitleEntry?.callingName ?: "")
    }
    var applyTitleToAll by remember(fromPerson.id, toPerson.id, activeTitleEntry?.id) {
        mutableStateOf(existingExactTitle == null && existingPairTitle != null)
    }

    var lang by remember { mutableStateOf(initialLang.ifBlank { "ta" }) }
    var applyCallingToAll by remember(fromPerson.id, toPerson.id, relation.kinshipKey) { mutableStateOf(false) }
    var callingTerm by remember { mutableStateOf("") }
    var translit by remember { mutableStateOf("") }
    var pron by remember { mutableStateOf("") }
    var tradition by remember { mutableStateOf("") }
    var expLang by remember { mutableStateOf(false) }

    val targetCallingId = if (applyCallingToAll) pairAllCallingId else exactPairCallingId
    LaunchedEffect(lang, targetCallingId, customNames) {
        val existing = customNames.firstOrNull {
            it.targetType == CallingNameTargetType.RELATIONSHIP.name &&
                it.targetId == targetCallingId &&
                it.languageCode.equals(lang, ignoreCase = true)
        }
        if (existing != null) {
            callingTerm = existing.callingName
            translit = existing.transliteration
            pron = existing.pronunciation
            tradition = existing.familyTradition
        } else {
            callingTerm = ""
            translit = ""
            pron = ""
            tradition = ""
        }
    }

    val relevantSavedEntries = remember(fromPerson.id, toPerson.id, relation, customNames, fromName, toName) {
        CallingNameResolver.customEntriesRelevantToPair(
            fromPersonId = fromPerson.id,
            toPersonId = toPerson.id,
            relation = relation,
            customNames = customNames,
            fromName = fromName,
            toName = toName
        )
    }

    var pendingDeleteLabel by remember { mutableStateOf<CustomCallingName?>(null) }
    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = {
            Text(
                text = "Customize: $fromName → $toName",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "$toName is $fromName's $baseTitle",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (relation.chainDescription.isNotBlank()) {
                            Text(
                                text = relation.chainDescription,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Text(
                    text = "Relationship Title (Only $fromName → $toName)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = customTitleText,
                    onValueChange = { customTitleText = it },
                    label = { Text("Custom Relationship Title (e.g. Uncle, Stepson, Mentor)") },
                    placeholder = { Text(baseTitle) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customize_pair_title_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = !applyTitleToAll,
                        onClick = { applyTitleToAll = false },
                        label = { Text("Only '$baseTitle'", style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = applyTitleToAll,
                        onClick = { applyTitleToAll = true },
                        label = { Text("All $fromName → $toName", style = MaterialTheme.typography.labelSmall) }
                    )
                }

                HorizontalDivider()

                Text(
                    text = "Calling Name When $fromName Calls $toName",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                ExposedDropdownMenuBox(expanded = expLang, onExpandedChange = { expLang = it }) {
                    OutlinedTextField(
                        value = LanguageRegistry.byCode(lang).let { "${it.englishName} (${it.nativeName})" },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Language") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expLang) },
                        modifier = Modifier.menuAnchor().fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = expLang, onDismissRequest = { expLang = false }) {
                        LanguageRegistry.allLanguages.forEach { l ->
                            DropdownMenuItem(
                                text = { Text("${l.englishName} (${l.nativeName})") },
                                onClick = { lang = l.code; expLang = false }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = callingTerm,
                    onValueChange = { callingTerm = it },
                    label = { Text("Preferred Calling Term in ${LanguageRegistry.byCode(lang).englishName}") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("customize_pair_calling_input")
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    FilterChip(
                        selected = !applyCallingToAll,
                        onClick = { applyCallingToAll = false },
                        label = { Text("Only as $baseTitle", style = MaterialTheme.typography.labelSmall) }
                    )
                    FilterChip(
                        selected = applyCallingToAll,
                        onClick = { applyCallingToAll = true },
                        label = { Text("Always ($fromName → $toName)", style = MaterialTheme.typography.labelSmall) }
                    )
                }
                OutlinedTextField(
                    value = translit,
                    onValueChange = { translit = it },
                    label = { Text("Transliteration (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pron,
                    onValueChange = { pron = it },
                    label = { Text("Pronunciation Guide (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tradition,
                    onValueChange = { tradition = it },
                    label = { Text("Family Note / Meaning (optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier.fillMaxWidth()
                )

                if (relevantSavedEntries.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        text = "Saved Custom Labels (${relevantSavedEntries.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    relevantSavedEntries.forEach { scoped ->
                        val entry = scoped.entry
                        val isTitle = CallingNameResolver.isTitleOverrideTargetId(entry.targetId)
                        val badgeLabel = if (isTitle) {
                            scoped.scopeLabel
                        } else {
                            "${scoped.scopeLabel} • ${LanguageRegistry.byCode(entry.languageCode).nativeName}"
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.callingName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = badgeLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { pendingDeleteLabel = entry },
                                    modifier = Modifier.testTag("delete_custom_label_${entry.id}")
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Reset or delete ${entry.callingName}",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                if (onEditDirectLink != null && relation.steps.size == 1) {
                    TextButton(
                        onClick = onEditDirectLink,
                        modifier = Modifier.align(Alignment.Start)
                    ) {
                        Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Edit Direct Relationship Link")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = customTitleText.isNotBlank() || callingTerm.isNotBlank(),
                onClick = {
                    if (customTitleText.isNotBlank()) {
                        onSaveCustomLabel(
                            CallingNameTargetType.RELATIONSHIP,
                            if (applyTitleToAll) pairAllTitleId else exactTitleId,
                            "en",
                            customTitleText.trim(),
                            "",
                            "",
                            "Custom title for $fromName -> $toName"
                        )
                    }
                    if (callingTerm.isNotBlank()) {
                        onSaveCustomLabel(
                            CallingNameTargetType.RELATIONSHIP,
                            targetCallingId,
                            lang,
                            callingTerm.trim(),
                            translit.trim(),
                            pron.trim(),
                            tradition.trim()
                        )
                    }
                    onDismiss()
                },
                modifier = Modifier.testTag("save_customize_pair_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    val labelToDelete = pendingDeleteLabel
    if (labelToDelete != null) {
        ConfirmDeleteDialog(
            title = "Remove Custom Label?",
            message = "Remove \"${labelToDelete.callingName}\" and revert to the default calling name?",
            confirmLabel = "Remove",
            confirmTestTag = "confirm_delete_custom_label_button",
            onConfirm = { onDeleteCustomLabel(labelToDelete.id) },
            onDismiss = { pendingDeleteLabel = null }
        )
    }
}

@Composable
fun PersonSummaryCard(
    person: Person,
    relations: List<ResolvedRelation>,
    callingPairs: List<Pair<ResolvedRelation, List<ResolvedCallingName>>>,
    branchNames: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    displayNameByPersonId: Map<String, String> = emptyMap(),
) {
    val dateFormat = LocalAppDateFormat.current
    val shownName = remember(person, displayNameByPersonId) {
        PersonNameDisambiguator.displayName(person, displayNameByPersonId)
    }
    val meta = remember(person, dateFormat) {
        val ageText = com.example.domain.engine.AgeCalculationHelper.formatPersonAgeLabel(
            birthDate = person.birthDate,
            deathDate = person.deathDate,
            living = person.living,
            manualAge = person.age,
            dateFormat = dateFormat
        )
        listOfNotNull(
            person.nickname.takeIf { it.isNotBlank() }?.let { "\"$it\"" },
            ageText.takeIf { it.isNotBlank() }?.let { "Age $it" },
            person.place.takeIf { it.isNotBlank() },
            person.city.takeIf { it.isNotBlank() },
            person.birthDate.takeIf { it.isNotBlank() }?.let {
                DateFormatHelper.extractYear(it)?.toString() ?: it.take(4)
            }
        ).joinToString(" • ")
    }
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val statusAccent = if (person.living) LivingAccent else DeceasedAccent
    val cardContainer = if (isDark) {
        lerp(MaterialTheme.colorScheme.surface, statusAccent, if (person.living) 0.11f else 0.08f)
    } else {
        if (person.living) LivingSurface else DeceasedSurface
    }
    val cardBorder = if (isDark) statusAccent.copy(alpha = 0.55f) else statusAccent.copy(alpha = 0.72f)
    val cardShape = RoundedCornerShape(18.dp)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(cardShape)
            .testTag("person_card_${person.id}")
            .clickable(onClick = onClick),
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = cardContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp),
        border = BorderStroke(1.2.dp, cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AvatarBadge(person = person, size = 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = shownName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (person.birthOrderRank > 0L) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text(
                                    text = "#${person.birthOrderRank}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (person.hiddenFromGuests) {
                            Icon(
                                Icons.Outlined.Lock,
                                contentDescription = "Hidden from guests",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    if (meta.isNotBlank()) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (branchNames.isNotEmpty()) {
                    AssistChip(
                        onClick = onClick,
                        label = {
                            Text(
                                text = if (branchNames.size == 1) branchNames.first() else "${branchNames.size} branches",
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            HorizontalDivider(color = cardBorder.copy(alpha = 0.25f))

            // All relation names and calling names stacked cleanly down below
            RelationNameStackBlock(
                relations = relations,
                callingPairs = callingPairs,
                compact = true
            )
        }
    }
}

/**
 * Renders a unified Family Block by default:
 * - Married couple + their unmarried dependents, OR
 * - Unmarried family household (unmarried parent + children or unmarried siblings).
 * Touching the single block smoothly expands a Split View showing every member inside the family block.
 */
@Composable
fun FamilyBlockSummaryCard(
    block: FamilyDisplayUnit.FamilyBlock,
    isSplit: Boolean,
    referencePersonId: String?,
    relationsByPersonId: Map<String, List<ResolvedRelation>>,
    callingNamesByPersonId: Map<String, List<Pair<ResolvedRelation, List<ResolvedCallingName>>>>,
    branchNamesForPerson: (String) -> List<String>,
    onToggleSplit: () -> Unit,
    onOpenPerson: (String) -> Unit,
    modifier: Modifier = Modifier,
    displayNameByPersonId: Map<String, String> = emptyMap(),
) {
    val headA = block.headPartnerA
    val headB = block.headPartnerB
    val dependents = block.unmarriedDependents
    val accentColor = if (block.isMarriedUnit) RoseCoral else MaterialTheme.colorScheme.primary
    val headerAvatars = remember(block.members) { block.members.take(3) }
    val extraAvatarCount = (block.members.size - headerAvatars.size).coerceAtLeast(0)
    val dateFormat = LocalAppDateFormat.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    val titleText = remember(headA, headB, dependents.size, displayNameByPersonId) {
        if (headB != null) {
            val base = PersonNameDisambiguator.formatCoupleTitle(headA, headB, displayNameByPersonId)
            if (dependents.isNotEmpty()) "$base (+${dependents.size})" else base
        } else {
            "${PersonNameDisambiguator.displayName(headA, displayNameByPersonId)}'s Family"
        }
    }

    val subtitleText = remember(block, referencePersonId, relationsByPersonId, displayNameByPersonId, dateFormat) {
        buildString {
            if (headB != null) {
                val relA = if (headA.id == referencePersonId) "Self"
                else relationsByPersonId[headA.id]?.firstOrNull()?.displayTitle ?: "Partner"
                val relB = if (headB.id == referencePersonId) "Self"
                else relationsByPersonId[headB.id]?.firstOrNull()?.displayTitle ?: "Spouse"
                append("$relA & $relB")
                if (dependents.isNotEmpty()) {
                    append(" • ${dependents.size} unmarried")
                }
                block.marriageRelationship?.startDate?.takeIf { it.isNotBlank() }?.let {
                    append(" • Since ${DateFormatHelper.formatDate(it, dateFormat)}")
                }
            } else if (block.blockKind == FamilyBlockKind.SINGLE_PARENT_FAMILY) {
                append("Children (${dependents.size}): ")
                append(dependents.joinToString(", ") { PersonNameDisambiguator.displayName(it, displayNameByPersonId) })
            } else {
                append("Siblings (${block.members.size}): ")
                append(block.members.joinToString(", ") { PersonNameDisambiguator.displayName(it, displayNameByPersonId) })
            }
        }
    }

    val memberPreview = remember(block.members, displayNameByPersonId) {
        block.members.joinToString(" • ") {
            PersonNameDisambiguator.displayName(it, displayNameByPersonId)
        }
    }

    AnimatedContent(
        targetState = isSplit,
        transitionSpec = {
            fadeIn(animationSpec = tween(durationMillis = 120)) togetherWith
                fadeOut(animationSpec = tween(durationMillis = 90))
        },
        label = "family_block_split_transition",
        modifier = modifier.fillMaxWidth()
    ) { split ->
        if (!split) {
            val blockShape = RoundedCornerShape(18.dp)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(blockShape)
                    .testTag("family_block_card_${block.unitId}")
                    .clickable(onClick = onToggleSplit),
                shape = blockShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.5.dp),
                border = BorderStroke(1.2.dp, accentColor.copy(alpha = if (isDark) 0.55f else 0.42f))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val avatarBoxW = when (headerAvatars.size) {
                            1 -> 46.dp
                            2 -> 74.dp
                            else -> if (extraAvatarCount > 0) 104.dp else 94.dp
                        }
                        Box(modifier = Modifier.width(avatarBoxW), contentAlignment = Alignment.CenterStart) {
                            headerAvatars.forEachIndexed { idx, member ->
                                AvatarBadge(
                                    person = member,
                                    size = 40.dp,
                                    modifier = Modifier
                                        .offset(x = (idx * 22).dp)
                                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                )
                            }
                            if (extraAvatarCount > 0) {
                                Surface(
                                    color = accentColor,
                                    shape = CircleShape,
                                    modifier = Modifier
                                        .offset(x = (headerAvatars.size * 22).dp)
                                        .size(28.dp)
                                        .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "+$extraAvatarCount",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = accentColor,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Surface(
                            color = accentColor.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.OpenInFull,
                                    contentDescription = "Split family block to view details",
                                    tint = accentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Split",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Text(
                        text = "$memberPreview — Tap to expand family view",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("family_split_container_${block.unitId}"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                if (block.isMarriedUnit) Icons.Filled.Favorite else Icons.Filled.Diversity3,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (block.isMarriedUnit) {
                                    "Family Block (${block.members.size}) • Split View"
                                } else {
                                    "Unmarried Family (${block.members.size}) • Split View"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentColor
                            )
                        }
                        AssistChip(
                            onClick = onToggleSplit,
                            modifier = Modifier.testTag("merge_family_button_${block.unitId}"),
                            leadingIcon = {
                                Icon(Icons.Filled.CallMerge, contentDescription = "Merge family block", modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Merge") }
                        )
                    }

                    if (headB != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Min)
                                .drawBehind {
                                    val midX = size.width / 2f
                                    val midY = size.height / 2f
                                    // Horizontal marriage bridge between Husband and Wife
                                    drawLine(
                                        color = RoseCoral.copy(alpha = 0.7f),
                                        start = Offset(midX - 20.dp.toPx(), midY),
                                        end = Offset(midX + 20.dp.toPx(), midY),
                                        strokeWidth = 2.5.dp.toPx(),
                                        cap = StrokeCap.Round
                                    )
                                    // Vertical stem descending from between Husband & Wife to children
                                    if (dependents.isNotEmpty()) {
                                        drawLine(
                                            color = HeritageNavy.copy(alpha = 0.65f),
                                            start = Offset(midX, midY),
                                            end = Offset(midX, size.height + 12.dp.toPx()),
                                            strokeWidth = 2.5.dp.toPx(),
                                            cap = StrokeCap.Round
                                        )
                                    }
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SplitPersonDetailBlock(
                                person = headA,
                                isReference = headA.id == referencePersonId,
                                relations = relationsByPersonId[headA.id].orEmpty(),
                                callingPairs = callingNamesByPersonId[headA.id].orEmpty(),
                                branchNames = branchNamesForPerson(headA.id),
                                displayNameByPersonId = displayNameByPersonId,
                                onClick = { onOpenPerson(headA.id) },
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )

                            Box(
                                modifier = Modifier.width(34.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = CircleShape,
                                    border = BorderStroke(1.5.dp, RoseCoral),
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Filled.Favorite,
                                            contentDescription = "Married link",
                                            tint = RoseCoral,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }

                            SplitPersonDetailBlock(
                                person = headB,
                                isReference = headB.id == referencePersonId,
                                relations = relationsByPersonId[headB.id].orEmpty(),
                                callingPairs = callingNamesByPersonId[headB.id].orEmpty(),
                                branchNames = branchNamesForPerson(headB.id),
                                displayNameByPersonId = displayNameByPersonId,
                                onClick = { onOpenPerson(headB.id) },
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    } else {
                        SplitPersonDetailBlock(
                            person = headA,
                            isReference = headA.id == referencePersonId,
                            relations = relationsByPersonId[headA.id].orEmpty(),
                            callingPairs = callingNamesByPersonId[headA.id].orEmpty(),
                            branchNames = branchNamesForPerson(headA.id),
                            displayNameByPersonId = displayNameByPersonId,
                            onClick = { onOpenPerson(headA.id) }
                        )
                    }

                    if (dependents.isNotEmpty()) {
                        val sectionLabel = when (block.blockKind) {
                            FamilyBlockKind.SIBLING_HOUSEHOLD -> "Unmarried Siblings (${dependents.size})"
                            else -> "Children in This Family (${dependents.size})"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider(modifier = Modifier.weight(1f), color = accentColor.copy(alpha = 0.3f))
                            Surface(
                                color = accentColor.copy(alpha = 0.1f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = sectionLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = accentColor,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            HorizontalDivider(modifier = Modifier.weight(1f), color = accentColor.copy(alpha = 0.3f))
                        }

                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            dependents.forEachIndexed { idx, member ->
                                val isLast = idx == dependents.lastIndex
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .drawBehind {
                                            val stemX = 10.dp.toPx()
                                            val midY = size.height / 2f
                                            val branchEnd = 22.dp.toPx()
                                            val lineColor = accentColor.copy(alpha = 0.55f)
                                            // Vertical trunk down to midY (and continuing if more children follow)
                                            drawLine(
                                                color = lineColor,
                                                start = Offset(stemX, 0f),
                                                end = Offset(stemX, if (isLast) midY else size.height + 10.dp.toPx()),
                                                strokeWidth = 2.5.dp.toPx(),
                                                cap = StrokeCap.Round
                                            )
                                            // Horizontal branch tick into child card
                                            drawLine(
                                                color = lineColor,
                                                start = Offset(stemX, midY),
                                                end = Offset(branchEnd, midY),
                                                strokeWidth = 2.5.dp.toPx(),
                                                cap = StrokeCap.Round
                                            )
                                            drawCircle(
                                                color = accentColor,
                                                radius = 3.5.dp.toPx(),
                                                center = Offset(stemX, midY)
                                            )
                                        }
                                        .padding(start = 24.dp)
                                ) {
                                    SplitPersonDetailBlock(
                                        person = member,
                                        isReference = member.id == referencePersonId,
                                        relations = relationsByPersonId[member.id].orEmpty(),
                                        callingPairs = callingNamesByPersonId[member.id].orEmpty(),
                                        branchNames = branchNamesForPerson(member.id),
                                        displayNameByPersonId = displayNameByPersonId,
                                        onClick = { onOpenPerson(member.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SplitPersonDetailBlock(
    person: Person,
    isReference: Boolean,
    relations: List<ResolvedRelation>,
    callingPairs: List<Pair<ResolvedRelation, List<ResolvedCallingName>>>,
    branchNames: List<String>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    displayNameByPersonId: Map<String, String> = emptyMap(),
) {
    val shownName = PersonNameDisambiguator.displayName(person, displayNameByPersonId)
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("split_person_detail_${person.id}")
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (person.living) LivingSurface else DeceasedSurface
        ),
        border = BorderStroke(1.5.dp, if (person.living) LivingAccent else DeceasedAccent)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AvatarBadge(person = person, size = 44.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = shownName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (person.birthOrderRank > 0L) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier.testTag("person_order_badge_${person.id}")
                            ) {
                                Text(
                                    text = "#${person.birthOrderRank}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        if (isReference) {
                            Surface(color = HeritageNavyContainer, shape = RoundedCornerShape(6.dp)) {
                                Text(
                                    text = "Self",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = HeritageNavy,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    val dateFormat = LocalAppDateFormat.current
                    val ageText = com.example.domain.engine.AgeCalculationHelper.formatPersonAgeLabel(
                        birthDate = person.birthDate,
                        deathDate = person.deathDate,
                        living = person.living,
                        manualAge = person.age,
                        dateFormat = dateFormat
                    )
                    val detailLine = listOfNotNull(
                        person.nickname.takeIf { it.isNotBlank() }?.let { "\"$it\"" },
                        person.genderEnum.displayLabel.takeIf { person.genderEnum != Gender.UNKNOWN },
                        ageText.takeIf { it.isNotBlank() }?.let { "Age $it" },
                        person.birthDate.takeIf { it.isNotBlank() }?.let { "Born ${DateFormatHelper.formatDate(it, dateFormat)}" },
                        if (!person.living) "Remembered" else null
                    ).joinToString(" • ")
                    if (detailLine.isNotBlank()) {
                        Text(
                            text = detailLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val locationOccupation = listOfNotNull(
                        listOfNotNull(
                            person.place.takeIf { it.isNotBlank() },
                            person.city.takeIf { it.isNotBlank() },
                            person.district.takeIf { it.isNotBlank() },
                            person.state.takeIf { it.isNotBlank() },
                            person.country.takeIf { it.isNotBlank() }
                        )
                            .joinToString(", ")
                            .takeIf { it.isNotBlank() },
                        person.occupation.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")
                    if (locationOccupation.isNotBlank()) {
                        Text(
                            text = locationOccupation,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open full profile",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (person.notes.isNotBlank()) {
                Text(
                    text = person.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (branchNames.isNotEmpty()) {
                Text(
                    text = "Trees: ${branchNames.joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            RelationNameStackBlock(
                relations = relations,
                callingPairs = callingPairs,
                compact = true
            )
        }
    }
}

@Composable
fun OtherFamiliesPickerDialog(
    allTrees: List<FamilyTree>,
    primaryTree: FamilyTree?,
    activeTreeId: String?,
    allPersons: List<Person>,
    allRelationships: List<Relationship>,
    displayNameByPersonId: Map<String, String> = emptyMap(),
    initialShowArchived: Boolean = false,
    onSelectTree: (String) -> Unit,
    onCreateNewTree: () -> Unit,
    onEditTree: ((FamilyTree) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(initialShowArchived) }
    var includeUnconnected by remember { mutableStateOf(true) }

    val personById = remember(allPersons) { allPersons.associateBy { it.id } }
    val connectivityScope = remember(primaryTree, allTrees, allRelationships, showArchived) {
        TreeConnectivityHelper.computeScope(
            activeTree = primaryTree,
            allTrees = allTrees,
            allRelationships = allRelationships,
            includeArchived = showArchived
        )
    }

    val otherTrees = remember(allTrees, primaryTree?.id, showArchived) {
        allTrees
            .filter { tree ->
                tree.id != primaryTree?.id && (showArchived || !tree.archived)
            }
            .sortedWith(
                compareByDescending<FamilyTree> { it.id == activeTreeId }
                    .thenBy { it.archived }
                    .thenBy { it.treeName.lowercase() }
            )
    }

    val filteredOthers = remember(
        otherTrees,
        search,
        includeUnconnected,
        connectivityScope,
        personById,
        displayNameByPersonId
    ) {
        val q = search.trim()
        otherTrees.filter { tree ->
            val connectivityOk = includeUnconnected ||
                connectivityScope.connectedTreeIds.isEmpty() ||
                tree.id in connectivityScope.connectedTreeIds
            val queryOk = q.isBlank() ||
                tree.treeName.contains(q, ignoreCase = true) ||
                tree.branchCategory.contains(q, ignoreCase = true) ||
                tree.description.contains(q, ignoreCase = true) ||
                tree.personIds.any { pid ->
                    val p = personById[pid]
                    p != null && (
                        p.fullName.contains(q, ignoreCase = true) ||
                            displayNameByPersonId[pid]?.contains(q, ignoreCase = true) == true
                        )
                }
            connectivityOk && queryOk
        }
    }

    val archivedOtherCount = remember(allTrees, primaryTree?.id) {
        allTrees.count { it.id != primaryTree?.id && it.archived }
    }

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Filled.AccountTree,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Other Families (${otherTrees.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (search.isNotBlank()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear family search")
                            }
                        }
                    },
                    placeholder = { Text("Search family name or member...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("other_families_search_input")
                )

                if (archivedOtherCount > 0 || connectivityScope.unconnectedTreeIds.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (connectivityScope.unconnectedTreeIds.isNotEmpty()) {
                            FilterChip(
                                selected = !includeUnconnected,
                                onClick = { includeUnconnected = !includeUnconnected },
                                label = {
                                    Text(
                                        if (includeUnconnected) "All (${otherTrees.size})" else "Connected Only",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                        if (archivedOtherCount > 0) {
                            FilterChip(
                                selected = showArchived,
                                onClick = { showArchived = !showArchived },
                                label = {
                                    Text(
                                        "Archived ($archivedOtherCount)",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }

                if (filteredOthers.isEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (search.isBlank()) {
                                "No other family trees yet. Tap New Family below to create one."
                            } else {
                                "No family matches \"$search\"."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = adaptiveMetrics.dialogMaxBodyHeight),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filteredOthers, key = { it.id }) { tree ->
                            val isSelected = tree.id == activeTreeId
                            val memberPreview = tree.personIds
                                .mapNotNull { pid ->
                                    personById[pid]?.let { PersonNameDisambiguator.displayName(it, displayNameByPersonId) }
                                }
                                .take(3)
                                .joinToString(", ")

                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    }
                                ),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("other_family_option_${tree.id}")
                                    .clickable {
                                        onSelectTree(tree.id)
                                        onDismiss()
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = if (tree.archived) "${tree.treeName} (Archived)" else tree.treeName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                            Surface(
                                                color = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "${tree.personIds.size}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        val parentTree = allTrees.firstOrNull { it.id == tree.parentTreeId }
                                        val anchorPerson = tree.anchorPersonId.takeIf { it.isNotBlank() }?.let { aid ->
                                            personById[aid]?.let { PersonNameDisambiguator.displayName(it, displayNameByPersonId) }
                                        }
                                        if (parentTree != null) {
                                            Text(
                                                text = buildString {
                                                    append("↳ Sub-Tree of ${parentTree.treeName}")
                                                    if (!anchorPerson.isNullOrBlank()) {
                                                        append(" • $anchorPerson")
                                                    }
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        val subText = tree.description.ifBlank {
                                            if (memberPreview.isNotBlank()) "Members: $memberPreview" else tree.branchCategory
                                        }
                                        Text(
                                            text = subText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (onEditTree != null) {
                                        IconButton(
                                            onClick = {
                                                onDismiss()
                                                onEditTree(tree)
                                            }
                                        ) {
                                            Icon(
                                                Icons.Filled.Edit,
                                                contentDescription = "Edit ${tree.treeName}",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (isSelected) {
                                        Icon(
                                            Icons.Filled.CheckCircle,
                                            contentDescription = "Currently selected",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onCreateNewTree()
                },
                modifier = Modifier.testTag("other_families_create_new_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Family")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun SpacesManagerDialog(
    spaces: List<FamilySpace>,
    activeSpaceId: String,
    defaultSpaceId: String,
    onSelectSpace: (String) -> Unit,
    onCreateAlternateSpace: () -> Unit,
    onDeleteAlternateSpace: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sortedSpaces = remember(spaces, defaultSpaceId) {
        SpaceHelper.sortSpaces(spaces, defaultSpaceId)
    }
    var pendingDeleteSpace by remember { mutableStateOf<FamilySpace?>(null) }

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Diversity3,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Spaces & Alternate Boards (${sortedSpaces.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Switch between your primary Family Space and separate Alternate Spaces for friends & custom distant relatives.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp, max = adaptiveMetrics.dialogMaxBodyHeight),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(sortedSpaces, key = { it.id }) { space ->
                        val isActive = space.id == activeSpaceId
                        val isAlternate = SpaceHelper.isAlternateSpace(space)
                        val kind = SpaceHelper.spaceKind(space)
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isActive) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                }
                            ),
                            border = BorderStroke(
                                width = if (isActive) 1.5.dp else 1.dp,
                                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("space_option_${space.id}")
                                .clickable {
                                    onSelectSpace(space.id)
                                    onDismiss()
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = space.spaceName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (isActive) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primary,
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = "Active",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        color = if (isAlternate) WarmGoldSoft else HeritageNavyContainer,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (kind == SpaceKind.ALTERNATE) {
                                                "Alternate Space • Friends & Custom Blocks"
                                            } else {
                                                "Primary Family Space"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isAlternate) WarmGold else HeritageNavy,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (isAlternate) {
                                    IconButton(
                                        onClick = { pendingDeleteSpace = space },
                                        modifier = Modifier.testTag("delete_alternate_space_${space.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete ${space.spaceName}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                if (isActive) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Active space",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onDismiss()
                    onCreateAlternateSpace()
                },
                modifier = Modifier.testTag("spaces_manager_create_alternate_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Alternate Space")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )

    val toDelete = pendingDeleteSpace
    if (toDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteSpace = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
            modifier = responsiveDialogModifier(),
            title = { Text("Delete \"${toDelete.spaceName}\"?") },
            text = {
                Text(
                    text = "This removes this alternate space and its people, blocks, and custom links. Your primary family space stays safe.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAlternateSpace(toDelete.id)
                        pendingDeleteSpace = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_alternate_space_button")
                ) { Text("Delete Space") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteSpace = null }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateAlternateSpaceDialog(
    defaultSelfName: String,
    onDismiss: () -> Unit,
    onCreate: (spaceName: String, selfName: String, initialGroupName: String) -> Unit,
) {
    var spaceName by remember { mutableStateOf("") }
    var selfName by remember(defaultSelfName) { mutableStateOf(defaultSelfName.ifBlank { "Me" }) }
    var groupName by remember { mutableStateOf("Friends & Custom Blocks") }

    val presets = listOf(
        "Friends Circle" to "Close Friends",
        "Distant Relatives" to "Extended Lineage",
        "College & Work" to "Classmates & Colleagues",
        "Neighborhood & Club" to "Community Circle"
    )

    val adaptiveMetrics = LocalAdaptiveScreenMetrics.current

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        title = { Text("Create Alternate Space") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = adaptiveMetrics.dialogMaxBodyHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = WarmGoldSoft,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "An entirely separate space for friends & custom distant relatives. People with No Direct Connection appear as clean standalone blocks with no link lines until you choose to connect them.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Text("Quick Focus Presets:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    presets.forEach { (presetSpace, presetGroup) ->
                        FilterChip(
                            selected = spaceName.equals(presetSpace, ignoreCase = true),
                            onClick = {
                                spaceName = presetSpace
                                groupName = presetGroup
                            },
                            label = { Text(presetSpace) },
                            modifier = Modifier.testTag("alt_space_preset_${presetSpace.lowercase().replace(" ", "_").replace("&", "and")}")
                        )
                    }
                }

                OutlinedTextField(
                    value = spaceName,
                    onValueChange = { spaceName = it },
                    label = { Text("Alternate Space Name *") },
                    placeholder = { Text("e.g. Friends Circle, Distant Kin") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_alternate_space_name_input")
                )

                OutlinedTextField(
                    value = selfName,
                    onValueChange = { selfName = it },
                    label = { Text("Your Starter Block Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_alternate_space_self_input")
                )

                OutlinedTextField(
                    value = groupName,
                    onValueChange = { groupName = it },
                    label = { Text("First Group / Board Name") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_alternate_space_group_input")
                )
            }
        },
        confirmButton = {
            Button(
                enabled = spaceName.isNotBlank(),
                onClick = {
                    onCreate(spaceName.trim(), selfName.trim(), groupName.trim())
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_create_alternate_space_button")
            ) {
                Text("Create Space")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun ConfirmDeleteDialog(
    title: String,
    message: String,
    confirmLabel: String = "Delete",
    confirmTestTag: String = "confirm_delete_dialog_button",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = responsiveDialogModifier(),
        icon = {
            Icon(
                imageVector = Icons.Filled.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text(title) },
        text = {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag(confirmTestTag)
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_delete_dialog_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ActiveSpaceSwitcherChip(
    spaceName: String,
    spaceCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
        shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Diversity3,
                contentDescription = "Change active space",
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (spaceCount > 1) "$spaceName ($spaceCount)" else spaceName,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(
                text = "Change Space",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                softWrap = false
            )
            Icon(
                imageVector = Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}



