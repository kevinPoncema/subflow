package com.example.subflow

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.content.ContextCompat
import com.example.subflow.config.OutputMode
import com.example.subflow.config.PipelineConfig
import com.example.subflow.config.SupportedLanguage
import com.example.subflow.config.TranslationPreferencesRepository
import com.example.subflow.config.WhisperModelProfile
import com.example.subflow.pipeline.ForegroundNotificationHelper
import com.example.subflow.pipeline.WhisperModelManager
import com.example.subflow.ui.SubFlowScreen
import com.example.subflow.ui.SubFlowUiState
import com.example.subflow.ui.TranslationModelStatus
import com.example.subflow.ui.WhisperDownloadState
import com.example.subflow.ui.theme.SubFlowTheme
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var preferencesRepository: TranslationPreferencesRepository
    private lateinit var whisperModelManager: WhisperModelManager
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val uiState = MutableStateFlow(SubFlowUiState())

    private var whisperDownloadJob: Job? = null

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        refreshPermissionState()
        if (!granted) {
            Toast.makeText(
                this,
                getString(R.string.toast_audio_permission_required),
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        refreshPermissionState()
    }

    private val overlaySettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        refreshPermissionState()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        preferencesRepository = TranslationPreferencesRepository(this)
        whisperModelManager = WhisperModelManager(this)
        uiState.update { state ->
            state.copy(
                sourceLanguage = preferencesRepository.sourceLanguage,
                targetLanguage = preferencesRepository.targetLanguage,
                outputMode = preferencesRepository.outputMode,
                selectedWhisperProfile = preferencesRepository.whisperModelProfile,
                downloadedWhisperProfiles = whisperModelManager.getDownloadedProfiles(),
                needsNotificationPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
            )
        }
        observeServiceState()

        setContent {
            SubFlowTheme {
                val state by uiState.collectAsState()
                SubFlowScreen(
                    uiState = state,
                    onToggleService = ::toggleTranslationService,
                    onSelectWhisperProfile = ::selectWhisperProfile,
                    onDownloadWhisperModel = ::downloadWhisperModel,
                    onCancelWhisperDownload = ::cancelWhisperDownload,
                    onDeleteWhisperModel = ::deleteWhisperModel,
                    onSelectSourceLanguage = ::selectSourceLanguage,
                    onSelectTargetLanguage = ::selectTargetLanguage,
                    onSwapLanguages = ::swapLanguages,
                    onDownloadModel = ::downloadSelectedOfflineModel,
                    onSelectOutputMode = ::selectOutputMode,
                    onRequestAudioPermission = {
                        audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    },
                    onRequestNotificationPermission = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(
                                Manifest.permission.POST_NOTIFICATIONS
                            )
                        }
                    },
                    onRequestOverlayPermission = ::launchOverlayPermissionSettings
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        refreshPermissionState()
        refreshLocalModelsState()
        checkOfflineModelStatus()
    }

    override fun onDestroy() {
        whisperDownloadJob?.cancel()
        uiScope.cancel()
        super.onDestroy()
    }

    private fun observeServiceState() {
        uiScope.launch {
            combine(
                TranslationState.isRunning,
                TranslationState.statusMessage
            ) { running, message ->
                running to message
            }.collect { (running, message) ->
                uiState.update { state ->
                    state.copy(
                        isServiceRunning = running,
                        serviceDetailMessage = message
                    )
                }
            }
        }
    }

    private fun toggleTranslationService() {
        if (TranslationState.isRunning.value) {
            val stopIntent = Intent(this, TranslationForegroundService::class.java).apply {
                action = PipelineConfig.ACTION_STOP
            }
            startService(stopIntent)
            return
        }

        if (!hasAudioPermission()) {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            return
        }

        val selectedProfile = preferencesRepository.whisperModelProfile
        if (!whisperModelManager.isModelDownloaded(selectedProfile)) {
            Toast.makeText(
                this,
                getString(R.string.toast_download_whisper_first),
                Toast.LENGTH_LONG
            ).show()
            return
        }

        val bridgeIntent = Intent(this, PermissionBridgeActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            putExtra(
                PipelineConfig.EXTRA_SOURCE_LANG,
                preferencesRepository.sourceLanguage.mlKitCode
            )
            putExtra(
                PipelineConfig.EXTRA_TARGET_LANG,
                preferencesRepository.targetLanguage.mlKitCode
            )
            putExtra(
                PipelineConfig.EXTRA_OUTPUT_MODE,
                preferencesRepository.outputMode.name
            )
            putExtra(
                PipelineConfig.EXTRA_WHISPER_PROFILE,
                selectedProfile.id
            )
        }
        startActivity(bridgeIntent)
    }

    private fun selectWhisperProfile(profile: WhisperModelProfile) {
        preferencesRepository.whisperModelProfile = profile
        uiState.update { state ->
            state.copy(
                selectedWhisperProfile = profile,
                whisperDownloadState = if (state.whisperDownloadState is WhisperDownloadState.Error) {
                    WhisperDownloadState.Idle
                } else {
                    state.whisperDownloadState
                }
            )
        }
    }

    private fun downloadWhisperModel(profile: WhisperModelProfile) {
        if (whisperDownloadJob?.isActive == true) return

        preferencesRepository.whisperModelProfile = profile
        uiState.update { state ->
            state.copy(
                selectedWhisperProfile = profile,
                whisperDownloadState = WhisperDownloadState.Downloading(
                    profile = profile,
                    fraction = 0f,
                    downloadedMb = 0,
                    totalMb = profile.approxSizeMb,
                    currentFileLabel = PipelineConfig.WHISPER_TOKENS_FILE_NAME
                )
            )
        }

        whisperDownloadJob = uiScope.launch {
            try {
                val result = whisperModelManager.downloadModel(profile) { progress ->
                    val downloadedMb = (progress.downloadedBytes / BYTES_PER_MIB).toInt()
                    val totalMb = (progress.totalBytes / BYTES_PER_MIB).toInt()
                        .coerceAtLeast(profile.approxSizeMb)
                    uiState.update { state ->
                        state.copy(
                            whisperDownloadState = WhisperDownloadState.Downloading(
                                profile = profile,
                                fraction = progress.fraction,
                                downloadedMb = downloadedMb,
                                totalMb = totalMb,
                                currentFileLabel = progress.currentFileLabel
                            )
                        )
                    }
                }

                result.fold(
                    onSuccess = {
                        uiState.update { state ->
                            state.copy(
                                downloadedWhisperProfiles = whisperModelManager.getDownloadedProfiles(),
                                whisperDownloadState = WhisperDownloadState.Idle
                            )
                        }
                    },
                    onFailure = { error ->
                        uiState.update { state ->
                            state.copy(
                                downloadedWhisperProfiles = whisperModelManager.getDownloadedProfiles(),
                                whisperDownloadState = WhisperDownloadState.Error(
                                    profile = profile,
                                    message = error.localizedMessage
                                        ?: getString(R.string.error_check_internet)
                                )
                            )
                        }
                    }
                )
            } catch (_: CancellationException) {
                uiState.update { state ->
                    state.copy(
                        downloadedWhisperProfiles = whisperModelManager.getDownloadedProfiles(),
                        whisperDownloadState = WhisperDownloadState.Idle
                    )
                }
            }
        }
    }

    private fun cancelWhisperDownload() {
        whisperDownloadJob?.cancel()
        whisperDownloadJob = null
    }

    private fun deleteWhisperModel(profile: WhisperModelProfile) {
        if (whisperDownloadJob?.isActive == true) return
        whisperModelManager.deleteModel(profile)
        uiState.update { state ->
            state.copy(
                downloadedWhisperProfiles = whisperModelManager.getDownloadedProfiles()
            )
        }
        Toast.makeText(
            this,
            getString(R.string.toast_whisper_deleted),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun selectSourceLanguage(language: SupportedLanguage) {
        val currentSource = preferencesRepository.sourceLanguage
        val currentTarget = preferencesRepository.targetLanguage
        if (currentSource == language) return

        val nextTarget = if (language == currentTarget) currentSource else currentTarget
        applyLanguagePair(source = language, target = nextTarget)
    }

    private fun selectTargetLanguage(language: SupportedLanguage) {
        val currentSource = preferencesRepository.sourceLanguage
        val currentTarget = preferencesRepository.targetLanguage
        if (currentTarget == language) return

        val nextSource = if (language == currentSource) currentTarget else currentSource
        applyLanguagePair(source = nextSource, target = language)
    }

    private fun swapLanguages() {
        val currentSource = preferencesRepository.sourceLanguage
        val currentTarget = preferencesRepository.targetLanguage
        applyLanguagePair(source = currentTarget, target = currentSource)
    }

    private fun applyLanguagePair(source: SupportedLanguage, target: SupportedLanguage) {
        preferencesRepository.setLanguagePair(source = source, target = target)
        uiState.update { state ->
            state.copy(
                sourceLanguage = source,
                targetLanguage = target,
                modelStatus = TranslationModelStatus.Checking
            )
        }
        checkOfflineModelStatus()
    }

    private fun selectOutputMode(outputMode: OutputMode) {
        preferencesRepository.outputMode = outputMode
        uiState.update { state ->
            state.copy(outputMode = outputMode)
        }

        if (outputMode.includesSubtitles && !Settings.canDrawOverlays(this)) {
            Toast.makeText(
                this,
                getString(R.string.toast_overlay_permission_recommended),
                Toast.LENGTH_SHORT
            ).show()
        }

        if (TranslationState.isRunning.value) {
            val updateIntent = Intent(this, TranslationForegroundService::class.java).apply {
                action = PipelineConfig.ACTION_UPDATE_SETTINGS
                putExtra(PipelineConfig.EXTRA_OUTPUT_MODE, outputMode.name)
            }
            startService(updateIntent)
        }
    }

    private fun launchOverlayPermissionSettings() {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.fromParts(PipelineConfig.PACKAGE_URI_SCHEME, packageName, null)
        )
        overlaySettingsLauncher.launch(intent)
    }

    private fun refreshPermissionState() {
        val needsNotifications = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val hasNotifications = !needsNotifications || ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED

        uiState.update { state ->
            state.copy(
                hasAudioPermission = hasAudioPermission(),
                needsNotificationPermission = needsNotifications,
                hasNotificationPermission = hasNotifications,
                hasOverlayPermission = Settings.canDrawOverlays(this)
            )
        }
    }

    private fun refreshLocalModelsState() {
        val missingBundled = ForegroundNotificationHelper.findMissingBundledAssets(assets)
        val downloadedProfiles = whisperModelManager.getDownloadedProfiles()
        uiState.update { state ->
            state.copy(
                missingBundledAssets = missingBundled,
                downloadedWhisperProfiles = downloadedProfiles
            )
        }
    }

    private fun checkOfflineModelStatus() {
        if (uiState.value.modelStatus is TranslationModelStatus.Downloading) return

        val sourceLanguage = preferencesRepository.sourceLanguage
        val targetLanguage = preferencesRepository.targetLanguage
        try {
            RemoteModelManager.getInstance()
                .getDownloadedModels(TranslateRemoteModel::class.java)
                .addOnSuccessListener { downloadedModels ->
                    val downloadedCodes = downloadedModels.mapTo(mutableSetOf()) { it.language }
                    val ready = sourceLanguage.mlKitCode in downloadedCodes &&
                        targetLanguage.mlKitCode in downloadedCodes
                    uiState.update { state ->
                        if (state.sourceLanguage == sourceLanguage &&
                            state.targetLanguage == targetLanguage
                        ) {
                            state.copy(
                                modelStatus = if (ready) {
                                    TranslationModelStatus.Ready
                                } else {
                                    TranslationModelStatus.Pending
                                }
                            )
                        } else {
                            state
                        }
                    }
                }
                .addOnFailureListener { error ->
                    uiState.update { state ->
                        state.copy(
                            modelStatus = TranslationModelStatus.Error(
                                error.localizedMessage ?: getString(R.string.error_unknown)
                            )
                        )
                    }
                }
        } catch (e: Exception) {
            uiState.update { state ->
                state.copy(
                    modelStatus = TranslationModelStatus.Error(
                        e.localizedMessage ?: getString(R.string.error_unknown)
                    )
                )
            }
        }
    }

    private fun downloadSelectedOfflineModel() {
        if (uiState.value.modelStatus is TranslationModelStatus.Downloading) return

        val sourceLanguage = preferencesRepository.sourceLanguage
        val targetLanguage = preferencesRepository.targetLanguage
        uiState.update { state ->
            state.copy(modelStatus = TranslationModelStatus.Downloading)
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceLanguage.mlKitCode)
            .setTargetLanguage(targetLanguage.mlKitCode)
            .build()
        val translator = Translation.getClient(options)
        val conditions = DownloadConditions.Builder().build()

        translator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                uiState.update { state ->
                    state.copy(modelStatus = TranslationModelStatus.Ready)
                }
            }
            .addOnFailureListener { error ->
                uiState.update { state ->
                    state.copy(
                        modelStatus = TranslationModelStatus.Error(
                            error.localizedMessage ?: getString(R.string.error_check_internet)
                        )
                    )
                }
            }
            .addOnCompleteListener {
                translator.close()
            }
    }

    private fun hasAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        private const val BYTES_PER_MIB = 1024L * 1024L
    }
}
