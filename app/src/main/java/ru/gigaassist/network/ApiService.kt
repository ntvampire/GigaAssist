package ru.gigaassist.network

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST

interface ApiService {
    /** Проверка API-ключа: список доступных моделей Cloud.ru Foundation Models. */
    @GET(NetworkConstants.MODELS_ENDPOINT)
    suspend fun getModels(
        @Header("Authorization") authorization: String
    ): Response<ResponseBody>

    @POST(NetworkConstants.CHAT_COMPLETIONS_ENDPOINT)
    suspend fun sendMessage(
        @Header("Authorization") authorization: String,
        @Body request: ChatCompletionRequest
    ): Response<ChatCompletionResponse>
}
