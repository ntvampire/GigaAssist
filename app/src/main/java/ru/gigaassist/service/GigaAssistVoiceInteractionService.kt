package ru.gigaassist.service

import android.os.Bundle
import android.service.voice.VoiceInteractionService
import android.speech.tts.TextToSpeech
import ru.gigaassist.data.Repository
import ru.gigaassist.network.GigaChatClient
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
// end minimal service