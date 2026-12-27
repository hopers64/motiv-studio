package ru.motiv.studio.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.SegmentationMask
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteOrder
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

/** On-device ML Kit selfie segmentation. No bitmap ever leaves the process. */
object BackgroundAi {
    /**
     * Returns a full-resolution copy of [source] where only the person remains, with a soft alpha.
     * ML Kit's mask is a row-major float buffer (0..1 foreground confidence), possibly smaller than
     * the input image, so it is sampled with nearest-neighbour at output pixel centres.
     */
    suspend fun cutout(source: Bitmap): Bitmap? = withContext(Dispatchers.IO) {
        var segmenter: com.google.mlkit.vision.segmentation.Segmenter? = null
        var working: Bitmap? = null
        try {
            // Segmentation runs on a bounded copy. This keeps peak memory low on 12–48 MP photos
            // and prevents the native detector from being killed by the OS during a picker return.
            val longest = max(source.width, source.height)
            working = if (longest > 1600) {
                val k = 1600f / longest
                Bitmap.createScaledBitmap(source, max(1, (source.width * k).roundToInt()), max(1, (source.height * k).roundToInt()), true)
            } else source
            val options = SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build()
            segmenter = Segmentation.getClient(options)
            val image = InputImage.fromBitmap(working, 0)
            val mask: SegmentationMask = Tasks.await(segmenter.process(image), 35, TimeUnit.SECONDS)
            val mw = mask.width; val mh = mask.height
            val buffer = mask.buffer
            buffer.order(ByteOrder.nativeOrder())
            buffer.rewind()
            val count = mw * mh
            val confidence = FloatArray(count)
            for (i in 0 until count) confidence[i] = if (buffer.hasRemaining()) buffer.float.coerceIn(0f, 1f) else 0f
            val w = working.width; val h = working.height
            val src = IntArray(w * h)
            working.getPixels(src, 0, w, 0, 0, w, h)
            val out = IntArray(w * h)
            // Soft edge: confidence 0.12..0.88 maps smoothly to alpha, preserving anti-aliased hairs.
            for (y in 0 until h) {
                val my = (y.toLong() * mh / h).toInt().coerceIn(0, mh - 1)
                for (x in 0 until w) {
                    val mx = (x.toLong() * mw / w).toInt().coerceIn(0, mw - 1)
                    val c = confidence[my * mw + mx]
                    val a = ((c - 0.10f) / 0.80f).coerceIn(0f, 1f)
                    // Ease the alpha curve so edges don't look jagged.
                    val alpha = (a * a * (3f - 2f * a) * 255f).roundToInt().coerceIn(0, 255)
                    out[y * w + x] = (src[y * w + x] and 0x00FFFFFF) or (alpha shl 24)
                }
            }
            val result = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            result.setPixels(out, 0, w, 0, 0, w, h)
            result
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { segmenter?.close() }
            if (working != null && working !== source) runCatching { working?.recycle() }
        }
    }
}

data class OcrResult(val text: String, val lines: List<String>)

/**
 * Fully offline OCR powered by Tesseract 4 (tessdata_fast rus + eng, Apache-2.0). The traineddata
 * files are bundled in assets and copied once into app-private storage. No photos leave the device.
 * (Google ML Kit Text Recognition does not ship a Cyrillic model, so it cannot satisfy our Russian
 * OCR requirement.)
 */
object OcrEngine {
    suspend fun recognize(context: Context, source: Bitmap): OcrResult = withContext(Dispatchers.IO) {
        val dataDir = File(context.filesDir, "ocr").apply { mkdirs() }
        val tessDir = File(dataDir, "tessdata").apply { mkdirs() }
        for (name in listOf("rus.traineddata", "eng.traineddata")) {
            val target = File(tessDir, name)
            if (!target.exists() || target.length() < 100_000) {
                context.assets.open("tessdata/$name").use { input -> FileOutputStream(target).use { out -> input.copyTo(out) } }
            }
        }
        // Upscale very small inputs to give Tesseract more pixels per glyph.
        val prepared = if (max(source.width, source.height) < 1200) {
            val k = 1400f / max(source.width, source.height)
            Bitmap.createScaledBitmap(source, (source.width * k).roundToInt(), (source.height * k).roundToInt(), true)
        } else source
        val api = TessBaseAPI()
        try {
            if (!api.init(dataDir.absolutePath, "rus+eng")) return@withContext OcrResult("", emptyList())
            api.setImage(prepared)
            api.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            val raw = api.utF8Text ?: ""
            val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
            OcrResult(lines.joinToString("\n"), lines)
        } catch (_: Throwable) {
            OcrResult("", emptyList())
        } finally {
            runCatching { api.recycle() }
            if (prepared !== source) prepared.recycle()
        }
    }
}
