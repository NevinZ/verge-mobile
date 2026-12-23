package io.ripper.vergemobile.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class AccentPalette(
    val label: String,
    val lightPrimary: Color,
    val lightSecondary: Color,
    val darkPrimary: Color,
    val darkSecondary: Color,
    val heroLightStart: Color,
    val heroLightEnd: Color,
    val heroDarkGlow: Color
) {
    OCEAN(
        label = "海蓝",
        lightPrimary = Color(0xFF2563EB),
        lightSecondary = Color(0xFF06B6D4),
        darkPrimary = Color(0xFF38BDF8),
        darkSecondary = Color(0xFF0EA5E9),
        heroLightStart = Color(0xFF1D4ED8),
        heroLightEnd = Color(0xFF06B6D4),
        heroDarkGlow = Color(0xFF0EA5E9)
    ),
    EMERALD(
        label = "翡翠",
        lightPrimary = Color(0xFF059669),
        lightSecondary = Color(0xFF14B8A6),
        darkPrimary = Color(0xFF34D399),
        darkSecondary = Color(0xFF2DD4BF),
        heroLightStart = Color(0xFF047857),
        heroLightEnd = Color(0xFF14B8A6),
        heroDarkGlow = Color(0xFF10B981)
    ),
    VIOLET(
        label = "暮紫",
        lightPrimary = Color(0xFF6366F1),
        lightSecondary = Color(0xFFA855F7),
        darkPrimary = Color(0xFFA78BFA),
        darkSecondary = Color(0xFFC084FC),
        heroLightStart = Color(0xFF4F46E5),
        heroLightEnd = Color(0xFFA855F7),
        heroDarkGlow = Color(0xFF8B5CF6)
    ),
    AMBER(
        label = "琥珀",
        lightPrimary = Color(0xFFEA580C),
        lightSecondary = Color(0xFFF59E0B),
        darkPrimary = Color(0xFFFB923C),
        darkSecondary = Color(0xFFFBBF24),
        heroLightStart = Color(0xFFC2410C),
        heroLightEnd = Color(0xFFF59E0B),
        heroDarkGlow = Color(0xFFF97316)
    )
}

object VergeColors {
    val LatencyGood = Color(0xFF059669)
    val LatencyMedium = Color(0xFFD97706)
    val LatencyBad = Color(0xFFDC2626)

    val UploadLine = Color(0xFF0284C7)
    val DownloadLine = Color(0xFF1D4ED8)
}

val LocalVergeAccent = staticCompositionLocalOf { AccentPalette.OCEAN }
val LocalVergeDarkTheme = staticCompositionLocalOf { false }

private fun buildDarkColorScheme() = darkColorScheme(
    primary = AccentPalette.OCEAN.darkPrimary,
    onPrimary = Color(0xFF06101E),
    primaryContainer = Color(0xFF172338),
    onPrimaryContainer = Color(0xFFE0F2FE),
    secondary = AccentPalette.OCEAN.darkSecondary,
    onSecondary = Color(0xFF082F49),
    tertiary = Color(0xFF10B981),
    background = Color(0xFF090D16),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF121826),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1A2235),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainer = Color(0xFF151C2C),
    surfaceContainerLow = Color(0xFF121826),
    surfaceContainerHigh = Color(0xFF1D263A),
    outline = Color(0xFF2D384F),
    outlineVariant = Color(0xFF222B3F),
    error = Color(0xFFEF4444),
    onError = Color(0xFFFFFFFF)
)

private fun buildLightColorScheme(accent: AccentPalette) = lightColorScheme(
    primary = accent.lightPrimary,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = accent.lightPrimary.copy(alpha = 0.14f),
    onPrimaryContainer = accent.heroLightStart,
    secondary = accent.lightSecondary,
    onSecondary = Color(0xFFFFFFFF),
    tertiary = Color(0xFF059669),
    background = Color(0xFFF2F5FA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEAEFF6),
    onSurfaceVariant = Color(0xFF64748B),
    surfaceContainer = Color(0xFFEDF1F7),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE2E8F2),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFE2E8F2),
    error = Color(0xFFDC2626),
    onError = Color(0xFFFFFFFF)
)

// Strict 3-size body discipline (17sp heading, 14sp body, 12.5sp meta) + 28sp architectural display
val VergeTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 28.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.8).sp
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    labelMedium = TextStyle(
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 12.5.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    )
)

fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

@Composable
fun VergeMobileTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: AccentPalette = AccentPalette.OCEAN,
    content: @Composable () -> Unit
) {
    val effectiveAccent = if (darkTheme) AccentPalette.OCEAN else accent
    CompositionLocalProvider(
        LocalVergeAccent provides effectiveAccent,
        LocalVergeDarkTheme provides darkTheme
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) buildDarkColorScheme() else buildLightColorScheme(effectiveAccent),
            typography = VergeTypography,
            content = content
        )
    }
}
