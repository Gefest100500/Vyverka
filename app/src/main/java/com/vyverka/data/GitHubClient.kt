package com.vyverka.data

import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Тонкий клиент GitHub: список файлов в папке и скачивание. */
object GitHubClient {

    data class RemoteFile(val name: String, val path: String, val downloadUrl: String)

    private const val API = "https://api.github.com"

    fun listFiles(repo: String, path: String, branch: String, token: String): List<RemoteFile> {
        val cleanPath = path.trim().trim('/')
        val url = if (cleanPath.isEmpty()) {
            "$API/repos/$repo/contents?ref=$branch"
        } else {
            "$API/repos/$repo/contents/$cleanPath?ref=$branch"
        }
        val text = request(url, token).inputStream.bufferedReader().use { it.readText() }
        val array = JSONArray(text)
        val files = mutableListOf<RemoteFile>()
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            if (item.optString("type") == "file") {
                files += RemoteFile(
                    name = item.getString("name"),
                    path = item.getString("path"),
                    downloadUrl = item.optString("download_url"),
                )
            }
        }
        return files
    }

    fun download(url: String, token: String): ByteArray =
        request(url, token).inputStream.use { it.readBytes() }

    private fun request(url: String, token: String): HttpURLConnection {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 20_000
        connection.readTimeout = 60_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "Vyverka")
        if (token.isNotBlank()) connection.setRequestProperty("Authorization", "Bearer $token")

        val code = connection.responseCode
        if (code !in 200..299) {
            connection.disconnect()
            throw IOException(
                when (code) {
                    401 -> "Токен не подошёл (401)"
                    403 -> "Нет доступа или превышен лимит (403)"
                    404 -> "Репозиторий или папка не найдены (404)"
                    else -> "GitHub ответил $code"
                }
            )
        }
        return connection
    }
}
