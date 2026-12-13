package com.example.subflow.pipeline

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.AssetManager
import androidx.core.app.NotificationCompat
import com.example.subflow.MainActivity
import com.example.subflow.R
import com.example.subflow.TranslationForegroundService
import com.example.subflow.config.PipelineConfig
import java.io.IOException

class ForegroundNotificationHelper(context: Context) {

    private val appContext: Context = context.applicationContext
    private val notificationManager: NotificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun ensureChannelCreated() {
        val channel = NotificationChannel(
            PipelineConfig.NOTIFICATION_CHANNEL_ID,
            appContext.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = appContext.getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    fun buildActiveNotification(
        title: String = appContext.getString(R.string.notification_title_running),
        contentText: String = appContext.getString(R.string.notification_text_running)
    ): Notification {
        val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            PipelineConfig.REQUEST_CODE_OPEN_APP,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(appContext, TranslationForegroundService::class.java).apply {
            action = PipelineConfig.ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            appContext,
            PipelineConfig.REQUEST_CODE_STOP_SERVICE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(appContext, PipelineConfig.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_translate)
            .setContentTitle(title)
            .setContentText(contentText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentText))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(contentPendingIntent)
            .addAction(
                0,
                appContext.getString(R.string.notification_action_stop),
                stopPendingIntent
            )
            .build()
    }

    fun notifyMissingAssets(missingAssets: List<String>) {
        val missingText = appContext.getString(
            R.string.notification_text_missing_assets_format,
            missingAssets.joinToString(", ")
        )
        updateNotification(
            title = appContext.getString(R.string.notification_title_models_missing),
            contentText = missingText
        )
    }

    fun notifyWhisperModelNotDownloaded(profileLabel: String) {
        updateNotification(
            title = appContext.getString(R.string.notification_title_whisper_not_downloaded),
            contentText = appContext.getString(
                R.string.notification_text_whisper_not_downloaded_format,
                profileLabel
            )
        )
    }

    fun notifyEngineError(reason: String) {
        updateNotification(
            title = appContext.getString(R.string.notification_title_models_missing),
            contentText = appContext.getString(R.string.notification_text_engine_error_format, reason)
        )
    }

    fun updateNotification(title: String, contentText: String) {
        notificationManager.notify(
            PipelineConfig.NOTIFICATION_ID,
            buildActiveNotification(title = title, contentText = contentText)
        )
    }

    companion object {
        fun findMissingBundledAssets(assetManager: AssetManager): List<String> {
            return PipelineConfig.REQUIRED_BUNDLED_ASSET_PATHS.filterNot { assetPath ->
                try {
                    assetManager.open(assetPath).use { true }
                } catch (_: IOException) {
                    false
                }
            }
        }
    }
}
