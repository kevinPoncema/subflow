package com.example.subflow.pipeline

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.subflow.config.PipelineConfig
import com.example.subflow.config.SupportedLanguage
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

class VoiceSpeaker(
    context: Context,
    initialLanguage: SupportedLanguage
) {

    private val appContext: Context = context.applicationContext
    private val audioManager: AudioManager =
        appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val isReady = AtomicBoolean(false)
    private val isReleased = AtomicBoolean(false)
    private val speakingState = AtomicBoolean(false)
    private val currentLanguage = AtomicReference(initialLanguage)
    private val utteranceCounter = AtomicInteger(0)
    private val pendingUtterances = AtomicInteger(0)

    val isSpeaking: Boolean
        get() = speakingState.get()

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
                configureEngine(currentLanguage.get())
            } else {
                Log.e(TAG, "Fallo al inicializar TextToSpeech (status=$status)")
            }
        }
    }

    private fun configureEngine(language: SupportedLanguage) {
        val tts = textToSpeech ?: return
        tts.setAudioAttributes(speechAudioAttributes)
        applyLanguageLocale(tts, language)
        tts.setSpeechRate(PipelineConfig.TTS_SPEECH_RATE)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                speakingState.set(true)
            }

            override fun onDone(utteranceId: String?) {
                onUtteranceFinished()
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                onUtteranceFinished()
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.w(TAG, "Error TTS en utteranceId=$utteranceId, errorCode=$errorCode")
                onUtteranceFinished()
            }

            override fun onStop(utteranceId: String?, interrupted: Boolean) {
                if (!interrupted) {
                    onUtteranceFinished()
                }
            }
        })
        isReady.set(true)
    }

    fun updateLanguage(language: SupportedLanguage) {
        currentLanguage.set(language)
        if (isReady.get() && !isReleased.get()) {
            textToSpeech?.let { applyLanguageLocale(it, language) }
        }
    }

    fun speak(text: String) {
        val cleanText = text.trim()
        if (cleanText.isEmpty() || !isReady.get() || isReleased.get()) return
        val tts = textToSpeech ?: return

        val focusResult = audioManager.requestAudioFocus(audioFocusRequest)
        if (focusResult != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            Log.w(TAG, "AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK no concedido ($focusResult)")
        }

        val queueMode = if (pendingUtterances.get() >= PipelineConfig.TTS_MAX_QUEUED_UTTERANCES) {
            pendingUtterances.set(1)
            TextToSpeech.QUEUE_FLUSH
        } else {
            pendingUtterances.incrementAndGet()
            TextToSpeech.QUEUE_ADD
        }

        speakingState.set(true)
        val utteranceId = "${PipelineConfig.TTS_UTTERANCE_PREFIX}${utteranceCounter.incrementAndGet()}"
        val speakResult = tts.speak(cleanText, queueMode, null, utteranceId)
        if (speakResult == TextToSpeech.ERROR) {
            Log.w(TAG, "TextToSpeech.speak devolvió ERROR para idioma=${currentLanguage.get().ttsLocaleTag}")
            onUtteranceFinished()
        }
    }

    fun stopSpeaking() {
        pendingUtterances.set(0)
        speakingState.set(false)
        textToSpeech?.stop()
        abandonAudioFocus()
    }

    fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        isReady.set(false)
        pendingUtterances.set(0)
        speakingState.set(false)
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

    private fun applyLanguageLocale(tts: TextToSpeech, language: SupportedLanguage) {
        var langResult = tts.setLanguage(Locale.forLanguageTag(language.ttsLocaleTag))
        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
            langResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            langResult = tts.setLanguage(Locale.forLanguageTag(language.ttsFallbackLocaleTag))
        }

        if (langResult == TextToSpeech.LANG_MISSING_DATA ||
            langResult == TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            Log.w(
                TAG,
                "Idioma TTS no instalado para ${language.displayName} (${language.ttsLocaleTag})."
            )
        }
    }

    private fun onUtteranceFinished() {
        val remaining = pendingUtterances.updateAndGet { current ->
            (current - 1).coerceAtLeast(0)
        }
        if (remaining == 0) {
            speakingState.set(false)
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
        private const val TAG = "VoiceSpeaker"

        /**
         * Resuelve los UIDs de todos los motores TTS instalados (ej. Google TTS, Samsung TTS).
         * Excluir estos UIDs en AudioPlaybackCapture evita por completo que el doblaje regrese
         * al AudioRecord aunque un motor OEM ignore USAGE_ASSISTANT.
         */
        fun resolveInstalledTtsEngineUids(context: Context): Set<Int> {
            val pm = context.packageManager
            val ttsIntent = Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE)
            val resolvedServices = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentServices(ttsIntent, PackageManager.ResolveInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentServices(ttsIntent, 0)
                }
            } catch (e: Exception) {
                Log.w(TAG, "No se pudieron consultar motores TTS instalados", e)
                emptyList()
            }

            return buildSet {
                for (resolveInfo in resolvedServices) {
                    val uid = resolveInfo.serviceInfo?.applicationInfo?.uid
                    if (uid != null && uid >= 0) {
                        add(uid)
                    }
                }
            }
        }
    }
}
