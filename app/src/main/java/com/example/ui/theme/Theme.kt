package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    DARK("Smoked Glass"),
    LIGHT("Frosted Glass"),
    SYSTEM("Follow System")
}

@Immutable
data class GlassPalette(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val orbPrimary: Color,
    val orbSecondary: Color,
    val orbTertiary: Color,
    val orbAccent: Color,
    val surfaceTop: Color,
    val surfaceBottom: Color,
    val surfaceStrongTop: Color,
    val surfaceStrongBottom: Color,
    val borderHighlight: Color,
    val borderMid: Color,
    val borderShadow: Color,
    val innerSheen: Color,
    val pillFill: Color,
    val pillSelectedFill: Color,
    val navDockTop: Color,
    val navDockBottom: Color,
    val scrim: Color
)

private val DarkGlassPalette = GlassPalette(
    isDark = true,
    bgTop = GlassDarkBgTop,
    bgMid = GlassDarkBgMid,
    bgBottom = GlassDarkBgBottom,
    orbPrimary = GlassDarkOrbAmber,
    orbSecondary = GlassDarkOrbTeal,
    orbTertiary = GlassDarkOrbSlate,
    orbAccent = GlassDarkOrbRose,
    surfaceTop = Color(0x2BFFFFFF),
    surfaceBottom = Color(0x12FFFFFF),
    surfaceStrongTop = Color(0xEB1A222E),
    surfaceStrongBottom = Color(0xDE121821),
    borderHighlight = Color(0x52FFFFFF),
    borderMid = Color(0x1FFFFFFF),
    borderShadow = Color(0x0DFFFFFF),
    innerSheen = Color(0x24FFFFFF),
    pillFill = Color(0x1EFFFFFF),
    pillSelectedFill = Color(0x40E3C286),
    navDockTop = Color(0xD91A222E),
    navDockBottom = Color(0xCC111720),
    scrim = Color(0x8806090D)
)

private val LightGlassPalette = GlassPalette(
    isDark = false,
    bgTop = GlassLightBgTop,
    bgMid = GlassLightBgMid,
    bgBottom = GlassLightBgBottom,
    orbPrimary = GlassLightOrbAmber,
    orbSecondary = GlassLightOrbTeal,
    orbTertiary = GlassLightOrbSlate,
    orbAccent = GlassLightOrbSage,
    surfaceTop = Color(0xC2FFFFFF),
    surfaceBottom = Color(0x8AFFFFFF),
    surfaceStrongTop = Color(0xEBFFFFFF),
    surfaceStrongBottom = Color(0xD9F4F6FA),
    borderHighlight = Color(0xEBFFFFFF),
    borderMid = Color(0x80FFFFFF),
    borderShadow = Color(0x248A95A5),
    innerSheen = Color(0x80FFFFFF),
    pillFill = Color(0x99FFFFFF),
    pillSelectedFill = Color(0xCCF1E3CA),
    navDockTop = Color(0xDFFFFFFF),
    navDockBottom = Color(0xC7F3F5F9),
    scrim = Color(0x661C222B)
)

val LocalGlassPalette = staticCompositionLocalOf { DarkGlassPalette }

private val DarkLibraryColorScheme = darkColorScheme(
    primary = BrassGold,
    onPrimary = BrassGoldDeep,
    primaryContainer = BrassContainer,
    onPrimaryContainer = ParchmentCream,
    secondary = CedarSecondary,
    onSecondary = CedarOnSecondary,
    secondaryContainer = CedarContainer,
    onSecondaryContainer = IvoryText,
    tertiary = SageTertiary,
    onTertiary = Color(0xFF102219),
    tertiaryContainer = SageContainer,
    onTertiaryContainer = Color(0xFFD5EDE0),
    background = GlassDarkBgTop,
    onBackground = IvoryText,
    surface = GlassDarkSurface,
    onSurface = IvoryText,
    surfaceVariant = GlassDarkSurfaceContainer,
    onSurfaceVariant = StoneMutedText,
    surfaceContainerLowest = Color(0xFF090C11),
    surfaceContainerLow = GlassDarkSurfaceLow,
    surfaceContainer = GlassDarkSurfaceContainer,
    surfaceContainerHigh = GlassDarkSurfaceHigh,
    surfaceContainerHighest = GlassDarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = TerracottaError,
    onError = Color(0xFF330F0C),
    errorContainer = TerracottaErrorContainer,
    onErrorContainer = Color(0xFFFCE1DE)
)

private val LightLibraryColorScheme = lightColorScheme(
    primary = BronzePrimary,
    onPrimary = Color.White,
    primaryContainer = BronzeContainer,
    onPrimaryContainer = BronzeOnContainer,
    secondary = UmberSecondary,
    onSecondary = Color.White,
    secondaryContainer = UmberContainer,
    onSecondaryContainer = InkText,
    tertiary = ForestTertiary,
    onTertiary = Color.White,
    tertiaryContainer = ForestContainer,
    onTertiaryContainer = Color(0xFF132A1F),
    background = GlassLightBgTop,
    onBackground = InkText,
    surface = ParchmentSurface,
    onSurface = InkText,
    surfaceVariant = ParchmentSurfaceContainer,
    onSurfaceVariant = SepiaMutedText,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = ParchmentSurfaceLow,
    surfaceContainer = ParchmentSurfaceContainer,
    surfaceContainerHigh = ParchmentSurfaceHigh,
    surfaceContainerHighest = ParchmentSurfaceHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = CrimsonError,
    onError = Color.White,
    errorContainer = CrimsonErrorContainer,
    onErrorContainer = Color(0xFF4E120B)
)

val LibraryShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
private fun animateColorSchemeAsState(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 360)
    return target.copy(
        primary = animateColorAsState(target.primary, spec, label = "primary").value,
        onPrimary = animateColorAsState(target.onPrimary, spec, label = "onPrimary").value,
        primaryContainer = animateColorAsState(target.primaryContainer, spec, label = "primaryContainer").value,
        onPrimaryContainer = animateColorAsState(target.onPrimaryContainer, spec, label = "onPrimaryContainer").value,
        secondary = animateColorAsState(target.secondary, spec, label = "secondary").value,
        secondaryContainer = animateColorAsState(target.secondaryContainer, spec, label = "secondaryContainer").value,
        background = animateColorAsState(target.background, spec, label = "background").value,
        onBackground = animateColorAsState(target.onBackground, spec, label = "onBackground").value,
        surface = animateColorAsState(target.surface, spec, label = "surface").value,
        onSurface = animateColorAsState(target.onSurface, spec, label = "onSurface").value,
        surfaceVariant = animateColorAsState(target.surfaceVariant, spec, label = "surfaceVariant").value,
        onSurfaceVariant = animateColorAsState(target.onSurfaceVariant, spec, label = "onSurfaceVariant").value,
        surfaceContainerLow = animateColorAsState(target.surfaceContainerLow, spec, label = "surfaceContainerLow").value,
        surfaceContainer = animateColorAsState(target.surfaceContainer, spec, label = "surfaceContainer").value,
        surfaceContainerHigh = animateColorAsState(target.surfaceContainerHigh, spec, label = "surfaceContainerHigh").value,
        surfaceContainerHighest = animateColorAsState(target.surfaceContainerHighest, spec, label = "surfaceContainerHighest").value,
        outline = animateColorAsState(target.outline, spec, label = "outline").value,
        outlineVariant = animateColorAsState(target.outlineVariant, spec, label = "outlineVariant").value
    )
}

@Composable
fun SanchaitaLibraryTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val targetScheme = if (darkTheme) DarkLibraryColorScheme else LightLibraryColorScheme
    val colorScheme = animateColorSchemeAsState(targetScheme)
    val glassPalette = if (darkTheme) DarkGlassPalette else LightGlassPalette

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalGlassPalette provides glassPalette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LibraryTypography,
            shapes = LibraryShapes,
            content = content
        )
    }
}
