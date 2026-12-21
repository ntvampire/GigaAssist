package ru.gigaassist.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Автообновление приложения из релизов GitHub (`repos/<owner>/<repo>/releases/latest`).
 *
 * Поток: проверить tag_name против versionName приложения → скачать APK из assets релиза
 * во внутренний кэш (без разрешений на внешнее хранилище) → ACTION_VIEW через FileProvider.
 * Тумблера нет — пункт «Проверить обновления» вызывается вручную из настроек.
 */
class UpdateManager(
    private val context: Context,
    private val githubRepoOwner: String,
    private val githubRepoName: String
) {

    data class ReleaseInfo(
        val tagName: String,
        val htmlUrl: String,
        val apkName: String,
        val apkUrl: String,
        val size: Long
    )

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .build()

    /** Текущая versionName приложения. */
    val currentVersion: String
        get() = try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0"
        } catch (e: Exception) {
            "0.0"
        }

    /**
     * Проверяет наличие новой версии на GitHub.
     * Возвращает ReleaseInfo, если версия новее текущей; null — если уже последняя.
     */
    suspend fun checkForUpdate(): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val url = java.net.URL("https://api.github.com/repos/$githubRepoOwner/$githubRepoName/releases/latest")
            val conn = url.openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
            conn.connectTimeout = 30_000
            conn.readTimeout = 10_000

            if (conn.responseCode != 200) {
                throw Exception("GitHub API: ${conn.responseCode}")
            }

            val json = conn.inputStream.bufferedReader().use { it.readText() }
            val obj = JSONObject(json)
            val latestTag = obj.getString("tag_name").removePrefix("v")
            if (!isNewerVersion(latestTag, currentVersion)) {
                return@runCatching null
            }

            val assetsArray = obj.getJSONArray("assets")
            var apkName = ""
            var apkUrl = ""
            var apkSize = 0L
            for (i in 0 until assetsArray.length()) {
                val assetObj = assetsArray.getJSONObject(i)
                val name = assetObj.getString("name")
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkName = name
                    apkUrl = assetObj.getString("browser_download_url")
                    apkSize = assetObj.optLong("size", 0L)
                    break
                }
            }
            if (apkUrl.isEmpty()) {
                throw Exception("В релизе $latestTag нет APK-файла")
            }

            ReleaseInfo(
                tagName = obj.getString("tag_name"),
                htmlUrl = obj.optString("html_url", ""),
                apkName = apkName,
                apkUrl = apkUrl,
                size = apkSize
            )
        }
    }

    /**
     * Скачивает APK релиза во внутренний кэш и запускает установку.
     * Возвращает true при успешном запуске установки.
     */
    suspend fun downloadAndInstall(release: ReleaseInfo): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val apkFile = File(context.cacheDir, "update-${release.tagName}.apk")
            val request = Request.Builder().url(release.apkUrl).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw Exception("Скачивание APK: HTTP ${response.code}")
                }
                response.body?.byteStream()?.use { input ->
                    apkFile.outputStream().use { output -> input.copyTo(output) }
                } ?: throw Exception("Пустой ответ при скачивании APK")
            }
            if (apkFile.length() == 0L) {
                throw Exception("Скачан пустой APK")
            }
            installApk(apkFile)
            true
        }.getOrElse { e ->
            withContext(Dispatchers.Main) {
                Toast.makeText(context, "Обновление не удалось: ${e.message}", Toast.LENGTH_LONG).show()
            }
            false
        }
    }

    private fun installApk(apkFile: File) {
        if (!apkFile.exists()) return
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!context.packageManager.canRequestPackageInstalls()) {
                val settings = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(settings)
                Toast.makeText(context, "Разрешите установку из этого источника и повторите", Toast.LENGTH_LONG).show()
                return
            }
        }
        context.startActivity(intent)
    }

    private fun isNewerVersion(remote: String, local: String): Boolean {
        fun parse(v: String): List<Int> = v.split(".").map { it.toIntOrNull() ?: 0 }
        val r = parse(remote)
        val l = parse(local)
        for (i in 0 until maxOf(r.size, l.size)) {
            val rv = r.getOrElse(i) { 0 }
            val lv = l.getOrElse(i) { 0 }
            if (rv > lv) return true
            if (rv < lv) return false
        }
        return false
    }

    /**
     * Ищет в списке релизов первый (самый новый) новее установленной versionName.
     * Фолбэк, когда releases/latest отдаёт устаревший тег (индексация флага latest / 403).
     * Публичное репо — анонимно; rate-limit ~60/ч/IP хватает для ручных проверок.
     */
    suspend fun findNewerReleaseFromList(): ReleaseInfo? = withContext(Dispatchers.IO) {
        runCatching {
            val url = java.net.URL("https://api.github.com/repos/$githubRepoOwner/$githubRepoName/releases?per_page=30")
            val conn = url.openConnection() as java.net.HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
            conn.connectTimeout = 30_000
            conn.readTimeout = 10_000
            if (conn.responseCode != 200) return@runCatching null
            val arr = org.json.JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val tag = obj.getString("tag_name").removePrefix("v")
                if (!isNewerVersion(tag, currentVersion)) continue
                val assets = obj.getJSONArray("assets")
                var apkName = ""
                var apkUrl = ""
                var apkSize = 0L
                for (j in 0 until assets.length()) {
                    val a = assets.getJSONObject(j)
                    val n = a.getString("name")
                    if (n.endsWith(".apk", ignoreCase = true)) { apkName = n; apkUrl = a.getString("browser_download_url"); apkSize = a.optLong("size", 0L); break }
                }
                if (apkUrl.isNotEmpty()) {
                    return@runCatching ReleaseInfo(
                        tagName = obj.getString("tag_name"),
                        htmlUrl = obj.optString("html_url", ""),
                        apkName = apkName,
                        apkUrl = apkUrl,
                        size = apkSize
                    )
                }
            }
            null
        }.getOrNull()
    }
}
// end update manager (github releases, internal cache install)