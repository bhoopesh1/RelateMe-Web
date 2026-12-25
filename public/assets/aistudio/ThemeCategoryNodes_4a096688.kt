package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.engine.DateFormatHelper
import com.example.domain.model.Gender
import com.example.domain.model.Person
import com.example.domain.model.RelationshipType
import com.example.ui.theme.DeceasedAccent
import com.example.ui.theme.LivingAccent
import com.example.ui.theme.LocalAppDateFormat
import com.example.ui.theme.RoseCoral
import com.example.ui.theme.VioletPlum
import com.example.ui.theme.WarmGold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
private fun MilestoneDatesBadgeRow(
    birthDate: String,
    anniversaryDate: String,
    darkSurface: Boolean,
) {
    val dateFormat = LocalAppDateFormat.current
    val b = DateFormatHelper.formatDate(birthDate, dateFormat)
    val a = DateFormatHelper.formatDate(anniversaryDate, dateFormat)
    if (b.isBlank() && a.isBlank()) return
    val textColor = if (darkSurface) Color(0xFFFDE68A) else MaterialTheme.colorScheme.primary
    val text = buildString {
        if (b.isNotBlank()) append("🎂 $b")
        if (a.isNotBlank()) {
            if (isNotEmpty()) append("  •  ")
            append("💍 $a")
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontSize = 9.5.sp,
        fontWeight = FontWeight.Medium,
        color = textColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        textAlign = TextAlign.Center
    )
}

@Composable
fun SolarSunFocalNode(
    person: Person,
    displayName: String,
    anniversaryDate: String,
    orbitCount: Int,
    isLinkSource: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sunCoreColor = if (isLinkSource) VioletPlum else WarmGold
    val sunRimColor = if (isLinkSource) RoseCoral else Color(0xFFF59E0B)
    val genderBadge = when (person.genderEnum) {
        Gender.MALE -> "♂"
        Gender.FEMALE -> "♀"
        Gender.NON_BINARY -> "⚧"
        else -> ""
    }

    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(92.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val center = Offset(size.width / 2f, size.height / 2f)
                val outerR = size.minDimension * 0.49f
                val midR = size.minDimension * 0.36f
                val innerR = size.minDimension * 0.31f

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFEF08A).copy(alpha = 0.55f),
                            sunCoreColor.copy(alpha = 0.30f),
                            Color.Transparent
                        ),
                        center = center,
                        radius = outerR
                    ),
                    radius = outerR,
                    center = center
                )

                val rayPath = buildStarPolygonPath(
                    center = center,
                    points = 12,
                    outerRadius = outerR,
                    innerRadius = midR
                )
                drawPath(
                    path = rayPath,
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFEF9C3), sunCoreColor, sunRimColor),
                        center = center,
                        radius = outerR
                    )
                )

                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xFFFFFBEB), sunCoreColor, sunRimColor),
                        center = Offset(center.x - innerR * 0.25f, center.y - innerR * 0.25f),
                        radius = innerR * 1.4f
                    ),
                    radius = innerR,
                    center = center
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color(0xFFFFFBEB), CircleShape)
            ) {
                AvatarBadge(person = person, size = 48.dp)
            }
        }

        Surface(
            color = Color(0xEE0F172A),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.3.dp, sunCoreColor),
            shadowElevation = 4.dp
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (genderBadge.isNotEmpty()) "☀ $displayName $genderBadge" else "☀ $displayName",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Central Star • $orbitCount orbiting • Profile",
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = Color(0xFFFDE68A),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                MilestoneDatesBadgeRow(
                    birthDate = person.birthDate,
                    anniversaryDate = anniversaryDate,
                    darkSurface = true
                )
            }
        }
    }
}

@Composable
fun PlanetOrbitNode(
    person: Person,
    displayName: String,
    relationLabel: String,
    anniversaryDate: String,
    relationType: RelationshipType?,
    neighborCount: Int,
    accentColor: Color,
    isLinkCandidate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val gender = person.genderEnum
    val hasPlanetaryRing = gender == Gender.FEMALE ||
        relationType == RelationshipType.PARTNERSHIP ||
        relationType == RelationshipType.GUARDIANSHIP

    // Real astronomical planet palettes tuned clearly by Gender
    val (litColor, midColor, darkColor, atmoRim, bandColor, genderGlyph) = when (gender) {
        Gender.MALE -> PlanetPaletteSpec(
            lit = Color(0xFFBAE6FD),
            mid = Color(0xFF0284C7),
            dark = Color(0xFF0F172A),
            atmoRim = Color(0xFF38BDF8),
            band = Color(0xFF7DD3FC),
            glyph = "♂"
        )
        Gender.FEMALE -> PlanetPaletteSpec(
            lit = Color(0xFFFFE4E6),
            mid = Color(0xFFE11D48),
            dark = Color(0xFF4C0519),
            atmoRim = Color(0xFFFB7185),
            band = Color(0xFFFDE047),
            glyph = "♀"
        )
        Gender.NON_BINARY, Gender.OTHER -> PlanetPaletteSpec(
            lit = Color(0xFFD1FAE5),
            mid = Color(0xFF0D9488),
            dark = Color(0xFF1E1B4B),
            atmoRim = Color(0xFFA78BFA),
            band = Color(0xFF5EEAD4),
            glyph = "⚧"
        )
        Gender.UNKNOWN -> PlanetPaletteSpec(
            lit = Color(0xFFE2E8F0),
            mid = accentColor,
            dark = Color(0xFF0F172A),
            atmoRim = accentColor,
            band = Color(0xFFCBD5E1),
            glyph = "★"
        )
    }

    val ringGlowColor = if (isLinkCandidate) VioletPlum else atmoRim
    val vitalDot = if (person.living) LivingAccent else DeceasedAccent

    Column(
        modifier = modifier.clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(width = 90.dp, height = 70.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                val r = size.height * 0.37f

                // Atmospheric glow around planet
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(ringGlowColor.copy(alpha = 0.42f), Color.Transparent),
                        center = c,
                        radius = r * 1.55f
                    ),
                    radius = r * 1.55f,
                    center = c
                )

                // Back half of planetary rings (Saturn / Venusian halo)
                if (hasPlanetaryRing) {
                    rotate(degrees = -18f, pivot = c) {
                        drawOval(
                            color = ringGlowColor.copy(alpha = 0.65f),
                            topLeft = Offset(c.x - r * 1.66f, c.y - r * 0.42f),
                            size = Size(r * 3.32f, r * 0.84f),
                            style = Stroke(width = 3.2f * density)
                        )
                    }
                }

                // Realistic 3D planet sphere clipped with surface cloud/ocean bands & polar ice cap
                val sphereClip = Path().apply {
                    addOval(
                        androidx.compose.ui.geometry.Rect(
                            left = c.x - r,
                            top = c.y - r,
                            right = c.x + r,
                            bottom = c.y + r
                        )
                    )
                }
                clipPath(sphereClip) {
                    // Base directional sunlit gradient (daylight upper-left -> deep night shadow lower-right)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(litColor, midColor, darkColor),
                            center = Offset(c.x - r * 0.38f, c.y - r * 0.38f),
                            radius = r * 1.72f
                        ),
                        radius = r,
                        center = c
                    )

                    // Atmospheric weather/continent bands across planet surface
                    drawArc(
                        color = bandColor.copy(alpha = 0.36f),
                        startAngle = 165f,
                        sweepAngle = 210f,
                        useCenter = false,
                        topLeft = Offset(c.x - r * 1.05f, c.y - r * 0.56f),
                        size = Size(r * 2.1f, r * 0.42f),
                        style = Stroke(width = 4.2f * density, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = litColor.copy(alpha = 0.30f),
                        startAngle = 10f,
                        sweepAngle = 160f,
                        useCenter = false,
                        topLeft = Offset(c.x - r * 0.96f, c.y + r * 0.04f),
                        size = Size(r * 1.92f, r * 0.44f),
                        style = Stroke(width = 3.4f * density, cap = StrokeCap.Round)
                    )
                    // Polar ice cap highlight
                    drawOval(
                        color = Color.White.copy(alpha = 0.42f),
                        topLeft = Offset(c.x - r * 0.44f, c.y - r * 1.02f),
                        size = Size(r * 0.88f, r * 0.34f)
                    )
                    // Subtle storm oval (Great Spot)
                    drawOval(
                        color = atmoRim.copy(alpha = 0.45f),
                        topLeft = Offset(c.x + r * 0.14f, c.y + r * 0.18f),
                        size = Size(r * 0.36f, r * 0.22f)
                    )
                }

                // Crisp atmospheric Fresnel rim
                drawCircle(
                    color = ringGlowColor.copy(alpha = 0.78f),
                    radius = r,
                    center = c,
                    style = Stroke(width = 1.4f * density)
                )

                // Orbiting natural moon
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, Color(0xFF94A3B8)),
                        center = Offset(c.x - r * 1.24f, c.y - r * 0.72f),
                        radius = 5.5f * density
                    ),
                    radius = 4.4f * density,
                    center = Offset(c.x - r * 1.20f, c.y - r * 0.68f)
                )

                // Front bright planetary ring arc
                if (hasPlanetaryRing) {
                    rotate(degrees = -18f, pivot = c) {
                        drawArc(
                            color = Color(0xFFFEF9C3).copy(alpha = 0.88f),
                            startAngle = 0f,
                            sweepAngle = 180f,
                            useCenter = false,
                            topLeft = Offset(c.x - r * 1.66f, c.y - r * 0.42f),
                            size = Size(r * 3.32f, r * 0.84f),
                            style = Stroke(width = 2.6f * density, cap = StrokeCap.Round)
                        )
                    }
                }
            }

            if (person.photoUri.isNotBlank()) {
                AvatarBadge(
                    person = person,
                    size = 32.dp,
                    modifier = Modifier.border(1.5.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                )
            } else {
                Text(
                    text = initialsFor(person),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }

            // Gender badge at top-left of planet
            Surface(
                color = Color(0xE60F172A),
                shape = CircleShape,
                border = BorderStroke(1.dp, atmoRim),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = 6.dp, top = 2.dp)
            ) {
                Text(
                    text = genderGlyph,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = atmoRim,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                )
            }

            // Sub-orbit stars count badge at top-right
            if (neighborCount > 0) {
                Surface(
                    color = Color(0xFF0F172A),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(end = 6.dp, top = 2.dp)
                ) {
                    Text(
                        text = "$neighborCount★",
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFDE68A),
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                    )
                }
            }
        }

        Surface(
            color = Color(0xE60B1226),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, ringGlowColor.copy(alpha = 0.85f))
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "$displayName $genderGlyph",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(modifier = Modifier.size(6.dp).background(vitalDot, CircleShape))
                    Text(
                        text = if (isLinkCandidate) "Tap to link" else relationLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = 10.sp,
                        color = Color(0xFFE2E8F0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                MilestoneDatesBadgeRow(
                    birthDate = person.birthDate,
                    anniversaryDate = anniversaryDate,
                    darkSurface = true
                )
            }
        }
    }
}

private data class PlanetPaletteSpec(
    val lit: Color,
    val mid: Color,
    val dark: Color,
    val atmoRim: Color,
    val band: Color,
    val glyph: String,
)

private fun buildStarPolygonPath(
    center: Offset,
    points: Int,
    outerRadius: Float,
    innerRadius: Float,
): Path {
    val path = Path()
    val totalVertices = points * 2
    val startAngle = -PI / 2.0
    for (i in 0 until totalVertices) {
        val radius = if (i % 2 == 0) outerRadius else innerRadius
        val angle = startAngle + (PI * i / points)
        val x = center.x + (radius * cos(angle)).toFloat()
        val y = center.y + (radius * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    return path
}

private fun initialsFor(person: Person): String {
    val parts = person.fullName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0].take(2).uppercase()
        else -> "${parts.first().first()}${parts.last().first()}".uppercase()
    }
}
