package ru.gigaassist.network

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import ru.gigaassist.data.Repository
import java.util.concurrent.TimeUnit

/**
 * Клиент для взаимодействия с GigaChat API.
 * Инкапсулирует логику получения токена и отправки сообщений.
 */
class GigaChatClient(
    private val context: Context,
    private val repository: Repository
) {
    private val apiService: ApiService

    init {
        val logging = HttpLoggingInterceptor { message -> Log.d("GigaChatAPI", message) }
            .setLevel(HttpLoggingInterceptor.Level.BODY)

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

    /**
     * Получает токен доступа, используя API-ключ из хранилища.
     */
    suspend fun refreshToken(): Result<TokenResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = repository.getApiKey()
                ?: throw IllegalStateException("API-ключ не задан в настройках")

            val response = apiService.getAccessToken(apiKey = apiKey)
            if (response.isSuccessful) {
                val body = response.body()
                if (body != null) {
                    repository.saveToken(body)
                    body
                } else {
                    throw IllegalStateException("Пустой ответ от сервера авторизации")
                }
            } else {
                throw Exception("Ошибка авторизации: ${response.code()} ${response.message()}")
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
            val accessToken = repository.getAccessToken()
                ?: throw IllegalStateException("Токен доступа отсутствует. Требуется авторизация.")

            val parts = mutableListOf<ContentPart>()
            parts.add(ContentPart(type = "text", text = userPrompt))

            imageBase64?.let {
                parts.add(ContentPart(type = "image_url", imageUrl = mapOf("url" to "data:image/png;base64,$it")))
            }

            val request = ChatCompletionRequest(
                model = "GigaChat-4-708B-A41",
                messages = listOf(Message(role = "user", content = parts))
            )

            val response = apiService.sendMessage(request)
            if (response.isSuccessful) {
                response.body() ?: throw IllegalStateException("Пустой ответ от GigaChat")
            } else {
                throw Exception("Ошибка запроса к GigaChat: ${response.code()} ${response.message()}")
            }
        }
    }
}