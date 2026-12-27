package ru.motiv.studio.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import ru.motiv.studio.model.Adjustments
import ru.motiv.studio.model.EditorPreset
import ru.motiv.studio.model.EffectSettings
import ru.motiv.studio.model.RetouchSettings
import ru.motiv.studio.model.StickerKind
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Pixel-independent look shared by preview and export.
 * Values mirror the web presets closely enough that a project reads the same on both platforms.
 */
data class Look(
    val brightness: Float = 1f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val fade: Float = 0f,
    val vignette: Float = 0f
)

object PhotoRenderer {
    private val presets: Map<EditorPreset, Look> = mapOf(
        EditorPreset.ORIGINAL to Look(),
        EditorPreset.MORNING to Look(brightness = 1.07f, contrast = 1.02f, saturation = 1.12f, warmth = 10f, fade = 4f),
        EditorPreset.GOLD to Look(brightness = 1.04f, contrast = 1.06f, saturation = 1.22f, warmth = 24f, vignette = 12f),
        EditorPreset.FILM to Look(brightness = 0.99f, contrast = 1.10f, saturation = 0.86f, warmth = 8f, fade = 10f, vignette = 22f),
        EditorPreset.MONO to Look(brightness = 1.02f, contrast = 1.16f, saturation = 0f, vignette = 10f),
        EditorPreset.COOL to Look(brightness = 1.01f, contrast = 1.04f, saturation = 0.9f, warmth = -26f, fade = 5f),
        EditorPreset.NEON to Look(brightness = 0.98f, contrast = 1.18f, saturation = 1.55f, warmth = -6f, vignette = 16f),
        EditorPreset.DREAM to Look(brightness = 1.10f, contrast = 0.9f, saturation = 0.9f, warmth = 10f, fade = 22f),
        EditorPreset.CLEAN to Look(brightness = 1.03f, contrast = 1.05f, saturation = 0.95f, warmth = -3f)
    )

    fun lookFor(preset: EditorPreset, adjustments: Adjustments): Look {
        val base = presets[preset] ?: Look()
        return base.copy(
            brightness = max(0.25f, base.brightness + adjustments.exposure / 100f),
            contrast = max(0.25f, base.contrast + adjustments.contrast / 100f),
            saturation = max(0f, base.saturation + adjustments.saturation / 100f),
            warmth = (base.warmth + adjustments.warmth).coerceIn(-100f, 100f)
        )
    }

    fun buildColorMatrix(look: Look): ColorMatrix {
        val saturation = ColorMatrix().apply { setSaturation(look.saturation) }
        val c = look.contrast
        val offset = (1f - c) * 127.5f + (look.brightness - 1f) * 255f
        val contrast = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, offset,
                0f, c, 0f, 0f, offset,
                0f, 0f, c, 0f, offset,
                0f, 0f, 0f, 1f, 0f
            )
        )
        saturation.postConcat(contrast)
        return saturation
    }

    /**
     * Renders a square-pixel crop with the selected look and optional caption badge.
     * Pass maxDimension for a fast preview; pass null for a full-resolution export.
     */
    fun render(
        source: Bitmap,
        preset: EditorPreset,
        adjustments: Adjustments,
        captionEnabled: Boolean,
        caption: String,
        aspect: Float?,
        maxDimension: Int? = 1080,
        retouch: RetouchSettings = RetouchSettings(),
        effects: EffectSettings = EffectSettings(),
        geometry: FaceGeometry? = null,
        sticker: StickerKind? = null
    ): Bitmap {
        var workingSource: Bitmap = source
        var ownedInput: Bitmap? = null
        var ownedProcessed: Bitmap? = null
        if (PortraitPipeline.hasActive(retouch, effects)) {
            val cap = if (maxDimension != null) (maxDimension * 1.2f).roundToInt() else max(source.width, source.height)
            if (max(source.width, source.height) > cap) {
                val scale = cap.toFloat() / max(source.width, source.height)
                val scaled = Bitmap.createScaledBitmap(source, max(1, (source.width * scale).roundToInt()), max(1, (source.height * scale).roundToInt()), true)
                if (scaled !== source) { ownedInput = scaled; workingSource = scaled }
            }
            val processed = PortraitPipeline.apply(workingSource, geometry, retouch, effects)
            if (processed != null) { ownedProcessed = processed; workingSource = processed }
        }
        try {
            return renderInternal(workingSource, preset, adjustments, captionEnabled, caption, aspect, maxDimension, sticker)
        } finally {
            ownedProcessed?.recycle()
            ownedInput?.recycle()
        }
    }

    private fun renderInternal(
        source: Bitmap,
        preset: EditorPreset,
        adjustments: Adjustments,
        captionEnabled: Boolean,
        caption: String,
        aspect: Float?,
        maxDimension: Int?,
        sticker: StickerKind?
    ): Bitmap {
        val look = lookFor(preset, adjustments)
        var srcX = 0f
        var srcY = 0f
        var srcW = source.width.toFloat()
        var srcH = source.height.toFloat()

        if (aspect != null && aspect > 0f) {
            if (srcW / srcH > aspect) {
                val newW = srcH * aspect
                srcX = (srcW - newW) / 2f
                srcW = newW
            } else {
                val newH = srcW / aspect
                srcY = (srcH - newH) / 2f
                srcH = newH
            }
        }

        var outW = srcW.roundToInt().coerceAtLeast(1)
        var outH = srcH.roundToInt().coerceAtLeast(1)
        if (maxDimension != null) {
            val longest = max(outW, outH)
            if (longest > maxDimension) {
                val scale = maxDimension.toFloat() / longest
                outW = (outW * scale).roundToInt().coerceAtLeast(1)
                outH = (outH * scale).roundToInt().coerceAtLeast(1)
            }
        }

        val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(buildColorMatrix(look))
        canvas.drawBitmap(
            source,
            Rect(
                srcX.roundToInt().coerceIn(0, source.width),
                srcY.roundToInt().coerceIn(0, source.height),
                (srcX + srcW).roundToInt().coerceIn(0, source.width),
                (srcY + srcH).roundToInt().coerceIn(0, source.height)
            ),
            RectF(0f, 0f, outW.toFloat(), outH.toFloat()),
            paint
        )
        paint.colorFilter = null

        // Warm or cool veil. SRC_OVER with restrained alpha keeps it predictable on every GPU.
        if (abs(look.warmth) > 0.1f) {
            val alpha = (abs(look.warmth) / 100f * 36f).roundToInt().coerceIn(0, 40)
            val color = if (look.warmth > 0) Color.rgb(255, 138, 61) else Color.rgb(63, 124, 255)
            canvas.drawColor(Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)))
        }
        if (look.fade > 0f) {
            val alpha = (look.fade / 100f * 54f).roundToInt().coerceIn(0, 60)
            canvas.drawColor(Color.argb(alpha, 245, 235, 219))
        }
        if (look.vignette > 0f) {
            val radius = max(outW, outH) * 0.74f
            val gradient = RadialGradient(
                outW / 2f,
                outH / 2f,
                radius,
                intArrayOf(Color.TRANSPARENT, Color.argb(0, 5, 7, 12), Color.argb((look.vignette / 100f * 190f).roundToInt(), 5, 7, 12)),
                floatArrayOf(0f, 0.65f, 1f),
                Shader.TileMode.CLAMP
            )
            paint.shader = gradient
            canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), paint)
            paint.shader = null
        }

        if (captionEnabled && caption.isNotBlank()) {
            drawCaption(canvas, caption.trim(), outW.toFloat(), outH.toFloat())
        }
        if (sticker != null) drawSticker(canvas, sticker, outW.toFloat(), outH.toFloat())
        return result
    }

    private fun drawSticker(canvas: Canvas, sticker: StickerKind, width: Float, height: Float) {
        val unit = min(width, height)
        val cx = width * 0.82f
        val cy = height * 0.19f
        val radius = unit * 0.085f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        when (sticker) {
            StickerKind.SPARK -> {
                paint.color = Color.rgb(247, 231, 122)
                val path = android.graphics.Path().apply {
                    moveTo(cx, cy - radius)
                    quadTo(cx + radius * 0.16f, cy - radius * 0.16f, cx + radius, cy)
                    quadTo(cx + radius * 0.16f, cy + radius * 0.16f, cx, cy + radius)
                    quadTo(cx - radius * 0.16f, cy + radius * 0.16f, cx - radius, cy)
                    quadTo(cx - radius * 0.16f, cy - radius * 0.16f, cx, cy - radius)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            StickerKind.HEART -> {
                paint.color = Color.rgb(255, 106, 61)
                val path = android.graphics.Path().apply {
                    moveTo(cx, cy + radius * 0.86f)
                    cubicTo(cx - radius * 1.32f, cy + radius * 0.04f, cx - radius * 0.92f, cy - radius * 0.94f, cx, cy - radius * 0.28f)
                    cubicTo(cx + radius * 0.92f, cy - radius * 0.94f, cx + radius * 1.32f, cy + radius * 0.04f, cx, cy + radius * 0.86f)
                    close()
                }
                canvas.drawPath(path, paint)
            }
            StickerKind.STAR -> {
                paint.color = Color.rgb(247, 231, 122)
                val path = android.graphics.Path().apply {
                    for (i in 0 until 10) {
                        val a = -Math.PI / 2 + i * Math.PI / 5
                        val rr = if (i % 2 == 0) radius else radius * 0.46f
                        val x = cx + cos(a).toFloat() * rr
                        val y = cy + sin(a).toFloat() * rr
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }
                canvas.drawPath(path, paint)
            }
            StickerKind.TAPE -> {
                paint.color = Color.argb(230, 243, 232, 201)
                canvas.save(); canvas.rotate(-9f, cx, cy)
                canvas.drawRoundRect(RectF(cx - radius * 1.45f, cy - radius * 0.42f, cx + radius * 1.45f, cy + radius * 0.42f), radius * 0.12f, radius * 0.12f, paint)
                canvas.restore()
            }
            StickerKind.BUBBLE -> {
                paint.color = Color.rgb(47, 73, 245)
                canvas.drawRoundRect(RectF(cx - radius * 1.3f, cy - radius * 0.72f, cx + radius * 1.3f, cy + radius * 0.62f), radius * 0.62f, radius * 0.62f, paint)
                canvas.drawRoundRect(RectF(cx - radius * 0.2f, cy + radius * 0.4f, cx + radius * 0.3f, cy + radius * 1.06f), radius * 0.1f, radius * 0.1f, paint)
            }
        }
    }

    private fun drawCaption(canvas: Canvas, caption: String, width: Float, height: Float) {
        val minSide = min(width, height)
        var textSize = minSide * 0.07f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create("sans-serif-black", Typeface.BOLD)
            color = Color.rgb(17, 26, 22)
            textAlign = Paint.Align.CENTER
            letterSpacing = -0.03f
        }
        paint.textSize = textSize
        val maxTextWidth = width * 0.82f
        val measured = paint.measureText(caption)
        if (measured > maxTextWidth) {
            textSize *= maxTextWidth / measured
            paint.textSize = textSize
        }
        val textWidth = paint.measureText(caption)
        val padX = textSize * 0.48f
        val padY = textSize * 0.34f
        val badgeW = textWidth + padX * 2f
        val badgeH = textSize + padY * 2f
        val cx = width / 2f
        val cy = height * 0.845f
        val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(247, 231, 122) }
        val rect = RectF(cx - badgeW / 2f, cy - badgeH / 2f, cx + badgeW / 2f, cy + badgeH / 2f)
        canvas.drawRoundRect(rect, textSize * 0.42f, textSize * 0.42f, bg)
        val metrics = paint.fontMetrics
        val baseline = cy - (metrics.ascent + metrics.descent) / 2f
        canvas.drawText(caption, cx, baseline, paint)
    }
}
