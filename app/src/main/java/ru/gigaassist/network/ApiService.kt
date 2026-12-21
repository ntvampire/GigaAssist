package ru.gigaassist.network

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.POST

interface ApiService {
    @FormUrlEncoded
    @POST(NetworkConstants.AUTH_ENDPOINT)
    suspend fun getAccessToken(
        @Field("grant_type") grantType: String = "client_credentials",
        @Field("scope") scope: String = NetworkConstants.SCOPE,
        @Field("api_key") apiKey: String
    ): Response<TokenResponse>

    @POST(NetworkConstants.CHAT_COMPLETIONS_ENDPOINT)
    suspend fun sendMessage(@Body request: ChatCompletionRequest): Response<ChatCompletionResponse>
}