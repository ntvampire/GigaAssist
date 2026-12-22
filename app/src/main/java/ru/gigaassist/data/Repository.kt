package ru.gigaassist.data

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import ru.gigaassist.network.TokenResponse

class Repository(private val context: Context) {
    private val masterKeyAlias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
    private val sharedPrefs = EncryptedSharedPreferences.create(
        "gigaassist_prefs",
        masterKeyAlias,
        context,
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    private val _token = MutableStateFlow<TokenResponse?>(null)
    val token: StateFlow<TokenResponse?> = _token

    fun saveApiKey(key: String) {
        sharedPrefs.edit().putString("api_key", key).apply()
    }

    fun getApiKey(): String? = sharedPrefs.getString("api_key", null)

    fun saveToken(tokenResponse: TokenResponse) {
        sharedPrefs.edit()
            .putString("access_token", tokenResponse.access_token)
            .putString("token_type", tokenResponse.token_type)
            .putInt("expires_in", tokenResponse.expires_in)
            .apply()
        _token.value = tokenResponse
    }

    fun clearCredentials() {
        sharedPrefs.edit().clear().apply()
        _token.value = null
    }

    fun getAccessToken(): String? = sharedPrefs.getString("access_token", null)

    // Настройки голосового ввода: 0 - системный, 1 - on-device STT
    fun saveVoiceMode(mode: Int) {
        sharedPrefs.edit().putInt("voice_mode", mode).apply()
    }

    fun getVoiceMode(): Int = sharedPrefs.getInt("voice_mode", 0)

    // Настройки озвучки ответов в чате
    fun saveTtsInChat(enabled: Boolean) {
        sharedPrefs.edit().putBoolean("tts_in_chat", enabled).apply()
    }

    fun getTtsInChat(): Boolean = sharedPrefs.getBoolean("tts_in_chat", false)
}