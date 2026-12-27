package ru.motiv.studio.domain

import android.graphics.Bitmap
import kotlin.math.roundToInt

/**
 * Local detail pass used by Smart Enhance and the manual sharpness/denoise controls.
 * It is deliberately deterministic and allocation-light: a 3x3 local mean gives the low-frequency
 * base; the high-frequency residual is attenuated for denoise or amplified for sharpness.
 */
object DetailEnhancer {
    fun apply(source: Bitmap, sharpness: Int, denoise: Int): Bitmap? {
        val s = sharpness.coerceIn(0, 100) / 100f
        val d = denoise.coerceIn(0, 100) / 100f
        if (s <= 0f && d <= 0f) return null
        val w = source.width
        val h = source.height
        if (w < 3 || h < 3) return null
        val src = IntArray(w * h)
        source.getPixels(src, 0, w, 0, 0, w, h)
        val out = src.copyOf()
        val gain = 1f - 0.68f * d + 1.65f * s
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                var sr = 0; var sg = 0; var sb = 0
                for (dy in -1..1) {
                    val base = (y + dy) * w + x
                    for (dx in -1..1) {
                        val c = src[base + dx]
                        sr += (c shr 16) and 0xFF
                        sg += (c shr 8) and 0xFF
                        sb += c and 0xFF
                    }
                }
                val c = src[row + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val br = sr / 9f; val bg = sg / 9f; val bb = sb / 9f
                val nr = (br + (r - br) * gain).roundToInt().coerceIn(0, 255)
                val ng = (bg + (g - bg) * gain).roundToInt().coerceIn(0, 255)
                val nb = (bb + (b - bb) * gain).roundToInt().coerceIn(0, 255)
                out[row + x] = (c and 0xFF000000.toInt()) or (nr shl 16) or (ng shl 8) or nb
            }
        }
        val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        result.setPixels(out, 0, w, 0, 0, w, h)
        return result
    }
}
