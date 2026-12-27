package ru.motiv.studio.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ru.motiv.studio.model.UpdateInfo
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * Downloads an APK from the signed update feed into the app's own external
 * files directory, verifies SHA-256 and hands it to the system installer.
 * Android always shows the final confirmation dialog; silent self-replacement
 * is intentionally not attempted.
 */
object ApkUpdater {
    fun canRequestInstall(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openInstallPermission(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startActivity(installPermissionIntent(context) ?: return)
        }
    }

    fun installPermissionIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        return Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun updatesDir(context: Context): File {
        val base = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        return File(base, "updates").apply { mkdirs() }
    }

    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    suspend fun download(context: Context, info: UpdateInfo, onProgress: (Int) -> Unit): File = withContext(Dispatchers.IO) {
        val target = File(updatesDir(context), "motiv-${info.versionCode}.apk")
        if (target.exists() && hex(MessageDigest.getInstance("SHA-256").digest(target.readBytes())) == info.sha256) {
            onProgress(100)
            return@withContext target
        }
        val temp = File(updatesDir(context), "motiv-${info.versionCode}.apk.part")
        if (temp.exists()) temp.delete()
        val connection = (URL(info.apkUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/vnd.android.package-archive, application/octet-stream")
            setRequestProperty("User-Agent", "MotivAndroid/${ru.motiv.studio.BuildConfig.VERSION_NAME}")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("Не удалось скачать обновление (код ${connection.responseCode})")
            val total = if (connection.contentLengthLong > 0) connection.contentLengthLong else info.sizeBytes
            val digest = MessageDigest.getInstance("SHA-256")
            var received = 0L
            var lastPercent = -1
            connection.inputStream.use { input ->
                temp.outputStream().use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        digest.update(buffer, 0, read)
                        received += read
                        if (total > 0) {
                            val percent = ((received * 100L) / total).toInt().coerceIn(0, 100)
                            if (percent != lastPercent) {
                                lastPercent = percent
                                onProgress(percent)
                            }
                        }
                    }
                }
            }
            if (info.sizeBytes > 0 && received != info.sizeBytes) throw IOException("Файл скачан не полностью")
            val hash = hex(digest.digest())
            if (!hash.equals(info.sha256, ignoreCase = true)) throw IOException("Контрольная сумма не совпала — файл отклонён")
            if (target.exists()) target.delete()
            if (!temp.renameTo(target)) throw IOException("Не удалось сохранить обновление")
            onProgress(100)
            target
        } catch (error: Throwable) {
            runCatching { temp.delete() }
            throw error
        } finally {
            connection.disconnect()
        }
    }

    fun install(context: Context, file: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", file)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
