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
import com.example.subflow.config.SupportedSourceLanguage
import com.example.subflow.config.TranslationPreferencesRepository
import com.example.subflow.pipeline.ForegroundNotificationHelper
import com.example.subflow.ui.SubFlowScreen
import com.example.subflow.ui.SubFlowUiState
import com.example.subflow.ui.TranslationModelStatus
import com.example.subflow.ui.theme.SubFlowTheme
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var preferencesRepository: TranslationPreferencesRepository
    private val uiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val uiState = MutableStateFlow(SubFlowUiState())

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
        uiState.update { state ->
            state.copy(
                selectedLanguage = preferencesRepository.sourceLanguage,
                outputMode = preferencesRepository.outputMode,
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
                    onSelectLanguage = ::selectSourceLanguage,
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
        refreshOnnxAssetsState()
        checkOfflineModelStatus()
    }

    override fun onDestroy() {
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

        val bridgeIntent = Intent(this, PermissionBridgeActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NO_ANIMATION)
            putExtra(
                PipelineConfig.EXTRA_SOURCE_LANG,
                preferencesRepository.sourceLanguage.mlKitCode
            )
            putExtra(
                PipelineConfig.EXTRA_OUTPUT_MODE,
                preferencesRepository.outputMode.name
            )
        }
        startActivity(bridgeIntent)
    }

    private fun selectSourceLanguage(language: SupportedSourceLanguage) {
        if (preferencesRepository.sourceLanguage == language) return
        preferencesRepository.sourceLanguage = language
        uiState.update { state ->
            state.copy(
                selectedLanguage = language,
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

    private fun refreshOnnxAssetsState() {
        val missingAssets = ForegroundNotificationHelper.findMissingModelAssets(assets)
        uiState.update { state ->
            state.copy(missingOnnxAssets = missingAssets)
        }
    }

    private fun checkOfflineModelStatus() {
        if (uiState.value.modelStatus is TranslationModelStatus.Downloading) return

        val selectedLanguage = preferencesRepository.sourceLanguage
        RemoteModelManager.getInstance()
            .getDownloadedModels(TranslateRemoteModel::class.java)
            .addOnSuccessListener { downloadedModels ->
                val downloadedCodes = downloadedModels.mapTo(mutableSetOf()) { it.language }
                val ready = selectedLanguage.mlKitCode in downloadedCodes &&
                    PipelineConfig.TARGET_ML_KIT_LANGUAGE in downloadedCodes
                uiState.update { state ->
                    if (state.selectedLanguage == selectedLanguage) {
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
    }

    private fun downloadSelectedOfflineModel() {
        if (uiState.value.modelStatus is TranslationModelStatus.Downloading) return

        val selectedLanguage = preferencesRepository.sourceLanguage
        uiState.update { state ->
            state.copy(modelStatus = TranslationModelStatus.Downloading)
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(selectedLanguage.mlKitCode)
            .setTargetLanguage(PipelineConfig.TARGET_ML_KIT_LANGUAGE)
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
}
