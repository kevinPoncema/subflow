package com.example.subflow.ui

import com.example.subflow.config.OutputMode
import com.example.subflow.config.SupportedLanguage
import com.example.subflow.config.WhisperModelProfile

sealed interface TranslationModelStatus {
    data object Checking : TranslationModelStatus
    data object Ready : TranslationModelStatus
    data object Pending : TranslationModelStatus
    data object Downloading : TranslationModelStatus
    data class Error(val message: String) : TranslationModelStatus
}

sealed interface WhisperDownloadState {
    data object Idle : WhisperDownloadState
    data class Downloading(
        val profile: WhisperModelProfile,
        val fraction: Float,
        val downloadedMb: Int,
        val totalMb: Int,
        val currentFileLabel: String
    ) : WhisperDownloadState

    data class Error(
        val profile: WhisperModelProfile,
        val message: String
    ) : WhisperDownloadState
}

data class SubFlowUiState(
    val isServiceRunning: Boolean = false,
    val serviceDetailMessage: String? = null,
    val sourceLanguage: SupportedLanguage = SupportedLanguage.DEFAULT_SOURCE,
    val targetLanguage: SupportedLanguage = SupportedLanguage.DEFAULT_TARGET,
    val outputMode: OutputMode = OutputMode.DEFAULT,
    val selectedWhisperProfile: WhisperModelProfile = WhisperModelProfile.DEFAULT,
    val downloadedWhisperProfiles: Set<WhisperModelProfile> = emptySet(),
    val whisperDownloadState: WhisperDownloadState = WhisperDownloadState.Idle,
    val hasAudioPermission: Boolean = false,
    val needsNotificationPermission: Boolean = true,
    val hasNotificationPermission: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val missingBundledAssets: List<String> = emptyList(),
    val modelStatus: TranslationModelStatus = TranslationModelStatus.Checking
) {
    val isSelectedWhisperReady: Boolean
        get() = selectedWhisperProfile in downloadedWhisperProfiles

    val totalRequiredPermissions: Int
        get() = if (needsNotificationPermission) 3 else 2

    val grantedRequiredPermissions: Int
        get() = listOf(
            hasAudioPermission,
            !needsNotificationPermission || hasNotificationPermission,
            hasOverlayPermission
        ).count { it } - if (needsNotificationPermission) 0 else 1
}
