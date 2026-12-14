package com.example.voice

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class UrduTtsStatus(
    val isReady: Boolean = false,
    val isSpeaking: Boolean = false,
    val urduVoiceFound: Boolean = false,
    val selectedVoiceLabel: String = "Initializing Urdu Voice...",
    val lastSpokenText: String = ""
)

/**
 * Pakistani Urdu Female Voice Assistant powered by Android TextToSpeech.
 * Prioritizes ur-PK female voices, configures natural pitch/speed/volume,
 * and ensures voice controls work seamlessly across signal announcements and Q&A.
 */
class UrduVoiceAssistant(context: Context) : TextToSpeech.OnInitListener {

    private val appContext = context.applicationContext
    private var tts: TextToSpeech? = TextToSpeech(appContext, this)

    private val _status = MutableStateFlow(UrduTtsStatus())
    val status: StateFlow<UrduTtsStatus> = _status.asStateFlow()

    private var voiceEnabled: Boolean = true
    private var speechSpeed: Float = 1.0f
    private var speechVolume: Float = 1.0f
    private var pitchMultiplier: Float = 1.08f

    override fun onInit(statusCode: Int) {
        val engine = tts ?: return
        if (statusCode != TextToSpeech.SUCCESS) {
            Log.e(TAG, "TextToSpeech initialization failed with status $statusCode")
            _status.value = _status.value.copy(
                isReady = false,
                selectedVoiceLabel = "TTS engine unavailable on device"
            )
            return
        }

        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                _status.value = _status.value.copy(isSpeaking = true)
            }

            override fun onDone(utteranceId: String?) {
                _status.value = _status.value.copy(isSpeaking = false)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                _status.value = _status.value.copy(isSpeaking = false)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                _status.value = _status.value.copy(isSpeaking = false)
            }
        })

        configurePakistaniFemaleUrduVoice(engine)
    }

    private fun configurePakistaniFemaleUrduVoice(engine: TextToSpeech) {
        val urPk = Locale.Builder().setLanguage("ur").setRegion("PK").build()
        val urAny = Locale.Builder().setLanguage("ur").build()

        val voices = runCatching { engine.voices }.getOrNull().orEmpty()
        val urduVoices = voices.filter { it.locale.language.equals("ur", ignoreCase = true) }

        val bestFemaleVoice: Voice? = urduVoices
            .sortedWith(
                compareByDescending<Voice> { v ->
                    val name = v.name.lowercase()
                    val isFemaleName = "female" in name || "-f-" in name || "ur-pk-x-urf" in name || "ur-in-x-urd" in name || "wavenet-c" in name || "wavenet-a" in name
                    if (isFemaleName) 10 else 0
                }.thenByDescending { v ->
                    if (v.locale.country.equals("PK", ignoreCase = true)) 5 else 0
                }.thenByDescending { v ->
                    if (!v.isNetworkConnectionRequired) 2 else 1
                }.thenByDescending { it.quality }
            )
            .firstOrNull()

        val label: String
        val foundUrdu: Boolean

        if (bestFemaleVoice != null) {
            engine.voice = bestFemaleVoice
            pitchMultiplier = if ("female" in bestFemaleVoice.name.lowercase()) 1.03f else 1.12f
            foundUrdu = true
            label = "Pakistani Urdu Female (${bestFemaleVoice.locale.toLanguageTag()})"
        } else {
            val langResult = engine.setLanguage(urPk)
            if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                val fallbackResult = engine.setLanguage(urAny)
                foundUrdu = fallbackResult >= TextToSpeech.LANG_AVAILABLE
                label = if (foundUrdu) "Urdu Voice Ready (ur)" else "Urdu TTS voice pack not installed on device"
            } else {
                foundUrdu = true
                label = "Pakistani Urdu (ur-PK)"
            }
            pitchMultiplier = 1.10f
        }

        engine.setPitch(pitchMultiplier)
        engine.setSpeechRate(speechSpeed)

        _status.value = _status.value.copy(
            isReady = true,
            urduVoiceFound = foundUrdu,
            selectedVoiceLabel = label
        )
    }

    fun applySettings(enabled: Boolean, speed: Float, volume: Float) {
        voiceEnabled = enabled
        speechSpeed = speed.coerceIn(0.6f, 1.5f)
        speechVolume = volume.coerceIn(0.0f, 1.0f)
        tts?.setSpeechRate(speechSpeed)
        if (!enabled) {
            stop()
        }
    }

    fun speakUrdu(text: String, flush: Boolean = true) {
        if (!voiceEnabled || text.isBlank()) return
        val engine = tts ?: return
        if (!_status.value.isReady) {
            Log.w(TAG, "TTS not ready yet; skipping utterance")
            return
        }

        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, speechVolume)
        }
        engine.setSpeechRate(speechSpeed)
        engine.setPitch(pitchMultiplier)

        val queueMode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
        val utteranceId = UUID.randomUUID().toString()
        _status.value = _status.value.copy(lastSpokenText = text)
        engine.speak(text, queueMode, params, utteranceId)
    }

    fun stop() {
        tts?.stop()
        _status.value = _status.value.copy(isSpeaking = false)
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
    }

    companion object {
        private const val TAG = "UrduVoiceAssistant"
    }
}
