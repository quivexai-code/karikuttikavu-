package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val TempleLightColorScheme = lightColorScheme(
    primary = TempleBlue,
    onPrimary = Color.White,
    primaryContainer = TempleBlueContainer,
    onPrimaryContainer = TempleBlueDark,
    secondary = NilavilakkuGold,
    onSecondary = Color.White,
    secondaryContainer = NilavilakkuGoldContainer,
    onSecondaryContainer = BrassBronze,
    tertiary = StatusPaidGreen,
    onTertiary = Color.White,
    tertiaryContainer = StatusPaidBg,
    onTertiaryContainer = StatusPaidGreen,
    background = IvoryParchment,
    onBackground = TextInk,
    surface = IvoryCard,
    onSurface = TextInk,
    surfaceVariant = IvorySurfaceVariant,
    onSurfaceVariant = TextMuted,
    outline = SandalwoodBorder,
    error = StatusOverdueRed,
    onError = Color.White,
    errorContainer = StatusOverdueBg,
    onErrorContainer = StatusOverdueRed
)

private val TempleDarkColorScheme = darkColorScheme(
    primary = NilavilakkuGoldBright,
    onPrimary = TempleBlueDark,
    primaryContainer = Color(0xFF1A346B),
    onPrimaryContainer = Color(0xFFDCE5F7),
    secondary = TempleBlueLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF3E3012),
    onSecondaryContainer = NilavilakkuGoldBright,
    tertiary = Color(0xFF66C78A),
    onTertiary = Color(0xFF062E17),
    tertiaryContainer = Color(0xFF123F24),
    onTertiaryContainer = Color(0xFFBDF2CF),
    background = SanctumNight,
    onBackground = TextLight,
    surface = SanctumSurface,
    onSurface = TextLight,
    surfaceVariant = SanctumSurfaceVariant,
    onSurfaceVariant = TextLightMuted,
    outline = SanctumBorder,
    error = Color(0xFFF28B82),
    onError = Color(0xFF5A110C),
    errorContainer = Color(0xFF5E1B16),
    onErrorContainer = Color(0xFFFCE2DF)
)

private val TempleShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TempleKuriTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    largeText: Boolean = false,
    themePreset: String = "KERALA_ROYAL",
    content: @Composable () -> Unit
) {
    val baseScheme = if (darkTheme) TempleDarkColorScheme else TempleLightColorScheme
    val colorScheme = when {
        darkTheme && themePreset == "DEEP_SANDAL" -> baseScheme.copy(
            primary = NilavilakkuGoldBright,
            primaryContainer = Color(0xFF47230C),
            onPrimaryContainer = Color(0xFFF5E1D3)
        )
        darkTheme && themePreset == "TEMPLE_EMERALD" -> baseScheme.copy(
            primary = Color(0xFF66C78A),
            primaryContainer = Color(0xFF0B422D),
            onPrimaryContainer = Color(0xFFD3F0E3)
        )
        !darkTheme && themePreset == "DEEP_SANDAL" -> baseScheme.copy(
            primary = SandalWoodPrimary,
            primaryContainer = SandalWoodContainer,
            onPrimaryContainer = SandalWoodDark
        )
        !darkTheme && themePreset == "TEMPLE_EMERALD" -> baseScheme.copy(
            primary = KeralaEmeraldPrimary,
            primaryContainer = KeralaEmeraldContainer,
            onPrimaryContainer = KeralaEmeraldDark
        )
        else -> baseScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = templeTypography(largeText = largeText),
        shapes = TempleShapes,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    TempleKuriTheme(darkTheme = darkTheme, largeText = false, content = content)
}
