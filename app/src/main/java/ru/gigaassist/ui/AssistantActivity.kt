package ru.gigaassist.ui

import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Send
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.Locale
import ru.gigaassist.data.Repository
import ru.gigaassist.network.GigaChatClient
import ru.gigaassist.ui.theme.GigaAssistTheme

private data class ChatMessage(val role: String, val text: String)

@OptIn(ExperimentalMaterial3Api::class)
class AssistantActivity : ComponentActivity() {

    private lateinit var repository: Repository
    private lateinit var gigaChatClient: GigaChatClient
    private var tts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        repository = Repository(applicationContext)
        gigaChatClient = GigaChatClient(this, repository)
        initTts()
        setContent {
            GigaAssistTheme {
                ChatScreen()
            }
        }
    }

    private fun initTts() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
            }
        }
    }

    private fun speak(text: String) {
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "GIGA_ANSWER")
    }

    override fun onDestroy() {
        tts?.shutdown()
        super.onDestroy()
    }

    @Composable
    fun ChatScreen() {
        val context = LocalContext.current
        val messages = remember { mutableStateListOf(ChatMessage("assistant", "Привет! Я GigaAssist. Спроси что-нибудь — отвечу голосом и в чате.")) }
        var input by remember { mutableStateOf("") }
        var inFlight by remember { mutableStateOf(false) }
        // TODO: v1 — из активности нет AssistStructure, контекст экрана заглушен.
        // Живой контекст придёт из VoiceInteractionService.onHandleAssist (парсер готов).
        var screenContext by remember { mutableStateOf("Контекст экрана недоступен из активности.") }
        var lastQuestion by remember { mutableStateOf("") }
        val scope = remember { CoroutineScope(Dispatchers.Main) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("GigaAssist") },
                    actions = {
                        IconButton(onClick = { openSettings() }) {
                            Text("⚙", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                )
            }
        ) { padding ->
            Column(modifier = Modifier.fillMaxSize().padding(padding)) {
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    reverseLayout = true
                ) {
                    items(messages) { msg ->
                        val label = if (msg.role == "user") "Вы" else "GigaAssist"
                        Text("$label: ${msg.text}", modifier = Modifier.padding(vertical = 4.dp))
                    }
                }
                AssistOverlayPanel(
                    answer = if (inFlight) "Думаю…" else messages.lastOrNull { it.role == "assistant" }?.text ?: "",
                    inFlight = inFlight,
                    onOpenChat = {},
                    onRetry = { if (lastQuestion.isNotEmpty()) sendQuestion(lastQuestion, screenContext, messages, scope, inFlightSetter = { inFlight = it }) }
                )
                Row(modifier = Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("Спросите GigaAssist") },
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        if (input.isNotBlank()) {
                            sendQuestion(input, screenContext, messages, scope) { inFlight = it }
                            lastQuestion = input
                            input = ""
                        }
                    }, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) {
                        Icon(Icons.Default.Send, contentDescription = "Отправить")
                    }
                }
            }
        }
    }

    private fun sendQuestion(
        question: String,
        screenContext: String,
        messages: MutableList<ChatMessage>,
        scope: CoroutineScope,
        inFlightSetter: (Boolean) -> Unit
    ) {
        messages.add(ChatMessage("user", question))
        inFlightSetter(true)
        scope.launch {
            try {
                if (repository.getAccessToken() == null) {
                    gigaChatClient.refreshToken()
                }
                val prompt = "Ты цифровой помощник GigaAssist. Отвечай коротко. Контекст экрана: $screenContext. Вопрос: $question"
                val response = gigaChatClient.sendMessage(prompt, imageBase64 = null)
                val answer = response.getOrNull()?.choices?.firstOrNull()?.message?.content?.toString()
                    ?: "Не удалось получить ответ от ассистента."
                messages.add(ChatMessage("assistant", answer))
                speak(answer)
            } catch (e: Exception) {
                val msg = "Сеть ограничена, ответ недоступен."
                messages.add(ChatMessage("assistant", msg))
                speak(msg)
            } finally {
                inFlightSetter(false)
            }
        }
    }

    private fun openSettings() {
        val intent = Intent(this, MainActivity::class.java)
        startActivity(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistOverlayPanel(
    answer: String,
    inFlight: Boolean,
    onOpenChat: () -> Unit,
    onRetry: () -> Unit
) {
    if (answer.isNotEmpty() || inFlight) {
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
}