package com.personaforge.app.ui

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

object AppColors {
    val ground = Color(0xFF0C0A08)
    val surface = Color(0xFF15110D)
    val raised = Color(0xFF211A14)
    val active = Color(0xFF2A2119)
    val rule = Color(0xFF221C16)
    val control = Color(0xFF4A3D2F)
    val text = Color(0xFFE5DFD4)
    val muted = Color(0xFFC3B6A2)
    val faint = Color(0xFFA2967F)
    val accent = Color(0xFFD9A253)
    val neutralData = Color(0xFFD8CBB4)
    val negative = Color(0xFFE58A76)
}

val cardRadius = 20.dp
val pillRadius = 999.dp

private val darkColors = darkColorScheme(
    background = AppColors.ground,
    surface = AppColors.surface,
    surfaceVariant = AppColors.raised,
    primary = AppColors.accent,
    onPrimary = AppColors.ground,
    onBackground = AppColors.text,
    onSurface = AppColors.text,
    onSurfaceVariant = AppColors.muted,
    outline = AppColors.rule,
    error = AppColors.negative,
)

private val appShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(cardRadius),
    large = RoundedCornerShape(cardRadius),
)

private val appTypography = Typography().let { base ->
    base.copy(
        bodyLarge = base.bodyLarge.copy(fontFamily = FontFamily.SansSerif),
        bodyMedium = base.bodyMedium.copy(fontFamily = FontFamily.SansSerif),
        titleLarge = base.titleLarge.copy(fontFamily = FontFamily.Serif),
        titleMedium = base.titleMedium.copy(fontFamily = FontFamily.Serif),
    )
}

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColors,
        shapes = appShapes,
        typography = appTypography,
        content = content,
    )
}
