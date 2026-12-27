package ru.motiv.studio.domain

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import com.google.ai.edge.litert.Accelerator
import com.google.ai.edge.litert.CompiledModel
import com.google.ai.edge.litert.Environment
import com.google.ai.edge.litert.TensorBuffer
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * On-device Real-ESRGAN x4 v3 (BSD-3-Clause) via LiteRT CompiledModel.
 * Input: signature "serving_default", float [1,128,128,3] NHWC RGB in [0..1].
 * Output: float [1,3,512,512] NCHW. Tiles are downsampled 2:1 to a 2× super-resolution.
 * Model creation, inference and closing are confined to one background thread.
 */
object UpscaleEngine {
    private const val TILE = 128
    private const val OUT = 512
    private const val OUT_TILE = 256
    private const val MODEL = "models/realesr_general_x4v3.tflite"
    private const val SIGNATURE = "serving_default"
    private const val INPUT_FLOATS = TILE * TILE * 3
    private const val OUTPUT_FLOATS = 3 * OUT * OUT
    private const val MAX_INPUT_SIDE = 1280
    private const val TAG = "MOTIV_Upscale"

    /** Dedicated single thread: LiteRT requires create/run/close on the same background thread. */
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "motiv-upscale").apply { isDaemon = true }
    }.asCoroutineDispatcher()

    @Volatile var lastError: String? = null
        private set
    @Volatile var lastEngine: String = ""
        private set

    private class Session(
        val mode: String,
        val environment: Environment,
        val model: CompiledModel,
        val inputs: List<TensorBuffer>,
        val outputs: List<TensorBuffer>
    ) : AutoCloseable {
        override fun close() {
            for (b in inputs + outputs) runCatching { b.close() }
            runCatching { model.close() }
            runCatching { environment.close() }
        }
    }

    private fun openSession(context: Context, cpuOnly: Boolean): Session {
        val attempts = if (cpuOnly) listOf("CPU") else listOf("GPU+CPU", "CPU")
        var failure: Throwable? = null
        for (mode in attempts) {
            var env: Environment? = null
            var model: CompiledModel? = null
            var inputs: List<TensorBuffer>? = null
            var outputs: List<TensorBuffer>? = null
            try {
                env = Environment.create(context)
                val threads = min(4, Runtime.getRuntime().availableProcessors().coerceAtLeast(1))
                val options = if (mode == "CPU") {
                    CompiledModel.Options(Accelerator.CPU).apply {
                        cpuOptions = CompiledModel.CpuOptions(numThreads = threads)
                    }
                } else {
                    // GPU handles supported ops; the CPU is a second accelerator for the rest.
                    CompiledModel.Options(Accelerator.GPU, Accelerator.CPU)
                }
                model = CompiledModel.create(context.assets, MODEL, options, env)
                inputs = model.createInputBuffers(SIGNATURE)
                outputs = model.createOutputBuffers(SIGNATURE)
                check(inputs.size == 1 && outputs.size == 1) { "Неожиданные сигнатуры модели" }
                // Warm-up compiles GPU shaders / XNNPACK kernels before the user waits on progress.
                inputs[0].writeFloat(FloatArray(INPUT_FLOATS))
                model.run(inputs, outputs, SIGNATURE)
                val warm = outputs[0].readFloat()
                check(warm.size == OUTPUT_FLOATS) { "Неожиданный размер выхода модели" }
                Log.i(TAG, "LiteRT ready: $mode")
                return Session(mode, env, model, inputs, outputs)
            } catch (t: Throwable) {
                failure = t
                Log.w(TAG, "LiteRT $mode unavailable: ${t.message}")
                for (b in (inputs.orEmpty() + outputs.orEmpty())) runCatching { b.close() }
                runCatching { model?.close() }
                runCatching { env?.close() }
            }
        }
        throw failure ?: IllegalStateException("LiteRT session is unavailable")
    }

    suspend fun upscale(context: Context, source: Bitmap, cpuOnly: Boolean = false, onProgress: (Float) -> Unit): Bitmap? =
        withContext(executor) {
            lastError = null
            lastEngine = ""
            var session: Session? = null
            var scaled: Bitmap? = null
            try {
                val opened = openSession(context, cpuOnly)
                session = opened
                lastEngine = "LiteRT ${opened.mode}"
                val longest = max(source.width, source.height)
                var work = source
                if (longest > MAX_INPUT_SIDE) {
                    val k = MAX_INPUT_SIDE.toFloat() / longest
                    scaled = Bitmap.createScaledBitmap(source, max(1, (source.width * k).roundToInt()), max(1, (source.height * k).roundToInt()), true)
                    work = scaled!!
                }
                val sw = work.width; val sh = work.height
                val outW = sw * 2; val outH = sh * 2
                val outPixels = IntArray(outW * outH)
                val srcPixels = IntArray(sw * sh)
                work.getPixels(srcPixels, 0, sw, 0, 0, sw, sh)
                val inFloats = FloatArray(INPUT_FLOATS)
                val tilesX = (sw + TILE - 1) / TILE
                val tilesY = (sh + TILE - 1) / TILE
                val total = tilesX * tilesY
                var done = 0
                for (ty in 0 until tilesY) {
                    val startY = min(ty * TILE, max(0, sh - TILE))
                    for (tx in 0 until tilesX) {
                        val startX = min(tx * TILE, max(0, sw - TILE))
                        var k = 0
                        for (yy in 0 until TILE) {
                            val sy = (startY + yy).coerceIn(0, sh - 1)
                            for (xx in 0 until TILE) {
                                val sx = (startX + xx).coerceIn(0, sw - 1)
                                val c = srcPixels[sy * sw + sx]
                                inFloats[k++] = ((c shr 16) and 0xFF) / 255f
                                inFloats[k++] = ((c shr 8) and 0xFF) / 255f
                                inFloats[k++] = (c and 0xFF) / 255f
                            }
                        }
                        opened.inputs[0].writeFloat(inFloats)
                        opened.model.run(opened.inputs, opened.outputs, SIGNATURE)
                        val out = opened.outputs[0].readFloat()
                        check(out.size == OUTPUT_FLOATS) { "Неожиданный размер выхода апскейла" }
                        // NCHW [1,3,512,512] -> downsample 2×2 to a 256×256 2× tile.
                        val dstX0 = startX * 2; val dstY0 = startY * 2
                        for (dy in 0 until OUT_TILE) {
                            val py = dstY0 + dy
                            if (py >= outH) continue
                            val oy = dy * 2
                            for (dx in 0 until OUT_TILE) {
                                val px = dstX0 + dx
                                if (px >= outW) continue
                                val ox = dx * 2
                                var r = 0f; var g = 0f; var b = 0f
                                for (iy in 0..1) {
                                    val y = oy + iy
                                    for (ix in 0..1) {
                                        val x = ox + ix
                                        val p = y * OUT + x
                                        r += out[p]
                                        g += out[OUT * OUT + p]
                                        b += out[2 * OUT * OUT + p]
                                    }
                                }
                                r = (r * 0.25f).coerceIn(0f, 1f); g = (g * 0.25f).coerceIn(0f, 1f); b = (b * 0.25f).coerceIn(0f, 1f)
                                outPixels[py * outW + px] = (0xFF shl 24) or ((r * 255f).roundToInt() shl 16) or ((g * 255f).roundToInt() shl 8) or (b * 255f).roundToInt()
                            }
                        }
                        done++
                        onProgress(done.toFloat() / total)
                    }
                }
                val result = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
                result.setPixels(outPixels, 0, outW, 0, 0, outW, outH)
                result
            } catch (e: OutOfMemoryError) {
                lastError = "Недостаточно памяти для AI Upscale. Попробуйте фото меньше."
                null
            } catch (e: Throwable) {
                Log.e(TAG, "Upscale failed", e)
                lastError = "AI Upscale не сработал: ${e.message?.take(120) ?: "неизвестная ошибка"}"
                null
            } finally {
                runCatching { session?.close() }
                scaled?.let { if (!it.isRecycled) it.recycle() }
            }
        }
}
