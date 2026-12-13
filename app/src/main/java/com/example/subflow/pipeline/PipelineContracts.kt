package com.example.subflow.pipeline

import com.example.subflow.config.OutputMode

interface AudioChunkSource {
    fun start()
    fun readNormalizedChunk(): FloatArray?
    fun stop()
    fun release()
}

interface SpeechSegmenter {
    fun processChunk(chunk: FloatArray): FloatArray?
    fun flushPendingSegment(): FloatArray?
    fun release()
}

interface SpeechTranscriber {
    fun transcribe(samples: FloatArray): String
    fun release()
}

interface TextTranslator {
    suspend fun ensureModelReady(): Boolean
    suspend fun translate(text: String): String
    fun release()
}

interface OutputDispatcher {
    fun onPipelineStarted(initialStatusText: String)
    fun dispatch(translatedText: String, originalText: String? = null)
    fun updateOutputMode(outputMode: OutputMode)
    fun release()
}
