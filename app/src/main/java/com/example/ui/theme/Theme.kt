package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
data class RafiqExtendedColors(
    val softAccentBg: Color,
    val softAccentText: Color,
    val goldSoftBg: Color,
    val goldSoftText: Color,
    val goldAccent: Color,
    val warningBg: Color,
    val warningText: Color,
    val successBg: Color,
    val successText: Color,
    val neutralBadgeBg: Color,
    val neutralBadgeText: Color,
    val solidActionBg: Color,
    val solidActionContent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val cardSurface: Color,
    val isDark: Boolean
)

val RafiqLightExtendedColors = RafiqExtendedColors(
    softAccentBg = SoftMintCard,
    softAccentText = TealPrimary,
    goldSoftBg = GoldSoftContainer,
    goldSoftText = LightGoldSoftText,
    goldAccent = GoldAccent,
    warningBg = WarningBadgeBg,
    warningText = WarningBadgeText,
    successBg = SuccessBadgeBg,
    successText = SuccessBadgeText,
    neutralBadgeBg = NeutralBadgeBg,
    neutralBadgeText = InkSecondary,
    solidActionBg = TealPrimary,
    solidActionContent = Color.White,
    textPrimary = InkPrimary,
    textSecondary = InkSecondary,
    cardSurface = PureWhiteSurface,
    isDark = false
)

val RafiqDarkExtendedColors = RafiqExtendedColors(
    softAccentBg = DarkSoftMintCard,
    softAccentText = DarkSoftMintText,
    goldSoftBg = DarkGoldSoftContainer,
    goldSoftText = DarkGoldSoftText,
    goldAccent = DarkGoldAccent,
    warningBg = DarkWarningBadgeBg,
    warningText = DarkWarningBadgeText,
    successBg = DarkSuccessBadgeBg,
    successText = DarkSuccessBadgeText,
    neutralBadgeBg = DarkNeutralBadgeBg,
    neutralBadgeText = DarkNeutralBadgeText,
    solidActionBg = DarkSolidActionBg,
    solidActionContent = Color.White,
    textPrimary = DarkInkPrimary,
    textSecondary = DarkInkSecondary,
    cardSurface = DarkSurface,
    isDark = true
)

val LocalRafiqColors = staticCompositionLocalOf { RafiqLightExtendedColors }

val MaterialTheme.rafiqColors: RafiqExtendedColors
    @Composable
    @ReadOnlyComposable
    get() = LocalRafiqColors.current

val RafiqLightColorScheme = lightColorScheme(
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
    onTertiaryContainer = LightGoldSoftText,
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

val RafiqDarkColorScheme = darkColorScheme(
    primary = DarkTealPrimary,
    onPrimary = DarkOnTealPrimary,
    primaryContainer = DarkSoftMintCard,
    onPrimaryContainer = DarkSoftMintText,
    secondary = DarkTealSecondary,
    onSecondary = DarkOnTealPrimary,
    secondaryContainer = DarkSurfaceVariant,
    onSecondaryContainer = DarkInkPrimary,
    tertiary = DarkGoldAccent,
    onTertiary = Color(0xFF281C04),
    tertiaryContainer = DarkGoldSoftContainer,
    onTertiaryContainer = DarkGoldSoftText,
    background = DarkBg,
    onBackground = DarkInkPrimary,
    surface = DarkSurface,
    onSurface = DarkInkPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkSecondary,
    outline = Color(0xFF2B4740),
    outlineVariant = Color(0xFF1F3831),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF531612),
    onErrorContainer = Color(0xFFFFDAD6)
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
    val extendedColors = if (darkTheme) RafiqDarkExtendedColors else RafiqLightExtendedColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            // Explicitly disable Android/MIUI/HyperOS hardware Force Dark on the root Compose View and Window decorView
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                view.isForceDarkAllowed = false
            }
            val window = (view.context as? Activity)?.window
            if (window != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    window.decorView.isForceDarkAllowed = false
                }
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalRafiqColors provides extendedColors,
        LocalContentColor provides colorScheme.onSurface
    ) {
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
