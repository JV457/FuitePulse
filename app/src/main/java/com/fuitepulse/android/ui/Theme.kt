package com.fuitepulse.android.ui

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object PillColors {
    val Background = Color(0xFF070A12)
    val SurfaceCard = Color(0xFF121826)
    val SurfaceElevated = Color(0xFF1A2235)
    val SurfacePill = Color(0xFF202A42)
    val BorderSoft = Color(0xFF283552)

    val Cyan = Color(0xFF38BDF8)
    val CyanDim = Color(0xFF15344A)
    val Coral = Color(0xFFFF4D6D)
    val CoralDim = Color(0xFF471625)
    val Amber = Color(0xFFFFB703)
    val AmberDim = Color(0xFF45320C)
    val Emerald = Color(0xFF10B981)
    val EmeraldDim = Color(0xFF0E392C)
    val Violet = Color(0xFFA78BFA)
    val VioletDim = Color(0xFF2B214A)

    val TextPrimary = Color(0xFFF3F6FC)
    val TextSecondary = Color(0xFF9AA8C7)
    val TextMuted = Color(0xFF6B7B9E)
}

private val FuitePulseColorScheme = darkColorScheme(
    primary = PillColors.Cyan,
    onPrimary = Color(0xFF04141F),
    primaryContainer = PillColors.CyanDim,
    onPrimaryContainer = PillColors.Cyan,
    secondary = PillColors.Violet,
    onSecondary = Color(0xFF140D29),
    secondaryContainer = PillColors.VioletDim,
    onSecondaryContainer = PillColors.Violet,
    tertiary = PillColors.Emerald,
    error = PillColors.Coral,
    background = PillColors.Background,
    onBackground = PillColors.TextPrimary,
    surface = PillColors.SurfaceCard,
    onSurface = PillColors.TextPrimary,
    surfaceVariant = PillColors.SurfaceElevated,
    onSurfaceVariant = PillColors.TextSecondary,
    outline = PillColors.BorderSoft
)

// Formes arrondies au maximum façon pilule partout dans l'application
private val FuitePulsePillShapes = Shapes(
    extraSmall = CircleShape,
    small = CircleShape,
    medium = RoundedCornerShape(32.dp),
    large = RoundedCornerShape(38.dp),
    extraLarge = RoundedCornerShape(44.dp)
)

private val FuitePulseTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun FuitePulseTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FuitePulseColorScheme,
        shapes = FuitePulsePillShapes,
        typography = FuitePulseTypography,
        content = content
    )
}
