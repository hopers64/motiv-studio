package ru.motiv.studio.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import ru.motiv.studio.model.ExportFormat
import java.io.File
import java.io.FileOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** Decodes a picker URI into a memory-friendly ARGB bitmap (longest side ≤ 2400 px). */
internal fun decodeFromUri(context: Context, uri: Uri): Bitmap? {
    val resolver = context.contentResolver
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > 3000) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) } ?: return null
        val longest = max(decoded.width, decoded.height)
        if (longest <= 2400) decoded else {
            val scale = 2400f / longest
            val scaled = Bitmap.createScaledBitmap(decoded, (decoded.width * scale).roundToInt().coerceAtLeast(1), (decoded.height * scale).roundToInt().coerceAtLeast(1), true)
            if (scaled !== decoded) decoded.recycle()
            scaled
        }
    }.getOrNull()
}

internal fun isFormatSupported(format: ExportFormat): Boolean = format != ExportFormat.HEIF

private fun compressFormat(format: ExportFormat): Bitmap.CompressFormat = when (format) {
    ExportFormat.PNG -> Bitmap.CompressFormat.PNG
    ExportFormat.JPEG -> Bitmap.CompressFormat.JPEG
    ExportFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
    // HEIF encoding is not exposed by Bitmap.compress on all devices; keep a JPEG fallback (the
    // format is currently hidden from the export chooser).
    ExportFormat.HEIF -> Bitmap.CompressFormat.JPEG
}

private fun compressBitmap(bitmap: Bitmap, format: ExportFormat, quality: Int, out: java.io.OutputStream): Boolean {
    // JPEG has no alpha; flatten transparent pixels onto warm paper first so a PNG cutout exported as
    // JPG doesn't turn black.
    if (format == ExportFormat.JPEG && bitmap.hasAlpha()) {
        val flat = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(flat)
        canvas.drawColor(0xFFF3F4EE.toInt())
        canvas.drawBitmap(bitmap, 0f, 0f, null)
        val ok = flat.compress(compressFormat(format), quality.coerceIn(40, 100), out)
        flat.recycle(); return ok
    }
    return bitmap.compress(compressFormat(format), quality.coerceIn(1, 100), out)
}

/** Saves the result to Pictures/MOTIV through MediaStore. No storage permission is needed on Android 10+. */
internal fun saveBitmapToGallery(context: Context, bitmap: Bitmap, format: ExportFormat = ExportFormat.PNG, quality: Int = 94): Boolean {
    val resolver = context.contentResolver
    val name = "motiv_${System.currentTimeMillis()}.${format.ext}"
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, format.mime)
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MOTIV")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        try {
            resolver.openOutputStream(uri)?.use { stream ->
                if (!compressBitmap(bitmap, format, quality, stream)) error("compress failed")
            } ?: error("no output stream")
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            true
        } catch (_: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            false
        }
    } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Media.insertImage(resolver, bitmap, name, "MOTIV") != null
    }
}

/** Writes a private cache copy and opens the system share sheet via our FileProvider. */
internal fun shareBitmap(context: Context, bitmap: Bitmap, format: ExportFormat, quality: Int): Boolean = runCatching {
    val dir = File(context.cacheDir, "shared").apply { mkdirs() }
    // Share only the latest export so cache doesn't grow indefinitely.
    dir.listFiles()?.forEach { if (it.isFile) it.delete() }
    val file = File(dir, "motiv_share.${format.ext}")
    FileOutputStream(file).use { out -> if (!compressBitmap(bitmap, format, quality, out)) error("compress failed") }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = format.mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Поделиться кадром").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    true
}.getOrDefault(false)
