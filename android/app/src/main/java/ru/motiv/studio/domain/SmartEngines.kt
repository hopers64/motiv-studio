package ru.motiv.studio.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import ru.motiv.studio.model.BackgroundMode
import ru.motiv.studio.model.EnhanceSuggestion
import ru.motiv.studio.model.PortraitAdvice
import ru.motiv.studio.model.RetouchSettings
import ru.motiv.studio.model.withAmount
import ru.motiv.studio.model.RetouchTool
import ru.motiv.studio.model.withTone
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Adaptive, deterministic "smart" enhancement. This is computational photography, not a generative
 * network: histogram analysis drives exposure/contrast/vibrance, then a restrained detail pass.
 */
object EnhanceEngine {
    fun analyze(bitmap: Bitmap): EnhanceSuggestion {
        val w = bitmap.width; val h = bitmap.height
        val step = max(1, max(w, h) / 320)
        val lum = FloatArray((w / step + 1) * (h / step + 1))
        val hist = IntArray(256)
        var n = 0
        var sumR = 0.0; var sumG = 0.0; var sumB = 0.0
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                val c = bitmap.getPixel(x, y)
                val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
                val l = (0.2126f * r + 0.7152f * g + 0.0722f * b).roundToInt().coerceIn(0, 255)
                hist[l]++; lum[n++] = l / 255f
                sumR += r; sumG += g; sumB += b
                x += step
            }
            y += step
        }
        if (n == 0) return EnhanceSuggestion(summary = "Недостаточно данных для анализа")
        var total = 0
        for (v in hist) total += v
        fun percentile(p: Float): Int {
            var acc = 0
            val target = (total * p).roundToInt().coerceAtLeast(1)
            for (i in 0..255) { acc += hist[i]; if (acc >= target) return i }
            return 255
        }
        val low = percentile(0.02f) / 255f
        val high = percentile(0.98f) / 255f
        var mean = 0.0
        for (i in 0..255) mean += i * hist[i].toFloat()
        mean /= total * 255f
        // Mean luminance is biased by clipping; exposure lifts shadows and protects highlights.
        val meanF = mean.toFloat()
        val exposure = ((0.5f - meanF) * 100f).coerceIn(-18f, 28f)
        val range = (high - low).coerceAtLeast(0.05f)
        val contrast = ((0.78f - range) * 80f).coerceIn(-12f, 22f)
        val avgR = sumR / n; val avgG = sumG / n; val avgB = sumB / n
        val warm = ((avgR - avgB) / 255.0).toFloat()
        // A slightly warm cast is pleasant; only neutralise a significant cast, gently.
        val warmth = (-warm * 85f).coerceIn(-14f, 14f)
        var satSum = 0.0
        for (i in 0 until n) { /* luminance variance proxy */ }
        val saturation = (((high - low) - 0.45f) * 45f).coerceIn(-10f, 18f)
        // Estimate micro-detail with neighbour variance on sampled luminance grid.
        var varSum = 0.0; var cnt = 0
        val sw = w / step
        if (sw > 1) {
            for (i in 1 until min(n, lum.size)) {
                if (i % sw == 0) continue
                val diff = lum[i] - lum[i - 1]
                varSum += diff * diff; cnt++
            }
        }
        val detail = if (cnt > 0) sqrt(varSum / cnt) else 0.0
        val sharpness = ((0.035 - detail) * 1000f).toFloat().coerceIn(4f, 34f)
        val denoise = ((detail - 0.01) * 1200f).toFloat().coerceIn(4f, 24f)
        val summary = when {
            mean < 0.36f -> "Кадр тёмный — поднимаю тени и сохраняю света"
            mean > 0.68f -> "Кадр светлый — возвращаю глубину и цвет"
            range < 0.62f -> "Мало контраста — добавляю объём и микродетали"
            else -> "Баланс хороший — аккуратно подчёркиваю детали"
        }
        return EnhanceSuggestion(exposure, contrast, saturation, warmth, sharpness, denoise, summary)
    }

    /** Returns adjustments deltas scaled from 0..100% strength. */
    fun scaled(s: EnhanceSuggestion, strength: Int): EnhanceSuggestion {
        val k = strength.coerceIn(0, 100) / 100f
        return s.copy(
            exposure = s.exposure * k, contrast = s.contrast * k, saturation = s.saturation * k,
            warmth = s.warmth * k, sharpness = s.sharpness * k, denoise = s.denoise * k
        )
    }
}

/**
 * Smart Portrait reads the same ML Kit geometry used by retouch and inspects only a few luminance
 * statistics inside the face. It returns human-readable advice and a tuned RetouchSettings preset.
 */
object PortraitAdvisor {
    fun analyze(bitmap: Bitmap, geometry: FaceGeometry?): Pair<List<PortraitAdvice>, RetouchSettings> {
        val base = RetouchSettings()
        if (geometry == null || !geometry.isValid) {
            return listOf(PortraitAdvice("Лицо не найдено", "Smart Portrait работает на портретах, где лицо хорошо видно. Попробуйте кадр крупнее.")) to base
        }
        val w = bitmap.width; val h = bitmap.height
        val oval = geometry.faceOval
        val minX = oval.minOf { it.x } * w; val maxX = oval.maxOf { it.x } * w
        val minY = oval.minOf { it.y } * h; val maxY = oval.maxOf { it.y } * h
        val left = max(0, minX.toInt()); val right = min(w - 1, maxX.toInt())
        val top = max(0, minY.toInt()); val bottom = min(h - 1, maxY.toInt())
        if (right <= left || bottom <= top) return listOf(PortraitAdvice("Недостаточно данных", "Лицо занимает слишком мало места в кадре.")) to base
        val step = max(1, (right - left) / 48)
        var sum = 0.0; var sumSq = 0.0; var count = 0; var clip = 0.0
        var y = top
        while (y <= bottom) {
            var x = left
            while (x <= right) {
                val nx = x.toFloat() / w; val ny = y.toFloat() / h
                if (insideOval(nx, ny, geometry)) {
                    val p = bitmap.getPixel(x, y)
                    val lum = (0.2126f * ((p shr 16) and 0xFF) + 0.7152f * ((p shr 8) and 0xFF) + 0.0722f * (p and 0xFF)) / 255f
                    sum += lum; sumSq += lum * lum; count++
                    if (lum > 0.88f) clip++
                }
                x += step
            }
            y += step
        }
        if (count == 0) return listOf(PortraitAdvice("Не удалось проанализировать", "Попробуйте другое фото.")) to base
        val mean = (sum / count).toFloat()
        val variance = (sumSq / count - mean * mean).toFloat().coerceAtLeast(0f)
        val texture = sqrt(variance)
        val clipped = (clip / count).toFloat()
        // a calm, conservative preset
        var preset = base
        val advice = mutableListOf<PortraitAdvice>()
        val smooth = (30 + (texture - 0.16f) * 120f).roundToInt().coerceIn(16, 46)
        val blemish = (28 + (texture - 0.16f) * 80f).roundToInt().coerceIn(16, 40)
        preset = preset.withAmount(RetouchTool.SMOOTH, smooth).withAmount(RetouchTool.BLEMISH, blemish)
        advice += PortraitAdvice("Смягчить кожу: $smooth%", "Текстура кожи оценена по портретной зоне; глаза и брови остаются нетронутыми.")
        if (mean < 0.38f) {
            val eye = (34 + (0.38f - mean) * 90f).roundToInt().coerceIn(30, 48); preset = preset.withAmount(RetouchTool.EYE_BRIGHTEN, eye)
            advice += PortraitAdvice("Яркость глаз: +$eye%", "Лицо в тени — чуть подсвечиваю взгляд, не меняя общий свет кадра.")
        } else if (mean > 0.72f) {
            val matte = ((mean - 0.68f) * 140f).roundToInt().coerceIn(16, 38); preset = preset.withAmount(RetouchTool.MATTE, matte)
            advice += PortraitAdvice("Убрать лишний блеск: $matte%", "На лице много ярких пикселей — приглушаю блики на Т-зоне.")
        } else {
            val eye = 22; preset = preset.withAmount(RetouchTool.EYE_BRIGHTEN, eye)
            advice += PortraitAdvice("Свежесть взгляда: $eye%", "Освещение сбалансировано — добавляю лишь лёгкую яркость глаз.")
        }
        if (clipped > 0.08f) {
            preset = preset.withAmount(RetouchTool.MATTE, 28); advice += PortraitAdvice("Матовость: 28%", "Найдено ${(clipped * 100).roundToInt()}% пересвеченных участков кожи.")
        }
        val lip = if (mean < 0.45f) 26 else 18
        preset = preset.withAmount(RetouchTool.LIP_COLOR, lip).withTone(RetouchTool.LIP_COLOR, 0)
        advice += PortraitAdvice("Естественный акцент губ: $lip%", "Тон выбран мягкий, чтобы не спорить с освещением.")
        if (texture > 0.2f) {
            preset = preset.withAmount(RetouchTool.WRINKLES, 18); advice += PortraitAdvice("Разгладить мелкие линии: 18%", "Текстура выражена — добавляю деликатное разглаживание.")
        }
        preset = preset.withAmount(RetouchTool.EYE_COLOR, 0).withAmount(RetouchTool.RED_EYE, 15)
        return advice to preset
    }

    private fun insideOval(nx: Float, ny: Float, geometry: FaceGeometry): Boolean {
        val oval = geometry.faceOval
        if (oval.size < 3) return true
        var inside = false
        var j = oval.size - 1
        for (i in oval.indices) {
            val xi = oval[i].x; val yi = oval[i].y
            val xj = oval[j].x; val yj = oval[j].y
            if (((yi > ny) != (yj > ny)) && (nx < (xj - xi) * (ny - yi) / (yj - yi + 1e-6f) + xi)) inside = !inside
            j = i
        }
        return inside
    }
}

/** Composes a cutout (foreground with alpha) over backgrounds for Background Lab. */
object BackgroundEngine {
    val colors: List<Pair<String, Int>> = listOf(
        "Бумага" to 0xFFF3F4EE.toInt(), "Чернила" to 0xFF111A16.toInt(), "Ультрамарин" to 0xFF2F49F5.toInt(),
        "Мандарин" to 0xFFFF6A3D.toInt(), "Мята" to 0xFFCDEBDA.toInt(), "Масло" to 0xFFF7E77A.toInt()
    )
    val gradients: List<Pair<String, IntArray>> = listOf(
        "Закат" to intArrayOf(0xFFFF8A5C.toInt(), 0xFFF7E77A.toInt()),
        "Океан" to intArrayOf(0xFF171E5B.toInt(), 0xFF5B72FF.toInt(), 0xFF92E6E6.toInt()),
        "Сирень" to intArrayOf(0xFF6B3FA0.toInt(), 0xFFE4A8D3.toInt()),
        "Изумруд" to intArrayOf(0xFF0D3B2B.toInt(), 0xFF6DB37F.toInt())
    )

    fun compose(
        cutout: Bitmap,
        original: Bitmap?,
        mode: BackgroundMode,
        color: Int,
        gradient: Int,
        blur: Int,
        custom: Bitmap?,
        maxSide: Int? = null
    ): Bitmap {
        val w = cutout.width; val h = cutout.height
        val full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(full)
        when (mode) {
            BackgroundMode.REMOVE -> Unit
            BackgroundMode.COLOR -> canvas.drawColor(color)
            BackgroundMode.GRADIENT -> {
                val g = gradients.getOrNull(gradient)?.second ?: intArrayOf(Color.WHITE, Color.BLACK)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG)
                paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), g, null, Shader.TileMode.CLAMP)
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            }
            BackgroundMode.BLUR -> {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                if (original != null) {
                    // Real software bokeh: downsample the background strongly and scale it back with
                    // bilinear filtering. Strength 0..100 maps to a 6..50 px-ish blur at 1600 px.
                    val div = 6f + blur.coerceIn(0, 100) / 100f * 44f
                    val sw = max(6, (w / div).roundToInt()); val sh = max(6, (h / div).roundToInt())
                    val small = Bitmap.createScaledBitmap(original, sw, sh, true)
                    val smooth = Bitmap.createScaledBitmap(small, w, h, true)
                    canvas.drawBitmap(smooth, 0f, 0f, paint)
                    if (small !== original) small.recycle(); if (smooth !== original && smooth !== small) smooth.recycle()
                    val veil = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = Color.argb((blur * 0.22f).roundToInt().coerceIn(0, 48), 16, 24, 20) }
                    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), veil)
                } else canvas.drawColor(Color.rgb(23, 33, 28))
            }
            BackgroundMode.IMAGE -> {
                if (custom != null) {
                    val scale = max(w.toFloat() / custom.width, h.toFloat() / custom.height)
                    val dw = custom.width * scale; val dh = custom.height * scale
                    val dst = android.graphics.RectF((w - dw) / 2f, (h - dh) / 2f, (w + dw) / 2f, (h + dh) / 2f)
                    canvas.drawBitmap(custom, null, dst, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                } else canvas.drawColor(color)
            }
        }
        canvas.drawBitmap(cutout, 0f, 0f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        if (maxSide != null && max(w, h) > maxSide) {
            val f = maxSide.toFloat() / max(w, h)
            val scaled = Bitmap.createScaledBitmap(full, max(1, (w * f).roundToInt()), max(1, (h * f).roundToInt()), true)
            full.recycle()
            return scaled
        }
        return full
    }
}
