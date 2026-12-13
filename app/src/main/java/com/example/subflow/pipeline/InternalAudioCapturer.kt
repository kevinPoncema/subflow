package com.example.subflow.pipeline

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.projection.MediaProjection
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import com.example.subflow.config.PipelineConfig
import java.util.concurrent.atomic.AtomicBoolean

class InternalAudioCapturer(
    private val mediaProjection: MediaProjection,
    private val onProjectionStopped: () -> Unit
) : AudioChunkSource {

    private val isActive = AtomicBoolean(false)
    private val isReleased = AtomicBoolean(false)
    private val pcmBuffer = ShortArray(PipelineConfig.VAD_WINDOW_SAMPLES)

    private var audioRecord: AudioRecord? = null
    private var projectionCallback: MediaProjection.Callback? = null

    @SuppressLint("MissingPermission")
    override fun start() {
        check(!isReleased.get()) { "InternalAudioCapturer ya fue liberado." }
        if (isActive.get()) return

        val callback = object : MediaProjection.Callback() {
            override fun onStop() {
                Log.i(TAG, "MediaProjection detenido por el sistema o el usuario.")
                stop()
                onProjectionStopped()
            }
        }
        projectionCallback = callback
        mediaProjection.registerCallback(callback, Handler(Looper.getMainLooper()))

        val captureConfig = AudioPlaybackCaptureConfiguration.Builder(mediaProjection)
            .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
            .addMatchingUsage(AudioAttributes.USAGE_GAME)
            .excludeUid(Process.myUid())
            .build()

        val audioFormat = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(PipelineConfig.SAMPLE_RATE_HZ)
            .setChannelMask(AudioFormat.CHANNEL_IN_MONO)
            .build()

        val minBufferBytes = AudioRecord.getMinBufferSize(
            PipelineConfig.SAMPLE_RATE_HZ,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        check(minBufferBytes > 0) {
            "AudioRecord.getMinBufferSize devolvió valor inválido: $minBufferBytes"
        }

        val chunkBytes = PipelineConfig.VAD_WINDOW_SAMPLES * PipelineConfig.BYTES_PER_PCM_16_SAMPLE
        val bufferSizeBytes = maxOf(
            minBufferBytes * PipelineConfig.AUDIO_RECORD_BUFFER_MULTIPLIER,
            chunkBytes * PipelineConfig.AUDIO_RECORD_MIN_CHUNKS_BUFFER
        )

        val record = AudioRecord.Builder()
            .setAudioFormat(audioFormat)
            .setBufferSizeInBytes(bufferSizeBytes)
            .setAudioPlaybackCaptureConfig(captureConfig)
            .build()

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            error("AudioRecord no se pudo inicializar (state=${record.state}).")
        }

        audioRecord = record
        record.startRecording()
        isActive.set(true)
        Log.i(
            TAG,
            "AudioRecord iniciado (${PipelineConfig.SAMPLE_RATE_HZ}Hz, MONO, PCM_16BIT, buffer=$bufferSizeBytes B)."
        )
    }

    override fun readNormalizedChunk(): FloatArray? {
        if (!isActive.get() || isReleased.get()) return null
        val record = audioRecord ?: return null

        val samplesRead = record.read(pcmBuffer, 0, pcmBuffer.size)
        if (samplesRead <= 0) {
            if (samplesRead == AudioRecord.ERROR_INVALID_OPERATION ||
                samplesRead == AudioRecord.ERROR_BAD_VALUE
            ) {
                Log.w(TAG, "AudioRecord.read devolvió código=$samplesRead; finalizando lectura.")
                return null
            }
            return FloatArray(0)
        }

        val factor = PipelineConfig.PCM_NORMALIZATION_FACTOR
        val minVal = PipelineConfig.NORMALIZED_AUDIO_MIN
        val maxVal = PipelineConfig.NORMALIZED_AUDIO_MAX
        return FloatArray(samplesRead) { index ->
            (pcmBuffer[index] / factor).coerceIn(minVal, maxVal)
        }
    }

    override fun stop() {
        if (!isActive.compareAndSet(true, false)) return
        audioRecord?.let { record ->
            try {
                if (record.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                    record.stop()
                }
            } catch (e: IllegalStateException) {
                Log.w(TAG, "AudioRecord ya se encontraba detenido", e)
            }
        }
    }

    override fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        stop()

        audioRecord?.let { record ->
            try {
                record.release()
            } catch (e: Exception) {
                Log.w(TAG, "Error liberando AudioRecord", e)
            }
        }
        audioRecord = null

        projectionCallback?.let { cb ->
            try {
                mediaProjection.unregisterCallback(cb)
            } catch (e: Exception) {
                Log.w(TAG, "Error desregistrando MediaProjection.Callback", e)
            }
        }
        projectionCallback = null

        try {
            mediaProjection.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error deteniendo MediaProjection", e)
        }
    }

    companion object {
        private const val TAG = "InternalAudioCapturer"
    }
}
