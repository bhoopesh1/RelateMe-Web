package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.CoupleGroupingHelper
import com.example.domain.engine.PersonNameDisambiguator
import com.example.domain.engine.RelationshipGraphEngine
import com.example.domain.i18n.CallingNameResolver
import com.example.domain.model.BiologicalStatus
import com.example.domain.model.ConnectionStyleConfig
import com.example.domain.model.CustomCallingName
import com.example.domain.model.EdgeColorToken
import com.example.domain.model.EdgeLineStyle
import com.example.domain.model.KinshipKey
import com.example.domain.model.PartnershipStatus
import com.example.domain.model.Person
import com.example.domain.model.Relationship
import com.example.domain.model.RelationshipType
import com.example.domain.model.ResolvedRelation
import com.example.domain.model.TreeViewMode
import com.example.domain.model.VisualMode
import com.example.ui.theme.DeceasedAccent
import com.example.ui.theme.LivingAccent
import com.example.ui.theme.VioletPlum
import com.example.ui.theme.WarmGold
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private data class RadialNodePlacement(
    val person: Person,
    val ringIndex: Int,
    val radiusPx: Float,
    val baseAngleRad: Double,
    val orbitSpeedMultiplier: Double,
    val directEdge: Relationship? = null,
    val neighborCount: Int = 0,
)

private data class StarDustPoint(
    val normX: Float,
    val normY: Float,
    val radiusDp: Float,
    val baseAlpha: Float,
    val phaseOffset: Float,
)

@Composable
fun CosmicTreeModesCanvas(
    persons: List<Person>,
    relationships: List<Relationship>,
    allPersons: List<Person>,
    allRelationships: List<Relationship>,
    callingNames: List<CustomCallingName>,
    referencePersonId: String?,
    displayNameByPersonId: Map<String, String>,
    visualMode: VisualMode,
    connectionStyleConfig: ConnectionStyleConfig,
    onOpenPerson: (String) -> Unit,
    onRequestLink: (sourcePerson: Person, targetPerson: Person?) -> Unit,
    modifier: Modifier = Modifier,
    treeViewMode: TreeViewMode = TreeViewMode.SINGLE_BRANCH,
    onTreeViewModeChange: (TreeViewMode) -> Unit = {},
    initialRelationsByPersonId: Map<String, List<ResolvedRelation>> = emptyMap(),
) {
    val visibleIdSet = remember(persons) { persons.map { it.id }.toSet() }
    val defaultRootId = remember(referencePersonId, persons) {
        referencePersonId?.takeIf { id -> persons.any { it.id == id } } ?: persons.firstOrNull()?.id
    }

    var focusPersonId by remember(defaultRootId, visualMode) { mutableStateOf(defaultRootId) }
    val focusBackStack = remember(defaultRootId, visualMode) { mutableStateListOf<String>() }
    var isOrbitAnimating by remember { mutableStateOf(false) }
    var showAllInBranch by remember { mutableStateOf(false) }
    var linkSourcePerson by remember { mutableStateOf<Person?>(null) }

    LaunchedEffect(visibleIdSet, defaultRootId) {
        if (focusPersonId == null || focusPersonId !in visibleIdSet) {
            focusPersonId = defaultRootId
            focusBackStack.clear()
        }
    }

    val focusPerson = remember(focusPersonId, persons) {
        persons.firstOrNull { it.id == focusPersonId } ?: persons.firstOrNull()
    }

    // Precompute wedding anniversary dates O(1) by personId
    val anniversaryByPersonId = remember(allRelationships) {
        buildMap {
            allRelationships.forEach { rel ->
                if (rel.typeEnum == RelationshipType.PARTNERSHIP &&
                    rel.partnershipEnum == PartnershipStatus.MARRIED &&
                    rel.startDate.isNotBlank()
                ) {
                    val dateStr = rel.startDate.trim()
                    putIfAbsent(rel.personAId, dateStr)
                    putIfAbsent(rel.personBId, dateStr)
                }
            }
        }
    }

    val focusIdForRelations = focusPerson?.id
    val focusRelationsByPersonId by produceState(
        initialValue = if (focusIdForRelations != null &&
            focusIdForRelations == referencePersonId &&
            initialRelationsByPersonId.isNotEmpty()
        ) {
            initialRelationsByPersonId
        } else {
            emptyMap()
        },
        focusIdForRelations,
        visibleIdSet,
        allPersons,
        allRelationships,
        callingNames,
        referencePersonId,
        initialRelationsByPersonId
    ) {
        val fid = focusIdForRelations
        if (fid == null) {
            value = emptyMap()
            return@produceState
        }
        if (fid == referencePersonId && initialRelationsByPersonId.isNotEmpty()) {
            value = initialRelationsByPersonId
            return@produceState
        }
        value = withContext(Dispatchers.Default) {
            RelationshipGraphEngine.findAllRelationshipsBatch(
                fromPersonId = fid,
                targetPersonIds = visibleIdSet,
                allPersons = allPersons,
                allRelationships = allRelationships
            ).mapValues { (targetId, rels) ->
                CallingNameResolver.applyCustomRelationshipTitles(
                    fromPersonId = fid,
                    targetPersonId = targetId,
                    relations = rels,
                    customNames = callingNames
                )
            }
        }
    }

    val directNeighborCountById = remember(persons, relationships) {
        val map = mutableMapOf<String, MutableSet<String>>()
        relationships.forEach { rel ->
            map.getOrPut(rel.personAId) { mutableSetOf() }.add(rel.personBId)
            map.getOrPut(rel.personBId) { mutableSetOf() }.add(rel.personAId)
        }
        map.mapValues { it.value.size }
    }

    val focusTransitionAnim = remember { Animatable(1f) }
    LaunchedEffect(focusPerson?.id, visualMode, treeViewMode) {
        focusTransitionAnim.snapTo(0.96f)
        focusTransitionAnim.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 130)
        )
    }

    // Run infinite frame animations ONLY when actively orbiting; eliminates idle canvas redraws!
    val runOrbitLoop = visualMode == VisualMode.STAR_ORBIT && isOrbitAnimating
    var pausedPhaseRad by remember { mutableFloatStateOf(0f) }
    val activeOrbitPhaseState: State<Float>
    val activePulsePhaseState: State<Float>
    if (runOrbitLoop) {
        val infiniteTransition = rememberInfiniteTransition(label = "cosmic_orbit_transition")
        activeOrbitPhaseState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 52_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "orbit_angle_rad"
        )
        activePulsePhaseState = infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 4_800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "star_pulse_phase"
        )
    } else {
        activeOrbitPhaseState = remember { mutableFloatStateOf(0f) }
        activePulsePhaseState = remember { mutableFloatStateOf(0f) }
    }
    val orbitPhaseProvider: () -> Double = {
        if (runOrbitLoop) {
            activeOrbitPhaseState.value.toDouble()
        } else {
            pausedPhaseRad.toDouble()
        }
    }

    var zoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    val backgroundStars = remember {
        List(24) { idx ->
            val seedA = ((idx * 73 + 19) % 100) / 100f
            val seedB = ((idx * 41 + 57) % 100) / 100f
            StarDustPoint(
                normX = seedA,
                normY = seedB,
                radiusDp = if (idx % 6 == 0) 1.8f else 1.1f,
                baseAlpha = 0.22f + ((idx * 17) % 45) / 100f,
                phaseOffset = (idx * 0.7f)
            )
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val density = LocalDensity.current
        val widthPx = with(density) { maxWidth.toPx() }
        val heightPx = with(density) { maxHeight.toPx() }
        val minZoom = 0.35f
        val maxZoom = 2.4f

        val ring1RadiusPx = with(density) { 215.dp.toPx() }
        val ring2RadiusPx = with(density) { 385.dp.toPx() }
        val ring3RadiusPx = with(density) { 555.dp.toPx() }

        val centerFocus = focusPerson ?: return@BoxWithConstraints

        val radialPlacements = remember(
            centerFocus.id,
            persons,
            relationships,
            visualMode,
            showAllInBranch,
            ring1RadiusPx,
            ring2RadiusPx,
            ring3RadiusPx,
            directNeighborCountById
        ) {
            buildRadialPlacements(
                centerPerson = centerFocus,
                visiblePersons = persons,
                visibleRels = relationships,
                showAllInBranch = showAllInBranch,
                ring1Px = ring1RadiusPx,
                ring2Px = ring2RadiusPx,
                ring3Px = ring3RadiusPx,
                neighborCounts = directNeighborCountById
            )
        }

        val radialPlacementById = remember(radialPlacements) { radialPlacements.associateBy { it.person.id } }

        val maxWorldRadius = remember(radialPlacements, ring1RadiusPx) {
            (radialPlacements.maxOfOrNull { it.radiusPx } ?: ring1RadiusPx) + with(density) { 120.dp.toPx() }
        }

        fun resetFit() {
            val availW = (widthPx - with(density) { 40.dp.toPx() }).coerceAtLeast(120f)
            val availH = (heightPx - with(density) { 180.dp.toPx() }).coerceAtLeast(120f)
            val neededDiameter = (maxWorldRadius * 2f).coerceAtLeast(1f)
            val fitZoom = minOf(availW / neededDiameter, availH / neededDiameter, 1.0f).coerceIn(minZoom, maxZoom)
            zoom = fitZoom
            panOffset = Offset(widthPx / 2f, heightPx / 2f + with(density) { 18.dp.toPx() })
        }

        LaunchedEffect(centerFocus.id, visualMode, treeViewMode, showAllInBranch, widthPx, heightPx) {
            resetFit()
        }

        fun zoomAt(targetZoom: Float, pivot: Offset, panDelta: Offset = Offset.Zero) {
            val oldZoom = zoom.coerceAtLeast(0.05f)
            val newZoom = targetZoom.coerceIn(minZoom, maxZoom)
            val ratio = newZoom / oldZoom
            panOffset = pivot + panDelta - (pivot - panOffset) * ratio
            zoom = newZoom
        }

        fun computeRadialWorldOffset(node: RadialNodePlacement): Offset {
            val angle = node.baseAngleRad + (orbitPhaseProvider() * node.orbitSpeedMultiplier)
            val rx = node.radiusPx
            val ry = node.radiusPx * 0.84f
            val burst = focusTransitionAnim.value
            return Offset(
                x = (rx * cos(angle)).toFloat() * burst,
                y = (ry * sin(angle)).toFloat() * burst
            )
        }

        val primaryAccent = MaterialTheme.colorScheme.primary

        fun navigateToStar(targetPerson: Person) {
            val currentSource = linkSourcePerson
            if (currentSource != null) {
                if (currentSource.id == targetPerson.id) {
                    linkSourcePerson = null
                } else {
                    onRequestLink(currentSource, targetPerson)
                    linkSourcePerson = null
                }
                return
            }
            if (targetPerson.id == centerFocus.id) {
                onOpenPerson(targetPerson.id)
            } else {
                if (focusBackStack.lastOrNull() != centerFocus.id) {
                    focusBackStack.add(centerFocus.id)
                }
                focusPersonId = targetPerson.id
            }
        }

        val backdropModifier = Modifier.background(
            Brush.radialGradient(
                colors = listOf(
                    Color(0xFF142146),
                    Color(0xFF090F24),
                    Color(0xFF040712)
                )
            )
        )

        val activeRings = remember(radialPlacements) {
            radialPlacements.map { it.ringIndex to it.radiusPx }.distinctBy { it.first }
        }
        val edgeSpecByRelId = remember(relationships, connectionStyleConfig) {
            relationships.associate { rel -> rel.id to resolveEdgeVisualSpec(rel, connectionStyleConfig) }
        }

        Box(
            contentAlignment = androidx.compose.ui.AbsoluteAlignment.TopLeft,
            modifier = Modifier
                .fillMaxSize()
                .then(backdropModifier)
                .clipToBounds()
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, gestureZoom, _ ->
                        zoomAt(
                            targetZoom = zoom * gestureZoom,
                            pivot = centroid,
                            panDelta = pan
                        )
                    }
                }
        ) {
            // Layer 1: Cosmic Sky, Orbital Tracks, & Styled Connection Beams (reads animated states ONLY in DrawScope!)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val curZoom = zoom
                val curPan = panOffset
                val centerScreen = curPan
                val curPulse = activePulsePhaseState.value

                backgroundStars.forEach { star ->
                    val alpha = if (runOrbitLoop) {
                        (star.baseAlpha * (0.55f + 0.45f * sin(curPulse + star.phaseOffset))).coerceIn(0.15f, 1f)
                    } else {
                        star.baseAlpha
                    }
                    drawCircle(
                        color = Color.White.copy(alpha = alpha),
                        radius = star.radiusDp * density.density,
                        center = Offset(star.normX * size.width, star.normY * size.height)
                    )
                }
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            WarmGold.copy(alpha = 0.22f),
                            primaryAccent.copy(alpha = 0.08f),
                            Color.Transparent
                        ),
                        center = centerScreen,
                        radius = (195.dp.toPx() * curZoom).coerceAtLeast(60f)
                    ),
                    radius = (195.dp.toPx() * curZoom).coerceAtLeast(60f),
                    center = centerScreen
                )

                // Concentric elliptical orbital tracks
                activeRings.forEach { (_, radPx) ->
                    val rx = radPx * curZoom
                    val ry = rx * 0.84f
                    drawOval(
                        color = Color.White.copy(alpha = 0.18f),
                        topLeft = Offset(centerScreen.x - rx, centerScreen.y - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = Stroke(
                            width = (1.3f * curZoom).coerceAtLeast(1f),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f * curZoom, 10f * curZoom), 0f)
                        )
                    )
                }

                fun screenPosForRadial(personId: String): Offset? {
                    if (personId == centerFocus.id) return centerScreen
                    val placement = radialPlacementById[personId] ?: return null
                    val w = computeRadialWorldOffset(placement)
                    return Offset(w.x * curZoom + curPan.x, w.y * curZoom + curPan.y)
                }

                // Connection beams between Sun and orbiting planets
                radialPlacements.forEach { placement ->
                    val sTarget = screenPosForRadial(placement.person.id) ?: return@forEach
                    val rel = placement.directEdge
                    val (baseColor, lineStyle) = if (rel != null) {
                        edgeSpecByRelId[rel.id] ?: resolveEdgeVisualSpec(rel, connectionStyleConfig)
                    } else {
                        Color(0xFF94A3B8) to EdgeLineStyle.DOTTED
                    }
                    val dx = sTarget.x - centerScreen.x
                    val dy = sTarget.y - centerScreen.y
                    val ctrlX = (centerScreen.x + sTarget.x) / 2f - dy * 0.14f
                    val ctrlY = (centerScreen.y + sTarget.y) / 2f + dx * 0.14f
                    val beamPath = Path().apply {
                        moveTo(centerScreen.x, centerScreen.y)
                        quadraticTo(ctrlX, ctrlY, sTarget.x, sTarget.y)
                    }
                    if (rel != null) {
                        drawPath(
                            path = beamPath,
                            color = baseColor.copy(alpha = 0.22f),
                            style = Stroke(width = (8.0f * curZoom).coerceAtLeast(2.6f))
                        )
                    }
                    drawStyledConnectionPath(
                        start = centerScreen,
                        end = sTarget,
                        curvePath = beamPath,
                        color = baseColor.copy(alpha = if (rel != null) 0.90f else 0.45f),
                        strokeWidth = ((if (rel != null) 3.4f else 2.2f) * curZoom).coerceAtLeast(1.5f),
                        lineStyle = lineStyle,
                        zoom = curZoom
                    )
                }

                // Soft radiant corona flare behind center sun
                val sunPulse = if (runOrbitLoop) 1f + 0.08f * sin(curPulse) else 1f
                val sunGlowRadius = with(density) { 74.dp.toPx() } * curZoom * sunPulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            WarmGold.copy(alpha = 0.42f),
                            WarmGold.copy(alpha = 0.14f),
                            Color.Transparent
                        ),
                        center = centerScreen,
                        radius = sunGlowRadius
                    ),
                    radius = sunGlowRadius,
                    center = centerScreen
                )
            }

            // Layer 2A: Orbiting Planet Nodes positioned inside graphicsLayer
            radialPlacements.forEach { placement ->
                key("radial_${placement.person.id}") {
                    val person = placement.person
                    val rels = focusRelationsByPersonId[person.id].orEmpty()
                        .filter { it.kinshipKey != KinshipKey.NO_VISIBLE_CONNECTION }
                    val relationLabel = when {
                        placement.directEdge == null -> "Branch Member"
                        rels.isNotEmpty() -> rels.first().displayTitle
                        else -> placement.directEdge.typeEnum.name.lowercase().replace('_', ' ')
                    }
                    val displayName = PersonNameDisambiguator.displayName(person, displayNameByPersonId)
                    val anniversaryDate = anniversaryByPersonId[person.id].orEmpty()
                    val isLinkCandidate = linkSourcePerson != null && linkSourcePerson?.id != person.id
                    val starColor = placement.directEdge?.let { resolveEdgeVisualSpec(it, connectionStyleConfig).first }
                        ?: if (person.living) LivingAccent else DeceasedAccent

                    val nodeModifier = Modifier
                        .unboundedNodeWidth(128.dp)
                        .graphicsLayer {
                            val curZoom = zoom
                            val curPan = panOffset
                            val worldPos = computeRadialWorldOffset(placement)
                            val sx = worldPos.x * curZoom + curPan.x
                            val sy = worldPos.y * curZoom + curPan.y
                            transformOrigin = TransformOrigin(0f, 0f)
                            scaleX = curZoom
                            scaleY = curZoom
                            translationX = sx - (size.width * curZoom) / 2f
                            translationY = sy - (size.height * curZoom) / 2f
                        }
                        .testTag("cosmic_star_node_${person.id}")

                    PlanetOrbitNode(
                        person = person,
                        displayName = displayName,
                        relationLabel = relationLabel,
                        anniversaryDate = anniversaryDate,
                        relationType = placement.directEdge?.typeEnum,
                        neighborCount = placement.neighborCount,
                        accentColor = starColor,
                        isLinkCandidate = isLinkCandidate,
                        onClick = { navigateToStar(person) },
                        modifier = nodeModifier
                    )
                }
            }

            // Layer 2B: Central Solar Sun Block
            key("center_${centerFocus.id}") {
                val centerDisplay = PersonNameDisambiguator.displayName(centerFocus, displayNameByPersonId)
                val centerAnniversary = anniversaryByPersonId[centerFocus.id].orEmpty()
                val isLinkSource = linkSourcePerson?.id == centerFocus.id
                val centerModifier = Modifier
                    .unboundedNodeWidth(170.dp)
                    .graphicsLayer {
                        val curZoom = zoom
                        val curPan = panOffset
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = curZoom
                        scaleY = curZoom
                        translationX = curPan.x - (size.width * curZoom) / 2f
                        translationY = curPan.y - (size.height * curZoom) / 2f
                    }
                    .testTag("cosmic_center_star_${centerFocus.id}")

                SolarSunFocalNode(
                    person = centerFocus,
                    displayName = centerDisplay,
                    anniversaryDate = centerAnniversary,
                    orbitCount = radialPlacements.size,
                    isLinkSource = isLinkSource,
                    onClick = { navigateToStar(centerFocus) },
                    modifier = centerModifier
                )
            }

            // Top-Left Interactive Orbit HUD
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                shadowElevation = 4.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
                    .widthIn(max = 265.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (focusBackStack.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clickable {
                                        focusPersonId = focusBackStack.removeAt(focusBackStack.lastIndex)
                                    }
                                    .testTag("cosmic_orbit_back_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back to previous star",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = PersonNameDisambiguator.displayName(centerFocus, displayNameByPersonId),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${visualMode.displayLabel} • ${radialPlacements.size} planets",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clickable { onOpenPerson(centerFocus.id) }
                                .testTag("cosmic_open_profile_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                Text("Profile", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            }
                        }

                        val isLinking = linkSourcePerson != null
                        Surface(
                            color = if (isLinking) VioletPlum else MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clickable {
                                    linkSourcePerson = if (isLinking) null else centerFocus
                                }
                                .testTag("cosmic_link_star_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isLinking) Icons.Filled.Close else Icons.Filled.Link,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = if (isLinking) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Text(
                                    text = if (isLinking) "Cancel Link" else "Link",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isLinking) Color.White else MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .clickable {
                                    if (isOrbitAnimating) {
                                        pausedPhaseRad = activeOrbitPhaseState.value
                                        isOrbitAnimating = false
                                    } else {
                                        isOrbitAnimating = true
                                    }
                                }
                                .testTag("cosmic_toggle_orbit_play")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = if (isOrbitAnimating) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (isOrbitAnimating) "Pause orbit" else "Resume orbit",
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(if (isOrbitAnimating) "Orbiting" else "Paused", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Surface(
                            color = if (showAllInBranch) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.clickable { showAllInBranch = !showAllInBranch }
                        ) {
                            Text(
                                text = if (showAllInBranch) "All Branch" else "Direct Only",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Text(
                        text = if (linkSourcePerson != null) {
                            "Tap another node to link with ${PersonNameDisambiguator.displayName(centerFocus, displayNameByPersonId)}"
                        } else {
                            "Tap an outer planet to focus • Tap center for Profile"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 13.sp
                    )
                }
            }

            // Isolated Top-Right Zoom & Fit Controls so zoom slider changes never recompose the canvas nodes
            CosmicZoomControlsBar(
                zoomProvider = { zoom },
                minZoom = minZoom,
                maxZoom = maxZoom,
                onZoomOut = { zoomAt(zoom / 1.25f, Offset(widthPx / 2f, heightPx / 2f)) },
                onZoomIn = { zoomAt(zoom * 1.25f, Offset(widthPx / 2f, heightPx / 2f)) },
                onResetFit = { resetFit() },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(12.dp)
            )
        }
    }
}

@Composable
private fun CosmicZoomControlsBar(
    zoomProvider: () -> Float,
    minZoom: Float,
    maxZoom: Float,
    onZoomOut: () -> Unit,
    onZoomIn: () -> Unit,
    onResetFit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val zoomPercent by remember(zoomProvider) { derivedStateOf { (zoomProvider() * 100f).roundToInt() } }
    val canZoomOut by remember(zoomProvider, minZoom) { derivedStateOf { zoomProvider() > minZoom + 0.01f } }
    val canZoomIn by remember(zoomProvider, maxZoom) { derivedStateOf { zoomProvider() < maxZoom - 0.01f } }
    Surface(
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 2.dp,
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                enabled = canZoomOut,
                onClick = onZoomOut,
                modifier = Modifier.testTag("cosmic_zoom_out")
            ) {
                Icon(Icons.Filled.ZoomOut, contentDescription = "Zoom out")
            }
            Text(
                text = "$zoomPercent%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
            IconButton(
                enabled = canZoomIn,
                onClick = onZoomIn,
                modifier = Modifier.testTag("cosmic_zoom_in")
            ) {
                Icon(Icons.Filled.ZoomIn, contentDescription = "Zoom in")
            }
            IconButton(
                onClick = onResetFit,
                modifier = Modifier.testTag("cosmic_zoom_reset")
            ) {
                Icon(Icons.Filled.CenterFocusStrong, contentDescription = "Fit cosmic tree")
            }
        }
    }
}

private fun buildRadialPlacements(
    centerPerson: Person,
    visiblePersons: List<Person>,
    visibleRels: List<Relationship>,
    showAllInBranch: Boolean,
    ring1Px: Float,
    ring2Px: Float,
    ring3Px: Float,
    neighborCounts: Map<String, Int>,
): List<RadialNodePlacement> {
    val others = visiblePersons.filter { it.id != centerPerson.id }
    if (others.isEmpty()) return emptyList()
    val personById = visiblePersons.associateBy { it.id }

    val directEdgeByOtherId = mutableMapOf<String, Relationship>()
    visibleRels.forEach { rel ->
        when {
            rel.personAId == centerPerson.id && rel.personBId != centerPerson.id ->
                directEdgeByOtherId.putIfAbsent(rel.personBId, rel)
            rel.personBId == centerPerson.id && rel.personAId != centerPerson.id ->
                directEdgeByOtherId.putIfAbsent(rel.personAId, rel)
        }
    }

    val directNeighbors = directEdgeByOtherId.keys.mapNotNull { personById[it] }
        .groupBy { p ->
            when (directEdgeByOtherId[p.id]?.typeEnum) {
                RelationshipType.PARTNERSHIP -> 0
                RelationshipType.PARENT_CHILD -> 1
                RelationshipType.GUARDIANSHIP -> 2
                RelationshipType.SIBLING_FALLBACK -> 3
                RelationshipType.CUSTOM -> 4
                null -> 5
            }
        }
        .toSortedMap()
        .values
        .flatMap { CoupleGroupingHelper.sortSiblingsByBirthOrder(it) }

    val selectedList: List<Person> = if (!showAllInBranch && directNeighbors.isNotEmpty()) {
        directNeighbors
    } else {
        val adj = mutableMapOf<String, MutableList<String>>()
        visibleRels.forEach { r ->
            adj.getOrPut(r.personAId) { mutableListOf() }.add(r.personBId)
            adj.getOrPut(r.personBId) { mutableListOf() }.add(r.personAId)
        }
        val depth = mutableMapOf(centerPerson.id to 0)
        val queue = ArrayDeque<String>()
        queue.add(centerPerson.id)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            val d = depth[cur] ?: 0
            adj[cur].orEmpty().forEach { nxt ->
                if (nxt !in depth) {
                    depth[nxt] = d + 1
                    queue.addLast(nxt)
                }
            }
        }
        others
            .groupBy { (depth[it.id] ?: 99) * 2 + (if (it.id in directEdgeByOtherId) 0 else 1) }
            .toSortedMap()
            .values
            .flatMap { CoupleGroupingHelper.sortSiblingsByBirthOrder(it) }
    }

    val ring1List = mutableListOf<Person>()
    val ring2List = mutableListOf<Person>()
    val ring3List = mutableListOf<Person>()

    selectedList.forEachIndexed { index, person ->
        when {
            index < 6 -> ring1List.add(person)
            index < 16 -> ring2List.add(person)
            else -> ring3List.add(person)
        }
    }

    val placements = mutableListOf<RadialNodePlacement>()

    fun appendRing(list: List<Person>, ringIdx: Int, radius: Float, angleOffsetRad: Double, speedMult: Double) {
        val count = list.size.coerceAtLeast(1)
        list.forEachIndexed { idx, p ->
            val angle = angleOffsetRad + (2.0 * PI * idx / count)
            placements.add(
                RadialNodePlacement(
                    person = p,
                    ringIndex = ringIdx,
                    radiusPx = radius,
                    baseAngleRad = angle,
                    orbitSpeedMultiplier = speedMult,
                    directEdge = directEdgeByOtherId[p.id],
                    neighborCount = neighborCounts[p.id] ?: 0
                )
            )
        }
    }

    appendRing(
        list = ring1List,
        ringIdx = 1,
        radius = ring1Px,
        angleOffsetRad = -PI / 2.0,
        speedMult = 1.0
    )
    if (ring2List.isNotEmpty()) {
        appendRing(
            list = ring2List,
            ringIdx = 2,
            radius = ring2Px,
            angleOffsetRad = -PI / 2.0 + 0.3,
            speedMult = -0.68
        )
    }
    if (ring3List.isNotEmpty()) {
        appendRing(
            list = ring3List,
            ringIdx = 3,
            radius = ring3Px,
            angleOffsetRad = -PI / 2.0 + 0.15,
            speedMult = 0.45
        )
    }
    return placements
}

private fun resolveEdgeVisualSpec(
    rel: Relationship,
    config: ConnectionStyleConfig,
): Pair<Color, EdgeLineStyle> {
    val configSpec = config.specFor(rel.typeEnum)
    val color = when (rel.typeEnum) {
        RelationshipType.CUSTOM -> Color(
            EdgeColorToken.entries.firstOrNull { it.name == rel.customColorToken }?.hex
                ?: configSpec.colorToken.hex
        )
        else -> Color(configSpec.colorToken.hex)
    }
    val lineStyle = when {
        rel.typeEnum == RelationshipType.CUSTOM ->
            EdgeLineStyle.entries.firstOrNull { it.name == rel.customLineStyle }
                ?: configSpec.lineStyle
        rel.bioEnum != BiologicalStatus.BIOLOGICAL || rel.partnershipEnum == PartnershipStatus.DIVORCED ->
            config.nonBioOverrideStyle
        else -> configSpec.lineStyle
    }
    return color to lineStyle
}

private fun Modifier.unboundedNodeWidth(width: Dp): Modifier = layout { measurable, constraints ->
    val w = width.roundToPx().coerceAtLeast(1)
    val placeable = measurable.measure(constraints.copy(minWidth = w, maxWidth = w))
    val reportedW = w.coerceIn(constraints.minWidth, constraints.maxWidth)
    val reportedH = placeable.height.coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(reportedW, reportedH) {
        placeable.place(0, 0)
    }
}
