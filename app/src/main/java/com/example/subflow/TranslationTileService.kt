package com.example.subflow

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.util.Log
import com.example.subflow.config.PipelineConfig
import com.example.subflow.config.TranslationPreferencesRepository

class TranslationTileService : TileService() {

    private val preferencesRepository: TranslationPreferencesRepository by lazy {
        TranslationPreferencesRepository(this)
    }

    override fun onTileAdded() {
        super.onTileAdded()
        syncTileState()
    }

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        unlockAndRun {
            handleTileClick()
        }
    }

    private fun handleTileClick() {
        if (TranslationState.isRunning.value) {
            val stopIntent = Intent(this, TranslationForegroundService::class.java).apply {
                action = PipelineConfig.ACTION_STOP
            }
            try {
                startService(stopIntent)
            } catch (e: IllegalStateException) {
                Log.w(TAG, "El servicio ya estaba detenido al pulsar el mosaico", e)
                TranslationState.setRunning(this, running = false)
            }
            updateTileAppearance(active = false)
        } else {
            val bridgeIntent = Intent(this, PermissionBridgeActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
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
                    preferencesRepository.whisperModelProfile.id
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = PendingIntent.getActivity(
                    this,
                    PipelineConfig.REQUEST_CODE_PERMISSION_BRIDGE,
                    bridgeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                launchBridgeLegacy(bridgeIntent)
            }
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun launchBridgeLegacy(bridgeIntent: Intent) {
        startActivityAndCollapse(bridgeIntent)
    }

    private fun syncTileState() {
        updateTileAppearance(active = TranslationState.isRunning.value)
    }

    private fun updateTileAppearance(active: Boolean) {
        val tile = qsTile ?: return
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.tile_label)
        tile.subtitle = getString(
            if (active) R.string.tile_subtitle_active else R.string.tile_subtitle_inactive
        )
        tile.updateTile()
    }

    companion object {
        private const val TAG = "TranslationTileService"
    }
}
