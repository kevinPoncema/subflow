package com.example.subflow.pipeline

import android.content.res.AssetManager
import android.util.Log
import com.example.subflow.config.PipelineConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import java.util.concurrent.atomic.AtomicBoolean

class VoiceActivitySegmenter(
    assetManager: AssetManager
) : SpeechSegmenter {

    private val isReleased = AtomicBoolean(false)
    private val vad: Vad = Vad(
        assetManager = assetManager,
        config = VadModelConfig(
            sileroVadModelConfig = SileroVadModelConfig(
                model = PipelineConfig.VAD_MODEL_PATH,
                threshold = PipelineConfig.VAD_THRESHOLD,
                minSilenceDuration = PipelineConfig.SILENCE_TIMEOUT_SECONDS,
                minSpeechDuration = PipelineConfig.MIN_SPEECH_DURATION_SECONDS,
                windowSize = PipelineConfig.VAD_WINDOW_SAMPLES,
                maxSpeechDuration = PipelineConfig.MAX_SEGMENT_DURATION_SECONDS
            ),
            sampleRate = PipelineConfig.SAMPLE_RATE_HZ,
            numThreads = PipelineConfig.VAD_THREADS,
            provider = PipelineConfig.INFERENCE_PROVIDER,
            debug = false
        )
    )

    private var segmentBuffer = FloatArray(
        PipelineConfig.MAX_SEGMENT_SAMPLES + PipelineConfig.VAD_WINDOW_SAMPLES
    )
    private var segmentLength = 0
    private var voicedSamples = 0
    private var trailingSilenceSamples = 0

    override fun processChunk(chunk: FloatArray): FloatArray? {
        if (isReleased.get() || chunk.isEmpty()) return null

        vad.acceptWaveform(chunk)
        val speechActive = vad.isSpeechDetected()

        // Drenar segmentos internos de Silero VAD para evitar crecimiento de cola nativa.
        var vadFinalizedSegment: FloatArray? = null
        while (!vad.empty()) {
            val popped = vad.front()
            vad.pop()
            if (popped.samples.isNotEmpty()) {
                vadFinalizedSegment = popped.samples
            }
        }

        if (speechActive) {
            appendToBuffer(chunk)
            voicedSamples += chunk.size
            trailingSilenceSamples = 0

            if (segmentLength >= PipelineConfig.MAX_SEGMENT_SAMPLES) {
                return consumeAccumulatedSegment()
            }
            return null
        }

        if (segmentLength > 0) {
            appendToBuffer(chunk)
            trailingSilenceSamples += chunk.size

            val pauseReached = trailingSilenceSamples >= PipelineConfig.SILENCE_TIMEOUT_SAMPLES
            val maxDurationReached = segmentLength >= PipelineConfig.MAX_SEGMENT_SAMPLES
            if (pauseReached || maxDurationReached) {
                return consumeAccumulatedSegment()
            }
            return null
        }

        if (vadFinalizedSegment != null &&
            vadFinalizedSegment.size >= PipelineConfig.MIN_SEGMENT_SAMPLES
        ) {
            return vadFinalizedSegment
        }

        return null
    }

    override fun flushPendingSegment(): FloatArray? {
        if (isReleased.get()) return null
        return consumeAccumulatedSegment()
    }

    override fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        resetAccumulator()
        try {
            vad.release()
        } catch (e: Exception) {
            Log.w(TAG, "Error liberando Silero VAD", e)
        }
    }

    private fun appendToBuffer(chunk: FloatArray) {
        val requiredCapacity = segmentLength + chunk.size
        if (requiredCapacity > segmentBuffer.size) {
            val newCapacity = maxOf(requiredCapacity, segmentBuffer.size * 2)
            segmentBuffer = segmentBuffer.copyOf(newCapacity)
        }
        chunk.copyInto(destination = segmentBuffer, destinationOffset = segmentLength)
        segmentLength += chunk.size
    }

    private fun consumeAccumulatedSegment(): FloatArray? {
        val result = if (voicedSamples >= PipelineConfig.MIN_SEGMENT_SAMPLES && segmentLength > 0) {
            segmentBuffer.copyOf(segmentLength)
        } else {
            null
        }
        resetAccumulator()
        return result
    }

    private fun resetAccumulator() {
        segmentLength = 0
        voicedSamples = 0
        trailingSilenceSamples = 0
    }

    companion object {
        private const val TAG = "VoiceActivitySegmenter"
    }
}
