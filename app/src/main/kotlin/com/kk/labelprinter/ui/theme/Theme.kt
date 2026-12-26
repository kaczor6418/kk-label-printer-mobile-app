package com.kk.labelprinter.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.kk.labelprinter.engine.model.ThemeMode

// Material Design 3 high-contrast Light palette (https://m3.material.io/styles/color/roles)
private val M3LightPrimary = Color(0xFF1A4B8C)
private val M3LightOnPrimary = Color(0xFFFFFFFF)
private val M3LightPrimaryContainer = Color(0xFFD6E3FF)
private val M3LightOnPrimaryContainer = Color(0xFF001B3E)
private val M3LightSecondary = Color(0xFF285549)
private val M3LightOnSecondary = Color(0xFFFFFFFF)
private val M3LightSecondaryContainer = Color(0xFFD0ECE3)
private val M3LightOnSecondaryContainer = Color(0xFF042019)
private val M3LightTertiary = Color(0xFF5A4278)
private val M3LightOnTertiary = Color(0xFFFFFFFF)
private val M3LightTertiaryContainer = Color(0xFFEADDFF)
private val M3LightOnTertiaryContainer = Color(0xFF200E38)
private val M3LightError = Color(0xFF8E0000)
private val M3LightOnError = Color(0xFFFFFFFF)
private val M3LightErrorContainer = Color(0xFFFFDAD6)
private val M3LightOnErrorContainer = Color(0xFF410002)
private val M3LightBackground = Color(0xFFF9F9FC)
private val M3LightSurface = Color(0xFFF9F9FC)
private val M3LightSurfaceLowest = Color(0xFFFFFFFF)
private val M3LightSurfaceLow = Color(0xFFF3F4F9)
private val M3LightSurfaceContainer = Color(0xFFEDF0F7)
private val M3LightSurfaceHigh = Color(0xFFE6EAF3)
private val M3LightSurfaceHighest = Color(0xFFDFE4EE)
private val M3LightOnSurface = Color(0xFF191C20)
private val M3LightOnSurfaceVariant = Color(0xFF3A3F47)
private val M3LightOutline = Color(0xFF505662)
private val M3LightOutlineVariant = Color(0xFFC4C9D4)

// Material Design 3 high-contrast Dark palette (https://m3.material.io/styles/color/roles)
private val M3DarkPrimary = Color(0xFFA9C7FF)
private val M3DarkOnPrimary = Color(0xFF002E68)
private val M3DarkPrimaryContainer = Color(0xFF1B4482)
private val M3DarkOnPrimaryContainer = Color(0xFFD6E3FF)
private val M3DarkSecondary = Color(0xFF9BD4C4)
private val M3DarkOnSecondary = Color(0xFF00382C)
private val M3DarkSecondaryContainer = Color(0xFF1B4F43)
private val M3DarkOnSecondaryContainer = Color(0xFFD0ECE3)
private val M3DarkTertiary = Color(0xFFD5BAFF)
private val M3DarkOnTertiary = Color(0xFF372054)
private val M3DarkTertiaryContainer = Color(0xFF4E366D)
private val M3DarkOnTertiaryContainer = Color(0xFFEADDFF)
private val M3DarkError = Color(0xFFFFB4AB)
private val M3DarkOnError = Color(0xFF5E0000)
private val M3DarkErrorContainer = Color(0xFF8E0000)
private val M3DarkOnErrorContainer = Color(0xFFFFDAD6)
private val M3DarkBackground = Color(0xFF111318)
private val M3DarkSurface = Color(0xFF111318)
private val M3DarkSurfaceLowest = Color(0xFF0C0E13)
private val M3DarkSurfaceLow = Color(0xFF191C20)
private val M3DarkSurfaceContainer = Color(0xFF1D2026)
private val M3DarkSurfaceHigh = Color(0xFF282B32)
private val M3DarkSurfaceHighest = Color(0xFF33363E)
private val M3DarkOnSurface = Color(0xFFE3E5EC)
private val M3DarkOnSurfaceVariant = Color(0xFFC4C7D0)
private val M3DarkOutline = Color(0xFF8E929E)
private val M3DarkOutlineVariant = Color(0xFF44474F)

private val SeniorLightColorScheme = lightColorScheme(
    primary = M3LightPrimary,
    onPrimary = M3LightOnPrimary,
    primaryContainer = M3LightPrimaryContainer,
    onPrimaryContainer = M3LightOnPrimaryContainer,
    secondary = M3LightSecondary,
    onSecondary = M3LightOnSecondary,
    secondaryContainer = M3LightSecondaryContainer,
    onSecondaryContainer = M3LightOnSecondaryContainer,
    tertiary = M3LightTertiary,
    onTertiary = M3LightOnTertiary,
    tertiaryContainer = M3LightTertiaryContainer,
    onTertiaryContainer = M3LightOnTertiaryContainer,
    error = M3LightError,
    onError = M3LightOnError,
    errorContainer = M3LightErrorContainer,
    onErrorContainer = M3LightOnErrorContainer,
    background = M3LightBackground,
    onBackground = M3LightOnSurface,
    surface = M3LightSurface,
    onSurface = M3LightOnSurface,
    surfaceVariant = M3LightSurfaceHigh,
    onSurfaceVariant = M3LightOnSurfaceVariant,
    surfaceContainerLowest = M3LightSurfaceLowest,
    surfaceContainerLow = M3LightSurfaceLow,
    surfaceContainer = M3LightSurfaceContainer,
    surfaceContainerHigh = M3LightSurfaceHigh,
    surfaceContainerHighest = M3LightSurfaceHighest,
    outline = M3LightOutline,
    outlineVariant = M3LightOutlineVariant
)

private val SeniorDarkColorScheme = darkColorScheme(
    primary = M3DarkPrimary,
    onPrimary = M3DarkOnPrimary,
    primaryContainer = M3DarkPrimaryContainer,
    onPrimaryContainer = M3DarkOnPrimaryContainer,
    secondary = M3DarkSecondary,
    onSecondary = M3DarkOnSecondary,
    secondaryContainer = M3DarkSecondaryContainer,
    onSecondaryContainer = M3DarkOnSecondaryContainer,
    tertiary = M3DarkTertiary,
    onTertiary = M3DarkOnTertiary,
    tertiaryContainer = M3DarkTertiaryContainer,
    onTertiaryContainer = M3DarkOnTertiaryContainer,
    error = M3DarkError,
    onError = M3DarkOnError,
    errorContainer = M3DarkErrorContainer,
    onErrorContainer = M3DarkOnErrorContainer,
    background = M3DarkBackground,
    onBackground = M3DarkOnSurface,
    surface = M3DarkSurface,
    onSurface = M3DarkOnSurface,
    surfaceVariant = M3DarkSurfaceHigh,
    onSurfaceVariant = M3DarkOnSurfaceVariant,
    surfaceContainerLowest = M3DarkSurfaceLowest,
    surfaceContainerLow = M3DarkSurfaceLow,
    surfaceContainer = M3DarkSurfaceContainer,
    surfaceContainerHigh = M3DarkSurfaceHigh,
    surfaceContainerHighest = M3DarkSurfaceHighest,
    outline = M3DarkOutline,
    outlineVariant = M3DarkOutlineVariant
)

private val SeniorShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private val SeniorTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

/** Shared semantic palette values required by the editor specification (Section 5.2). */
object EditorPalette {
    val DestructiveRed: Color = Color(0xFFD32F2F)
    val OnDestructiveRed: Color = Color(0xFFFFFFFF)
}

/** High-contrast Material Design 3 theme supporting Light, Dark, and System modes. */
@Composable
fun KKLabelPrinterTheme(themeMode: ThemeMode = ThemeMode.LIGHT, content: @Composable () -> Unit) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !useDarkTheme
            controller.isAppearanceLightNavigationBars = !useDarkTheme
        }
    }
    MaterialTheme(
        colorScheme = if (useDarkTheme) SeniorDarkColorScheme else SeniorLightColorScheme,
        typography = SeniorTypography,
        shapes = SeniorShapes,
        content = content
    )
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
