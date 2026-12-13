package com.example.subflow.ui

import com.example.subflow.config.OutputMode
import com.example.subflow.config.SupportedLanguage

sealed interface TranslationModelStatus {
    data object Checking : TranslationModelStatus
    data object Ready : TranslationModelStatus
    data object Pending : TranslationModelStatus
    data object Downloading : TranslationModelStatus
    data class Error(val message: String) : TranslationModelStatus
}

data class SubFlowUiState(
    val isServiceRunning: Boolean = false,
    val serviceDetailMessage: String? = null,
    val sourceLanguage: SupportedLanguage = SupportedLanguage.DEFAULT_SOURCE,
    val targetLanguage: SupportedLanguage = SupportedLanguage.DEFAULT_TARGET,
    val outputMode: OutputMode = OutputMode.DEFAULT,
    val hasAudioPermission: Boolean = false,
    val needsNotificationPermission: Boolean = true,
    val hasNotificationPermission: Boolean = false,
    val hasOverlayPermission: Boolean = false,
    val missingOnnxAssets: List<String> = emptyList(),
    val modelStatus: TranslationModelStatus = TranslationModelStatus.Checking
) {
    val totalRequiredPermissions: Int
        get() = if (needsNotificationPermission) 3 else 2

    val grantedRequiredPermissions: Int
        get() = listOf(
            hasAudioPermission,
            !needsNotificationPermission || hasNotificationPermission,
            hasOverlayPermission
        ).count { it } - if (needsNotificationPermission) 0 else 1
}
