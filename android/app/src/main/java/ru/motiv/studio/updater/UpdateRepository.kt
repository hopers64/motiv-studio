package ru.motiv.studio.updater

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import ru.motiv.studio.BuildConfig
import ru.motiv.studio.model.UpdateInfo
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * The update feed is a small static JSON file hosted next to the website.
 * No account, device identifier or analytics data is sent.
 */
object UpdateRepository {
    const val MANIFEST_URL = "https://hopers64.github.io/motiv-studio/downloads/updates.json"

    fun isNewer(latestVersionCode: Int, currentVersionCode: Int): Boolean = latestVersionCode > currentVersionCode

    suspend fun fetch(): UpdateInfo = withContext(Dispatchers.IO) {
        val connection = (URL("$MANIFEST_URL?t=${System.currentTimeMillis()}").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Cache-Control", "no-cache")
            setRequestProperty("User-Agent", "MotivAndroid/${BuildConfig.VERSION_NAME}")
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("Сервер обновлений ответил кодом ${connection.responseCode}")
            }
            val text = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val json = JSONObject(text)
            val notesArray = json.optJSONArray("notes")
            val notes = buildList {
                if (notesArray != null) for (i in 0 until notesArray.length()) add(notesArray.optString(i))
            }
            val info = UpdateInfo(
                versionCode = json.getInt("versionCode"),
                versionName = json.getString("versionName"),
                apkUrl = json.getString("apkUrl"),
                sha256 = json.getString("sha256").lowercase(),
                sizeBytes = json.optLong("sizeBytes", 0L),
                releasedAt = json.optString("releasedAt"),
                notes = notes,
                mandatory = json.optBoolean("mandatory", false)
            )
            if (info.versionCode <= 0 || info.versionName.isBlank()) throw IOException("Некорректный манифест обновления")
            if (!info.apkUrl.startsWith("https://")) throw IOException("Ссылка на обновление должна использовать HTTPS")
            if (!Regex("^[0-9a-f]{64}$").matches(info.sha256)) throw IOException("В манифесте нет контрольной суммы SHA-256")
            info
        } finally {
            connection.disconnect()
        }
    }
}
