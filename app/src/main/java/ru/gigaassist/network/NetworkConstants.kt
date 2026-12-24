package ru.gigaassist.network

/**
 * Константы Cloud.ru Foundation Models (OpenAI-совместимый API).
 * Авторизация: заголовок `Authorization: Bearer <API-ключ cloud.ru>`, без OAuth-обмена.
 */
object NetworkConstants {
    const val BASE_URL = "https://foundation-models.api.cloud.ru/v1/"
    const val MODELS_ENDPOINT = "models"
    const val CHAT_COMPLETIONS_ENDPOINT = "chat/completions"
    const val MODEL = "GigaChat/GigaChat-4-708B-A41"

    // Таймауты (секунды)
    const val CONNECT_TIMEOUT = 15L
    const val READ_TIMEOUT = 60L
    const val WRITE_TIMEOUT = 30L
}
