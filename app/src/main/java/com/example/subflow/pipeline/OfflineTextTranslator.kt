package com.example.subflow.pipeline

import android.util.Log
import com.example.subflow.config.SupportedLanguage
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class OfflineTextTranslator(
    private val sourceLanguage: SupportedLanguage,
    private val targetLanguage: SupportedLanguage
) : TextTranslator {

    private val isReleased = AtomicBoolean(false)
    private val isModelReady = AtomicBoolean(sourceLanguage == targetLanguage)

    private val translator: Translator? = if (sourceLanguage == targetLanguage) {
        null
    } else {
        Translation.getClient(
            TranslatorOptions.Builder()
                .setSourceLanguage(sourceLanguage.mlKitCode)
                .setTargetLanguage(targetLanguage.mlKitCode)
                .build()
        )
    }

    override suspend fun ensureModelReady(): Boolean {
        if (isReleased.get()) return false
        if (isModelReady.get()) return true
        val client = translator ?: return true

        return try {
            client.downloadModelIfNeeded(DownloadConditions.Builder().build()).awaitResult()
            isModelReady.set(true)
            Log.i(
                TAG,
                "Modelo ML Kit offline listo (${sourceLanguage.mlKitCode} -> ${targetLanguage.mlKitCode})."
            )
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(
                TAG,
                "Modelo offline de ML Kit no disponible para ${sourceLanguage.mlKitCode} -> ${targetLanguage.mlKitCode}",
                e
            )
            false
        }
    }

    override suspend fun translate(text: String): String {
        val cleanText = text.trim()
        if (cleanText.isEmpty() || isReleased.get()) return ""
        val client = translator ?: return cleanText

        return try {
            if (!isModelReady.get() && !ensureModelReady()) {
                return ""
            }
            client.translate(cleanText).awaitResult().trim()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Error traduciendo segmento offline: ${e.localizedMessage}")
            ""
        }
    }

    override fun release() {
        if (!isReleased.compareAndSet(false, true)) return
        isModelReady.set(false)
        try {
            translator?.close()
        } catch (e: Exception) {
            Log.w(TAG, "Error cerrando traductor ML Kit", e)
        }
    }

    private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { continuation ->
        addOnSuccessListener { result ->
            if (continuation.isActive) {
                continuation.resume(result)
            }
        }
        addOnFailureListener { exception ->
            if (continuation.isActive) {
                continuation.resumeWithException(exception)
            }
        }
        addOnCanceledListener {
            continuation.cancel()
        }
    }

    companion object {
        private const val TAG = "OfflineTextTranslator"
    }
}
