package ru.motiv.studio.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.motiv.studio.R

// ---- Sunlit Studio palette (kept as named constants for older screens/widgets) ------------------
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
val WarnWash = Color(0xFFFFF2D0)
val WarnInk = Color(0xFF73560A)

// ---- Graphite palette (editor / settings / AI Studio in the default hybrid theme) --------------
val GraphiteBg = Color(0xFF0E1512)
val GraphiteBgDeep = Color(0xFF090F0C)
val GraphiteSurface = Color(0xFF17211C)
val GraphiteSurfaceHigh = Color(0xFF1F2C26)
val GraphiteText = Color(0xFFF3F4EE)
val GraphiteTextSoft = Color(0xFFD8E0DA)
val GraphiteMuted = Color(0xFFA6B3AB)
val GraphiteLine = Color(0x1AF3F4EE)
val GraphiteBlue = Color(0xFF5B72FF)
val GraphiteBlueDeep = Color(0xFF2F49F5)
val GraphiteBlueWash = Color(0xFF1E2A4A)
val GraphiteWarm = Color(0xFFFF8A5C)
val GraphiteButter = Color(0xFFF7E77A)
val GraphiteSuccess = Color(0xFF6ED9A0)
val GraphiteDanger = Color(0xFFFF7B83)
val GraphiteWarnBg = Color(0xFF3B3118)
val GraphiteWarnText = Color(0xFFFFD479)

@Immutable
data class MotivPalette(
    val dark: Boolean,
    val bg: Color,
    val bgDeep: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val text: Color,
    val textSoft: Color,
    val muted: Color,
    val line: Color,
    val blue: Color,
    val blueDeep: Color,
    val blueWash: Color,
    val warm: Color,
    val butter: Color,
    val success: Color,
    val danger: Color,
    val warnBg: Color,
    val warnText: Color
)

val SunlitPalette = MotivPalette(
    dark = false, bg = Paper, bgDeep = PaperDeep, surface = Surface, surfaceHigh = Color(0xFFF8F8F3),
    text = Ink, textSoft = InkSoft, muted = Muted, line = Color(0xFFD4DAD3), blue = MotivBlue, blueDeep = MotivBlueDeep,
    blueWash = BlueWash, warm = Tangerine, butter = Butter, success = Success, danger = Danger, warnBg = WarnWash, warnText = WarnInk
)

val GraphitePalette = MotivPalette(
    dark = true, bg = GraphiteBg, bgDeep = GraphiteBgDeep, surface = GraphiteSurface, surfaceHigh = GraphiteSurfaceHigh,
    text = GraphiteText, textSoft = GraphiteTextSoft, muted = GraphiteMuted, line = GraphiteLine, blue = GraphiteBlue, blueDeep = GraphiteBlueDeep,
    blueWash = GraphiteBlueWash, warm = GraphiteWarm, butter = GraphiteButter, success = GraphiteSuccess, danger = GraphiteDanger, warnBg = GraphiteWarnBg, warnText = GraphiteWarnText
)

val LocalMotivPalette = staticCompositionLocalOf { SunlitPalette }
val MotivPaletteLocal get() = LocalMotivPalette

// ---- Typography: Unbounded for display, Onest for interface ------------------------------------
@OptIn(ExperimentalTextApi::class)
private fun variableFace(res: Int, weight: Int): Font = Font(
    resId = res,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight))
)

val UnboundedFamily = FontFamily(
    variableFace(R.font.unbounded, 400), variableFace(R.font.unbounded, 500), variableFace(R.font.unbounded, 600),
    variableFace(R.font.unbounded, 700), variableFace(R.font.unbounded, 800), variableFace(R.font.unbounded, 900)
)
val OnestFamily = FontFamily(
    variableFace(R.font.onest, 400), variableFace(R.font.onest, 500), variableFace(R.font.onest, 600),
    variableFace(R.font.onest, 700), variableFace(R.font.onest, 800), variableFace(R.font.onest, 900)
)
val ManropeFamily = FontFamily(
    variableFace(R.font.manrope, 400), variableFace(R.font.manrope, 500), variableFace(R.font.manrope, 600),
    variableFace(R.font.manrope, 700), variableFace(R.font.manrope, 800)
)
val PlayfairFamily = FontFamily(variableFace(R.font.playfair_display, 400), variableFace(R.font.playfair_display, 600), variableFace(R.font.playfair_display, 700), variableFace(R.font.playfair_display, 900))
val PtSerifFamily = FontFamily(Font(R.font.pt_serif, FontWeight.Normal))

private val MotivTypography = Typography(
    displayLarge = TextStyle(fontFamily = UnboundedFamily, fontWeight = FontWeight.Black, fontSize = 42.sp, lineHeight = 46.sp, letterSpacing = (-1.4).sp),
    displayMedium = TextStyle(fontFamily = UnboundedFamily, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-1.0).sp),
    displaySmall = TextStyle(fontFamily = UnboundedFamily, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 34.sp, letterSpacing = (-0.8).sp),
    headlineLarge = TextStyle(fontFamily = UnboundedFamily, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontFamily = UnboundedFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp, lineHeight = 29.sp, letterSpacing = (-0.4).sp),
    headlineSmall = TextStyle(fontFamily = OnestFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 27.sp),
    titleLarge = TextStyle(fontFamily = OnestFamily, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, lineHeight = 25.sp, letterSpacing = (-0.2).sp),
    titleMedium = TextStyle(fontFamily = OnestFamily, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = OnestFamily, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = OnestFamily, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = OnestFamily, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = OnestFamily, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = OnestFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = OnestFamily, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = OnestFamily, fontWeight = FontWeight.SemiBold, fontSize = 11.sp, lineHeight = 14.sp, letterSpacing = 0.2.sp)
)

private val MotivShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp), small = RoundedCornerShape(14.dp), medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp), extraLarge = RoundedCornerShape(36.dp)
)

object MotivMotion {
    val spatial = spring<Float>(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)
    val spatialFast = spring<Float>(dampingRatio = 0.78f, stiffness = Spring.StiffnessMedium)
    val effects = spring<Float>(dampingRatio = 1f, stiffness = Spring.StiffnessMedium)
}

@Composable
fun MotivTheme(palette: MotivPalette = SunlitPalette, content: @Composable () -> Unit) {
    val scheme = if (palette.dark) darkColorScheme(
        primary = palette.blue, onPrimary = Color.White, primaryContainer = palette.blueWash, onPrimaryContainer = palette.text,
        secondary = palette.warm, onSecondary = Color(0xFF1C130E), background = palette.bg, onBackground = palette.text,
        surface = palette.surface, onSurface = palette.text, surfaceVariant = palette.surfaceHigh, onSurfaceVariant = palette.muted,
        outline = palette.muted, outlineVariant = palette.line, error = palette.danger, onError = Color(0xFF240004)
    ) else lightColorScheme(
        primary = palette.blue, onPrimary = Color.White, primaryContainer = palette.blueWash, onPrimaryContainer = palette.blueDeep,
        secondary = palette.warm, onSecondary = Color(0xFF1C130E), background = palette.bg, onBackground = palette.text,
        surface = palette.surface, onSurface = palette.text, surfaceVariant = palette.surfaceHigh, onSurfaceVariant = palette.muted,
        outline = palette.muted, outlineVariant = palette.line, error = palette.danger, onError = Color.White
    )
    CompositionLocalProvider(LocalMotivPalette provides palette) {
        MaterialTheme(colorScheme = scheme, typography = MotivTypography, shapes = MotivShapes, content = content)
    }
}
