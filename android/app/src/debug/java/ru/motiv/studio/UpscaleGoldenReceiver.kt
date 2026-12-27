package ru.motiv.studio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ru.motiv.studio.domain.UpscaleEngine
import java.io.File
import kotlin.math.abs

/** Debug-only golden-output capture / migration check; never included in release builds. */
class UpscaleGoldenReceiver : BroadcastReceiver() {
    companion object { private const val TAG = "MOTIV_GOLDEN" }

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val file = File(context.filesDir, "golden_upscale.txt")
                when (intent.getStringExtra("mode")) {
                    "capture" -> {
                        val cpuOnly = intent.getBooleanExtra("cpuOnly", true)
                        val input = Bitmap.createBitmap(150, 100, Bitmap.Config.ARGB_8888)
                        val pixels = IntArray(150 * 100)
                        for (y in 0 until 100) for (x in 0 until 150) {
                            val r = x * 255 / 149
                            val g = y * 255 / 99
                            val b = if ((x / 11 + y / 9) % 2 == 0) 210 else 35
                            pixels[y * 150 + x] = Color.rgb(r, g, b)
                        }
                        input.setPixels(pixels, 0, 150, 0, 0, 150, 100)
                        val t0 = android.os.SystemClock.elapsedRealtime()
                        val out = UpscaleEngine.upscale(context, input, cpuOnly = cpuOnly) {}
                        input.recycle()
                        if (out == null) {
                            Log.e(TAG, "CAPTURE_FAILED ${UpscaleEngine.lastError}")
                        } else {
                            val f = floats(out)
                            val target = File(context.filesDir, if (cpuOnly) "golden_upscale.txt" else "golden_upscale_gpu.txt")
                            target.bufferedWriter().use { w ->
                                w.write("${out.width}\n${out.height}\n")
                                for (v in f) w.write(v.toString() + "\n")
                            }
                            Log.i(TAG, "CAPTURE_OK ${out.width}x${out.height} values=${f.size} bytes=${target.length()} engine=${UpscaleEngine.lastEngine} ms=${android.os.SystemClock.elapsedRealtime() - t0}")
                            out.recycle()
                        }
                    }
                    "compare" -> {
                        val cpuOnly = intent.getBooleanExtra("cpuOnly", true)
                        val lines = file.readLines()
                        val w = lines[0].toInt(); val h = lines[1].toInt()
                        val golden = FloatArray(lines.size - 2) { lines[it + 2].toFloat() }
                        val input = Bitmap.createBitmap(150, 100, Bitmap.Config.ARGB_8888)
                        val pixels = IntArray(150 * 100)
                        for (y in 0 until 100) for (x in 0 until 150) {
                            val r = x * 255 / 149
                            val g = y * 255 / 99
                            val b = if ((x / 11 + y / 9) % 2 == 0) 210 else 35
                            pixels[y * 150 + x] = Color.rgb(r, g, b)
                        }
                        input.setPixels(pixels, 0, 150, 0, 0, 150, 100)
                        val out = UpscaleEngine.upscale(context, input, cpuOnly = cpuOnly) {}
                        input.recycle()
                        if (out == null || out.width != w || out.height != h) {
                            Log.e(TAG, "COMPARE_FAILED result=${out?.width}x${out?.height} expected=${w}x$h error=${UpscaleEngine.lastError}")
                        } else {
                            val f = floats(out)
                            var maxDiff = 0f; var sum = 0.0
                            for (i in golden.indices) { val d = abs(f[i] - golden[i]); if (d > maxDiff) maxDiff = d; sum += d }
                            val msg = "COMPARE_OK size=${w}x$h maxAbsDiff=$maxDiff meanAbsDiff=${sum / golden.size} engine=${UpscaleEngine.lastEngine}"
                            Log.i(TAG, msg)
                            File(context.filesDir, "golden_compare.txt").writeText(msg)
                            out.recycle()
                        }
                    }
                    else -> Log.e(TAG, "UNKNOWN_MODE")
                }
            } catch (t: Throwable) {
                Log.e(TAG, "ERROR", t)
            } finally {
                pending.finish()
            }
        }
    }

    private fun floats(bitmap: Bitmap): FloatArray {
        val out = FloatArray(bitmap.width * bitmap.height * 3)
        val row = IntArray(bitmap.width)
        var k = 0
        for (y in 0 until bitmap.height) {
            bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
            for (x in 0 until bitmap.width) {
                val c = row[x]
                out[k++] = ((c shr 16) and 255) / 255f
                out[k++] = ((c shr 8) and 255) / 255f
                out[k++] = (c and 255) / 255f
            }
        }
        return out
    }
}
