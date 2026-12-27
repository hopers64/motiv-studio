package ru.motiv.studio.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Paper = Color(0xFFF3F4EE)
val PaperDeep = Color(0xFFE5E8DE)
val Surface = Color(0xFFFCFCF8)
val Ink = Color(0xFF111A16)
val InkSoft = Color(0xFF35433C)
val Muted = Color(0xFF596860)
val MotivBlue = Color(0xFF2F49F5)
val MotivBlueDeep = Color(0xFF2037CD)
val BlueWash = Color(0xFFEEF1FF)
val BlueSoft = Color(0xFFDFE4FF)
val BlueDark = Color(0xFF1D2E96)
val Tangerine = Color(0xFFFF6A3D)
val TangerineSoft = Color(0xFFFFE0D3)
val Butter = Color(0xFFF7E77A)
val Mint = Color(0xFFCDEBDA)
val Danger = Color(0xFFB92B32)
val Success = Color(0xFF146C46)

private val MotivColorScheme = lightColorScheme(
    primary = MotivBlue,
    onPrimary = Color.White,
    primaryContainer = BlueSoft,
    onPrimaryContainer = BlueDark,
    secondary = Tangerine,
    onSecondary = Color(0xFF1C130E),
    secondaryContainer = TangerineSoft,
    onSecondaryContainer = Color(0xFF74260D),
    tertiary = Color(0xFF7A6400),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFF3BF),
    onTertiaryContainer = Color(0xFF4A3D00),
    background = Paper,
    onBackground = Ink,
    surface = Surface,
    onSurface = Ink,
    surfaceVariant = PaperDeep,
    onSurfaceVariant = InkSoft,
    surfaceContainer = Paper,
    surfaceContainerHigh = Color(0xFFF8F8F3),
    outline = Color(0xFF7C8981),
    outlineVariant = Color(0xFFD4DAD3),
    error = Danger,
    onError = Color.White
)

private val MotivTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 42.sp,
        lineHeight = 44.sp,
        letterSpacing = (-1.6).sp
    ),
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 34.sp,
        lineHeight = 36.sp,
        letterSpacing = (-1.3).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.8).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp
    )
)

private val MotivShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

/** Motion defaults: spatial springs for shape and scale, critically damped for colour. */
object MotivMotion {
    val spatial = spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
    val spatialFast = spring<Float>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
    val effects = spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)
}

@Composable
fun MotivTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MotivColorScheme,
        typography = MotivTypography,
        shapes = MotivShapes,
        content = content
    )
}
