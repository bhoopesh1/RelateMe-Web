package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.domain.model.AppDateFormat
import com.example.domain.model.AppThemePalette

private val HeritageLightScheme = lightColorScheme(
    primary = HeritageNavy,
    onPrimary = CrispWhite,
    primaryContainer = HeritageNavyContainer,
    onPrimaryContainer = OnHeritageNavyContainer,
    secondary = SageTeal,
    onSecondary = CrispWhite,
    secondaryContainer = SageTealSoft,
    onSecondaryContainer = OnSageTealSoft,
    tertiary = WarmGold,
    onTertiary = CrispWhite,
    tertiaryContainer = WarmGoldSoft,
    onTertiaryContainer = OnWarmGoldSoft,
    error = RoseCoral,
    onError = CrispWhite,
    errorContainer = RoseCoralSoft,
    background = AlabasterBg,
    onBackground = InkDark,
    surface = CrispWhite,
    onSurface = InkDark,
    surfaceVariant = SoftSlateSurface,
    onSurfaceVariant = InkMuted,
    outline = SlateBorder
)

private val HeritageDarkScheme = darkColorScheme(
    primary = SteelBlueLight,
    onPrimary = HeritageNavy,
    primaryContainer = MidnightSurfaceElevated,
    onPrimaryContainer = IvoryText,
    secondary = TealBright,
    onSecondary = MidnightSlateBg,
    secondaryContainer = Color(0xFF0E3B39),
    onSecondaryContainer = SageTealSoft,
    tertiary = WarmAmberLight,
    onTertiary = MidnightSlateBg,
    tertiaryContainer = Color(0xFF472C04),
    onTertiaryContainer = WarmGoldSoft,
    error = Color(0xFFFB7185),
    onError = MidnightSlateBg,
    background = MidnightSlateBg,
    onBackground = IvoryText,
    surface = MidnightSurface,
    onSurface = IvoryText,
    surfaceVariant = MidnightSurfaceElevated,
    onSurfaceVariant = SlateTextMuted,
    outline = MidnightBorder
)

private val BotanicalLightScheme = lightColorScheme(
    primary = Color(0xFF1B4332),
    onPrimary = CrispWhite,
    primaryContainer = Color(0xFFD8F3DC),
    onPrimaryContainer = Color(0xFF081C15),
    secondary = Color(0xFF2D6A4F),
    onSecondary = CrispWhite,
    secondaryContainer = Color(0xFFE9F5EC),
    onSecondaryContainer = Color(0xFF1B4332),
    tertiary = Color(0xFFB45309),
    onTertiary = CrispWhite,
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF451A03),
    error = RoseCoral,
    onError = CrispWhite,
    errorContainer = RoseCoralSoft,
    background = Color(0xFFF6FAF6),
    onBackground = Color(0xFF0F2419),
    surface = CrispWhite,
    onSurface = Color(0xFF0F2419),
    surfaceVariant = Color(0xFFEAF2EC),
    onSurfaceVariant = Color(0xFF40594B),
    outline = Color(0xFFCDE0D3)
)

private val BotanicalDarkScheme = darkColorScheme(
    primary = Color(0xFF74C69D),
    onPrimary = Color(0xFF081C15),
    primaryContainer = Color(0xFF1B4332),
    onPrimaryContainer = Color(0xFFD8F3DC),
    secondary = Color(0xFF52B788),
    onSecondary = Color(0xFF081C15),
    secondaryContainer = Color(0xFF163829),
    onSecondaryContainer = Color(0xFFD8F3DC),
    tertiary = WarmAmberLight,
    onTertiary = Color(0xFF281802),
    tertiaryContainer = Color(0xFF472C04),
    onTertiaryContainer = WarmGoldSoft,
    error = Color(0xFFFB7185),
    onError = Color(0xFF2B0610),
    background = Color(0xFF0A1711),
    onBackground = Color(0xFFEAF4EE),
    surface = Color(0xFF11231B),
    onSurface = Color(0xFFEAF4EE),
    surfaceVariant = Color(0xFF193227),
    onSurfaceVariant = Color(0xFF9AB8A6),
    outline = Color(0xFF274B3B)
)

private val RoyalOrchidLightScheme = lightColorScheme(
    primary = Color(0xFF5B21B6),
    onPrimary = CrispWhite,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF2E1065),
    secondary = Color(0xFFDB2777),
    onSecondary = CrispWhite,
    secondaryContainer = Color(0xFFFCE7F3),
    onSecondaryContainer = Color(0xFF500724),
    tertiary = WarmGold,
    onTertiary = CrispWhite,
    tertiaryContainer = WarmGoldSoft,
    onTertiaryContainer = OnWarmGoldSoft,
    error = RoseCoral,
    onError = CrispWhite,
    errorContainer = RoseCoralSoft,
    background = Color(0xFFFAF8FF),
    onBackground = Color(0xFF1E1433),
    surface = CrispWhite,
    onSurface = Color(0xFF1E1433),
    surfaceVariant = Color(0xFFF1ECF9),
    onSurfaceVariant = Color(0xFF5A4E75),
    outline = Color(0xFFE2D9F3)
)

private val RoyalOrchidDarkScheme = darkColorScheme(
    primary = Color(0xFFC4B5FD),
    onPrimary = Color(0xFF2E1065),
    primaryContainer = Color(0xFF3B1B75),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Color(0xFFF472B6),
    onSecondary = Color(0xFF500724),
    secondaryContainer = Color(0xFF5A173B),
    onSecondaryContainer = Color(0xFFFCE7F3),
    tertiary = WarmAmberLight,
    onTertiary = Color(0xFF2E1D04),
    tertiaryContainer = Color(0xFF4A2E07),
    onTertiaryContainer = WarmGoldSoft,
    error = Color(0xFFFB7185),
    onError = Color(0xFF2B0610),
    background = Color(0xFF110B22),
    onBackground = Color(0xFFF4F0FF),
    surface = Color(0xFF1A1230),
    onSurface = Color(0xFFF4F0FF),
    surfaceVariant = Color(0xFF251A42),
    onSurfaceVariant = Color(0xFFB3A6D4),
    outline = Color(0xFF392B60)
)

private val TerracottaLightScheme = lightColorScheme(
    primary = Color(0xFFB45309),
    onPrimary = CrispWhite,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF451A03),
    secondary = Color(0xFFBE123C),
    onSecondary = CrispWhite,
    secondaryContainer = Color(0xFFFFE4E6),
    onSecondaryContainer = Color(0xFF4C0519),
    tertiary = Color(0xFF0F766E),
    onTertiary = CrispWhite,
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF042F2E),
    error = RoseCoral,
    onError = CrispWhite,
    errorContainer = RoseCoralSoft,
    background = Color(0xFFFFFAF5),
    onBackground = Color(0xFF2C1808),
    surface = CrispWhite,
    onSurface = Color(0xFF2C1808),
    surfaceVariant = Color(0xFFF8EDE3),
    onSurfaceVariant = Color(0xFF6E513B),
    outline = Color(0xFFECD8C6)
)

private val TerracottaDarkScheme = darkColorScheme(
    primary = Color(0xFFFBBF24),
    onPrimary = Color(0xFF3D1903),
    primaryContainer = Color(0xFF5B2C07),
    onPrimaryContainer = Color(0xFFFEF3C7),
    secondary = Color(0xFFFB7185),
    onSecondary = Color(0xFF4C0519),
    secondaryContainer = Color(0xFF5E1128),
    onSecondaryContainer = Color(0xFFFFE4E6),
    tertiary = TealBright,
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF0E3B39),
    onTertiaryContainer = SageTealSoft,
    error = Color(0xFFFB7185),
    onError = Color(0xFF2B0610),
    background = Color(0xFF1A1008),
    onBackground = Color(0xFFFFF5EB),
    surface = Color(0xFF24170D),
    onSurface = Color(0xFFFFF5EB),
    surfaceVariant = Color(0xFF322014),
    onSurfaceVariant = Color(0xFFD2B49A),
    outline = Color(0xFF4C3320)
)

private val OceanLightScheme = lightColorScheme(
    primary = Color(0xFF0369A1),
    onPrimary = CrispWhite,
    primaryContainer = Color(0xFFE0F2FE),
    onPrimaryContainer = Color(0xFF0C4A6E),
    secondary = Color(0xFF0D9488),
    onSecondary = CrispWhite,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = RoseCoral,
    onTertiary = CrispWhite,
    tertiaryContainer = RoseCoralSoft,
    onTertiaryContainer = Color(0xFF4C0519),
    error = RoseCoral,
    onError = CrispWhite,
    errorContainer = RoseCoralSoft,
    background = Color(0xFFF5FAFF),
    onBackground = Color(0xFF0B253A),
    surface = CrispWhite,
    onSurface = Color(0xFF0B253A),
    surfaceVariant = Color(0xFFE6F1FA),
    onSurfaceVariant = Color(0xFF47637A),
    outline = Color(0xFFCDE1F0)
)

private val OceanDarkScheme = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color(0xFF082F49),
    primaryContainer = Color(0xFF0C4A6E),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF0E3B39),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFFB7185),
    onTertiary = Color(0xFF4C0519),
    tertiaryContainer = Color(0xFF5E1128),
    onTertiaryContainer = RoseCoralSoft,
    error = Color(0xFFFB7185),
    onError = Color(0xFF2B0610),
    background = Color(0xFF071622),
    onBackground = Color(0xFFF0F9FF),
    surface = Color(0xFF0E2131),
    onSurface = Color(0xFFF0F9FF),
    surfaceVariant = Color(0xFF162E42),
    onSurfaceVariant = Color(0xFF94B4CC),
    outline = Color(0xFF24455E)
)

private val ClassicEspressoLightScheme = lightColorScheme(
    primary = Color(0xFF44403C),
    onPrimary = CrispWhite,
    primaryContainer = Color(0xFFE7E5E4),
    onPrimaryContainer = Color(0xFF1C1917),
    secondary = Color(0xFFB45309),
    onSecondary = CrispWhite,
    secondaryContainer = Color(0xFFFEF3C7),
    onSecondaryContainer = Color(0xFF451A03),
    tertiary = Color(0xFF0F766E),
    onTertiary = CrispWhite,
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF042F2E),
    error = RoseCoral,
    onError = CrispWhite,
    errorContainer = RoseCoralSoft,
    background = Color(0xFFFAF9F7),
    onBackground = Color(0xFF1C1917),
    surface = CrispWhite,
    onSurface = Color(0xFF1C1917),
    surfaceVariant = Color(0xFFF2EFEA),
    onSurfaceVariant = Color(0xFF57534E),
    outline = Color(0xFFE0DBD3)
)

private val ClassicEspressoDarkScheme = darkColorScheme(
    primary = Color(0xFFD6D3D1),
    onPrimary = Color(0xFF1C1917),
    primaryContainer = Color(0xFF44403C),
    onPrimaryContainer = Color(0xFFF5F5F4),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF3D1903),
    secondaryContainer = Color(0xFF5B2C07),
    onSecondaryContainer = Color(0xFFFEF3C7),
    tertiary = TealBright,
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF0E3B39),
    onTertiaryContainer = SageTealSoft,
    error = Color(0xFFFB7185),
    onError = Color(0xFF2B0610),
    background = Color(0xFF12100E),
    onBackground = Color(0xFFFAFAF9),
    surface = Color(0xFF1C1917),
    onSurface = Color(0xFFFAFAF9),
    surfaceVariant = Color(0xFF292524),
    onSurfaceVariant = Color(0xFFA8A29E),
    outline = Color(0xFF3F3A36)
)

private val RelateYouShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Immutable
data class AdaptiveScreenMetrics(
    val isCompactWidth: Boolean = false,
    val isMediumOrExpanded: Boolean = false,
    val dialogMaxBodyHeight: Dp = 420.dp,
    val dialogMaxWidth: Dp = 540.dp,
)

val LocalAppDateFormat = staticCompositionLocalOf { AppDateFormat.DD_MM_YYYY }
val LocalAdaptiveScreenMetrics = staticCompositionLocalOf { AdaptiveScreenMetrics() }

@Composable
fun responsiveDialogModifier(): Modifier {
    val metrics = LocalAdaptiveScreenMetrics.current
    return Modifier
        .fillMaxWidth(0.94f)
        .widthIn(max = metrics.dialogMaxWidth)
        .imePadding()
}

@Composable
fun RelateYouTheme(
    palette: AppThemePalette = AppThemePalette.HERITAGE_NAVY,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    forceRtl: Boolean = false,
    dateFormat: AppDateFormat = AppDateFormat.DD_MM_YYYY,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> when (palette) {
            AppThemePalette.HERITAGE_NAVY -> if (darkTheme) HeritageDarkScheme else HeritageLightScheme
            AppThemePalette.BOTANICAL_SAGE -> if (darkTheme) BotanicalDarkScheme else BotanicalLightScheme
            AppThemePalette.ROYAL_ORCHID -> if (darkTheme) RoyalOrchidDarkScheme else RoyalOrchidLightScheme
            AppThemePalette.SUNSET_TERRACOTTA -> if (darkTheme) TerracottaDarkScheme else TerracottaLightScheme
            AppThemePalette.OCEAN_HORIZON -> if (darkTheme) OceanDarkScheme else OceanLightScheme
            AppThemePalette.CLASSIC_ESPRESSO -> if (darkTheme) ClassicEspressoDarkScheme else ClassicEspressoLightScheme
        }
    }

    val layoutDirection = if (forceRtl) LayoutDirection.Rtl else LocalLayoutDirection.current

    CompositionLocalProvider(
        LocalLayoutDirection provides layoutDirection,
        LocalAppDateFormat provides dateFormat
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RelateYouTypography,
            shapes = RelateYouShapes,
            content = content
        )
    }
}

