package com.example.subflow.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object SubFlowPalette {
    val IndigoPrimary = Color(0xFF4F6BFF)
    val IndigoDeep = Color(0xFF283593)
    val IndigoSoft = Color(0xFF7B93FF)
    val CyanAccent = Color(0xFF0EA5E9)
    val TealAccent = Color(0xFF14B8A6)
    val EmeraldActive = Color(0xFF16A34A)
    val EmeraldGlow = Color(0xFF22C55E)
    val AmberWarning = Color(0xFFF59E0B)
    val CoralStop = Color(0xFFEF4444)

    val LightBackground = Color(0xFFF4F6FB)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFE9EEF8)
    val LightOutline = Color(0xFFD2DBE9)

    val DarkBackground = Color(0xFF0C1018)
    val DarkSurface = Color(0xFF151B26)
    val DarkSurfaceVariant = Color(0xFF1E2636)
    val DarkOutline = Color(0xFF2C364A)
}

private val LightColors = lightColorScheme(
    primary = SubFlowPalette.IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE2E8FF),
    onPrimaryContainer = Color(0xFF15246B),
    secondary = SubFlowPalette.TealAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F5F0),
    onSecondaryContainer = Color(0xFF064E46),
    tertiary = SubFlowPalette.CyanAccent,
    onTertiary = Color.White,
    background = SubFlowPalette.LightBackground,
    onBackground = Color(0xFF111827),
    surface = SubFlowPalette.LightSurface,
    onSurface = Color(0xFF111827),
    surfaceVariant = SubFlowPalette.LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF4B5565),
    outline = SubFlowPalette.LightOutline,
    outlineVariant = Color(0xFFE2E8F0),
    error = SubFlowPalette.CoralStop,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = SubFlowPalette.IndigoSoft,
    onPrimary = Color(0xFF091447),
    primaryContainer = Color(0xFF213173),
    onPrimaryContainer = Color(0xFFDDE4FF),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF114440),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFF38BDF8),
    onTertiary = Color(0xFF082F49),
    background = SubFlowPalette.DarkBackground,
    onBackground = Color(0xFFF1F5F9),
    surface = SubFlowPalette.DarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = SubFlowPalette.DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFFA0AEC0),
    outline = SubFlowPalette.DarkOutline,
    outlineVariant = Color(0xFF242E42),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A)
)

private val SubFlowTypography = Typography(
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun SubFlowTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = SubFlowTypography,
        content = content
    )
}
