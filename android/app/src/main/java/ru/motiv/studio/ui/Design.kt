package ru.motiv.studio.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import android.os.SystemClock
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FaceRetouchingNatural
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Flare
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Healing
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Troubleshoot
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import ru.motiv.studio.model.*
import ru.motiv.studio.ui.theme.*
import kotlin.math.abs
import kotlin.math.roundToInt

fun paletteFor(mode: ThemeMode, darkPreferred: Boolean): MotivPalette = when (mode) {
    ThemeMode.DARK -> GraphitePalette
    ThemeMode.LIGHT -> SunlitPalette
    ThemeMode.HYBRID -> if (darkPreferred) GraphitePalette else SunlitPalette
}

/** Deliberate icon map: every menu item, mode, category and tool has its own readable glyph. */
fun modeIcon(mode: EditorMode): ImageVector = when (mode) {
    EditorMode.BASICS -> Icons.Rounded.Tune
    EditorMode.FILTERS -> Icons.Rounded.FilterVintage
    EditorMode.RETOUCH -> Icons.Rounded.FaceRetouchingNatural
    EditorMode.EFFECTS -> Icons.Rounded.AutoAwesome
    EditorMode.STICKERS -> Icons.Rounded.EmojiEmotions
}
fun basicsIcon(tool: BasicsTool): ImageVector = when (tool) {
    BasicsTool.LIGHT -> Icons.Rounded.LightMode
    BasicsTool.FRAME -> Icons.Rounded.Crop
    BasicsTool.TEXT -> Icons.Rounded.TextFields
    BasicsTool.LAYERS -> Icons.Rounded.Layers
}
fun retouchGroupIcon(group: RetouchGroup): ImageVector = when (group) {
    RetouchGroup.SKIN -> Icons.Rounded.FaceRetouchingNatural
    RetouchGroup.SHAPE -> Icons.Rounded.Face
    RetouchGroup.EYES -> Icons.Rounded.Visibility
    RetouchGroup.LIPS -> Icons.Rounded.EmojiEmotions
    RetouchGroup.MAKEUP -> Icons.Rounded.Brush
    RetouchGroup.HAIR -> Icons.Rounded.ContentCut
    RetouchGroup.ART -> Icons.Rounded.Gesture
}
fun retouchToolIcon(tool: RetouchTool): ImageVector = when (tool) {
    RetouchTool.AUTO -> Icons.Rounded.AutoFixHigh
    RetouchTool.SMOOTH -> Icons.Rounded.BlurOn
    RetouchTool.BLEMISH -> Icons.Rounded.Healing
    RetouchTool.WRINKLES -> Icons.Rounded.Highlight
    RetouchTool.MATTE -> Icons.Rounded.Opacity
    RetouchTool.TAN -> Icons.Rounded.WbSunny
    RetouchTool.BLUSH -> Icons.Rounded.Palette
    RetouchTool.FACE_SLIM -> Icons.Rounded.PhotoSizeSelectLarge
    RetouchTool.EYE_ENLARGE -> Icons.Rounded.ImageSearch
    RetouchTool.NOSE_SLIM -> Icons.Rounded.Straighten
    RetouchTool.SMILE -> Icons.Rounded.EmojiEmotions
    RetouchTool.BROW_LIFT -> Icons.Rounded.Handyman
    RetouchTool.EYE_BRIGHTEN -> Icons.Rounded.WbSunny
    RetouchTool.RED_EYE -> Icons.Rounded.Troubleshoot
    RetouchTool.EYE_COLOR -> Icons.Rounded.ColorLens
    RetouchTool.LIP_COLOR -> Icons.Rounded.Palette
    RetouchTool.TEETH -> Icons.Rounded.AutoAwesome
    RetouchTool.EYESHADOW -> Icons.Rounded.Brush
    RetouchTool.EYELINER -> Icons.Rounded.Edit
    RetouchTool.MASCARA -> Icons.Rounded.Visibility
    RetouchTool.BROW_PENCIL -> Icons.Rounded.Edit
    RetouchTool.HAIR_COLOR -> Icons.Rounded.ColorLens
    RetouchTool.LIQUIFY -> Icons.Rounded.Gesture
}
fun effectIcon(tool: EffectTool): ImageVector = when (tool) {
    EffectTool.GLOW -> Icons.Rounded.AutoAwesome
    EffectTool.BOKEH -> Icons.Rounded.BlurOn
    EffectTool.LEAK -> Icons.Rounded.Flare
    EffectTool.PRISM -> Icons.Rounded.Palette
}
fun aiIcon(tool: AITool): ImageVector = when (tool) {
    AITool.BACKGROUND -> Icons.Rounded.AutoAwesome
    AITool.ENHANCE -> Icons.Rounded.AutoFixHigh
    AITool.PORTRAIT -> Icons.Rounded.FaceRetouchingNatural
    AITool.OCR -> Icons.Rounded.TextSnippet
    AITool.UPSCALE -> Icons.Rounded.HighQuality
}
fun layerIcon(layer: OverlayLayer): ImageVector = if (layer.kind == LayerKind.TEXT) Icons.Rounded.TextFields else Icons.Rounded.EmojiEmotions
fun stickerPackIcon(pack: StickerPack): ImageVector = when (pack) {
    StickerPack.BASIC -> Icons.Rounded.AutoAwesome
    StickerPack.SUMMER -> Icons.Rounded.WbSunny
    StickerPack.COFFEE -> Icons.Rounded.EmojiEmotions
    StickerPack.NOTES -> Icons.Rounded.Edit
    StickerPack.GEOMETRY -> Icons.Rounded.Category
}
@Composable
fun IconCircle(
    icon: ImageVector, contentDescription: String?, onClick: () -> Unit, modifier: Modifier = Modifier,
    palette: MotivPalette = LocalMotivPalette.current, container: Color = palette.surface, tint: Color = palette.text,
    size: Dp = 46.dp, border: Boolean = false, badge: Boolean = false
) {
    Box(modifier = modifier.size(size)) {
        IconButton(
            onClick = onClick,
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(container)
                .then(if (border) Modifier.border(1.dp, palette.line, CircleShape) else Modifier)
        ) { Icon(icon, contentDescription, tint = tint, modifier = Modifier.size((size.value * 0.48f).dp)) }
        if (badge) Box(Modifier.align(Alignment.TopEnd).padding(5.dp).size(9.dp).clip(CircleShape).background(palette.warm))
    }
}

@Composable
fun MotivCard(
    modifier: Modifier = Modifier, palette: MotivPalette = LocalMotivPalette.current, color: Color = palette.surface,
    radius: Int = 24, border: Color? = palette.line, padding: PaddingValues = PaddingValues(18.dp), content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.clip(RoundedCornerShape(radius.dp)).background(color).then(if (border != null) Modifier.border(1.dp, border, RoundedCornerShape(radius.dp)) else Modifier).padding(padding), content = content)
}

@Composable
fun PrimaryButton(
    text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: ImageVector? = null,
    palette: MotivPalette = LocalMotivPalette.current, color: Color = palette.blue, contentColor: Color = Color.White,
    enabled: Boolean = true, small: Boolean = false, outlined: Boolean = false
) {
    val bg = if (enabled) (if (outlined) Color.Transparent else color) else palette.muted.copy(alpha = 0.25f)
    val fg = if (!enabled) palette.muted else if (outlined) palette.text else contentColor
    Row(
        modifier = modifier.clip(RoundedCornerShape(if (small) 14.dp else 18.dp)).background(bg)
            .then(if (outlined) Modifier.border(1.dp, palette.line, RoundedCornerShape(if (small) 14.dp else 18.dp)) else Modifier)
            .clickable(enabled = enabled, onClick = onClick).padding(horizontal = if (small) 12.dp else 18.dp, vertical = if (small) 8.dp else 13.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) { Icon(icon, null, tint = fg, modifier = Modifier.size(if (small) 16.dp else 19.dp)); Spacer(Modifier.width(7.dp)) }
        Text(text, color = fg, style = if (small) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
fun Pill(
    text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier,
    palette: MotivPalette = LocalMotivPalette.current, icon: ImageVector? = null
) {
    val bg by animateColorAsState(if (selected) palette.text else palette.surface, label = "pillBg")
    val fg by animateColorAsState(if (selected) palette.bg else palette.text, label = "pillFg")
    Row(
        modifier = modifier.clip(RoundedCornerShape(50)).background(bg).border(1.dp, if (selected) Color.Transparent else palette.line, RoundedCornerShape(50)).clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (icon != null) Icon(icon, null, tint = fg, modifier = Modifier.size(15.dp))
        Text(text, color = fg, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/**
 * Large custom slider: thick gradient track, elevated 30dp thumb, tick marks, value pill and
 * animated first-use gesture hint. The whole 54dp height is draggable; double-tap resets.
 */
@Composable
fun MotivSlider(
    value: Float, onValueChange: (Float) -> Unit, label: String, valueText: String, modifier: Modifier = Modifier,
    range: ClosedFloatingPointRange<Float> = 0f..100f, palette: MotivPalette = LocalMotivPalette.current,
    showHint: Boolean = false, onHintShown: () -> Unit = {}, resetValue: Float = 0f, haptics: Boolean = true,
    accent: Color = palette.blue, ticks: Int = 5
) {
    val haptic = LocalHapticFeedback.current
    val currentOnChange by androidx.compose.runtime.rememberUpdatedState(onValueChange)
    val currentOnHintShown by androidx.compose.runtime.rememberUpdatedState(onHintShown)
    val hintAnim = remember { Animatable(0f) }
    androidx.compose.runtime.LaunchedEffect(showHint) {
        if (showHint) {
            hintAnim.snapTo(0.22f)
            repeat(2) {
                hintAnim.animateTo(0.78f, tween(620, easing = FastOutSlowInEasing))
                hintAnim.animateTo(0.22f, tween(620, easing = FastOutSlowInEasing))
            }
            currentOnHintShown()
        }
    }
    val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(label, color = palette.text, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(valueText, color = palette.blue, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.clip(RoundedCornerShape(10.dp)).background(palette.blueWash).padding(horizontal = 9.dp, vertical = 4.dp))
        }
        Spacer(Modifier.height(2.dp))
        Box(
            Modifier.fillMaxWidth().height(48.dp).pointerInput(range, resetValue) {
                // Immediate tracking: no touch-slop delay, one single gesture detector. Updating on
                // DOWN makes the thumb land under the finger at once; moving events are consumed so
                // a parent vertical scroll cannot steal a horizontal slider drag.
                var lastTapAt = 0L
                var lastTapPos = Offset.Zero
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val fullWidth = size.width.toFloat()
                    val minV = range.start
                    val span = range.endInclusive - range.start
                    val padPx = fullWidth * 0.036f
                    fun applyX(x: Float) {
                        val f = ((x - padPx) / (fullWidth - padPx * 2f)).coerceIn(0f, 1f)
                        val raw = minV + f * span
                        val next = if (span <= 100.5f) raw.roundToInt().toFloat().coerceIn(range.start, range.endInclusive) else raw
                        currentOnChange(next)
                    }
                    applyX(down.position.x)
                    var moved = false
                    var last = down.position
                    while (true) {
                        val event = awaitPointerEvent()
                        val ch = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!ch.pressed) break
                        if ((ch.position - last).getDistance() > 0.4f) {
                            moved = true
                            last = ch.position
                            applyX(ch.position.x)
                            ch.consume()
                        }
                    }
                    if (!moved) {
                        val now = SystemClock.uptimeMillis()
                        if (now - lastTapAt in 20..340 && (down.position - lastTapPos).getDistance() < 48.dp.toPx()) {
                            if (haptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnChange(resetValue)
                            lastTapAt = 0L
                        } else {
                            lastTapAt = now
                            lastTapPos = down.position
                        }
                    }
                }
            }
        ) {
            Canvas(Modifier.fillMaxWidth().height(48.dp)) {
                val pad = 18.dp.toPx()
                val cy = size.height / 2f
                val w = size.width - pad * 2f
                drawRoundRect(color = palette.line.copy(alpha = if (palette.dark) 0.22f else 0.9f), topLeft = Offset(pad, cy - 3.5.dp.toPx()), size = Size(w, 7.dp.toPx()), cornerRadius = CornerRadius(4.dp.toPx()))
                val fw = w * fraction
                if (fw > 0.5f) {
                    drawRoundRect(brush = Brush.horizontalGradient(listOf(palette.blueDeep, accent, palette.warm.copy(alpha = 0.85f)).take(if (palette.dark) 3 else 2)), topLeft = Offset(pad, cy - 3.5.dp.toPx()), size = Size(fw.coerceAtLeast(4.dp.toPx()), 7.dp.toPx()), cornerRadius = CornerRadius(4.dp.toPx()))
                }
                for (i in 0 until ticks) {
                    val tx = pad + w * i / (ticks - 1f).coerceAtLeast(1f)
                    drawLine(if (i == 0 || i == ticks - 1) palette.muted.copy(alpha = 0.6f) else palette.muted.copy(alpha = 0.3f), Offset(tx, cy + 10.dp.toPx()), Offset(tx, cy + 13.dp.toPx()), strokeWidth = 1.5.dp.toPx(), cap = StrokeCap.Round)
                }
                val x = pad + w * fraction
                drawCircle(Color.Black.copy(alpha = if (palette.dark) 0.4f else 0.2f), radius = 16.dp.toPx(), center = Offset(x, cy + 2.5.dp.toPx()))
                drawCircle(palette.surfaceHigh, radius = 15.dp.toPx(), center = Offset(x, cy))
                drawCircle(palette.blue, radius = 15.dp.toPx(), center = Offset(x, cy), style = Stroke(width = 2.5.dp.toPx()))
                drawCircle(Color.White, radius = 8.dp.toPx(), center = Offset(x, cy))
                if (showHint) {
                    val hx = pad + w * hintAnim.value
                    drawCircle(palette.butter.copy(alpha = 0.35f), radius = 21.dp.toPx(), center = Offset(hx, cy))
                    drawCircle(palette.butter, radius = 6.dp.toPx(), center = Offset(hx, cy))
                    drawLine(palette.butter, Offset(hx - 24.dp.toPx(), cy), Offset(hx - 10.dp.toPx(), cy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(palette.butter, Offset(hx + 10.dp.toPx(), cy), Offset(hx + 24.dp.toPx(), cy), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                }
            }
        }
    }
}

private fun commitSlider(x: Float, fullWidth: Int, range: ClosedFloatingPointRange<Float>, onValueChange: (Float) -> Unit, haptic: androidx.compose.ui.hapticfeedback.HapticFeedback, haptics: Boolean) {
    val pad = fullWidth * 0.036f
    val f = ((x - pad) / (fullWidth - pad * 2f)).coerceIn(0f, 1f)
    val raw = range.start + f * (range.endInclusive - range.start)
    val newVal = if (range.endInclusive - range.start <= 100.5f) raw.roundToInt().toFloat().coerceIn(range.start, range.endInclusive) else raw
    onValueChange(newVal)
    if (haptics && (newVal.roundToInt() % 10 == 0)) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
}

/** Tiny checkerboard brush for showing PNG transparency. */
fun checkerboardBrush(colorA: Color = Color(0xFF25312A), colorB: Color = Color(0xFF1B251F)): Brush {
    val pixels = IntArray(32) { i -> val x = i % 8; val y = i / 8; val c = if ((x + y) % 2 == 0) colorA else colorB; android.graphics.Color.argb(255, (c.red * 255).roundToInt(), (c.green * 255).roundToInt(), (c.blue * 255).roundToInt()) }
    val bmp = android.graphics.Bitmap.createBitmap(pixels, 8, 8, android.graphics.Bitmap.Config.ARGB_8888)
    return ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

@Composable
fun SectionLabel(text: String, palette: MotivPalette = LocalMotivPalette.current, modifier: Modifier = Modifier) {
    Text(text.uppercase(), color = palette.muted, style = MaterialTheme.typography.labelSmall, letterSpacing = 1.4.sp, modifier = modifier.padding(top = 18.dp, bottom = 8.dp))
}

@Composable
fun PhotoImage(bitmap: android.graphics.Bitmap?, modifier: Modifier = Modifier, contentScale: ContentScale = ContentScale.Crop, alignment: Alignment = Alignment.Center) {
    if (bitmap != null && !bitmap.isRecycled) {
        Image(bitmap = bitmap.asImageBitmap(), contentDescription = null, modifier = modifier, contentScale = contentScale, alignment = alignment)
    }
}
