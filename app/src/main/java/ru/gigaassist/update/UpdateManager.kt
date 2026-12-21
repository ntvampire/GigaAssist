package ru.gigaassist.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Менеджер автообновления приложения из релизов GitHub.
 * Проверяет версию, скачивает APK и запускает установку.
 */
class UpdateManager(
    private val context: Context,
    private val githubRepoOwner: String,
    private val githubRepoName: String,
    private val githubToken: String? = null // Токен для повышения лимита запросов
) {

    data class ReleaseInfo(
        val tagName: String,
        val htmlUrl: String,
        val assets: List<Asset>
    ) {
        data class Asset(
            val name: String,
            val downloadUrl: String,
            val size: Long
        )
    }

    /**
     * Проверяет наличие новой версии на GitHub.
     * Возвращает информацию о релизе, если версия новее текущей.
     */
    suspend fun checkForUpdate(): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val currentVersion = context.packageManager.getPackageInfo(
                context.packageName, 0
            ).versionName

            val url = URL("https://api.github.com/repos/$githubRepoOwner/$githubRepoName/releases/latest")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
            githubToken?.let {
                conn.setRequestProperty("Authorization", "Bearer $it")
            }

            if (conn.responseCode == 200) {
                val json = conn.inputStream.bufferedReader().use { it.readText() }
                val obj = JSONObject(json)
                val latestVersion = obj.getString("tag_name").removePrefix("v")

                if (isNewerVersion(latestVersion, currentVersion)) {
                    val assetsArray = obj.getJSONArray("assets")
                    val assets = mutableListOf<ReleaseInfo.Asset>()
                    for (i in 0 until assetsArray.length()) {
                        val assetObj = assetsArray.getJSONObject(i)
                        val name = assetObj.getString("name")
                        if (name.endsWith(".apk")) {
                            assets.add(
                                ReleaseInfo.Asset(
                                    name = name,
                                    downloadUrl = assetObj.getString("browser_download_url"),
                                    size = assetObj.getLong("size")
                                )
                            )
                        }
                    }
                    ReleaseInfo(
                        tagName = obj.getString("tag_name"),
                        htmlUrl = obj.getString("html_url"),
                        assets = assets
                    )
                } else {
                    null // Обновление не требуется
                }
            } else {
                throw Exception("Ошибка проверки обновлений: ${conn.responseCode}")
            }
        }
    }

    /**
     * Сравнивает версии (упрощенно, для формата X.Y.Z).
     */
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
     * Скачивает APK-файл и запускает установку.
     */
    fun downloadAndInstall(release: ReleaseInfo, launcher: ActivityResultLauncher<Intent>?) {
        val asset = release.assets.firstOrNull { it.name.endsWith(".apk") }
            ?: run {
                Toast.makeText(context, "APK-файл не найден в релизе", Toast.LENGTH_LONG).show()
                return
            }

        val request = DownloadManager.Request(Uri.parse(asset.downloadUrl))
            .setTitle("Обновление GigaAssist до ${release.tagName}")
            .setDescription("Загрузка новой версии...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, asset.name)

        val downloadManager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val downloadId = downloadManager.enqueue(request)

        // Регистрация слушателя завершения загрузки
        val onComplete = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
                if (id == downloadId) {
                    ctx?.unregisterReceiver(this)
                    installApk(asset.name)
                }
            }
        }
        context.registerReceiver(onComplete, android.content.IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
    }

    /**
     * Запускает установку APK-файла.
     */
    private fun installApk(apkName: String) {
        val file = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), apkName)
        if (!file.exists()) {
            Toast.makeText(context, "Файл не найден: $apkName", Toast.LENGTH_LONG).show()
            return
        }

        val intent = Intent(Intent.ACTION_VIEW).apply {
            val apkUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
            } else {
                Uri.fromFile(file)
            }
            data = apkUri
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }

        context.startActivity(intent)
    }
}