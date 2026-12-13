package com.example.subflow.pipeline

import com.example.subflow.SubtitleOverlayManager
import com.example.subflow.config.OutputMode
import java.util.concurrent.atomic.AtomicReference

class TranslationOutputDispatcher(
    private val subtitleOverlayManager: SubtitleOverlayManager,
    private val voiceSpeaker: VoiceSpeaker,
    initialOutputMode: OutputMode
) : OutputDispatcher {

    private val currentMode = AtomicReference(initialOutputMode)

    override fun onPipelineStarted(initialStatusText: String) {
        if (currentMode.get().includesSubtitles) {
            subtitleOverlayManager.show(initialStatusText)
        } else {
            subtitleOverlayManager.hide()
        }
    }

    override fun dispatch(translatedText: String, originalText: String?) {
        val cleanTranslation = translatedText.trim()
        if (cleanTranslation.isEmpty()) return

        val mode = currentMode.get()
        if (mode.includesSubtitles) {
            subtitleOverlayManager.updateSubtitle(
                translatedText = cleanTranslation,
                originalText = originalText
            )
        }
        if (mode.includesVoiceDubbing) {
            voiceSpeaker.speak(cleanTranslation)
        }
    }

    override fun updateOutputMode(outputMode: OutputMode) {
        currentMode.set(outputMode)
        if (outputMode.includesSubtitles) {
            subtitleOverlayManager.show()
        } else {
            subtitleOverlayManager.hide()
        }
        if (!outputMode.includesVoiceDubbing) {
            voiceSpeaker.stopSpeaking()
        }
    }

    override fun release() {
        voiceSpeaker.release()
        subtitleOverlayManager.release()
    }
}
