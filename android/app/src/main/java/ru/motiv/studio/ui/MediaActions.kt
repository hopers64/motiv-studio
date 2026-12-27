package ru.motiv.studio.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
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

/** Saves a PNG to Pictures/MOTIV through MediaStore. No storage permission is needed on Android 10+. */
internal fun saveBitmapToGallery(context: Context, bitmap: Bitmap): Boolean {
    val resolver = context.contentResolver
    val name = "motiv_${System.currentTimeMillis()}.png"
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/MOTIV")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        try {
            resolver.openOutputStream(uri)?.use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) error("compress failed")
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
