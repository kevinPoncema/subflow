package com.example.subflow.pipeline

import android.content.res.AssetManager
import android.util.Log
import com.example.subflow.config.PipelineConfig
import com.example.subflow.config.SupportedSourceLanguage
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import java.util.concurrent.atomic.AtomicBoolean

class WhisperSpeechTranscriber(
    assetManager: AssetManager,
    selectedLanguage: SupportedSourceLanguage
) : SpeechTranscriber {

    private val isReleased = AtomicBoolean(false)
    private val recognizer: OfflineRecognizer = OfflineRecognizer(
        assetManager = assetManager,
        config = OfflineRecognizerConfig(
            featConfig = FeatureConfig(
                sampleRate = PipelineConfig.SAMPLE_RATE_HZ,
                featureDim = PipelineConfig.FEATURE_DIM
            ),
            modelConfig = OfflineModelConfig(
                whisper = OfflineWhisperModelConfig(
                    encoder = PipelineConfig.WHISPER_ENCODER_PATH,
                    decoder = PipelineConfig.WHISPER_DECODER_PATH,
                    language = selectedLanguage.whisperCode,
                    task = PipelineConfig.WHISPER_TASK_TRANSCRIBE
                ),
                tokens = PipelineConfig.WHISPER_TOKENS_PATH,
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
            recognizer.getResult(stream).text.trim()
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

    companion object {
        private const val TAG = "WhisperSpeechTranscriber"
    }
}
