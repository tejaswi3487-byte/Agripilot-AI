package com.smartagrocare.ai.ui

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/** Android TextToSpeech wrapper with a fallback to English when the chosen voice is missing. */
class TtsSpeaker(context: Context) {
    private var tts: TextToSpeech? = null
    var isReady by mutableStateOf(false)
        private set
    var isUnavailable by mutableStateOf(false)
        private set
    var isSpeaking by mutableStateOf(false)
        private set

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isReady = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        isSpeaking = true
                    }

                    override fun onDone(utteranceId: String?) {
                        isSpeaking = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        isSpeaking = false
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        isSpeaking = false
                    }
                })
            } else {
                isUnavailable = true
            }
        }
    }

    /**
     * Speaks [text] in [languageTag]. Returns true when it used English as a fallback,
     * false when it used the requested language or could not speak.
     */
    fun speak(text: String, languageTag: String): Boolean {
        val engine = tts ?: return false
        if (!isReady) return false
        var usedFallback = false
        val locale = Locale.forLanguageTag(languageTag)
        val result = engine.setLanguage(locale)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            val enResult = engine.setLanguage(Locale.ENGLISH)
            usedFallback = true
            if (enResult == TextToSpeech.LANG_MISSING_DATA || enResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                return false
            }
        }
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "advisory")
        return usedFallback
    }

    fun stop() {
        tts?.stop()
        isSpeaking = false
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
