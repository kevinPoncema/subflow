package com.example.subflow.pipeline

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.subflow.config.PipelineConfig
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class SpanishVoiceSpeaker(context: Context) {

    private val appContext: Context = context.applicationContext
    private val audioManager: AudioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val isReady = AtomicBoolean(false)
    private val isReleased = AtomicBoolean(false)
    private val utteranceCounter = AtomicInteger(0)
    private val activeUtteranceId = AtomicReference<String?>(null)

    private val speechAudioAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANT)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val audioFocusRequest: AudioFocusRequest = AudioFocusRequest.Builder(
        AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
    )
        .setAudioAttributes(speechAudioAttributes)
        .setAcceptsDelayedFocusGain(false)
        .setOnAudioFocusChangeListener { focusChange ->
            if (focusChange == AudioManager.AUDIOFOCUS_LOSS) {
                stopSpeaking()
            }
        }
        .build()

    private var textToSpeech: TextToSpeech? = null

    init {
        textToSpeech = TextToSpeech(appContext) { status ->
            if (isReleased.get()) {
                textToSpeech?.shutdown()
                textToSpeech = null
                return@TextToSpeech
            }
            if (status == TextToSpeech.SUCCESS) {
                configureEngine()
            } else {
                Log.e(TAG, "Fallo al inicializar TextToSpeech (status=$status)")
            }
        }
    }

    private fun configureEngine() {
        val tts = textToSpeech ?: return
        tts.setAudioAttributes(speechAudioAttributes)

        var langResult = tts.setLanguage(Locale.forLanguageTag(PipelineConfig.TTS_PRIMARY_LOCALE_TAG))
        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
            langResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            langResult = tts.setLanguage(
                Locale.forLanguageTag(PipelineConfig.TTS_FALLBACK_LOCALE_TAG)
            )
        }

        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
            langResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            Log.w(TAG, "Idioma español no instalado en el motor TTS del dispositivo.")
        }

        tts.setSpeechRate(PipelineConfig.TTS_SPEECH_RATE)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                releaseFocusIfLatest(utteranceId)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                releaseFocusIfLatest(utteranceId)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.w(TAG, "Error TTS en utteranceId=$utteranceId, errorCode=$errorCode")
                releaseFocusIfLatest(utteranceId)
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (!interrupted) {
                    releaseFocusIfLatest(utteranceId)
                }
            }
        })
        isReady.set(true)
    }

    fun speak(text: String) {
        val cleanText = text.trim()
        if (cleanText.isEmpty() || !isReady.get() || isReleased.get()) return
        val tts = textToSpeech ?: return

        val focusResult = audioManager.requestAudioFocus(audioFocusRequest)
        if (focusResult != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            Log.w(TAG, "AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK no concedido ($focusResult)")
        }

        val utteranceId = "${PipelineConfig.TTS_UTTERANCE_PREFIX}${utteranceCounter.incrementAndGet()}"
        activeUtteranceId.set(utteranceId)
        tts.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
    }

    fun stopSpeaking() {
        activeUtteranceId.set(null)
        textToSpeech?.stop()
        abandonAudioFocus()
    }

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        isReady.set(false)
        activeUtteranceId.set(null)
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Error liberando TextToSpeech", e)
        } finally {
            textToSpeech = null
            abandonAudioFocus()
        }
    }

    private fun releaseFocusIfLatest(utteranceId: String?) {
        if (utteranceId != null && activeUtteranceId.compareAndSet(utteranceId, null)) {
            abandonAudioFocus()
        }
    }

    private fun abandonAudioFocus() {
        try {
            audioManager.abandonAudioFocusRequest(audioFocusRequest)
        } catch (e: Exception) {
            Log.w(TAG, "Error liberando AudioFocus", e)
        }
    }

    companion object {
        private const val TAG = "SpanishVoiceSpeaker"
    }
}
