package ru.motiv.studio.domain

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import ru.motiv.studio.model.EffectSettings
import ru.motiv.studio.model.LiquifyStroke
import ru.motiv.studio.model.RetouchSettings
import ru.motiv.studio.model.blushTones
import ru.motiv.studio.model.browTones
import ru.motiv.studio.model.eyeTones
import ru.motiv.studio.model.eyeshadowTones
import ru.motiv.studio.model.hairTones
import ru.motiv.studio.model.lipTones
import ru.motiv.studio.model.tanTones
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Local portrait pipeline for Android 1.0. It mirrors the web engine:
 * soft masks → per-pixel skin work → makeup/hair → bilinear mesh warps →
 * manual liquify → creative light effects. Every step is deterministic and
 * runs on the device; no image leaves the phone.
 */
object PortraitPipeline {
    fun hasActive(retouch: RetouchSettings, effects: EffectSettings): Boolean = retouch.isActive || effects.isActive

    fun apply(source: Bitmap, geometry: FaceGeometry?, retouch: RetouchSettings, effects: EffectSettings): Bitmap? {
        if (!hasActive(retouch, effects)) return null
        val work = source.copy(Bitmap.Config.ARGB_8888, true) ?: return null
        val w = work.width
        val h = work.height
        if (geometry != null && geometry.isValid && retouch.isActive) {
            val g = Geo(geometry, w, h)
            applyRetouch(work, g, retouch)
        }
        retouch.strokes.forEach { applyStroke(work, it) }
        if (effects.isActive) applyEffects(work, geometry, effects)
        return work
    }

    // ---------------------------------------------------------------- geometry
    private data class EyeInfo(val cx: Float, val cy: Float, val width: Float, val height: Float, val contour: List<PointF>)

    private class Geo(val source: FaceGeometry, val W: Int, val H: Int) {
        val oval: List<PointF> = source.faceOval.map { PointF(it.x * W, it.y * H) }
        val leftEyeContour: List<PointF> = source.leftEye.map { PointF(it.x * W, it.y * H) }
        val rightEyeContour: List<PointF> = source.rightEye.map { PointF(it.x * W, it.y * H) }
        val leftEye: EyeInfo
        val rightEye: EyeInfo
        val leftBrow: List<PointF> = source.leftBrowTop.map { PointF(it.x * W, it.y * H) }
        val rightBrow: List<PointF> = source.rightBrowTop.map { PointF(it.x * W, it.y * H) }
        val lipOuter: List<PointF> = (source.upperLipTop + source.lowerLipBottom.reversed()).map { PointF(it.x * W, it.y * H) }
        val lipInner: List<PointF> = (source.upperLipBottom + source.lowerLipTop.reversed()).map { PointF(it.x * W, it.y * H) }
        val mouthLeft = PointF(source.mouthLeft.x * W, source.mouthLeft.y * H)
        val mouthRight = PointF(source.mouthRight.x * W, source.mouthRight.y * H)
        val noseBase = PointF(source.noseBase.x * W, source.noseBase.y * H)
        val noseTip: PointF = source.noseBottom.lastOrNull()?.let { PointF(it.x * W, it.y * H) } ?: PointF(W * 0.5f, source.noseBase.y * H)
        val noseBridge: PointF = source.noseBridge.firstOrNull()?.let { PointF(it.x * W, it.y * H) } ?: PointF(W * 0.5f, (source.noseBase.y - 0.12f) * H)
        val topY: Float
        val chinY: Float
        val faceW: Float
        val faceH: Float
        val faceCx: Float
        val faceCy: Float
        val cheeks: List<PointF>

        init {
            val minX = oval.minOfOrNull { it.x } ?: (W * 0.25f)
            val maxX = oval.maxOfOrNull { it.x } ?: (W * 0.75f)
            val minY = oval.minOfOrNull { it.y } ?: (H * 0.1f)
            val maxY = oval.maxOfOrNull { it.y } ?: (H * 0.9f)
            topY = minY
            chinY = maxY
            faceW = max(8f, maxX - minX)
            faceH = max(8f, maxY - minY)
            faceCx = (minX + maxX) / 2f
            faceCy = (minY + maxY) / 2f
            leftEye = eyeInfo(leftEyeContour, source.leftEyeCenter, true)
            rightEye = eyeInfo(rightEyeContour, source.rightEyeCenter, false)
            cheeks = listOfNotNull(
                source.leftCheek.takeIf { it.isNotEmpty() }?.let { pts -> PointF(pts.map { it.x }.average().toFloat() * W, pts.map { it.y }.average().toFloat() * H) },
                source.rightCheek.takeIf { it.isNotEmpty() }?.let { pts -> PointF(pts.map { it.x }.average().toFloat() * W, pts.map { it.y }.average().toFloat() * H) }
            ).ifEmpty {
                listOf(PointF(faceCx - faceW * 0.22f, faceCy + faceH * 0.07f), PointF(faceCx + faceW * 0.22f, faceCy + faceH * 0.07f))
            }
        }

        private fun eyeInfo(contour: List<PointF>, fallback: NormPoint, isLeft: Boolean): EyeInfo {
            if (contour.size >= 4) {
                val minX = contour.minOf { it.x }; val maxX = contour.maxOf { it.x }
                val minY = contour.minOf { it.y }; val maxY = contour.maxOf { it.y }
                return EyeInfo((minX + maxX) / 2f, (minY + maxY) / 2f, max(8f, maxX - minX), max(4f, maxY - minY), contour)
            }
            val cx = fallback.x * W; val cy = fallback.y * H
            val ew = faceW * 0.2f
            return EyeInfo(cx, cy, ew, ew * 0.34f, emptyList())
        }
    }

    // ---------------------------------------------------------------- drawing
    private fun fill(c: Canvas, pts: List<PointF>, color: Int = Color.WHITE, blur: Float = 0f) {
        if (pts.size < 3) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            style = Paint.Style.FILL
            if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }
        c.drawPath(path(pts), paint)
    }

    private fun clear(c: Canvas, pts: List<PointF>, blur: Float = 0f) {
        if (pts.size < 3) return
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
            style = Paint.Style.FILL
            if (blur > 0f) maskFilter = BlurMaskFilter(blur, BlurMaskFilter.Blur.NORMAL)
        }
        c.drawPath(path(pts), paint)
    }

    private fun path(pts: List<PointF>): Path = Path().apply {
        moveTo(pts[0].x, pts[0].y)
        for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y)
        close()
    }

    private fun scalePts(pts: List<PointF>, cx: Float, cy: Float, s: Float): List<PointF> = pts.map { PointF(cx + (it.x - cx) * s, cy + (it.y - cy) * s) }
    private fun mean(pts: List<PointF>): PointF = PointF(pts.map { it.x }.average().toFloat(), pts.map { it.y }.average().toFloat())
    private fun ellipsePts(cx: Float, cy: Float, rx: Float, ry: Float, n: Int = 20): List<PointF> = (0 until n).map { val a = it * 2.0 * Math.PI / n; PointF(cx + cos(a).toFloat() * rx, cy + sin(a).toFloat() * ry) }

    private fun maskBitmap(block: (Canvas) -> Unit): FloatArray {
        val bmp = Bitmap.createBitmap(workW, workH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        block(canvas)
        val pixels = IntArray(workW * workH)
        bmp.getPixels(pixels, 0, workW, 0, 0, workW, workH)
        bmp.recycle()
        return FloatArray(pixels.size) { ((pixels[it] ushr 24) and 0xFF) / 255f }
    }

    // masks are created sequentially while applying one bitmap; these are set by applyRetouch.
    private var workW = 1
    private var workH = 1

    // ---------------------------------------------------------------- pixels
    private fun argb(a: Int, r: Float, g: Float, b: Float): Int {
        val rr = r.roundToInt().coerceIn(0, 255)
        val gg = g.roundToInt().coerceIn(0, 255)
        val bb = b.roundToInt().coerceIn(0, 255)
        return (a shl 24) or (rr shl 16) or (gg shl 8) or bb
    }

    private fun boxBlur(input: IntArray, w: Int, h: Int, radius: Int): IntArray {
        if (radius <= 0) return input.copyOf()
        val r = min(radius, 48)
        val temp = IntArray(w * h)
        val out = IntArray(w * h)
        val div = (r * 2 + 1).toFloat()
        for (y in 0 until h) {
            var sr = 0f; var sg = 0f; var sb = 0f
            val row = y * w
            for (x in -r..r) { val p = input[row + x.coerceIn(0, w - 1)]; sr += (p shr 16) and 255; sg += (p shr 8) and 255; sb += p and 255 }
            for (x in 0 until w) {
                temp[row + x] = (255 shl 24) or ((sr / div).roundToInt() shl 16) or ((sg / div).roundToInt() shl 8) or (sb / div).roundToInt()
                val rem = input[row + (x - r).coerceIn(0, w - 1)]; val add = input[row + (x + r + 1).coerceIn(0, w - 1)]
                sr += ((add shr 16) and 255) - ((rem shr 16) and 255)
                sg += ((add shr 8) and 255) - ((rem shr 8) and 255)
                sb += (add and 255) - (rem and 255)
            }
        }
        for (x in 0 until w) {
            var sr = 0f; var sg = 0f; var sb = 0f
            for (y in -r..r) { val p = temp[y.coerceIn(0, h - 1) * w + x]; sr += (p shr 16) and 255; sg += (p shr 8) and 255; sb += p and 255 }
            for (y in 0 until h) {
                out[y * w + x] = (255 shl 24) or ((sr / div).roundToInt() shl 16) or ((sg / div).roundToInt() shl 8) or (sb / div).roundToInt()
                val rem = temp[(y - r).coerceIn(0, h - 1) * w + x]; val add = temp[(y + r + 1).coerceIn(0, h - 1) * w + x]
                sr += ((add shr 16) and 255) - ((rem shr 16) and 255)
                sg += ((add shr 8) and 255) - ((rem shr 8) and 255)
                sb += (add and 255) - (rem and 255)
            }
        }
        return out
    }

    private fun applyRetouch(work: Bitmap, g: Geo, rt: RetouchSettings) {
        val w = work.width; val h = work.height
        workW = w; workH = h
        val unit = min(w, h).toFloat()
        val src = IntArray(w * h); work.getPixels(src, 0, w, 0, 0, w, h)
        val light = boxBlur(src, w, h, max(2, (unit * 0.0045f).roundToInt()))
        val strong = boxBlur(src, w, h, max(3, (unit * 0.009f).roundToInt()))
        val skinOps = rt.smooth + rt.blemish + rt.wrinkles + rt.matte + rt.tan + rt.blush > 0
        val lipCenter = if (g.lipOuter.isNotEmpty()) mean(g.lipOuter) else PointF(g.faceCx, g.noseBase.y + g.faceH * 0.18f)
        val skin: FloatArray? = if (skinOps) maskBitmap { c ->
            fill(c, scalePts(g.oval, g.faceCx, g.faceCy, 1.012f), blur = max(1.4f, unit * 0.006f))
            for (eye in listOf(g.leftEye, g.rightEye)) {
                clear(c, ellipsePts(eye.cx, eye.cy, eye.width * 0.57f, max(eye.height * 0.82f, eye.width * 0.23f)), max(0.8f, unit * 0.0028f))
            }
            for (brow in listOf(g.leftBrow, g.rightBrow)) {
                if (brow.isNotEmpty()) { val m = mean(brow); clear(c, ellipsePts(m.x, m.y, g.faceW * 0.2f, g.faceH * 0.04f), max(0.8f, unit * 0.0028f)) }
            }
            if (g.lipOuter.isNotEmpty()) clear(c, scalePts(g.lipOuter, lipCenter.x, lipCenter.y, 1.06f), max(0.8f, unit * 0.0028f))
        } else null
        val wrinkle: FloatArray? = if (rt.wrinkles > 0) maskBitmap { c ->
            val b = max(3f, unit * 0.014f)
            fill(c, ellipsePts(g.faceCx, g.topY + g.faceH * 0.14f, g.faceW * 0.3f, g.faceH * 0.1f, 24), blur = b)
            for (corner in listOf(g.mouthLeft, g.mouthRight)) {
                val nx = lerp(g.noseBase.x, corner.x, 0.55f); val ny = lerp(g.noseBase.y, corner.y, 0.42f)
                fill(c, ellipsePts(nx, ny, g.faceW * 0.055f, g.faceH * 0.115f, 18), blur = b)
            }
            for (eye in listOf(g.leftEye, g.rightEye)) fill(c, ellipsePts(eye.cx - eye.width * (if (eye === g.leftEye) 0.67f else -0.67f), eye.cy, g.faceW * 0.065f, g.faceH * 0.055f, 16), blur = b)
        } else null
        val tzone: FloatArray? = if (rt.matte > 0) maskBitmap { c ->
            val b = max(2f, unit * 0.008f)
            fill(c, ellipsePts(g.faceCx, g.topY + g.faceH * 0.2f, g.faceW * 0.24f, g.faceH * 0.12f, 24), blur = b)
            val mx = g.noseBridge.x; val my = lerp(g.noseBridge.y, g.noseTip.y, 0.55f)
            fill(c, ellipsePts(mx, my, g.faceW * 0.07f, g.faceH * 0.17f, 20), blur = b)
            for (cheek in g.cheeks) fill(c, ellipsePts(cheek.x, cheek.y - g.faceH * 0.025f, g.faceW * 0.105f, g.faceH * 0.055f, 20), blur = b)
        } else null
        val lipsMask: FloatArray? = if (rt.lipAmount > 0 && g.lipOuter.isNotEmpty()) maskBitmap { c ->
            fill(c, g.lipOuter, blur = max(0.7f, unit * 0.0018f))
            if (g.lipInner.isNotEmpty()) clear(c, scalePts(g.lipInner, lipCenter.x, lipCenter.y, 0.985f), max(0.7f, unit * 0.0018f))
        } else null
        val mouthMask: FloatArray? = if (rt.teeth > 0 && g.lipInner.isNotEmpty()) maskBitmap { c ->
            fill(c, scalePts(g.lipInner, lipCenter.x, lipCenter.y, 0.93f), blur = max(0.6f, unit * 0.0014f))
        } else null
        val hairMask: FloatArray? = if (rt.hairColor > 0) maskBitmap { c ->
            fill(c, ellipsePts(g.faceCx, g.topY - g.faceH * 0.13f, g.faceW * 0.64f, g.faceH * 0.36f, 32))
            fill(c, ellipsePts(g.faceCx, g.topY + g.faceH * 0.19f, g.faceW * 0.6f, g.faceH * 0.46f, 32))
            clear(c, g.oval, max(1f, unit * 0.006f))
        } else null

        val out = src.copyOf()
        val tan = tanTones[rt.tanTone.coerceIn(0, tanTones.lastIndex)].color
        val tanLum = 0.2126f * Color.red(tan) + 0.7152f * Color.green(tan) + 0.0722f * Color.blue(tan)
        val tanMul = floatArrayOf(Color.red(tan) / tanLum, Color.green(tan) / tanLum, Color.blue(tan) / tanLum)
        val blush = blushTones[rt.blushTone.coerceIn(0, blushTones.lastIndex)].color
        val lip = lipTones[rt.lipTone.coerceIn(0, lipTones.lastIndex)].color
        val eyeTint = eyeTones[rt.eyeColorTone.coerceIn(0, eyeTones.lastIndex)].color
        val hair = hairTones[rt.hairTone.coerceIn(0, hairTones.lastIndex)].color
        val blushRx = g.faceW * 0.19f; val blushRy = g.faceH * 0.082f
        val eyes = listOf(g.leftEye to g.faceCx, g.rightEye to g.faceCx)
        // Natural makeup is applied to existing pixels (tonal shading), never by drawing new
        // lines/ovals on top of the photo. This keeps lashes, lid texture and brow hairs intact.
        val eyeShadowColor = eyeshadowTones[rt.eyeshadowTone.coerceIn(0, eyeshadowTones.lastIndex)].color
        val browTint = browTones[rt.browPencilTone.coerceIn(0, browTones.lastIndex)].color
        val browCenters = listOf(g.leftBrow, g.rightBrow).filter { it.size >= 3 }.map { mean(it) }
        val browRx = g.faceW * 0.19f
        val browRy = max(2.4f, g.faceH * 0.032f)
        val makeupActive = rt.eyeshadow > 0 || rt.eyeliner > 0 || rt.mascara > 0 || (rt.browPencil > 0 && browCenters.isNotEmpty())

        for (i in src.indices) {
            val px = i % w; val py = i / w
            var r = ((src[i] shr 16) and 255).toFloat(); var gr = ((src[i] shr 8) and 255).toFloat(); var b = (src[i] and 255).toFloat()
            val alpha = (src[i] ushr 24) and 255
            var lum = (0.2126f * r + 0.7152f * gr + 0.0722f * b) / 255f
            val sk = skin?.get(i) ?: 0f
            if (sk > 0.01f) {
                if (rt.smooth > 0) {
                    val wt = clamp01(sk * (rt.smooth / 100f) * 0.56f)
                    // Frequency separation (photo-editing-craft / portrait-retouch): even out
                    // mottled colour on the low-frequency layer, but keep most of the original
                    // luminance detail (pores, fine lines, eyelashes) so skin never turns plastic.
                    val lr = ((light[i] shr 16) and 255).toFloat(); val lg = ((light[i] shr 8) and 255).toFloat(); val lb = (light[i] and 255).toFloat()
                    val mixedR = lerp(r, lr, wt); val mixedG = lerp(gr, lg, wt); val mixedB = lerp(b, lb, wt)
                    val mixedLum = (0.2126f * mixedR + 0.7152f * mixedG + 0.0722f * mixedB) / 255f
                    val lightLum = (0.2126f * lr + 0.7152f * lg + 0.0722f * lb) / 255f
                    val detail = abs(lum - lightLum)
                    val textureGuard = 1f - 0.55f * (detail / (detail + 0.018f))
                    val wantedLum = lerp(lum, lightLum, wt * (0.34f + 0.18f * textureGuard))
                    val keepDetail = (wantedLum - mixedLum) * 255f
                    r = (mixedR + keepDetail).coerceIn(0f, 255f); gr = (mixedG + keepDetail).coerceIn(0f, 255f); b = (mixedB + keepDetail).coerceIn(0f, 255f)
                }
                if (rt.blemish > 0) {
                    val bl = (0.2126f * ((light[i] shr 16) and 255) + 0.7152f * ((light[i] shr 8) and 255) + 0.0722f * (light[i] and 255)) / 255f
                    val bs = (0.2126f * ((strong[i] shr 16) and 255) + 0.7152f * ((strong[i] shr 8) and 255) + 0.0722f * (strong[i] and 255)) / 255f
                    val contrastValue = abs(lum - bl) * 4.8f + abs(lum - bs) * 2.4f
                    val redness = max(0f, r - max(gr, b) - 18f) / 255f
                    val spot = clamp01(contrastValue + redness * 2.1f - 0.15f)
                    val wt = clamp01(sk * (rt.blemish / 100f) * (0.12f + spot * 0.54f))
                    val tr = ((strong[i] shr 16) and 255) * 0.6f + ((light[i] shr 16) and 255) * 0.4f
                    val tg = ((strong[i] shr 8) and 255) * 0.6f + ((light[i] shr 8) and 255) * 0.4f
                    val tb = (strong[i] and 255) * 0.6f + (light[i] and 255) * 0.4f
                    r = lerp(r, tr, wt); gr = lerp(gr, tg, wt); b = lerp(b, tb, wt)
                }
                if (rt.wrinkles > 0 && wrinkle != null) {
                    val wt = clamp01(sk * wrinkle[i] * (rt.wrinkles / 100f) * 0.58f)
                    r = lerp(r, ((strong[i] shr 16) and 255).toFloat(), wt); gr = lerp(gr, ((strong[i] shr 8) and 255).toFloat(), wt); b = lerp(b, (strong[i] and 255).toFloat(), wt)
                }
                if (rt.matte > 0 && tzone != null) {
                    val highlight = max(0f, (lum - 0.58f) / 0.42f)
                    val wt = clamp01(tzone[i] * sk * (rt.matte / 100f) * highlight)
                    r *= 1 - wt * 0.22f; gr *= 1 - wt * 0.19f; b *= 1 - wt * 0.15f
                }
                if (rt.tan > 0) {
                    val wt = clamp01(sk * (rt.tan / 100f) * 0.40f)
                    r = lerp(r, r * tanMul[0], wt); gr = lerp(gr, gr * tanMul[1], wt); b = lerp(b, b * tanMul[2], wt)
                }
                if (rt.blush > 0) {
                    var cheek = 0f
                    for (c in g.cheeks) cheek = max(cheek, gaussian(px - c.x, py - c.y, blushRx, blushRy))
                    if (cheek > 0.01f) {
                        val wt = clamp01(sk * cheek * (rt.blush / 100f) * 0.38f)
                        r = lerp(r, r * 0.36f + Color.red(blush) * 0.64f, wt); gr = lerp(gr, gr * 0.36f + Color.green(blush) * 0.64f, wt); b = lerp(b, b * 0.36f + Color.blue(blush) * 0.64f, wt)
                    }
                }
            }
            if (rt.lipAmount > 0 && lipsMask != null) {
                val wt = clamp01(lipsMask[i] * (rt.lipAmount / 100f) * 0.56f)
                if (wt > 0.005f) {
                    val f = 0.42f + lum * 1.05f
                    r = lerp(r, Color.red(lip) * f, wt); gr = lerp(gr, Color.green(lip) * f, wt); b = lerp(b, Color.blue(lip) * f, wt)
                }
            }
            if (rt.teeth > 0 && mouthMask != null) {
                val mouth = mouthMask[i]
                if (mouth > 0.03f) {
                    val mx = max(r, max(gr, b)); val mn = min(r, min(gr, b)); val sat = if (mx > 0f) (mx - mn) / mx else 0f
                    if (lum > 0.3f && sat < 0.48f) {
                        val wt = mouth * (rt.teeth / 100f)
                        r += (249 - r) * 0.2f * wt; gr += (250 - gr) * 0.26f * wt; b += (252 - b) * 0.45f * wt
                    }
                }
            }
            for ((eye, faceCx) in eyes) {
                val ex = eye.cx - px; val ey = eye.cy - py
                val rx = eye.width * 0.6f; val ry = max(eye.height * 0.86f, eye.width * 0.25f)
                val ew = clamp01(1f - (ex * ex) / (rx * rx) - (ey * ey) / (ry * ry))
                if (ew > 0.01f && rt.eyeBrighten > 0) {
                    val wt = kotlin.math.sqrt(ew) * (rt.eyeBrighten / 100f)
                    r += (255 - r) * 0.13f * wt; gr += (255 - gr) * 0.14f * wt; b += (255 - b) * 0.14f * wt
                }
                // ML Kit gives no iris centre, so the geometric eye centre is the best local approximation.
                val dx = px - eye.cx; val dy = py - eye.cy
                val ir = eye.width * 0.2f
                val iris = clamp01(1f - (dx * dx + dy * dy) / (ir * ir))
                if (iris > 0.01f) {
                    val iw = iris * iris * (3 - 2 * iris)
                    if (rt.redEye > 0 && r > gr * 1.16f && r > b * 1.14f) {
                        val wt = iw * (rt.redEye / 100f)
                        r = lerp(r, max(gr, b) * 1.06f, wt * 0.86f); gr = lerp(gr, gr * 1.06f, wt * 0.5f)
                    }
                    if (rt.eyeColor > 0) {
                        val wt = iw * (rt.eyeColor / 100f) * 0.42f
                        val f = 0.36f + lum * 1.28f
                        r = lerp(r, Color.red(eyeTint) * f, wt); gr = lerp(gr, Color.green(eyeTint) * f, wt); b = lerp(b, Color.blue(eyeTint) * f, wt)
                    }
                }
                if (faceCx == 0f) break
            }
            if (rt.hairColor > 0 && hairMask != null) {
                val mass = hairMask[i]
                if (mass > 0.02f) {
                    val mx = max(r, max(gr, b)); val mn = min(r, min(gr, b)); val sat = if (mx > 0f) (mx - mn) / mx else 0f
                    val region = mass * (if (lum < 0.5f) 1f else if (lum < 0.72f) 0.72f else if (sat > 0.34f) 0.6f else 0.12f)
                    if (region > 0.02f) {
                        val wt = clamp01(region * (rt.hairColor / 100f) * 0.52f)
                        val f = 0.35f + lum * 1.25f
                        r = lerp(r, Color.red(hair) * f, wt); gr = lerp(gr, Color.green(hair) * f, wt); b = lerp(b, Color.blue(hair) * f, wt)
                    }
                }
            }
            // -------- Люминанс-зависимый макияж: мягкая тень поверх существующей текстуры --------
            if (makeupActive) {
                if (rt.eyeshadow > 0) {
                    // Soft colour on the mobile lid / crease only where skin is already lit.
                    var w = 0f
                    for (eye in listOf(g.leftEye, g.rightEye)) {
                        val rx = max(6f, eye.width * 0.56f)
                        val ry = max(3f, eye.height * 0.95f)
                        val cy = eye.cy - eye.height * 0.50f - ry * 0.34f
                        w = max(w, gaussian(px - eye.cx, py - cy, rx, ry))
                    }
                    if (w > 0.01f && lum > 0.10f) {
                        val wt = w * (rt.eyeshadow / 100f) * 0.34f
                        val k = 0.52f + lum * 0.56f
                        r = lerp(r, Color.red(eyeShadowColor) * k, wt)
                        gr = lerp(gr, Color.green(eyeShadowColor) * k, wt)
                        b = lerp(b, Color.blue(eyeShadowColor) * k, wt)
                    }
                }
                if (rt.eyeliner > 0) {
                    // Deepen the existing lash root along the upper lid instead of painting a stroke.
                    var w = 0f
                    for (eye in listOf(g.leftEye, g.rightEye)) {
                        w = max(w, gaussian(px - eye.cx, py - (eye.cy - eye.height * 0.51f), eye.width * 0.42f, max(1.15f, eye.height * 0.105f)))
                    }
                    if (w > 0.01f) {
                        val wt = (w * (rt.eyeliner / 100f) * 0.62f).coerceAtMost(0.52f)
                        r *= 1f - wt * 0.80f; gr *= 1f - wt * 0.84f; b *= 1f - wt * 0.82f
                    }
                }
                if (rt.mascara > 0 && lum < 0.52f) {
                    // Only darker existing hairs in the lash band are enriched; bare skin is untouched.
                    var w = 0f
                    for (eye in listOf(g.leftEye, g.rightEye)) {
                        w = max(w, gaussian(px - eye.cx, py - (eye.cy - eye.height * 0.74f), eye.width * 0.45f, max(1.8f, eye.height * 0.32f)))
                    }
                    if (w > 0.015f) {
                        val dark = (1f - lum / 0.52f).coerceIn(0f, 1f)
                        val wt = (w * (rt.mascara / 100f) * 0.48f * (0.25f + 0.75f * dark)).coerceAtMost(0.40f)
                        r *= 1f - wt * 0.72f; gr *= 1f - wt * 0.74f; b *= 1f - wt * 0.72f
                    }
                }
                if (rt.browPencil > 0 && browCenters.isNotEmpty() && lum < 0.56f) {
                    var w = 0f
                    for (bc in browCenters) w = max(w, gaussian(px - bc.x, py - bc.y, browRx, browRy))
                    if (w > 0.015f) {
                        val hair = (1f - lum / 0.56f).coerceIn(0f, 1f)
                        val wt = (w * (rt.browPencil / 100f) * 0.50f * (0.35f + 0.65f * hair)).coerceAtMost(0.46f)
                        val f = 0.30f + lum * 1.18f
                        r = lerp(r, Color.red(browTint) * f, wt); gr = lerp(gr, Color.green(browTint) * f, wt); b = lerp(b, Color.blue(browTint) * f, wt)
                    }
                }
            }
            out[i] = argb(alpha, r, gr, b)
        }
        work.setPixels(out, 0, w, 0, 0, w, h)

        applyGeometry(work, g, rt)
    }

    private fun drawMakeup(work: Bitmap, g: Geo, rt: RetouchSettings) {
        val canvas = Canvas(work)
        val w = g.W; val h = g.H
        val faceCenter = g.faceCx
        if (rt.eyeshadow > 0) {
            val tint = eyeshadowTones[rt.eyeshadowTone.coerceIn(0, eyeshadowTones.lastIndex)].color
            val alpha = (rt.eyeshadow / 100f * 150f).roundToInt().coerceIn(0, 255)
            for (eye in listOf(g.leftEye, g.rightEye)) {
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(alpha, Color.red(tint), Color.green(tint), Color.blue(tint))
                    style = Paint.Style.FILL
                    maskFilter = BlurMaskFilter(max(1.5f, eye.width * 0.10f), BlurMaskFilter.Blur.NORMAL)
                }
                val rx = eye.width * 0.62f; val ry = eye.width * 0.33f
                val top = eye.cy - eye.height * 0.55f - ry * 0.15f
                canvas.drawOval(RectF(eye.cx - rx, top - ry, eye.cx + rx, top + ry), paint)
            }
        }
        if (rt.eyeliner > 0) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((rt.eyeliner / 100f * 238f).roundToInt(), 23, 20, 20); style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
            for ((eye, centerX) in listOf(g.leftEye to g.leftEye.cx, g.rightEye to g.rightEye.cx)) {
                if (eye.contour.isEmpty()) continue
                val upper = eye.contour.filter { it.y <= eye.cy + eye.height * 0.06f }.sortedBy { it.x }
                if (upper.size < 3) continue
                paint.strokeWidth = max(1.4f, eye.width * 0.06f * (0.55f + rt.eyeliner / 100f * 0.7f))
                val p = Path().apply { moveTo(upper[0].x, upper[0].y); for (i in 1 until upper.size) lineTo(upper[i].x, upper[i].y) }
                canvas.drawPath(p, paint)
                val outer = if (abs(upper.first().x - faceCenter) > abs(upper.last().x - faceCenter)) upper.first() else upper.last()
                val dir = if (outer === upper.first()) -1 else 1
                paint.strokeWidth = max(1.2f, eye.width * 0.045f * (0.6f + rt.eyeliner / 100f * 0.6f))
                canvas.drawLine(outer.x, outer.y, outer.x + dir * eye.width * 0.24f, outer.y - eye.height * 0.24f, paint)
            }
        }
        if (rt.mascara > 0) {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb((rt.mascara / 100f * 210f).roundToInt(), 21, 19, 19); style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
            for ((eye, _) in listOf(g.leftEye to 0, g.rightEye to 0)) {
                if (eye.contour.isEmpty()) continue
                val upper = eye.contour.filter { it.y <= eye.cy }.sortedBy { it.x }
                for (i in 1 until upper.size - 1) {
                    val bias = 1f - i.toFloat() / upper.size
                    val len = eye.height * (0.55f + bias * 0.45f) * (0.35f + rt.mascara / 100f * 0.75f)
                    val angle = (bias - 0.35f) * 0.8f
                    paint.strokeWidth = max(1.1f, eye.width * 0.022f)
                    canvas.drawLine(upper[i].x, upper[i].y - eye.height * 0.04f, upper[i].x + sin(angle) * len * 0.72f, upper[i].y - cos(angle) * len, paint)
                }
            }
        }
        if (rt.browPencil > 0) {
            val tint = browTones[rt.browPencilTone.coerceIn(0, browTones.lastIndex)].color
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb((rt.browPencil / 100f * 184f).roundToInt(), Color.red(tint), Color.green(tint), Color.blue(tint))
                style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
            }
            for (brow in listOf(g.leftBrow, g.rightBrow)) {
                if (brow.size < 3) continue
                val pts = brow.sortedBy { it.x }
                paint.strokeWidth = max(2f, g.faceH * 0.032f * (0.55f + rt.browPencil / 100f * 0.55f))
                val p = Path().apply { moveTo(pts[0].x, pts[0].y); for (i in 1 until pts.size) lineTo(pts[i].x, pts[i].y) }
                canvas.drawPath(p, paint)
            }
        }
    }

    // ---------------------------------------------------------------- warps
    private fun applyGeometry(work: Bitmap, g: Geo, rt: RetouchSettings) {
        if (rt.faceSlim != 0) {
            val k = (rt.faceSlim / 50f).coerceIn(-1f, 1f) * 0.095f
            val rx = g.faceW * 0.58f; val ry = g.faceH * 0.46f
            // Bias the deformation to the lower cheeks/jaw and keep the eye/nose centre anchored.
            warp(work, (g.faceCx - g.faceW * 0.88f).toInt(), (g.topY + g.faceH * 0.06f).toInt(), (g.faceCx + g.faceW * 0.88f).toInt(), (g.chinY + g.faceH * 0.1f).toInt()) { x, y ->
                val dx = x - g.faceCx; val dy = y - g.faceCy
                val centred = dy - g.faceH * 0.16f
                val wt = exp(-((dx * dx) / (rx * rx) + (centred * centred) / (ry * ry)) * 1.9f)
                val edge = (abs(dx) / (g.faceW * 0.62f)).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                Pair(g.faceCx + dx * (1 + k * wt * edge), y)
            }
        }
        if (rt.eyeEnlarge > 0) {
            val amount = rt.eyeEnlarge / 100f
            for (eye in listOf(g.leftEye, g.rightEye)) {
                val r = eye.width * 0.95f
                warp(work, (eye.cx - r).toInt(), (eye.cy - r).toInt(), (eye.cx + r).toInt(), (eye.cy + r).toInt()) { x, y ->
                    val dx = x - eye.cx; val dy = y - eye.cy; val dist = sqrt(dx * dx + dy * dy)
                    if (dist >= r) Pair(x, y) else {
                        val fall = (1 - dist * dist / (r * r)).pow(2)
                        val scale = 1 + amount * 0.135f * fall
                        Pair(eye.cx + dx / scale, eye.cy + dy / scale)
                    }
                }
            }
        }
        if (rt.noseSlim > 0) {
            val amount = rt.noseSlim / 100f
            val r = g.faceW * 0.19f
            val midY = lerp(g.noseBridge.y, g.noseTip.y, 0.62f)
            val span = g.faceH * 0.26f
            warp(work, (g.noseBridge.x - r).toInt(), (midY - span).toInt(), (g.noseBridge.x + r * 2).toInt(), (midY + span).toInt()) { x, y ->
                if (abs(y - midY) >= span) Pair(x, y) else {
                    val axis = lerp(g.noseBridge.x, g.noseTip.x, ((y - g.noseBridge.y) / max(1f, g.noseTip.y - g.noseBridge.y)).coerceIn(-0.2f, 1f))
                    val dx = x - axis
                    if (abs(dx) >= r) Pair(x, y) else {
                        val fx = (1 - dx * dx / (r * r)).pow(2)
                        val fy = cos((y - midY) / span * (Math.PI / 2).toFloat()).pow(2)
                        Pair(axis + dx * (1 + amount * 0.13f * fx * fy), y)
                    }
                }
            }
        }
        if (rt.smile > 0) {
            val amount = rt.smile / 100f
            for (corner in listOf(g.mouthLeft, g.mouthRight)) {
                val r = g.faceW * 0.15f; val lift = g.faceH * 0.017f * amount
                warp(work, (corner.x - r).toInt(), (corner.y - r).toInt(), (corner.x + r).toInt(), (corner.y + r * 0.5f).toInt()) { x, y -> Pair(x, y + lift * gaussian(x - corner.x, y - corner.y, r * 0.72f, r * 0.62f)) }
            }
        }
        if (rt.browLift > 0) {
            val amount = rt.browLift / 100f
            for (brow in listOf(g.leftBrow, g.rightBrow)) {
                if (brow.size < 3) continue
                val center = mean(brow)
                val r = g.faceW * 0.2f; val lift = g.faceH * 0.014f * amount
                warp(work, (center.x - r).toInt(), (center.y - r).toInt(), (center.x + r).toInt(), (center.y + r).toInt()) { x, y -> Pair(x, y + lift * gaussian(x - center.x, y - center.y, r * 0.75f, r * 0.48f)) }
            }
        }
    }

    private fun warp(work: Bitmap, left: Int, top: Int, right: Int, bottom: Int, map: (Float, Float) -> Pair<Float, Float>) {
        val w = work.width; val h = work.height
        val x0 = left.coerceIn(0, w); val y0 = top.coerceIn(0, h); val x1 = right.coerceIn(0, w); val y1 = bottom.coerceIn(0, h)
        if (x1 <= x0 || y1 <= y0) return
        val src = IntArray(w * h); work.getPixels(src, 0, w, 0, 0, w, h)
        val rw = x1 - x0; val rh = y1 - y0
        val region = IntArray(rw * rh); work.getPixels(region, 0, rw, x0, y0, rw, rh)
        for (yy in 0 until rh) for (xx in 0 until rw) {
            val dx = (x0 + xx + 0.5f); val dy = (y0 + yy + 0.5f)
            val (sx, sy) = map(dx, dy)
            if (sx == dx && sy == dy) continue
            val fx = sx - 0.5f; val fy = sy - 0.5f
            if (fx < 0 || fy < 0 || fx > w - 1 || fy > h - 1) continue
            val ix = fx.toInt(); val iy = fy.toInt(); val ix1 = min(w - 1, ix + 1); val iy1 = min(h - 1, iy + 1)
            val tx = fx - ix; val ty = fy - iy
            var result = 0xFF000000.toInt()
            for (shift in intArrayOf(16, 8, 0)) {
                val c00 = (src[iy * w + ix] shr shift) and 255; val c10 = (src[iy * w + ix1] shr shift) and 255
                val c01 = (src[iy1 * w + ix] shr shift) and 255; val c11 = (src[iy1 * w + ix1] shr shift) and 255
                val v = lerp(lerp(c00.toFloat(), c10.toFloat(), tx), lerp(c01.toFloat(), c11.toFloat(), tx), ty).roundToInt().coerceIn(0, 255)
                result = result or (v shl shift)
            }
            region[yy * rw + xx] = result
        }
        work.setPixels(region, 0, rw, x0, y0, rw, rh)
    }

    private fun applyStroke(work: Bitmap, stroke: LiquifyStroke) {
        val w = work.width; val h = work.height
        val x0 = stroke.x0 * w; val y0 = stroke.y0 * h; val x1 = stroke.x1 * w; val y1 = stroke.y1 * h
        val dxMove = x1 - x0; val dyMove = y1 - y0
        if (sqrt(dxMove * dxMove + dyMove * dyMove) < 0.3f) return
        val r = max(4f, stroke.radius * min(w, h))
        val mx = (x0 + x1) / 2f; val my = (y0 + y1) / 2f
        warp(work, (mx - r).toInt(), (my - r).toInt(), (mx + r).toInt(), (my + r).toInt()) { x, y ->
            val dx = x - mx; val dy = y - my; val dist = sqrt(dx * dx + dy * dy)
            if (dist >= r) Pair(x, y) else {
                val fall = (1 - dist * dist / (r * r)).pow(2)
                Pair(x - dxMove * stroke.strength * fall, y - dyMove * stroke.strength * fall)
            }
        }
    }

    // ---------------------------------------------------------------- effects
    private fun applyEffects(work: Bitmap, geometry: FaceGeometry?, fx: EffectSettings) {
        val w = work.width; val h = work.height; val unit = min(w, h).toFloat()
        val canvas = Canvas(work)
        val src = IntArray(w * h); work.getPixels(src, 0, w, 0, 0, w, h)
        if (fx.bokeh > 0) {
            val amount = fx.bokeh / 100f
            val radius = max(2, (unit * 0.024f * (0.35f + amount * 0.8f)).roundToInt())
            val blurred = boxBlur(src, w, h, radius)
            val blurredBitmap = Bitmap.createBitmap(blurred, w, h, Bitmap.Config.ARGB_8888)
            val mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val mc = Canvas(mask); mc.drawColor(Color.WHITE)
            val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK; style = Paint.Style.FILL; maskFilter = BlurMaskFilter(max(3f, unit * 0.012f), BlurMaskFilter.Blur.NORMAL) }
            if (geometry != null && geometry.isValid) {
                val oval = geometry.faceOval.map { PointF(it.x * w, it.y * h) }
                val center = mean(oval)
                mc.drawPath(path(scalePts(oval, center.x, center.y, 1.2f)), clearPaint)
            } else mc.drawOval(RectF(w * 0.25f, h * 0.08f, w * 0.75f, h * 0.88f), clearPaint)
            val bc = Canvas(blurredBitmap)
            val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) }
            bc.drawBitmap(mask, 0f, 0f, maskPaint)
            canvas.drawBitmap(blurredBitmap, 0f, 0f, Paint())
            blurredBitmap.recycle(); mask.recycle()
        }
        if (fx.prism > 0) {
            val out = src.copyOf()
            val maxShift = w * 0.009f * (fx.prism / 100f)
            val cx = w / 2f
            for (y in 0 until h) for (x in 0 until w) {
                val edge = (abs(x - cx) / cx).pow(1.4f)
                val shift = (maxShift * edge).roundToInt()
                val i = y * w + x
                val xr = (x - shift).coerceIn(0, w - 1); val xb = (x + shift).coerceIn(0, w - 1)
                out[i] = (0xFF000000.toInt()) or (src[y * w + xr] and 0x00FF0000) or (src[i] and 0x0000FF00) or (src[y * w + xb] and 0x000000FF)
            }
            work.setPixels(out, 0, w, 0, 0, w, h)
        }
        if (fx.glow > 0) {
            val amount = fx.glow / 100f
            val radius = max(3, (unit * 0.018f).roundToInt())
            val blurred = boxBlur(src, w, h, radius)
            val bmp = Bitmap.createBitmap(blurred, w, h, Bitmap.Config.ARGB_8888)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                alpha = (255 * (amount * 0.62f)).roundToInt().coerceIn(0, 255)
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN)
            }
            canvas.drawBitmap(bmp, 0f, 0f, paint)
            bmp.recycle()
        }
        if (fx.leak > 0) {
            val strength = fx.leak / 100f
            val colors = when (fx.leakTone) { 1 -> intArrayOf(0xFFFF6F95.toInt(), 0xFFFFD0B5.toInt()); 2 -> intArrayOf(0xFF4EA1FF.toInt(), 0xFFB9F1FF.toInt()); else -> intArrayOf(0xFFFF8B4A.toInt(), 0xFFFFE08A.toInt()) }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.SCREEN) }
            val leaks = listOf(
                Triple(w * 1.02f, h * 0.02f, w * 0.72f) to colors[0],
                Triple(w * 0.94f, h * 0.22f, w * 0.38f) to colors[1],
                Triple(-w * 0.04f, h * 0.98f, w * 0.58f) to colors[0]
            )
            for ((geo, color) in leaks) {
                val (cx, cy, radius) = geo
                val a = (Color.alpha(color) * strength).roundToInt().coerceIn(0, 255)
                paint.shader = RadialGradient(cx, cy, radius, intArrayOf(Color.argb((a * 0.74f).roundToInt(), Color.red(color), Color.green(color), Color.blue(color)), Color.argb((a * 0.32f).roundToInt(), Color.red(color), Color.green(color), Color.blue(color)), Color.TRANSPARENT), floatArrayOf(0f, 0.48f, 1f), Shader.TileMode.CLAMP)
                paint.alpha = 255
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            }
        }
    }

    // ---------------------------------------------------------------- helpers
    private fun clamp01(v: Float): Float = v.coerceIn(0f, 1f)
    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
    private fun gaussian(dx: Float, dy: Float, rx: Float, ry: Float): Float {
        val q = dx * dx / (rx * rx) + dy * dy / (ry * ry)
        return if (q >= 1.6f) 0f else exp(-q * 1.6f)
    }
}
