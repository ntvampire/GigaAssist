package ru.gigaassist.update

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

/**
 * Проверяет наличие новой версии приложения на GitHub.
 * Для работы требуется токен доступа к GitHub API (без прав на запись репозитория).
 */
class UpdateChecker(
    private val context: Context,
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
     * Возвращает информацию о последнем релизе, если версия новее текущей.
     */
    suspend fun checkForUpdate(): Result<ReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val currentVersion = context.packageManager.getPackageInfo(
                context.packageName, 0
            ).versionName

            val url = URL("https://api.github.com/repos/ИМЯ_ПОЛЬЗОВАТЕЛЯ/GigaAssist/releases/latest")
            val conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("Accept", "application/vnd.github.v3+json")
            githubToken?.let {
                conn.setRequestProperty("Authorization", "Bearer $it")
            }

            if (conn.responseCode == 200) {
                BufferedReader(InputStreamReader(conn.inputStream)).use { reader ->
                    val json = reader.readText()
                    // TODO: Парсинг JSON (Moshi/Gson)
                    // Сравнение версии из tagName с currentVersion
                    // Если новее - вернуть ReleaseInfo
                }
            }
            null // Заглушка
        }
    }
}