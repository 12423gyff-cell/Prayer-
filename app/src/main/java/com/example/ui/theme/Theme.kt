package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val RafiqLightColorScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = SoftMintCard,
    onPrimaryContainer = TealPrimary,
    secondary = TealPrimaryContainer,
    onSecondary = Color.White,
    secondaryContainer = SoftMintCard,
    onSecondaryContainer = InkPrimary,
    tertiary = GoldAccent,
    onTertiary = Color.White,
    tertiaryContainer = GoldSoftContainer,
    onTertiaryContainer = InkPrimary,
    background = IvoryBackground,
    onBackground = InkPrimary,
    surface = PureWhiteSurface,
    onSurface = InkPrimary,
    surfaceVariant = SoftMintCard,
    onSurfaceVariant = InkSecondary,
    outline = SubtleDivider,
    outlineVariant = SubtleDivider,
    error = DangerText,
    onError = Color.White,
    errorContainer = DangerContainer,
    onErrorContainer = DangerText
)

private val RafiqDarkColorScheme = darkColorScheme(
    primary = DarkTealPrimary,
    onPrimary = DarkBg,
    primaryContainer = TealPrimary,
    onPrimaryContainer = Color.White,
    secondary = DarkTealPrimary,
    onSecondary = DarkBg,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkInkPrimary,
    tertiary = DarkGoldAccent,
    onTertiary = DarkBg,
    tertiaryContainer = Color(0xFF3E3115),
    onTertiaryContainer = DarkGoldAccent,
    background = DarkBg,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = Color(0xFF2B413B),
    outlineVariant = Color(0xFF233631),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val RafiqShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RafiqTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) RafiqDarkColorScheme else RafiqLightColorScheme
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RafiqTypography,
            shapes = RafiqShapes,
            content = content
        )
    }
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) = RafiqTheme(darkTheme = darkTheme, content = content)
