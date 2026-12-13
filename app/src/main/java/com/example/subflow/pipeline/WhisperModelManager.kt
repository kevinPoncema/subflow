package com.example.subflow.pipeline

import android.content.Context
import android.util.Log
import com.example.subflow.config.PipelineConfig
import com.example.subflow.config.WhisperModelProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class WhisperModelFiles(
    val encoderFile: File,
    val decoderFile: File,
    val tokensFile: File
) {
    fun existsAndNonEmpty(): Boolean {
        return encoderFile.isFile && encoderFile.length() > 0L &&
            decoderFile.isFile && decoderFile.length() > 0L &&
            tokensFile.isFile && tokensFile.length() > 0L
    }
}

data class WhisperDownloadProgress(
    val profile: WhisperModelProfile,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val currentFileLabel: String
) {
    val fraction: Float
        get() = if (totalBytes > 0L) {
            (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        } else {
            0f
        }
}

class WhisperModelManager(context: Context) {

    private val modelsRootDir: File = File(
        context.applicationContext.filesDir,
        PipelineConfig.WHISPER_MODELS_ROOT_DIR
    )

    fun getModelFiles(profile: WhisperModelProfile): WhisperModelFiles {
        val profileDir = File(modelsRootDir, profile.id)
        return WhisperModelFiles(
            encoderFile = File(profileDir, PipelineConfig.WHISPER_ENCODER_FILE_NAME),
            decoderFile = File(profileDir, PipelineConfig.WHISPER_DECODER_FILE_NAME),
            tokensFile = File(profileDir, PipelineConfig.WHISPER_TOKENS_FILE_NAME)
        )
    }

    fun isModelDownloaded(profile: WhisperModelProfile): Boolean {
        return getModelFiles(profile).existsAndNonEmpty()
    }

    fun getDownloadedProfiles(): Set<WhisperModelProfile> {
        return WhisperModelProfile.entries.filterTo(mutableSetOf()) { isModelDownloaded(it) }
    }

    fun deleteModel(profile: WhisperModelProfile): Boolean {
        val profileDir = File(modelsRootDir, profile.id)
        if (!profileDir.exists()) return true
        return profileDir.deleteRecursively()
    }

    suspend fun downloadModel(
        profile: WhisperModelProfile,
        onProgress: (WhisperDownloadProgress) -> Unit
    ): Result<WhisperModelFiles> = withContext(Dispatchers.IO) {
        val modelFiles = getModelFiles(profile)
        val profileDir = modelFiles.encoderFile.parentFile
            ?: return@withContext Result.failure(IOException("Directorio de modelos inválido"))

        if (!profileDir.exists() && !profileDir.mkdirs()) {
            return@withContext Result.failure(
                IOException("No se pudo crear el directorio ${profileDir.absolutePath}")
            )
        }

        val items = listOf(
            DownloadItem(profile.tokensUrl, modelFiles.tokensFile, PipelineConfig.WHISPER_TOKENS_FILE_NAME),
            DownloadItem(profile.encoderUrl, modelFiles.encoderFile, PipelineConfig.WHISPER_ENCODER_FILE_NAME),
            DownloadItem(profile.decoderUrl, modelFiles.decoderFile, PipelineConfig.WHISPER_DECODER_FILE_NAME)
        )

        val estimatedTotalBytes = profile.approxSizeMb.toLong() * BYTES_PER_MIB
        var completedBytes = 0L

        try {
            // Consultar tamaños exactos cuando sea posible; fallback al tamaño aproximado del perfil.
            val knownSizes = items.map { item ->
                if (item.targetFile.isFile && item.targetFile.length() > 0L) {
                    item.targetFile.length()
                } else {
                    fetchContentLengthOrMinusOne(item.url)
                }
            }
            val totalBytes = if (knownSizes.all { it > 0L }) {
                knownSizes.sum()
            } else {
                estimatedTotalBytes
            }

            items.forEachIndexed { index, item ->
                currentCoroutineContext().ensureActive()

                if (item.targetFile.isFile && item.targetFile.length() > 0L) {
                    completedBytes += item.targetFile.length()
                    onProgress(
                        WhisperDownloadProgress(
                            profile = profile,
                            downloadedBytes = completedBytes,
                            totalBytes = totalBytes,
                            currentFileLabel = item.label
                        )
                    )
                    return@forEachIndexed
                }

                val baseOffset = completedBytes
                val downloadedForFile = downloadFileAtomically(
                    urlString = item.url,
                    targetFile = item.targetFile,
                    onBytesRead = { fileBytes ->
                        onProgress(
                            WhisperDownloadProgress(
                                profile = profile,
                                downloadedBytes = (baseOffset + fileBytes).coerceAtMost(totalBytes),
                                totalBytes = totalBytes,
                                currentFileLabel = item.label
                            )
                        )
                    }
                )
                completedBytes += downloadedForFile
                Log.i(
                    TAG,
                    "Descargado ${profile.id}/${item.label} ($downloadedForFile bytes) [${index + 1}/${items.size}]"
                )
            }

            if (!modelFiles.existsAndNonEmpty()) {
                return@withContext Result.failure(
                    IOException("Los archivos descargados de Whisper quedaron incompletos.")
                )
            }

            onProgress(
                WhisperDownloadProgress(
                    profile = profile,
                    downloadedBytes = totalBytes,
                    totalBytes = totalBytes,
                    currentFileLabel = PipelineConfig.WHISPER_DECODER_FILE_NAME
                )
            )
            Result.success(modelFiles)
        } catch (e: CancellationException) {
            cleanupTempFiles(profileDir)
            throw e
        } catch (e: Exception) {
            cleanupTempFiles(profileDir)
            Log.e(TAG, "Error descargando modelo Whisper (${profile.id})", e)
            Result.failure(e)
        }
    }

    private suspend fun downloadFileAtomically(
        urlString: String,
        targetFile: File,
        onBytesRead: (Long) -> Unit
    ): Long {
        val tempFile = File(targetFile.parentFile, "${targetFile.name}${PipelineConfig.DOWNLOAD_TEMP_SUFFIX}")
        if (tempFile.exists()) {
            tempFile.delete()
        }

        val connection = openConnectionFollowingRedirects(urlString, method = "GET")
        try {
            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                throw IOException("HTTP $responseCode al descargar ${targetFile.name}")
            }

            val buffer = ByteArray(PipelineConfig.DOWNLOAD_BUFFER_BYTES)
            var totalRead = 0L
            var lastReportedBytes = 0L

            BufferedInputStream(connection.inputStream).use { input ->
                FileOutputStream(tempFile).use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        totalRead += read

                        if (totalRead - lastReportedBytes >= PROGRESS_NOTIFY_STEP_BYTES) {
                            lastReportedBytes = totalRead
                            onBytesRead(totalRead)
                        }
                    }
                    output.flush()
                }
            }

            if (totalRead <= 0L) {
                throw IOException("Archivo vacío recibido para ${targetFile.name}")
            }

            if (targetFile.exists() && !targetFile.delete()) {
                throw IOException("No se pudo reemplazar ${targetFile.name}")
            }
            if (!tempFile.renameTo(targetFile)) {
                throw IOException("No se pudo guardar ${targetFile.name}")
            }

            onBytesRead(totalRead)
            return totalRead
        } catch (e: Throwable) {
            tempFile.delete()
            throw e
        } finally {
            connection.disconnect()
        }
    }

    private fun fetchContentLengthOrMinusOne(urlString: String): Long {
        return try {
            val connection = openConnectionFollowingRedirects(urlString, method = "HEAD")
            try {
                if (connection.responseCode in 200..299) {
                    connection.contentLengthLong
                } else {
                    -1L
                }
            } finally {
                connection.disconnect()
            }
        } catch (_: Exception) {
            -1L
        }
    }

    private fun openConnectionFollowingRedirects(urlString: String, method: String): HttpURLConnection {
        var currentUrl = urlString
        repeat(PipelineConfig.HTTP_MAX_REDIRECTS + 1) {
            val connection = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                instanceFollowRedirects = false
                connectTimeout = PipelineConfig.HTTP_CONNECT_TIMEOUT_MS
                readTimeout = PipelineConfig.HTTP_READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "SubFlow-Android/1.0")
            }

            val code = connection.responseCode
            if (code == HttpURLConnection.HTTP_MOVED_PERM ||
                code == HttpURLConnection.HTTP_MOVED_TEMP ||
                code == HttpURLConnection.HTTP_SEE_OTHER ||
                code == HTTP_TEMP_REDIRECT ||
                code == HTTP_PERM_REDIRECT
            ) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirección HTTP $code sin cabecera Location")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
            } else {
                return connection
            }
        }
        throw IOException("Demasiadas redirecciones HTTP al descargar modelo Whisper")
    }

    private fun cleanupTempFiles(dir: File) {
        dir.listFiles()?.forEach { file ->
            if (file.name.endsWith(PipelineConfig.DOWNLOAD_TEMP_SUFFIX)) {
                file.delete()
            }
        }
    }

    private data class DownloadItem(
        val url: String,
        val targetFile: File,
        val label: String
    )

    companion object {
        private const val TAG = "WhisperModelManager"
        private const val BYTES_PER_MIB = 1024L * 1024L
        private const val PROGRESS_NOTIFY_STEP_BYTES = 256L * 1024L
        private const val HTTP_TEMP_REDIRECT = 307
        private const val HTTP_PERM_REDIRECT = 308
    }
}
