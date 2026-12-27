package ru.motiv.studio.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import ru.motiv.studio.model.Adjustments
import ru.motiv.studio.model.CropTransform
import ru.motiv.studio.model.EditorPreset
import ru.motiv.studio.model.EffectSettings
import ru.motiv.studio.model.LayerFont
import ru.motiv.studio.model.LayerKind
import ru.motiv.studio.model.OverlayLayer
import ru.motiv.studio.model.RetouchSettings
import ru.motiv.studio.model.StickerKind
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * Pixel-independent look shared by preview and export.
 */
data class Look(
    val brightness: Float = 1f,
    val contrast: Float = 1f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val fade: Float = 0f,
    val vignette: Float = 0f,
    val grain: Float = 0f
)

object PhotoRenderer {
    private val presets: Map<EditorPreset, Look> = mapOf(
        EditorPreset.ORIGINAL to Look(),
        EditorPreset.MORNING to Look(brightness = 1.07f, contrast = 1.02f, saturation = 1.12f, warmth = 10f, fade = 4f),
        EditorPreset.GOLD to Look(brightness = 1.04f, contrast = 1.06f, saturation = 1.22f, warmth = 24f, vignette = 12f),
        EditorPreset.FILM to Look(brightness = 0.99f, contrast = 1.10f, saturation = 0.86f, warmth = 8f, fade = 10f, vignette = 22f, grain = 12f),
        EditorPreset.MONO to Look(brightness = 1.02f, contrast = 1.16f, saturation = 0f, vignette = 10f),
        EditorPreset.COOL to Look(brightness = 1.01f, contrast = 1.04f, saturation = 0.9f, warmth = -26f, fade = 5f),
        EditorPreset.NEON to Look(brightness = 0.98f, contrast = 1.18f, saturation = 1.55f, warmth = -6f, vignette = 16f),
        EditorPreset.DREAM to Look(brightness = 1.10f, contrast = 0.9f, saturation = 0.9f, warmth = 10f, fade = 22f),
        EditorPreset.CLEAN to Look(brightness = 1.03f, contrast = 1.05f, saturation = 0.95f, warmth = -3f),
        EditorPreset.FOG to Look(brightness = 1.04f, contrast = 0.88f, saturation = 0.78f, warmth = -8f, fade = 16f),
        EditorPreset.WARM_FILM to Look(brightness = 1.02f, contrast = 1.04f, saturation = 1.04f, warmth = 18f, fade = 8f, grain = 15f, vignette = 10f),
        EditorPreset.EDITORIAL to Look(brightness = 1.02f, contrast = 1.13f, saturation = 0.8f, warmth = -14f, fade = 2f),
        EditorPreset.PEACH to Look(brightness = 1.07f, contrast = 0.94f, saturation = 1.08f, warmth = 16f, fade = 14f),
        EditorPreset.GRAPHITE to Look(brightness = 0.95f, contrast = 1.22f, saturation = 0.45f, warmth = -4f, vignette = 20f, grain = 8f),
        EditorPreset.LEMONADE to Look(brightness = 1.1f, contrast = 0.96f, saturation = 1.28f, warmth = 12f, fade = 5f)
    )

    fun lookFor(preset: EditorPreset, adjustments: Adjustments): Look {
        val base = presets[preset] ?: Look()
        return base.copy(
            brightness = max(0.25f, base.brightness + (adjustments.exposure - adjustments.fade * 0.12f) / 100f),
            contrast = max(0.25f, base.contrast + adjustments.contrast / 100f),
            saturation = max(0f, base.saturation + adjustments.saturation / 100f),
            warmth = (base.warmth + adjustments.warmth).coerceIn(-100f, 100f),
            fade = (base.fade + adjustments.fade).coerceIn(0f, 100f),
            vignette = (base.vignette + adjustments.vignette).coerceIn(0f, 100f),
            grain = (base.grain + adjustments.grain).coerceIn(0f, 100f)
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
     * Renders the current document. Preview, save-thumbnail and export all run this same code.
     * `retouch`/`effects` are applied on the original source before the free crop; editable layers are
     * drawn in full source coordinates and then cropped/straightened, so the export matches the preview.
     */
    fun render(
        source: Bitmap,
        preset: EditorPreset,
        adjustments: Adjustments,
        layers: List<OverlayLayer> = emptyList(),
        crop: CropTransform = CropTransform.FULL,
        maxDimension: Int? = 1080,
        retouch: RetouchSettings = RetouchSettings(),
        effects: EffectSettings = EffectSettings(),
        geometry: FaceGeometry? = null
    ): Bitmap {
        val safeCrop = crop.normalized()
        val look = lookFor(preset, adjustments)
        var working: Bitmap = source
        var ownedInput: Bitmap? = null
        var ownedProcessed: Bitmap? = null
        var styled: Bitmap? = null

        val needsPixelPass = PortraitPipeline.hasActive(retouch, effects) || adjustments.sharpness > 0 || adjustments.denoise > 0
        if (needsPixelPass) {
            val cap = if (maxDimension != null) (maxDimension * 1.25f).roundToInt() else max(source.width, source.height)
            if (max(source.width, source.height) > cap) {
                val f = cap.toFloat() / max(source.width, source.height)
                val scaled = Bitmap.createScaledBitmap(source, max(1, (source.width * f).roundToInt()), max(1, (source.height * f).roundToInt()), true)
                if (scaled !== source) { ownedInput = scaled; working = scaled }
            }
            if (PortraitPipeline.hasActive(retouch, effects)) {
                val processed = runCatching { PortraitPipeline.apply(working, geometry, retouch, effects) }.getOrNull()
                if (processed != null) {
                    ownedProcessed?.recycle()
                    ownedProcessed = processed
                    working = processed
                }
            }
            if (adjustments.sharpness > 0 || adjustments.denoise > 0) {
                val detailed = DetailEnhancer.apply(working, adjustments.sharpness, adjustments.denoise)
                if (detailed !== null && detailed !== working) {
                    if (ownedProcessed != null && ownedProcessed !== detailed) ownedProcessed.recycle()
                    ownedProcessed = detailed
                    working = detailed
                }
            }
        }

        try {
            // 1. Full-size styled source (color look + layers). Layers stay crisp because the color
            //    matrix is applied before they are drawn.
            styled = Bitmap.createBitmap(working.width, working.height, Bitmap.Config.ARGB_8888)
            val styledCanvas = Canvas(styled)
            val colorPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            colorPaint.colorFilter = ColorMatrixColorFilter(buildColorMatrix(look))
            styledCanvas.drawBitmap(working, 0f, 0f, colorPaint)
            colorPaint.colorFilter = null
            for (layer in layers) if (layer.visible) drawLayer(styledCanvas, layer, styled.width.toFloat(), styled.height.toFloat())

            // 2. Free crop + straighten. Auto-zoom guarantees that the rotated cropped content fills
            //    the whole output frame without empty corners.
            val sw = (safeCrop.width * styled.width).coerceAtLeast(2f)
            val sh = (safeCrop.height * styled.height).coerceAtLeast(2f)
            var f = 1f
            if (maxDimension != null) {
                val longest = max(sw, sh)
                if (longest > maxDimension) f = maxDimension / longest
            }
            val outW = (sw * f).roundToInt().coerceAtLeast(1)
            val outH = (sh * f).roundToInt().coerceAtLeast(1)
            val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(result)
            val drawPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            val sourceRect = Rect(
                (safeCrop.left * styled.width).roundToInt().coerceIn(0, styled.width - 1),
                (safeCrop.top * styled.height).roundToInt().coerceIn(0, styled.height - 1),
                (safeCrop.right * styled.width).roundToInt().coerceIn(1, styled.width),
                (safeCrop.bottom * styled.height).roundToInt().coerceIn(1, styled.height)
            )
            val angleRad = Math.toRadians(safeCrop.angle.toDouble())
            val c = abs(cos(angleRad)).toFloat()
            val s = abs(sin(angleRad)).toFloat()
            val aspect = sw / sh
            val autoZoom = max(c + s / aspect, s * aspect + c)
            val q = f * autoZoom
            canvas.save()
            canvas.translate(outW / 2f, outH / 2f)
            canvas.rotate(safeCrop.angle)
            canvas.scale(q, q)
            canvas.translate(-sw / 2f, -sh / 2f)
            canvas.drawBitmap(styled, sourceRect, RectF(0f, 0f, sw, sh), drawPaint)
            canvas.restore()

            // 3. Output-only look overlays: warm/cool veil, fade, vignette, film grain.
            drawVeil(canvas, look, outW.toFloat(), outH.toFloat())
            drawVignette(canvas, look.vignette, outW, outH)
            drawGrain(canvas, look.grain, outW, outH)
            return result
        } finally {
            styled?.recycle()
            ownedProcessed?.recycle()
            ownedInput?.recycle()
        }
    }

    private fun drawVeil(canvas: Canvas, look: Look, w: Float, h: Float) {
        if (abs(look.warmth) > 0.1f) {
            val alpha = (abs(look.warmth) / 100f * 36f).roundToInt().coerceIn(0, 40)
            val color = if (look.warmth > 0) Color.rgb(255, 138, 61) else Color.rgb(63, 124, 255)
            canvas.drawColor(Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color)))
        }
        if (look.fade > 0f) {
            val alpha = (look.fade / 100f * 54f).roundToInt().coerceIn(0, 60)
            canvas.drawColor(Color.argb(alpha, 245, 235, 219))
        }
    }

    private fun drawVignette(canvas: Canvas, raw: Float, outW: Int, outH: Int) {
        if (raw <= 0f) return
        val radius = max(outW, outH) * 0.74f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = RadialGradient(
            outW / 2f, outH / 2f, radius,
            intArrayOf(Color.TRANSPARENT, Color.argb(0, 5, 7, 12), Color.argb((raw / 100f * 190f).roundToInt().coerceIn(0, 210), 5, 7, 12)),
            floatArrayOf(0f, 0.65f, 1f), Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), paint)
    }

    private fun drawGrain(canvas: Canvas, raw: Float, outW: Int, outH: Int) {
        if (raw <= 0f) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val random = Random(73)
        val density = (raw / 100f * 0.18f).coerceIn(0f, 0.2f)
        val step = max(2, min(outW, outH) / 420)
        var y = 0
        while (y < outH) {
            var x = 0
            while (x < outW) {
                val light = random.nextBoolean()
                paint.color = if (light) Color.argb((random.nextFloat() * density * 255).toInt(), 255, 255, 255)
                else Color.argb((random.nextFloat() * density * 255).toInt(), 0, 0, 0)
                canvas.drawRect(x.toFloat(), y.toFloat(), (x + step).toFloat(), (y + step).toFloat(), paint)
                x += step
            }
            y += step
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Editable layers: text and original vector stickers
    // ---------------------------------------------------------------------------------------------

    private fun drawLayer(canvas: Canvas, layer: OverlayLayer, width: Float, height: Float) {
        val unit = min(width, height)
        canvas.save()
        canvas.translate(layer.x * width, layer.y * height)
        if (layer.rotation != 0f) canvas.rotate(layer.rotation)
        if (layer.kind == LayerKind.STICKER) {
            drawSticker(canvas, layer.sticker, 0f, 0f, max(4f, layer.fontSize * 0.5f * unit), layer.color, layer.opacity)
        } else if (layer.kind == LayerKind.TEXT) {
            drawTextLayer(canvas, layer, width, height, unit)
        }
        canvas.restore()
    }

    private fun typefaceFor(font: LayerFont, bold: Boolean): Typeface {
        val base = when (font) {
            LayerFont.SANS -> Typeface.create("sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            LayerFont.SERIF -> Typeface.create("serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            LayerFont.DISPLAY -> Typeface.create("sans-serif-black", Typeface.BOLD)
            LayerFont.MONO -> Typeface.create("monospace", if (bold) Typeface.BOLD else Typeface.NORMAL)
            LayerFont.CONDENSED -> Typeface.create("sans-serif-condensed", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
        return base
    }

    private fun drawTextLayer(canvas: Canvas, layer: OverlayLayer, width: Float, height: Float, unit: Float) {
        val text = layer.text.trim().ifBlank { " " }
        val lines = text.split('\n').ifEmpty { listOf(" ") }
        var textSize = max(8f, layer.fontSize * unit)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
            typeface = typefaceFor(layer.font, layer.bold)
            color = layer.color
            textAlign = Paint.Align.CENTER
            alpha = (layer.opacity.coerceIn(0f, 1f) * 255).toInt()
            if (layer.shadow) {
                setShadowLayer(textSize * 0.06f, 0f, textSize * 0.04f, Color.argb((alpha * 0.52f).toInt(), 0, 0, 0))
            }
            this.textSize = textSize
        }
        val maxLineWidth = lines.maxOf { paint.measureText(it) }
        val maxAllowed = width * 0.86f
        if (maxLineWidth > maxAllowed && maxLineWidth > 0f) {
            textSize *= maxAllowed / maxLineWidth
            paint.textSize = textSize
            if (layer.shadow) paint.setShadowLayer(textSize * 0.06f, 0f, textSize * 0.04f, Color.argb((layer.opacity.coerceIn(0f, 1f) * 132f).toInt(), 0, 0, 0))
        }
        val lineHeight = textSize * 1.14f
        val metrics = paint.fontMetrics
        val totalH = (lines.size - 1) * lineHeight + (metrics.descent - metrics.ascent)
        if (layer.badge) {
            val maxW = lines.maxOf { paint.measureText(it) }
            val padX = textSize * 0.5f
            val padY = textSize * 0.34f
            val rect = RectF(-maxW / 2f - padX, -totalH / 2f - padY, maxW / 2f + padX, totalH / 2f + padY)
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = layer.bgColor
                alpha = (layer.opacity.coerceIn(0f, 1f) * 255).toInt()
            }
            canvas.drawRoundRect(rect, textSize * 0.42f, textSize * 0.42f, bg)
        }
        var baseline = -totalH / 2f - metrics.ascent
        for (line in lines) {
            canvas.drawText(line, 0f, baseline, paint)
            baseline += lineHeight
        }
    }

    /** Draws an original vector sticker centred at (cx, cy) with radius. Color is supplied by the layer. */
    fun drawSticker(canvas: Canvas, kind: StickerKind, cx: Float, cy: Float, radius: Float, color: Int, opacity: Float = 1f) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
            alpha = (opacity.coerceIn(0f, 1f) * 255).toInt()
        }
        val ink = Color.argb(paint.alpha, Color.red(color), Color.green(color), Color.blue(color))
        val r = radius.coerceAtLeast(2f)
        val p = Path()
        when (kind) {
            StickerKind.SPARK -> {
                p.moveTo(cx, cy - r)
                p.quadTo(cx + r * 0.16f, cy - r * 0.16f, cx + r, cy)
                p.quadTo(cx + r * 0.16f, cy + r * 0.16f, cx, cy + r)
                p.quadTo(cx - r * 0.16f, cy + r * 0.16f, cx - r, cy)
                p.quadTo(cx - r * 0.16f, cy - r * 0.16f, cx, cy - r); p.close()
                canvas.drawPath(p, paint)
            }
            StickerKind.HEART -> {
                p.moveTo(cx, cy + r * 0.86f)
                p.cubicTo(cx - r * 1.32f, cy + r * 0.04f, cx - r * 0.92f, cy - r * 0.94f, cx, cy - r * 0.28f)
                p.cubicTo(cx + r * 0.92f, cy - r * 0.94f, cx + r * 1.32f, cy + r * 0.04f, cx, cy + r * 0.86f); p.close()
                canvas.drawPath(p, paint)
            }
            StickerKind.STAR, StickerKind.SUN, StickerKind.FLOWER -> {
                val points = if (kind == StickerKind.SUN) 16 else if (kind == StickerKind.FLOWER) 12 else 10
                for (i in 0 until points) {
                    val a = -Math.PI / 2 + i * Math.PI * 2 / points
                    val rr = when {
                        kind == StickerKind.FLOWER -> if (i % 2 == 0) r else r * 0.48f
                        kind == StickerKind.SUN -> if (i % 2 == 0) r else r * 0.7f
                        else -> if (i % 2 == 0) r else r * 0.46f
                    }
                    val x = cx + cos(a).toFloat() * rr
                    val y = cy + sin(a).toFloat() * rr
                    if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                }
                p.close(); canvas.drawPath(p, paint)
                if (kind != StickerKind.STAR) {
                    paint.color = Color.rgb(47, 73, 245); canvas.drawCircle(cx, cy, r * 0.26f, paint)
                }
            }
            StickerKind.TAPE -> {
                canvas.save(); canvas.rotate(-9f, cx, cy)
                canvas.drawRoundRect(RectF(cx - r * 1.45f, cy - r * 0.42f, cx + r * 1.45f, cy + r * 0.42f), r * 0.12f, r * 0.12f, paint)
                canvas.restore()
            }
            StickerKind.BUBBLE, StickerKind.NOTE -> {
                canvas.drawRoundRect(RectF(cx - r * 1.15f, cy - r * 0.84f, cx + r * 1.15f, cy + r * 0.6f), r * 0.3f, r * 0.3f, paint)
                if (kind == StickerKind.BUBBLE) {
                    val tail = Path().apply { moveTo(cx - r * 0.5f, cy + r * 0.5f); lineTo(cx - r * 0.72f, cy + r * 1.06f); lineTo(cx - r * 0.05f, cy + r * 0.54f); close() }
                    canvas.drawPath(tail, paint)
                    paint.color = Color.rgb(255, 255, 255); canvas.drawCircle(cx - r * 0.4f, cy - r * 0.12f, r * 0.1f, paint); canvas.drawCircle(cx, cy - r * 0.12f, r * 0.1f, paint); canvas.drawCircle(cx + r * 0.4f, cy - r * 0.12f, r * 0.1f, paint)
                } else {
                    paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.1f; paint.strokeCap = Paint.Cap.ROUND; paint.color = Color.rgb(17, 26, 22)
                    canvas.drawLine(cx - r * 0.65f, cy - r * 0.25f, cx + r * 0.55f, cy - r * 0.25f, paint)
                    canvas.drawLine(cx - r * 0.65f, cy + r * 0.08f, cx + r * 0.25f, cy + r * 0.08f, paint)
                    paint.style = Paint.Style.FILL
                }
            }
            StickerKind.LEAF -> {
                canvas.save(); canvas.rotate(-32f, cx, cy)
                p.moveTo(cx, cy + r * 0.92f); p.cubicTo(cx - r * 1.15f, cy + r * 0.1f, cx - r * 0.72f, cy - r * 0.9f, cx, cy - r); p.cubicTo(cx + r * 0.85f, cy - r * 0.5f, cx + r * 1.0f, cy + r * 0.55f, cx, cy + r * 0.92f); p.close(); canvas.drawPath(p, paint)
                paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.08f; paint.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(cx, cy + r * 0.8f, cx, cy - r * 0.75f, paint); canvas.restore()
            }
            StickerKind.WAVE -> {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.22f; paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
                for (k in 0..1) {
                    val yy = cy + (k - 0.5f) * r * 0.7f
                    p.moveTo(cx - r * 1.15f, yy); p.cubicTo(cx - r * 0.6f, yy - r * 0.65f, cx - r * 0.2f, yy + r * 0.65f, cx + r * 0.25f, yy); p.cubicTo(cx + r * 0.6f, yy - r * 0.5f, cx + r * 0.85f, yy - r * 0.1f, cx + r * 1.15f, yy); canvas.drawPath(p, paint)
                }
            }
            StickerKind.LEMON -> {
                canvas.save(); canvas.rotate(-18f, cx, cy); canvas.drawOval(RectF(cx - r, cy - r * 0.68f, cx + r, cy + r * 0.68f), paint); canvas.restore()
                paint.color = Color.rgb(47, 115, 86); canvas.save(); canvas.rotate(22f, cx, cy); canvas.drawOval(RectF(cx + r * 0.35f, cy - r * 0.95f, cx + r * 1.05f, cy - r * 0.55f), paint); canvas.restore()
            }
            StickerKind.CUP -> {
                p.moveTo(cx - r * 0.62f, cy - r * 0.55f); p.lineTo(cx + r * 0.62f, cy - r * 0.55f); p.lineTo(cx + r * 0.42f, cy + r * 0.85f); p.lineTo(cx - r * 0.42f, cy + r * 0.85f); p.close(); canvas.drawPath(p, paint)
                paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.16f; paint.strokeCap = Paint.Cap.ROUND; canvas.drawLine(cx + r * 0.1f, cy - r * 0.5f, cx + r * 0.48f, cy - r * 1.15f, paint)
                canvas.drawRoundRect(RectF(cx - r * 0.7f, cy - r * 0.7f, cx + r * 0.7f, cy - r * 0.5f), r * 0.08f, r * 0.08f, paint); paint.style = Paint.Style.FILL
            }
            StickerKind.BEAN -> {
                canvas.save(); canvas.rotate(-28f, cx, cy); canvas.drawOval(RectF(cx - r * 0.72f, cy - r, cx + r * 0.72f, cy + r), paint)
                paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.14f; paint.strokeCap = Paint.Cap.ROUND; paint.color = Color.rgb(59, 36, 26)
                p.moveTo(cx, cy - r * 0.72f); p.cubicTo(cx - r * 0.4f, cy - r * 0.25f, cx + r * 0.4f, cy + r * 0.25f, cx, cy + r * 0.72f); canvas.drawPath(p, paint); canvas.restore()
            }
            StickerKind.STEAM, StickerKind.ALERT -> {
                if (kind == StickerKind.STEAM) {
                    paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.16f; paint.strokeCap = Paint.Cap.ROUND
                    for (k in -1..1) { val xx = cx + k * r * 0.55f; p.moveTo(xx, cy + r * 0.55f); p.cubicTo(xx - r * 0.45f, cy + r * 0.1f, xx + r * 0.45f, cy - r * 0.2f, xx, cy - r * 0.7f); canvas.drawPath(p, paint) }
                } else {
                    canvas.drawRoundRect(RectF(cx - r * 0.5f, cy - r * 0.95f, cx + r * 0.5f, cy + r * 0.35f), r * 0.45f, r * 0.45f, paint); canvas.drawCircle(cx, cy + r * 0.74f, r * 0.17f, paint)
                }
            }
            StickerKind.CROISSANT -> {
                p.moveTo(cx - r, cy + r * 0.32f); p.cubicTo(cx - r * 0.85f, cy - r * 0.75f, cx + r * 0.85f, cy - r * 0.75f, cx + r, cy + r * 0.32f); p.cubicTo(cx + r * 0.55f, cy + r * 0.02f, cx + r * 0.3f, cy + r * 0.75f, cx, cy + r * 0.56f); p.cubicTo(cx - r * 0.3f, cy + r * 0.75f, cx - r * 0.55f, cy + r * 0.02f, cx - r, cy + r * 0.32f); p.close(); canvas.drawPath(p, paint)
            }
            StickerKind.PIN -> {
                canvas.drawCircle(cx, cy - r * 0.3f, r * 0.62f, paint); p.moveTo(cx - r * 0.38f, cy + r * 0.08f); p.lineTo(cx, cy + r * 1.0f); p.lineTo(cx + r * 0.38f, cy + r * 0.08f); p.close(); canvas.drawPath(p, paint)
                paint.color = Color.rgb(255, 255, 255); canvas.drawCircle(cx, cy - r * 0.3f, r * 0.22f, paint)
            }
            StickerKind.PEN -> {
                canvas.save(); canvas.rotate(38f, cx, cy)
                p.moveTo(cx - r * 0.24f, cy + r); p.lineTo(cx - r * 0.24f, cy - r * 0.55f); p.lineTo(cx, cy - r); p.lineTo(cx + r * 0.24f, cy - r * 0.55f); p.lineTo(cx + r * 0.24f, cy + r); p.close(); canvas.drawPath(p, paint)
                paint.color = Color.rgb(17, 26, 22); canvas.drawRect(cx - r * 0.24f, cy - r * 0.55f, cx + r * 0.24f, cy - r * 0.43f, paint); canvas.restore()
            }
            StickerKind.DIAMOND -> {
                p.moveTo(cx, cy - r); p.lineTo(cx + r * 0.85f, cy - r * 0.12f); p.lineTo(cx, cy + r); p.lineTo(cx - r * 0.85f, cy - r * 0.12f); p.close(); canvas.drawPath(p, paint)
                paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.07f; paint.color = Color.argb(170, 255, 255, 255)
                canvas.drawLine(cx - r * 0.85f, cy - r * 0.12f, cx + r * 0.85f, cy - r * 0.12f, paint); canvas.drawLine(cx - r * 0.42f, cy - r * 0.12f, cx, cy - r, paint); canvas.drawLine(cx + r * 0.42f, cy - r * 0.12f, cx, cy - r, paint)
            }
            StickerKind.RING -> { paint.style = Paint.Style.STROKE; paint.strokeWidth = r * 0.26f; canvas.drawCircle(cx, cy, r * 0.7f, paint) }
            StickerKind.TRIANGLE -> { p.moveTo(cx, cy - r); p.lineTo(cx + r * 0.94f, cy + r * 0.75f); p.lineTo(cx - r * 0.94f, cy + r * 0.75f); p.close(); canvas.drawPath(p, paint) }
            StickerKind.CROSS -> { canvas.drawRoundRect(RectF(cx - r * 0.28f, cy - r, cx + r * 0.28f, cy + r), r * 0.2f, r * 0.2f, paint); canvas.drawRoundRect(RectF(cx - r, cy - r * 0.28f, cx + r, cy + r * 0.28f), r * 0.2f, r * 0.2f, paint) }
            StickerKind.MOON -> {
                val outer = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
                val inner = Path().apply { addCircle(cx + r * 0.48f, cy - r * 0.2f, r * 0.85f, Path.Direction.CW) }
                val crescent = Path().apply { addPath(outer); op(inner, Path.Op.DIFFERENCE) }
                canvas.drawPath(crescent, paint)
            }
            StickerKind.CLOUD -> {
                canvas.drawCircle(cx - r * 0.55f, cy + r * 0.15f, r * 0.48f, paint); canvas.drawCircle(cx, cy - r * 0.2f, r * 0.66f, paint); canvas.drawCircle(cx + r * 0.6f, cy + r * 0.1f, r * 0.5f, paint)
                canvas.drawRoundRect(RectF(cx - r * 0.9f, cy + r * 0.1f, cx + r * 1.05f, cy + r * 0.62f), r * 0.25f, r * 0.25f, paint)
            }
        }
    }

    /** Default accent colour per sticker, used when the layer is created. */
    fun defaultStickerColor(kind: StickerKind): Int = when (kind) {
        StickerKind.HEART -> 0xFFFF6A3D.toInt()
        StickerKind.LEAF -> 0xFF6DB37F.toInt()
        StickerKind.SUN, StickerKind.LEMON -> 0xFFF7E77A.toInt()
        StickerKind.WAVE, StickerKind.SPARK, StickerKind.BUBBLE -> 0xFF5B72FF.toInt()
        StickerKind.CUP, StickerKind.CROISSANT, StickerKind.BEAN -> 0xFFD9A26C.toInt()
        StickerKind.NOTE, StickerKind.CLOUD, StickerKind.ALERT -> 0xFFF3F4EE.toInt()
        StickerKind.MOON, StickerKind.DIAMOND, StickerKind.RING, StickerKind.PIN -> 0xFFF7E77A.toInt()
        else -> ink
    }
    private val ink: Int = 0xFF2037CD.toInt()
}
