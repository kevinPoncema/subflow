package com.example.subflow

import android.Manifest
import android.app.Activity
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.IBinder
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.example.subflow.config.OutputMode
import com.example.subflow.config.PipelineConfig
import com.example.subflow.config.SupportedLanguage
import com.example.subflow.config.TranslationPreferencesRepository
import com.example.subflow.pipeline.ForegroundNotificationHelper
import com.example.subflow.pipeline.InternalAudioCapturer
import com.example.subflow.pipeline.OfflineTextTranslator
import com.example.subflow.pipeline.TranslationOutputDispatcher
import com.example.subflow.pipeline.TranslationPipelineOrchestrator
import com.example.subflow.pipeline.VoiceActivitySegmenter
import com.example.subflow.pipeline.VoiceSpeaker
import com.example.subflow.pipeline.WhisperSpeechTranscriber
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

class TranslationForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val isDestroyed = AtomicBoolean(false)

    private lateinit var preferencesRepository: TranslationPreferencesRepository
    private lateinit var notificationHelper: ForegroundNotificationHelper

    @Volatile
    private var orchestrator: TranslationPipelineOrchestrator? = null
    private var startupJob: Job? = null
    private var pendingProjection: MediaProjection? = null
    private var statusOverlay: SubtitleOverlayManager? = null

    override fun onCreate() {
        super.onCreate()
        preferencesRepository = TranslationPreferencesRepository(this)
        notificationHelper = ForegroundNotificationHelper(this)
        notificationHelper.ensureChannelCreated()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            PipelineConfig.ACTION_STOP -> {
                Log.i(TAG, "Recibida acción de detención.")
                stopSelf()
            }

            PipelineConfig.ACTION_UPDATE_SETTINGS -> {
                val updatedMode = resolveOutputMode(intent)
                orchestrator?.updateOutputMode(updatedMode)
            }

            PipelineConfig.ACTION_START, null -> {
                startTranslationSession(intent)
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        Log.i(TAG, "Deteniendo TranslationForegroundService.")
        isDestroyed.set(true)

        startupJob?.cancel()
        startupJob = null

        orchestrator?.releaseAll()
        orchestrator = null

        pendingProjection?.let { projection ->
            try {
                projection.stop()
            } catch (e: Exception) {
                Log.w(TAG, "Error deteniendo MediaProjection pendiente", e)
            }
        }
        pendingProjection = null

        statusOverlay?.release()
        statusOverlay = null

        serviceScope.cancel()
        TranslationState.setRunning(this, running = false)
        super.onDestroy()
    }

    private fun startTranslationSession(intent: Intent?) {
        // Promover a Foreground Service con FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION antes de obtener MediaProjection.
        startForeground(
            PipelineConfig.NOTIFICATION_ID,
            notificationHelper.buildActiveNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        )

        if (orchestrator != null || startupJob?.isActive == true) {
            orchestrator?.updateOutputMode(resolveOutputMode(intent))
            return
        }

        val resultCode = intent?.getIntExtra(
            PipelineConfig.EXTRA_RESULT_CODE,
            Activity.RESULT_CANCELED
        ) ?: Activity.RESULT_CANCELED
        val resultData = intent?.let {
            IntentCompat.getParcelableExtra(it, PipelineConfig.EXTRA_RESULT_DATA, Intent::class.java)
        }

        if (resultCode != Activity.RESULT_OK || resultData == null) {
            Log.e(TAG, "Credenciales inválidas de MediaProjection (resultCode=$resultCode).")
            TranslationState.setRunning(
                this,
                running = false,
                message = getString(R.string.service_detail_missing_projection)
            )
            stopSelf()
            return
        }

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Log.e(TAG, "Permiso RECORD_AUDIO no concedido.")
            TranslationState.setRunning(
                this,
                running = false,
                message = getString(R.string.service_detail_missing_audio_permission)
            )
            stopSelf()
            return
        }

        val sourceLanguage = resolveSourceLanguage(intent)
        val targetLanguage = resolveTargetLanguage(intent)
        val outputMode = resolveOutputMode(intent)

        TranslationState.setRunning(
            this,
            running = true,
            message = getString(R.string.service_detail_starting)
        )

        val missingAssets = ForegroundNotificationHelper.findMissingModelAssets(assets)
        if (missingAssets.isNotEmpty()) {
            handleMissingModelAssets(missingAssets, outputMode)
            return
        }

        val projectionManager =
            getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val mediaProjection = try {
            projectionManager.getMediaProjection(resultCode, resultData)
        } catch (e: Exception) {
            Log.e(TAG, "Error obteniendo MediaProjection", e)
            null
        }

        if (mediaProjection == null) {
            TranslationState.setRunning(
                this,
                running = false,
                message = getString(R.string.service_detail_projection_error)
            )
            stopSelf()
            return
        }

        pendingProjection = mediaProjection

        // Inicializar los modelos ONNX (~360 MB) en Dispatchers.IO para no bloquear el hilo principal (evita ANR).
        val overlayManager = SubtitleOverlayManager(this)
        val voiceSpeaker = VoiceSpeaker(this, initialLanguage = targetLanguage)
        val outputDispatcher = TranslationOutputDispatcher(
            subtitleOverlayManager = overlayManager,
            voiceSpeaker = voiceSpeaker,
            initialOutputMode = outputMode
        )
        outputDispatcher.onPipelineStarted(getString(R.string.subtitle_loading_models))
        TranslationState.updateStatusMessage(getString(R.string.subtitle_loading_models))

        startupJob = serviceScope.launch(Dispatchers.IO) {
            val audioCapturer = InternalAudioCapturer(
                mediaProjection = mediaProjection,
                onProjectionStopped = { stopSelf() }
            )
            pendingProjection = null

            var segmenter: VoiceActivitySegmenter? = null
            var transcriber: WhisperSpeechTranscriber? = null

            try {
                segmenter = VoiceActivitySegmenter(assets)
                if (!isActive || isDestroyed.get()) {
                    throw CancellationException("Servicio detenido durante la carga de Silero VAD")
                }

                transcriber = WhisperSpeechTranscriber(
                    assetManager = assets,
                    selectedLanguage = sourceLanguage
                )
                if (!isActive || isDestroyed.get()) {
                    throw CancellationException("Servicio detenido durante la carga de Whisper")
                }

                val translator = OfflineTextTranslator(
                    sourceLanguage = sourceLanguage,
                    targetLanguage = targetLanguage
                )
                val createdOrchestrator = TranslationPipelineOrchestrator(
                    audioChunkSource = audioCapturer,
                    speechSegmenter = segmenter,
                    speechTranscriber = transcriber,
                    textTranslator = translator,
                    outputDispatcher = outputDispatcher,
                    initialStatusText = getString(R.string.subtitle_listening),
                    onPipelineError = { error ->
                        val reason = error.localizedMessage ?: error.javaClass.simpleName
                        notificationHelper.notifyEngineError(reason)
                        TranslationState.updateStatusMessage(
                            getString(R.string.service_detail_engine_error)
                        )
                    }
                )

                if (!isActive || isDestroyed.get()) {
                    createdOrchestrator.releaseAll()
                    return@launch
                }

                orchestrator = createdOrchestrator
                TranslationState.updateStatusMessage(
                    getString(
                        R.string.service_detail_listening_format,
                        sourceLanguage.shortName,
                        targetLanguage.shortName
                    )
                )
                createdOrchestrator.start(serviceScope)
            } catch (e: CancellationException) {
                transcriber?.release()
                segmenter?.release()
                audioCapturer.release()
                outputDispatcher.release()
                throw e
            } catch (t: Throwable) {
                transcriber?.release()
                segmenter?.release()
                audioCapturer.release()
                outputDispatcher.release()
                handleEngineInitFailure(t, outputMode)
            }
        }
    }

    private fun handleMissingModelAssets(missingAssets: List<String>, outputMode: OutputMode) {
        val missingJoined = missingAssets.joinToString(", ")
        Log.e(
            TAG,
            "Modelos ONNX faltantes en app/src/main/assets/: $missingJoined"
        )
        notificationHelper.notifyMissingAssets(missingAssets)
        TranslationState.updateStatusMessage(getString(R.string.service_detail_missing_models))

        if (outputMode.includesSubtitles) {
            val overlay = statusOverlay ?: SubtitleOverlayManager(this).also {
                statusOverlay = it
            }
            overlay.updateSubtitle(
                translatedText = getString(R.string.subtitle_models_missing),
                originalText = getString(R.string.subtitle_missing_detail_format, missingJoined)
            )
        }
    }

    private fun handleEngineInitFailure(error: Throwable, outputMode: OutputMode) {
        val reason = error.localizedMessage ?: error.javaClass.simpleName
        Log.e(TAG, "Error inicializando motor Whisper/VAD", error)
        notificationHelper.notifyEngineError(reason)
        TranslationState.updateStatusMessage(getString(R.string.service_detail_engine_error))

        if (outputMode.includesSubtitles) {
            val overlay = statusOverlay ?: SubtitleOverlayManager(this).also {
                statusOverlay = it
            }
            overlay.updateSubtitle(
                translatedText = getString(R.string.subtitle_engine_error),
                originalText = reason
            )
        }
    }

    private fun resolveSourceLanguage(intent: Intent?): SupportedLanguage {
        val extraCode = intent?.getStringExtra(PipelineConfig.EXTRA_SOURCE_LANG)
        return if (!extraCode.isNullOrBlank()) {
            SupportedLanguage.fromMlKitCode(extraCode, fallback = SupportedLanguage.DEFAULT_SOURCE)
        } else {
            preferencesRepository.sourceLanguage
        }
    }

    private fun resolveTargetLanguage(intent: Intent?): SupportedLanguage {
        val extraCode = intent?.getStringExtra(PipelineConfig.EXTRA_TARGET_LANG)
        return if (!extraCode.isNullOrBlank()) {
            SupportedLanguage.fromMlKitCode(extraCode, fallback = SupportedLanguage.DEFAULT_TARGET)
        } else {
            preferencesRepository.targetLanguage
        }
    }

    private fun resolveOutputMode(intent: Intent?): OutputMode {
        val extraMode = intent?.getStringExtra(PipelineConfig.EXTRA_OUTPUT_MODE)
        return if (!extraMode.isNullOrBlank()) {
            OutputMode.fromName(extraMode)
        } else {
            preferencesRepository.outputMode
        }
    }

    companion object {
        private const val TAG = "TranslationFgService"
    }
}
