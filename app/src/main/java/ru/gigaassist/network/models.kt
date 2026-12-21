package ru.gigaassist.network

import com.squareup.moshi.Json

data class ChatCompletionRequest(
    val model: String,
    val messages: List<Message>,
    val max_tokens: Int? = null,
    val temperature: Double? = null,
    val stream: Boolean = false,
    @Json(name = "image_url") val imageUrl: ImageUrl? = null
)

data class Message(
    val role: String,
    val content: Any // String или List<ContentPart>
)

data class ContentPart(
    val type: String, // "text" или "image_url"
    val text: String? = null,
    @Json(name = "image_url") val imageUrl: Map<String, String>? = null
)

data class ImageUrl(
    val url: String,
    val detail: String? = null
)

data class ChatCompletionResponse(
    val id: String,
    @Json(name = "object") val objType: String,
    val created: Long,
    val model: String,
    val choices: List<Choice>
)

data class Choice(
    val index: Int,
    val message: Message,
    val finish_reason: String?
)

data class TokenResponse(
    val access_token: String,
    val token_type: String,
    val expires_in: Int,
    val scope: String?
)