package ru.motiv.studio.domain

import android.content.Context
import android.graphics.Bitmap
import org.tensorflow.lite.Interpreter
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * On-device Real-ESRGAN x4 (RealESRGAN-general-x4v3, BSD-3-Clause) via TensorFlow Lite.
 * The network has a fixed 128×128×3 RGB [0..1] NHWC input and returns [1,3,512,512] NCHW.
 * To keep memory and time bounded we tile the photo, and downsample each 4× tile output 2:1, so
 * the visible result is a 2× super-resolution with reduced tile seams. Inference is strictly local.
 */
object UpscaleEngine {
    private const val TILE = 128
    private const val MODEL = "models/realesr_general_x4v3.tflite"
    private const val MAX_INPUT_SIDE = 1280
    @Volatile var lastError: String? = null
        private set

    suspend fun upscale(context: Context, source: Bitmap, onProgress: (Float) -> Unit): Bitmap? {
        lastError = null
        var interpreter: Interpreter? = null
        var scaled: Bitmap? = null
        try {
            val options = Interpreter.Options().apply { setNumThreads(min(4, Runtime.getRuntime().availableProcessors().coerceAtLeast(1))) }
            interpreter = Interpreter(loadModel(context), options)
            val input = interpreter.getInputTensor(0)
            val output = interpreter.getOutputTensor(0)
            if (input.shape().contentEquals(intArrayOf(1, TILE, TILE, 3)) && output.shape().contentEquals(intArrayOf(1, 3, 512, 512))) {
                // validated contract
            } else {
                lastError = "Неожиданная сигнатура модели апскейла"; return null
            }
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
            val inBuffer = ByteBuffer.allocateDirect(TILE * TILE * 3 * 4).order(ByteOrder.nativeOrder())
            val outArray = Array(1) { Array(3) { Array(512) { FloatArray(512) } } }
            val tilesX = (sw + TILE - 1) / TILE
            val tilesY = (sh + TILE - 1) / TILE
            val total = tilesX * tilesY
            var done = 0
            for (ty in 0 until tilesY) {
                val startY = min(ty * TILE, max(0, sh - TILE))
                for (tx in 0 until tilesX) {
                    val startX = min(tx * TILE, max(0, sw - TILE))
                    inBuffer.rewind()
                    for (yy in 0 until TILE) {
                        val sy = (startY + yy).coerceIn(0, sh - 1)
                        for (xx in 0 until TILE) {
                            val sx = (startX + xx).coerceIn(0, sw - 1)
                            val c = srcPixels[sy * sw + sx]
                            inBuffer.putFloat(((c shr 16) and 0xFF) / 255f)
                            inBuffer.putFloat(((c shr 8) and 0xFF) / 255f)
                            inBuffer.putFloat((c and 0xFF) / 255f)
                        }
                    }
                    inBuffer.rewind()
                    interpreter.run(inBuffer, outArray)
                    val out = outArray[0]
                    // Downsample 512 -> 256 (4× model -> 2× result), 2×2 average in linear-ish space.
                    val dstX0 = startX * 2; val dstY0 = startY * 2
                    for (dy in 0 until 256) {
                        val py = dstY0 + dy
                        if (py >= outH) continue
                        val oy = dy * 2
                        for (dx in 0 until 256) {
                            val px = dstX0 + dx
                            if (px >= outW) continue
                            val ox = dx * 2
                            var r = 0f; var g = 0f; var b = 0f
                            for (iy in 0..1) for (ix in 0..1) {
                                val y = oy + iy; val x = ox + ix
                                r += out[0][y][x]; g += out[1][y][x]; b += out[2][y][x]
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
            return result
        } catch (e: OutOfMemoryError) {
            lastError = "Недостаточно памяти для AI Upscale. Попробуйте фото меньше."
            return null
        } catch (e: Throwable) {
            lastError = "AI Upscale не сработал: ${e.message?.take(120) ?: "неизвестная ошибка"}"
            return null
        } finally {
            runCatching { interpreter?.close() }
            scaled?.let { if (!it.isRecycled) it.recycle() }
        }
    }

    private fun loadModel(context: Context): MappedByteBuffer {
        context.assets.openFd(MODEL).use { fd ->
            FileInputStream(fd.fileDescriptor).use { input ->
                return input.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
            }
        }
    }
}
