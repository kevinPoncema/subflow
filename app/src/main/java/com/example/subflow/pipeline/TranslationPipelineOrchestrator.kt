package com.example.subflow.pipeline

import android.os.Process
import android.util.Log
import com.example.subflow.config.OutputMode
import com.example.subflow.config.PipelineConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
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

        pipelineJob = scope.launch(Dispatchers.Default) {
            val segmentChannel = Channel<FloatArray>(
                capacity = PipelineConfig.SEGMENT_QUEUE_CAPACITY,
                onBufferOverflow = BufferOverflow.DROP_OLDEST
            )
            val recognizedTextChannel = Channel<String>(
                capacity = PipelineConfig.RECOGNIZED_TEXT_QUEUE_CAPACITY,
                onBufferOverflow = BufferOverflow.DROP_OLDEST
            )

            try {
                outputDispatcher.onPipelineStarted(initialStatusText)

                // Precalentar modelo de ML Kit en paralelo sin retrasar el inicio de la captura.
                val modelWarmupJob = launch(Dispatchers.IO) {
                    textTranslator.ensureModelReady()
                }

                coroutineScope {
                    // Etapa 1 (Dispatchers.IO, prioridad de audio): captura PCM + Silero VAD sin bloqueos.
                    launch(Dispatchers.IO) {
                        val previousPriority = safeGetThreadPriority()
                        safeSetThreadPriority(Process.THREAD_PRIORITY_AUDIO)
                        try {
                            audioChunkSource.start()
                            while (isActive && !isStopped.get()) {
                                val chunk = captureAudioChunk() ?: break
                                if (chunk.isEmpty()) continue

                                val segment = extractSpeechSegment(chunk) ?: continue
                                segmentChannel.trySend(segment)
                            }

                            if (!isStopped.get()) {
                                speechSegmenter.flushPendingSegment()?.let { pending ->
                                    segmentChannel.trySend(pending)
                                }
                            }
                        } finally {
                            safeSetThreadPriority(previousPriority)
                            segmentChannel.close()
                        }
                    }

                    // Etapa 2 (Dispatchers.Default, prioridad favorable): Whisper STT dedicado sin esperar a ML Kit.
                    launch(Dispatchers.Default) {
                        val previousPriority = safeGetThreadPriority()
                        safeSetThreadPriority(Process.THREAD_PRIORITY_MORE_FAVORABLE)
                        try {
                            for (segment in segmentChannel) {
                                if (!isActive || isStopped.get()) break

                                val recognizedText = transcribeSegment(segment)
                                if (recognizedText.isBlank()) continue

                                recognizedTextChannel.trySend(recognizedText)
                            }
                        } finally {
                            safeSetThreadPriority(previousPriority)
                            recognizedTextChannel.close()
                        }
                    }

                    // Etapa 3 (Dispatchers.Default): Traducción ML Kit + salida (subtítulos y TTS) en paralelo con Whisper.
                    launch(Dispatchers.Default) {
                        for (recognizedText in recognizedTextChannel) {
                            if (!isActive || isStopped.get()) break

                            val translatedText = translateText(recognizedText)
                            if (translatedText.isBlank()) continue

                            dispatchOutput(
                                translatedText = translatedText,
                                originalText = recognizedText
                            )
                        }
                    }
                }

                modelWarmupJob.cancel()
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.e(TAG, "Error durante la ejecución del pipeline de traducción", t)
                onPipelineError(t)
            } finally {
                segmentChannel.close()
                recognizedTextChannel.close()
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

    private suspend fun translateText(text: String): String {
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

    private fun safeGetThreadPriority(): Int {
        return try {
            Process.getThreadPriority(Process.myTid())
        } catch (_: Exception) {
            Process.THREAD_PRIORITY_DEFAULT
        }
    }

    private fun safeSetThreadPriority(priority: Int) {
        try {
            Process.setThreadPriority(priority)
        } catch (_: Exception) {
            // Ignorar si el sistema restringe cambios de prioridad en algún dispositivo.
        }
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
