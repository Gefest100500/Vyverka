package com.vyverka.data

import com.vyverka.BuildConfig
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Проверка обновлений по публичной папке Яндекс.Диска.
 *
 * В папке лежат файлы вида `Vyverka-1.2.4-release.apk`; берём самый свежий,
 * сравниваем с текущей версией приложения.
 */
object UpdateChecker {

    private const val PUBLIC_KEY = "https://disk.yandex.ru/d/WY9PLgLfM04WbQ"
    private const val API = "https://cloud-api.yandex.net/v1/disk/public/resources"
    private val apkPattern = Regex("""(?i)^(?:vyverka|coremobile|core-mobile)-(\d+(?:\.\d+){1,2})-release\.apk$""")

    data class Update(
        val version: String,
        val url: String,
        val size: Long,
    )

    /** Возвращает обновление, если в папке есть APK новее установленного. */
    fun check(): Update? {
        val files = listFiles()
        val candidates = files.mapNotNull { (name, meta) ->
            val match = apkPattern.find(name) ?: return@mapNotNull null
            val version = match.groupValues[1]
            Triple(version, name, meta)
        }
        val latest = candidates.maxWithOrNull { left, right -> compareVersions(left.first, right.first) }
            ?: return null
        if (!isNewer(latest.first, BuildConfig.VERSION_NAME)) return null
        val url = latest.third.downloadUrl ?: downloadHref("/" + latest.second) ?: return null
        return Update(version = latest.first, url = url, size = latest.third.size)
    }

    fun download(url: String, destination: File, onProgress: (Float) -> Unit) {
        val connection = open(url)
        try {
            val total = connection.contentLengthLong
            destination.parentFile?.mkdirs()
            connection.inputStream.use { input ->
                destination.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var readTotal = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        readTotal += read
                        if (total > 0) onProgress((readTotal.toFloat() / total).coerceIn(0f, 1f))
                    }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private data class Meta(val path: String, val size: Long, val downloadUrl: String?)

    private fun listFiles(): List<Pair<String, Meta>> {
        val encoded = URLEncoder.encode(PUBLIC_KEY, "UTF-8")
        val url = "$API?public_key=$encoded&path=%2F&limit=200&sort=modified"
        val text = open(url).inputStream.bufferedReader().use { it.readText() }
        val items = JSONObject(text)
            .optJSONObject("_embedded")
            ?.optJSONArray("items")
            ?: return emptyList()
        val result = mutableListOf<Pair<String, Meta>>()
        for (index in 0 until items.length()) {
            val item = items.optJSONObject(index) ?: continue
            if (item.optString("type") != "file") continue
            result += item.optString("name") to Meta(
                path = item.optString("path"),
                size = item.optLong("size"),
                downloadUrl = item.optString("file").takeIf { it.isNotBlank() },
            )
        }
        return result
    }

    private fun downloadHref(path: String): String? {
        val encoded = URLEncoder.encode(PUBLIC_KEY, "UTF-8")
        val encodedPath = URLEncoder.encode(path, "UTF-8")
        val url = "$API/download?public_key=$encoded&path=$encodedPath"
        val text = open(url).inputStream.bufferedReader().use { it.readText() }
        return JSONObject(text).optString("href").takeIf { it.isNotBlank() }
    }

    private fun open(url: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 20_000
        connection.readTimeout = 60_000
        connection.instanceFollowRedirects = true
        connection.setRequestProperty("User-Agent", "Vyverka")
        val code = connection.responseCode
        if (code !in 200..299) {
            connection.disconnect()
            throw IOException("Яндекс.Диск ответил $code")
        }
        return connection
    }

    private fun compareVersions(left: String, right: String): Int {
        val a = left.split('.').map { it.toIntOrNull() ?: 0 }
        val b = right.split('.').map { it.toIntOrNull() ?: 0 }
        for (index in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(index) { 0 }
            val y = b.getOrElse(index) { 0 }
            if (x != y) return x.compareTo(y)
        }
        return 0
    }

    fun isNewer(remote: String, current: String): Boolean = compareVersions(remote, current) > 0
}

/** Настройка «проверять обновления при запуске». */
class UpdatePrefs(context: android.content.Context) {
    private val prefs = context.getSharedPreferences("updates", android.content.Context.MODE_PRIVATE)

    var autoCheck: Boolean
        get() = prefs.getBoolean("auto_check", true)
        set(value) = prefs.edit().putBoolean("auto_check", value).apply()
}
