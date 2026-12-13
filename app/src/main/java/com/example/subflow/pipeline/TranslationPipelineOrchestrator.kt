package com.example.subflow.pipeline

import android.util.Log
import com.example.subflow.config.OutputMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class TranslationPipelineOrchestrator(
    private val audioChunkSource: AudioChunkSource,
    private val speechSegmenter: SpeechSegmenter,
    private val speechTranscriber: SpeechTranscriber,
    private val textTranslator: TextTranslator,
    private val outputDispatcher: OutputDispatcher,
    private val initialStatusText: String,
    private val onPipelineError: (Throwable) -> Unit
) {

    private val isStopped = AtomicBoolean(false)
    private val resourcesReleased = AtomicBoolean(false)
    private var pipelineJob: Job? = null

    fun start(scope: CoroutineScope) {
        if (isStopped.get() || pipelineJob != null) return

        pipelineJob = scope.launch(Dispatchers.IO) {
            try {
                outputDispatcher.onPipelineStarted(initialStatusText)
                textTranslator.ensureModelReady()
                audioChunkSource.start()

                while (isActive && !isStopped.get()) {
                    val chunk = captureAudioChunk() ?: break
                    if (chunk.isEmpty()) continue

                    val segment = extractSpeechSegment(chunk) ?: continue
                    val recognizedText = transcribeSegment(segment)
                    if (recognizedText.isBlank()) continue

                    val translatedText = translateToSpanish(recognizedText)
                    if (translatedText.isBlank()) continue

                    dispatchOutput(translatedText = translatedText, originalText = recognizedText)
                }

                if (!isStopped.get()) {
                    val pendingSegment = speechSegmenter.flushPendingSegment()
                    if (pendingSegment != null) {
                        val recognizedText = transcribeSegment(pendingSegment)
                        if (recognizedText.isNotBlank()) {
                            val translatedText = translateToSpanish(recognizedText)
                            if (translatedText.isNotBlank()) {
                                dispatchOutput(
                                    translatedText = translatedText,
                                    originalText = recognizedText
                                )
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Error durante la ejecución del pipeline de traducción", t)
                onPipelineError(t)
            } finally {
                releaseResourcesInReverseOrder()
            }
        }
    }

    fun updateOutputMode(outputMode: OutputMode) {
        if (!resourcesReleased.get()) {
            outputDispatcher.updateOutputMode(outputMode)
        }
    }

    fun releaseAll() {
        isStopped.set(true)
        try {
            audioChunkSource.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error deteniendo fuente de audio", e)
        }

        val job = pipelineJob
        if (job != null) {
            job.cancel()
            job.invokeOnCompletion {
                releaseResourcesInReverseOrder()
            }
        } else {
            releaseResourcesInReverseOrder()
        }
    }

    private fun captureAudioChunk(): FloatArray? {
        return audioChunkSource.readNormalizedChunk()
    }

    private fun extractSpeechSegment(chunk: FloatArray): FloatArray? {
        return speechSegmenter.processChunk(chunk)
    }

    private fun transcribeSegment(segment: FloatArray): String {
        return speechTranscriber.transcribe(segment)
    }

    private suspend fun translateToSpanish(text: String): String {
        return textTranslator.translate(text)
    }

    private fun dispatchOutput(translatedText: String, originalText: String) {
        outputDispatcher.dispatch(translatedText = translatedText, originalText = originalText)
    }

    private fun releaseResourcesInReverseOrder() {
        if (!resourcesReleased.compareAndSet(false, true)) return

        safelyRelease("OutputDispatcher") { outputDispatcher.release() }
        safelyRelease("TextTranslator") { textTranslator.release() }
        safelyRelease("SpeechTranscriber") { speechTranscriber.release() }
        safelyRelease("SpeechSegmenter") { speechSegmenter.release() }
        safelyRelease("AudioChunkSource") { audioChunkSource.release() }
    }

    private inline fun safelyRelease(componentName: String, action: () -> Unit) {
        try {
            action()
        } catch (e: Exception) {
            Log.w(TAG, "Error liberando $componentName", e)
        }
    }

    companion object {
        private const val TAG = "PipelineOrchestrator"
    }
}
