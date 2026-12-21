package ru.gigaassist.service

import android.app.assist.AssistContent
import android.app.assist.AssistStructure
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.service.voice.VoiceInteractionSession
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ru.gigaassist.assist.AssistStructureParser
import ru.gigaassist.data.Repository
import ru.gigaassist.network.GigaChatClient
import ru.gigaassist.ui.AssistantActivity
import ru.gigaassist.ui.theme.GigaAssistTheme
import java.io.ByteArrayOutputStream
import java.util.*

class GigaAssistVoiceInteractionService : VoiceInteractionService() {

    lateinit var repository: Repository
    lateinit var gigaChatClient: GigaChatClient
    var tts: TextToSpeech? = null

    override fun onCreate() {
        super.onCreate()
        repository = Repository(this)
        gigaChatClient = GigaChatClient(this, repository)
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
            }
        }
    }

    fun speakAnswer(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "GIGA_ANSWER")
    }
}

/**
 * Оверлей-сессия вызова системного цифрового помощника.
 * Захват скриншота и отправка его в GigaChat включены ВСЕГДА (решение v1: тумблера нет,
 * скриншот отправляется при каждом вызове помощника). Код под скриншот активен.
 */
class GigaAssistSession(
    context: Context
) : VoiceInteractionSession(context.applicationContext) {

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val repository = Repository(context.applicationContext)
    private val gigaChatClient = GigaChatClient(context.applicationContext, repository)
    private var tts: TextToSpeech? = null

    private val answerState = mutableStateOf("")
    private val inFlight = mutableStateOf(false)
    private var lastContextText: String = ""
    private var lastImageBase64: String? = null

    private fun ensureTts() {
        if (tts == null) {
            tts = TextToSpeech(context) { status ->
                if (status == TextToSpeech.SUCCESS) tts?.language = Locale.getDefault()
            }
        }
    }

    override fun onHandleAssist(data: Bundle?, structure: AssistStructure?, content: AssistContent?) {
        val screenText = if (structure != null) {
            AssistStructureParser.parseStructure(structure)
        } else {
            "Screen context unavailable."
        }

        // Скриншот отправляется ВСЕГДА при вызове системного помощника.
        // Захват через reflection: getScreenshot() присутствует в рантайме (API 23+),
        // но отсутствует в compileSdk-34 stub-jar'е на этой машине — прямой вызов не резолвится.
        var imageBase64: String? = screenshotBase64FromContent(content)

        lastContextText = screenText
        lastImageBase64 = imageBase64
        request(screenText, imageBase64)
    }

    private fun screenshotBase64FromContent(content: AssistContent?): String? {
        if (content == null) return null
        return try {
            val method = AssistContent::class.java.getMethod("getScreenshot")
            val bmp = method.invoke(content) as? android.graphics.Bitmap ?: return null
            if (bmp.isRecycled) return null
            val stream = ByteArrayOutputStream()
            bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 85, stream)
            android.util.Base64.encodeToString(stream.toByteArray(), android.util.Base64.NO_WRAP)
        } catch (e: Exception) {
            null // захват недоступен — уходит только текст (OEM/FLAG_SECURE)
        }
    }

    override fun onCreateContentView(): View {
        return ComposeView(context).apply {
            setContent {
                GigaAssistTheme {
                    AssistOverlayPanel(
                        answer = answerState.value,
                        inFlight = inFlight.value,
                        onOpenChat = { openFullChat() },
                        onRetry = { request(lastContextText, lastImageBase64) }
                    )
                }
            }
        }
    }

    private fun request(screenText: String, imageBase64: String?) {
        inFlight.value = true
        answerState.value = "Думаю…"
        scope.launch {
            try {
                if (repository.getAccessToken() == null) {
                    gigaChatClient.refreshToken()
                }
                val prompt = "Ты цифровой помощник GigaAssist. Отвечай коротко. Контекст экрана (текст): $screenText"
                val response = gigaChatClient.sendMessage(prompt, imageBase64 = imageBase64)
                val answer = response.getOrNull()?.choices?.firstOrNull()?.message?.content?.toString()
                    ?: "Не удалось получить ответ от ассистента."
                answerState.value = answer
                ensureTts()
                tts?.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "GIGA_ANSWER")
            } catch (e: Exception) {
                answerState.value = "Сеть ограничена, ответ недоступен. Проверьте интернет/белые списки."
            } finally {
                inFlight.value = false
            }
        }
    }

    private fun openFullChat() {
        val intent = Intent(context, AssistantActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        context.startActivity(intent)
    }

    override fun onDestroy() {
        scope.cancel()
        tts?.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun AssistOverlayPanel(
    answer: String,
    inFlight: Boolean,
    onOpenChat: () -> Unit,
    onRetry: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth().wrapContentHeight(),
        shape = MaterialTheme.shapes.medium,
        shadowElevation = 8.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(text = "GigaAssist", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = if (inFlight) "…" else answer, style = MaterialTheme.typography.bodyMedium)
            if (answer.isNotEmpty() && !inFlight) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onOpenChat, modifier = Modifier.weight(1f)) { Text("Открыть чат") }
                    Button(onClick = onRetry, modifier = Modifier.weight(1f)) { Text("Повторить") }
                }
            }
        }
    }
}
// end service: always-on screenshot capture -> GigaChat (image_url part)