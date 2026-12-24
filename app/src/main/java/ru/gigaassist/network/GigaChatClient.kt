package ru.gigaassist.network

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import ru.gigaassist.data.Repository
import java.util.concurrent.TimeUnit

/**
 * Клиент Cloud.ru Foundation Models (OpenAI-совместимый GigaChat API).
 * Ключ cloud.ru передаётся напрямую в `Authorization: Bearer <API-ключ>`.
 */
class GigaChatClient(
    private val context: Context,
    private val repository: Repository
) {
    private val apiService: ApiService

    init {
        val logging = HttpLoggingInterceptor { message -> Log.d("GigaChatAPI", message) }
            .apply {
                redactHeader("Authorization")
                level = HttpLoggingInterceptor.Level.BASIC
            }

        val client = OkHttpClient.Builder()
            .addInterceptor(logging)
            .connectTimeout(NetworkConstants.CONNECT_TIMEOUT, TimeUnit.SECONDS)
            .readTimeout(NetworkConstants.READ_TIMEOUT, TimeUnit.SECONDS)
            .writeTimeout(NetworkConstants.WRITE_TIMEOUT, TimeUnit.SECONDS)
            .build()

        val retrofit = Retrofit.Builder()
            .baseUrl(NetworkConstants.BASE_URL)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create())
            .build()

        apiService = retrofit.create(ApiService::class.java)
    }

    private fun authHeader(apiKey: String): String = "Bearer ${apiKey.trim()}"

    private fun formatHttpError(code: Int, message: String, errorBody: String?): String {
        val detail = errorBody?.trim()?.takeIf { it.isNotEmpty() }?.take(300)
        val base = "HTTP $code ${message.trim()}".trim()
        return if (detail != null) "$base: $detail" else base
    }

    private fun <T> formatHttpError(response: Response<T>): String =
        formatHttpError(response.code(), response.message(), runCatching { response.errorBody()?.string() }.getOrNull())

    /**
     * Проверяет API-ключ запросом списка моделей (`GET /v1/models`).
     */
    suspend fun verifyApiKey(apiKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val response = apiService.getModels(authHeader(apiKey))
            if (!response.isSuccessful) {
                throw Exception(formatHttpError(response))
            }
        }
    }

    /**
     * Отправляет сообщение в чат с контекстом экрана и опциональным скриншотом.
     */
    suspend fun sendMessage(
        userPrompt: String,
        imageBase64: String? = null
    ): Result<ChatCompletionResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = repository.getApiKey()?.trim()
            if (apiKey.isNullOrEmpty()) {
                throw IllegalStateException("API-ключ не задан в настройках")
            }

            val parts = mutableListOf<ContentPart>()
            parts.add(ContentPart(type = "text", text = userPrompt))

            imageBase64?.let {
                parts.add(ContentPart(type = "image_url", imageUrl = mapOf("url" to "data:image/png;base64,$it")))
            }

            val request = ChatCompletionRequest(
                model = NetworkConstants.MODEL,
                messages = listOf(Message(role = "user", content = parts))
            )

            val response = apiService.sendMessage(authHeader(apiKey), request)
            if (response.isSuccessful) {
                response.body() ?: throw IllegalStateException("Пустой ответ от GigaChat API")
            } else {
                throw Exception(formatHttpError(response))
            }
        }
    }
}
