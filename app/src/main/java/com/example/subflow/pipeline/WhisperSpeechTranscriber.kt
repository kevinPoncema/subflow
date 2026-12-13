package com.example.subflow.pipeline

import android.util.Log
import com.example.subflow.config.PipelineConfig
import com.example.subflow.config.SupportedLanguage
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import java.util.concurrent.atomic.AtomicBoolean

class WhisperSpeechTranscriber(
    modelFiles: WhisperModelFiles,
    selectedLanguage: SupportedLanguage
) : SpeechTranscriber {

    private val isReleased = AtomicBoolean(false)

    // assetManager = null indica a sherpa-onnx cargar directamente desde archivos locales (newFromFile / mmap).
    private val recognizer: OfflineRecognizer = OfflineRecognizer(
        assetManager = null,
        config = OfflineRecognizerConfig(
            featConfig = FeatureConfig(
                sampleRate = PipelineConfig.SAMPLE_RATE_HZ,
                featureDim = PipelineConfig.FEATURE_DIM
            ),
            modelConfig = OfflineModelConfig(
                whisper = OfflineWhisperModelConfig(
                    encoder = modelFiles.encoderFile.absolutePath,
                    decoder = modelFiles.decoderFile.absolutePath,
                    language = selectedLanguage.whisperCode,
                    task = PipelineConfig.WHISPER_TASK_TRANSCRIBE
                ),
                tokens = modelFiles.tokensFile.absolutePath,
                numThreads = PipelineConfig.INFERENCE_THREADS,
                debug = false,
                provider = PipelineConfig.INFERENCE_PROVIDER
            ),
            decodingMethod = PipelineConfig.DECODING_METHOD_GREEDY
        )
    )

    override fun transcribe(samples: FloatArray): String {
        if (isReleased.get() || samples.isEmpty()) return ""
        val stream = recognizer.createStream()
        return try {
            stream.acceptWaveform(samples, PipelineConfig.SAMPLE_RATE_HZ)
            recognizer.decode(stream)
            sanitizeWhisperOutput(recognizer.getResult(stream).text)
        } finally {
            try {
                stream.release()
            } catch (e: Exception) {
                Log.w(TAG, "Error liberando OfflineStream de Whisper", e)
            }
        }
    }

    override fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        try {
            recognizer.release()
        } catch (e: Exception) {
            Log.w(TAG, "Error liberando OfflineRecognizer de Whisper", e)
        }
    }

    private fun sanitizeWhisperOutput(rawText: String): String {
        val cleaned = NON_SPEECH_ARTIFACT_REGEX.replace(rawText, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
        if (cleaned.isEmpty() || cleaned.none { it.isLetterOrDigit() }) {
            return ""
        }
        return cleaned
    }

    companion object {
        private const val TAG = "WhisperSpeechTranscriber"
        private val NON_SPEECH_ARTIFACT_REGEX =
            Regex("""(\[[^]]*]|\([^)]*\)|♪+|♫+)""")
        private val WHITESPACE_REGEX = Regex("""\s+""")
    }
}
