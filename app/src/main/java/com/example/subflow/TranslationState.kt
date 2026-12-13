package com.example.subflow

import android.content.ComponentName
import android.content.Context
import android.service.quicksettings.TileService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object TranslationState {

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun setRunning(context: Context, running: Boolean, message: String? = null) {
        _isRunning.value = running
        _statusMessage.value = message
        requestTileSync(context)
    }

    fun updateStatusMessage(message: String?) {
        _statusMessage.value = message
    }

    fun requestTileSync(context: Context) {
        val componentName = ComponentName(context.applicationContext, TranslationTileService::class.java)
        TileService.requestListeningState(context.applicationContext, componentName)
    }
}
