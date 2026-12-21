package ru.gigaassist.network

/**
 * Константы для работы с GigaChat API (cloud.ru).
 * Значения необходимо актуализировать согласно официальной документации cloud.ru на момент реализации.
 */
object NetworkConstants {
    // TODO: Заменить на актуальные URL из документации cloud.ru
    const val BASE_URL = "https://api.gigachat.cloud.ru/v1/"
    const val AUTH_ENDPOINT = "oauth/token"
    const val CHAT_COMPLETIONS_ENDPOINT = "chat/completions"

    // Область видимости для токена
    const val SCOPE = "GIGACHAT_API_B2B"

    // Таймауты (секунды)
    const val CONNECT_TIMEOUT = 10L
    const val READ_TIMEOUT = 10L
    const val WRITE_TIMEOUT = 10L
}