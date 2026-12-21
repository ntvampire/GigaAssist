package ru.gigaassist.service

import android.app.assist.AssistStructure
import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.LayoutInflaterCompat

class GigaAssistVoiceInteractionService : VoiceInteractionService() {

    override fun onCreate() {
        super.onCreate()
        // Инициализация сети, хранилища ключей и TTS
    }

    override fun onHandleAssist(
        data: AssistStructure?,
        content: Bundle?,
        callback: VoiceInteractionService.AssistStructureCallback?
    ) {
        // Сбор текста view-иерархии и опционально скриншота
        // Отправка запроса к GigaChat
        // Отображение ответа в оверлей-панели
    }

    override fun onCreateContentView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        return ComposeView(this).apply {
            setContent {
                // UI оверлей-панели вызова
            }
        }
    }
}