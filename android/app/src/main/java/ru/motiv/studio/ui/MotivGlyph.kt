package ru.motiv.studio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class Glyph {
    SPARK, LIGHT, TEXT, FRAME, EXPORT, BACK, CHECK, ADD, CLOSE, PHOTO, SHIELD, ARROW_RIGHT,
    FACE, STICKER, HOME, WORKS, UPDATE, DOWNLOAD, BRUSH, MAGIC
}

/** Original line-and-spark icon set; one stroke language across the app. */
@Composable
fun MotivGlyph(
    glyph: Glyph,
    color: Color,
    modifier: Modifier = Modifier,
    size: Dp = 24.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val stroke = Stroke(width = w * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        when (glyph) {
            Glyph.SPARK -> {
                val p = Path().apply {
                    moveTo(w * 0.5f, h * 0.08f)
                    quadraticTo(w * 0.58f, h * 0.4f, w * 0.92f, h * 0.5f)
                    quadraticTo(w * 0.58f, h * 0.6f, w * 0.5f, h * 0.92f)
                    quadraticTo(w * 0.42f, h * 0.6f, w * 0.08f, h * 0.5f)
                    quadraticTo(w * 0.42f, h * 0.4f, w * 0.5f, h * 0.08f)
                    close()
                }
                drawPath(p, color)
            }
            Glyph.LIGHT -> {
                drawCircle(color, radius = w * 0.19f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                for (i in 0 until 8) {
                    val angle = i * PI / 4.0
                    val inner = w * 0.32f
                    val outer = w * 0.44f
                    drawLine(
                        color = color,
                        start = Offset(w * 0.5f + cos(angle).toFloat() * inner, h * 0.5f + sin(angle).toFloat() * inner),
                        end = Offset(w * 0.5f + cos(angle).toFloat() * outer, h * 0.5f + sin(angle).toFloat() * outer),
                        strokeWidth = stroke.width,
                        cap = StrokeCap.Round
                    )
                }
            }
            Glyph.TEXT -> {
                drawLine(color, Offset(w * 0.2f, h * 0.25f), Offset(w * 0.8f, h * 0.25f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.5f, h * 0.25f), Offset(w * 0.5f, h * 0.8f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.35f, h * 0.8f), Offset(w * 0.65f, h * 0.8f), stroke.width, StrokeCap.Round)
            }
            Glyph.FRAME -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.16f, h * 0.2f),
                    size = Size(w * 0.68f, h * 0.6f),
                    cornerRadius = CornerRadius(w * 0.1f),
                    style = stroke
                )
                drawLine(color, Offset(w * 0.37f, h * 0.4f), Offset(w * 0.37f, h * 0.6f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.3f, h * 0.34f), Offset(w * 0.44f, h * 0.34f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.3f, h * 0.66f), Offset(w * 0.44f, h * 0.66f), stroke.width, StrokeCap.Round)
            }
            Glyph.EXPORT -> {
                drawLine(color, Offset(w * 0.5f, h * 0.12f), Offset(w * 0.5f, h * 0.62f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.32f, h * 0.45f), Offset(w * 0.5f, h * 0.63f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.68f, h * 0.45f), Offset(w * 0.5f, h * 0.63f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.2f, h * 0.72f), Offset(w * 0.2f, h * 0.86f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.2f, h * 0.86f), Offset(w * 0.8f, h * 0.86f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.8f, h * 0.86f), Offset(w * 0.8f, h * 0.72f), stroke.width, StrokeCap.Round)
            }
            Glyph.BACK -> {
                drawLine(color, Offset(w * 0.54f, h * 0.22f), Offset(w * 0.28f, h * 0.5f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.28f, h * 0.5f), Offset(w * 0.54f, h * 0.78f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.3f, h * 0.5f), Offset(w * 0.8f, h * 0.5f), stroke.width, StrokeCap.Round)
            }
            Glyph.CHECK -> {
                drawLine(color, Offset(w * 0.18f, h * 0.52f), Offset(w * 0.41f, h * 0.74f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.41f, h * 0.74f), Offset(w * 0.84f, h * 0.27f), stroke.width, StrokeCap.Round)
            }
            Glyph.ADD -> {
                drawLine(color, Offset(w * 0.5f, h * 0.2f), Offset(w * 0.5f, h * 0.8f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.2f, h * 0.5f), Offset(w * 0.8f, h * 0.5f), stroke.width, StrokeCap.Round)
            }
            Glyph.CLOSE -> {
                drawLine(color, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), stroke.width, StrokeCap.Round)
            }
            Glyph.PHOTO -> {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(w * 0.1f, h * 0.22f),
                    size = Size(w * 0.8f, h * 0.56f),
                    cornerRadius = CornerRadius(w * 0.14f),
                    style = stroke
                )
                drawCircle(color, radius = w * 0.08f, center = Offset(w * 0.67f, h * 0.38f))
                drawLine(color, Offset(w * 0.17f, h * 0.72f), Offset(w * 0.42f, h * 0.5f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.42f, h * 0.5f), Offset(w * 0.58f, h * 0.64f), stroke.width, StrokeCap.Round)
            }
            Glyph.SHIELD -> {
                val p = Path().apply {
                    moveTo(w * 0.5f, h * 0.1f)
                    lineTo(w * 0.82f, h * 0.24f)
                    lineTo(w * 0.82f, h * 0.5f)
                    quadraticTo(w * 0.8f, h * 0.78f, w * 0.5f, h * 0.92f)
                    quadraticTo(w * 0.2f, h * 0.78f, w * 0.18f, h * 0.5f)
                    lineTo(w * 0.18f, h * 0.24f)
                    close()
                }
                drawPath(p, color, style = stroke)
                drawLine(color, Offset(w * 0.36f, h * 0.5f), Offset(w * 0.47f, h * 0.61f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.47f, h * 0.61f), Offset(w * 0.66f, h * 0.4f), stroke.width, StrokeCap.Round)
            }
            Glyph.ARROW_RIGHT -> {
                drawLine(color, Offset(w * 0.16f, h * 0.5f), Offset(w * 0.82f, h * 0.5f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.58f, h * 0.26f), Offset(w * 0.84f, h * 0.5f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.58f, h * 0.74f), Offset(w * 0.84f, h * 0.5f), stroke.width, StrokeCap.Round)
            }
            Glyph.FACE -> {
                drawCircle(color, radius = w * 0.34f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
                drawCircle(color, radius = w * 0.045f, center = Offset(w * 0.38f, h * 0.43f))
                drawCircle(color, radius = w * 0.045f, center = Offset(w * 0.62f, h * 0.43f))
                val p = Path().apply { moveTo(w * 0.36f, h * 0.6f); quadraticTo(w * 0.5f, h * 0.76f, w * 0.64f, h * 0.6f) }
                drawPath(p, color, style = stroke)
            }
            Glyph.STICKER -> {
                drawRoundRect(color, Offset(w * 0.15f, h * 0.15f), Size(w * 0.7f, h * 0.7f), CornerRadius(w * 0.22f), style = stroke)
                drawCircle(color, radius = w * 0.05f, center = Offset(w * 0.37f, h * 0.42f))
                drawCircle(color, radius = w * 0.05f, center = Offset(w * 0.63f, h * 0.42f))
                val p = Path().apply { moveTo(w * 0.35f, h * 0.6f); quadraticTo(w * 0.5f, h * 0.72f, w * 0.65f, h * 0.6f) }
                drawPath(p, color, style = stroke)
            }
            Glyph.HOME -> {
                val p = Path().apply { moveTo(w * 0.12f, h * 0.5f); lineTo(w * 0.5f, h * 0.16f); lineTo(w * 0.88f, h * 0.5f); moveTo(w * 0.22f, h * 0.44f); lineTo(w * 0.22f, h * 0.84f); lineTo(w * 0.78f, h * 0.84f); lineTo(w * 0.78f, h * 0.44f) }
                drawPath(p, color, style = stroke)
            }
            Glyph.WORKS -> {
                drawRoundRect(color, Offset(w * 0.12f, h * 0.2f), Size(w * 0.76f, h * 0.64f), CornerRadius(w * 0.16f), style = stroke)
                drawCircle(color, radius = w * 0.085f, center = Offset(w * 0.68f, h * 0.38f))
                val p = Path().apply { moveTo(w * 0.18f, h * 0.72f); lineTo(w * 0.42f, h * 0.48f); lineTo(w * 0.58f, h * 0.64f); lineTo(w * 0.68f, h * 0.54f) }
                drawPath(p, color, style = stroke)
            }
            Glyph.UPDATE -> {
                drawArc(color, startAngle = -65f, sweepAngle = 285f, useCenter = false, topLeft = Offset(w * 0.16f, h * 0.16f), size = Size(w * 0.68f, h * 0.68f), style = stroke)
                drawLine(color, Offset(w * 0.78f, h * 0.16f), Offset(w * 0.8f, h * 0.4f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.8f, h * 0.38f), Offset(w * 0.58f, h * 0.32f), stroke.width, StrokeCap.Round)
            }
            Glyph.DOWNLOAD -> {
                drawLine(color, Offset(w * 0.5f, h * 0.14f), Offset(w * 0.5f, h * 0.66f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.3f, h * 0.46f), Offset(w * 0.5f, h * 0.67f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.7f, h * 0.46f), Offset(w * 0.5f, h * 0.67f), stroke.width, StrokeCap.Round)
                drawLine(color, Offset(w * 0.2f, h * 0.86f), Offset(w * 0.8f, h * 0.86f), stroke.width, StrokeCap.Round)
            }
            Glyph.BRUSH -> {
                drawLine(color, Offset(w * 0.76f, h * 0.18f), Offset(w * 0.46f, h * 0.55f), stroke.width, StrokeCap.Round)
                drawRoundRect(color, Offset(w * 0.2f, h * 0.56f), Size(w * 0.28f, h * 0.25f), CornerRadius(w * 0.08f), style = stroke)
            }
            Glyph.MAGIC -> {
                drawLine(color, Offset(w * 0.16f, h * 0.82f), Offset(w * 0.6f, h * 0.38f), stroke.width, StrokeCap.Round)
                drawCircle(color, radius = w * 0.06f, center = Offset(w * 0.76f, h * 0.22f))
                drawLine(color, Offset(w * 0.76f, h * 0.1f), Offset(w * 0.76f, h * 0.34f), stroke.width * 0.7f, StrokeCap.Round)
                drawLine(color, Offset(w * 0.64f, h * 0.22f), Offset(w * 0.88f, h * 0.22f), stroke.width * 0.7f, StrokeCap.Round)
                drawLine(color, Offset(w * 0.72f, h * 0.7f), Offset(w * 0.88f, h * 0.7f), stroke.width * 0.75f, StrokeCap.Round)
            }
        }
    }
}
