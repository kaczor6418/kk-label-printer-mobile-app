package com.kk.labelprinter.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val HighContrastPrimary = Color(0xFF0D47A1)
private val HighContrastOnPrimary = Color(0xFFFFFFFF)
private val HighContrastPrimaryContainer = Color(0xFFD6E4FF)
private val HighContrastOnPrimaryContainer = Color(0xFF001B3E)
private val HighContrastSecondary = Color(0xFF004D40)
private val HighContrastOnSecondary = Color(0xFFFFFFFF)
private val HighContrastError = Color(0xFF8E0000)
private val HighContrastOnError = Color(0xFFFFFFFF)
private val HighContrastErrorContainer = Color(0xFFFFEBEE)
private val HighContrastOnErrorContainer = Color(0xFF5F0A0A)
private val HighContrastBackground = Color(0xFFF8F9FA)
private val HighContrastSurface = Color(0xFFFFFFFF)
private val HighContrastSurfaceVariant = Color(0xFFE9EEF5)
private val HighContrastOnSurface = Color(0xFF111111)
private val HighContrastOnSurfaceVariant = Color(0xFF212121)
private val HighContrastOutline = Color(0xFF424242)

private val SeniorLightColorScheme = lightColorScheme(
    primary = HighContrastPrimary,
    onPrimary = HighContrastOnPrimary,
    primaryContainer = HighContrastPrimaryContainer,
    onPrimaryContainer = HighContrastOnPrimaryContainer,
    secondary = HighContrastSecondary,
    onSecondary = HighContrastOnSecondary,
    error = HighContrastError,
    onError = HighContrastOnError,
    errorContainer = HighContrastErrorContainer,
    onErrorContainer = HighContrastOnErrorContainer,
    background = HighContrastBackground,
    onBackground = HighContrastOnSurface,
    surface = HighContrastSurface,
    onSurface = HighContrastOnSurface,
    surfaceVariant = HighContrastSurfaceVariant,
    onSurfaceVariant = HighContrastOnSurfaceVariant,
    outline = HighContrastOutline
)

private val SeniorTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold
    ),
    titleMedium = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 18.sp,
        lineHeight = 24.sp,
        fontWeight = FontWeight.Bold
    )
)

/** Shared semantic palette values required by the editor specification (Section 5.2). */
object EditorPalette {
    val DestructiveRed: Color = Color(0xFFD32F2F)
    val OnDestructiveRed: Color = Color(0xFFFFFFFF)
    val WorkspaceBackground: Color = Color(0xFFDCE1E7)
}

/** High-contrast WCAG AAA Material 3 theme tailored for older adults (Section 1). */
@Composable
fun KKLabelPrinterTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SeniorLightColorScheme,
        typography = SeniorTypography,
        content = content
    )
}
