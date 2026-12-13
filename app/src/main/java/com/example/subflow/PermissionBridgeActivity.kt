package com.example.subflow

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.subflow.config.PipelineConfig
import com.example.subflow.config.TranslationPreferencesRepository

class PermissionBridgeActivity : ComponentActivity() {

    private val preferencesRepository: TranslationPreferencesRepository by lazy {
        TranslationPreferencesRepository(this)
    }

    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val resultData = result.data
        if (result.resultCode == RESULT_OK && resultData != null) {
            val sourceLang = intent?.getStringExtra(PipelineConfig.EXTRA_SOURCE_LANG)
                ?: preferencesRepository.sourceLanguage.mlKitCode
            val targetLang = intent?.getStringExtra(PipelineConfig.EXTRA_TARGET_LANG)
                ?: preferencesRepository.targetLanguage.mlKitCode
            val outputMode = intent?.getStringExtra(PipelineConfig.EXTRA_OUTPUT_MODE)
                ?: preferencesRepository.outputMode.name
            val whisperProfile = intent?.getStringExtra(PipelineConfig.EXTRA_WHISPER_PROFILE)
                ?: preferencesRepository.whisperModelProfile.id

            val serviceIntent = Intent(this, TranslationForegroundService::class.java).apply {
                action = PipelineConfig.ACTION_START
                putExtra(PipelineConfig.EXTRA_RESULT_CODE, result.resultCode)
                putExtra(PipelineConfig.EXTRA_RESULT_DATA, resultData)
                putExtra(PipelineConfig.EXTRA_SOURCE_LANG, sourceLang)
                putExtra(PipelineConfig.EXTRA_TARGET_LANG, targetLang)
                putExtra(PipelineConfig.EXTRA_OUTPUT_MODE, outputMode)
                putExtra(PipelineConfig.EXTRA_WHISPER_PROFILE, whisperProfile)
            }
            ContextCompat.startForegroundService(this, serviceIntent)
        } else {
            TranslationState.requestTileSync(this)
        }
        finishWithoutAnimation()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        disableTransitionAnimation(isOpen = true)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            Toast.makeText(
                this,
                getString(R.string.toast_grant_audio_first),
                Toast.LENGTH_LONG
            ).show()
            startActivity(
                Intent(this, MainActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                }
            )
            finishWithoutAnimation()
            return
        }

        if (savedInstanceState == null) {
            val projectionManager =
                getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
        }
    }

    private fun finishWithoutAnimation() {
        finish()
        disableTransitionAnimation(isOpen = false)
    }

    private fun disableTransitionAnimation(isOpen: Boolean) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val type = if (isOpen) {
                OVERRIDE_TRANSITION_OPEN
            } else {
                OVERRIDE_TRANSITION_CLOSE
            }
            overrideActivityTransition(type, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }
}
