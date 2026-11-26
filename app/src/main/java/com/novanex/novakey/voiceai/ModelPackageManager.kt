package com.novanex.novakey.voiceai

import android.content.Context
import android.os.StatFs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

data class VoiceModelAsset(
    val fileName: String,
    val url: String,
    val estimatedBytes: Long
)

sealed class DownloadState {
    data object NotInstalled : DownloadState()

    data class Downloading(
        val currentFileName: String,
        val currentFileIndex: Int,
        val totalFiles: Int,
        val overallPercent: Int,
        val currentFilePercent: Int,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : DownloadState() {
        val downloadedMb: String get() = formatMb(downloadedBytes)
        val totalMb: String get() = formatMb(totalBytes.coerceAtLeast(downloadedBytes))
    }

    data class Installed(val totalSizeBytes: Long) : DownloadState() {
        val totalSizeMb: String get() = formatMb(totalSizeBytes)
    }

    data class Cancelled(val message: String = "Download cancelled") : DownloadState()

    data class Failed(val message: String) : DownloadState()

    companion object {
        fun formatMb(bytes: Long): String =
            String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}

/**
 * Manages on-demand downloading, atomic staging, verification, and deletion of
 * the Nara SAR offline voice AI model package (~450 MB) in `filesDir/nara_sar_v1`.
 */
class ModelPackageManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null

    val modelDir: File
        get() = File(context.filesDir, DIR_NAME).apply { if (!exists()) mkdirs() }

    val acousticFile: File get() = File(modelDir, FILE_ACOUSTIC)
    val languageModelFile: File get() = File(modelDir, FILE_LANGUAGE_LM)
    val vocabJsonFile: File get() = File(modelDir, FILE_SAR_JSON)

    private val _downloadState = MutableStateFlow<DownloadState>(computeInitialState())
    val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

    private val _isInstalledFlow = MutableStateFlow(isInstalled())
    val isInstalledFlow: StateFlow<Boolean> = _isInstalledFlow.asStateFlow()

    fun isInstalled(): Boolean {
        val a = acousticFile
        val lm = languageModelFile
        val j = vocabJsonFile
        return a.exists() && a.length() > MIN_ONNX_BYTES &&
            lm.exists() && lm.length() > MIN_LM_BYTES &&
            j.exists() && j.length() > 16L
    }

    fun installedTotalBytes(): Long {
        if (!isInstalled()) return 0L
        return acousticFile.length() + languageModelFile.length() + vocabJsonFile.length()
    }

    fun refreshStatus() {
        if (downloadJob?.isActive == true) return
        val installed = isInstalled()
        _isInstalledFlow.value = installed
        _downloadState.value = if (installed) {
            DownloadState.Installed(installedTotalBytes())
        } else {
            DownloadState.NotInstalled
        }
    }

    fun startDownload() {
        if (downloadJob?.isActive == true) return
        if (isInstalled()) {
            _isInstalledFlow.value = true
            _downloadState.value = DownloadState.Installed(installedTotalBytes())
            return
        }

        downloadJob = scope.launch {
            val totalEstimatedBytes = ASSETS.sumOf { it.estimatedBytes }
            val availableBytes = runCatching {
                StatFs(modelDir.absolutePath).availableBytes
            }.getOrDefault(Long.MAX_VALUE)

            val remainingNeeded = ASSETS.sumOf { asset ->
                val f = File(modelDir, asset.fileName)
                if (isAssetReady(f, asset.fileName)) 0L else asset.estimatedBytes
            }
            if (availableBytes < remainingNeeded + EXTRA_DISK_BUFFER_BYTES) {
                _downloadState.value = DownloadState.Failed(
                    "Not enough free storage (${DownloadState.formatMb(availableBytes)} free, ~${DownloadState.formatMb(remainingNeeded)} needed)."
                )
                return@launch
            }

            try {
                val resolvedTotals = ASSETS.map { asset ->
                    val existing = File(modelDir, asset.fileName)
                    if (isAssetReady(existing, asset.fileName)) existing.length() else asset.estimatedBytes
                }.toLongArray()

                var completedBytes = 0L

                ASSETS.forEachIndexed { index, asset ->
                    if (!isActive) throw CancellationException()

                    val targetFile = File(modelDir, asset.fileName)
                    if (isAssetReady(targetFile, asset.fileName)) {
                        completedBytes += targetFile.length()
                        return@forEachIndexed
                    }

                    val tmpFile = File(modelDir, "${asset.fileName}.tmp")
                    if (tmpFile.exists()) tmpFile.delete()

                    val actualSize = downloadSingleAsset(
                        asset = asset,
                        tmpFile = tmpFile,
                        onProgress = { fileRead, fileTotal ->
                            if (fileTotal > 0L) {
                                resolvedTotals[index] = fileTotal
                            }
                            val effectiveFileTotal = resolvedTotals[index].coerceAtLeast(1L)
                            val overallTotal = resolvedTotals.sum().coerceAtLeast(totalEstimatedBytes)
                            val totalDownloadedNow = (completedBytes + fileRead).coerceAtMost(overallTotal)
                            val overallPct = ((totalDownloadedNow * 100L) / overallTotal).toInt().coerceIn(0, 100)
                            val filePct = ((fileRead * 100L) / effectiveFileTotal).toInt().coerceIn(0, 100)

                            _downloadState.value = DownloadState.Downloading(
                                currentFileName = asset.fileName,
                                currentFileIndex = index + 1,
                                totalFiles = ASSETS.size,
                                overallPercent = overallPct,
                                currentFilePercent = filePct,
                                downloadedBytes = totalDownloadedNow,
                                totalBytes = overallTotal
                            )
                        }
                    )

                    if (!isActive) {
                        tmpFile.delete()
                        throw CancellationException()
                    }

                    if (!validateTmpAsset(tmpFile, asset.fileName, actualSize)) {
                        tmpFile.delete()
                        throw IOException("Downloaded ${asset.fileName} failed integrity validation.")
                    }

                    if (targetFile.exists()) targetFile.delete()
                    if (!tmpFile.renameTo(targetFile)) {
                        tmpFile.copyTo(targetFile, overwrite = true)
                        tmpFile.delete()
                    }

                    completedBytes += targetFile.length()
                }

                if (isInstalled()) {
                    _isInstalledFlow.value = true
                    _downloadState.value = DownloadState.Installed(installedTotalBytes())
                } else {
                    _isInstalledFlow.value = false
                    _downloadState.value = DownloadState.Failed("Package incomplete after download.")
                }
            } catch (_: CancellationException) {
                cleanupTempFiles()
                _isInstalledFlow.value = isInstalled()
                _downloadState.value = DownloadState.Cancelled()
            } catch (e: Exception) {
                cleanupTempFiles()
                _isInstalledFlow.value = isInstalled()
                _downloadState.value = DownloadState.Failed(
                    e.localizedMessage ?: "Download failed. Please check internet connection and retry."
                )
            }
        }
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        scope.launch {
            cleanupTempFiles()
            val installed = isInstalled()
            _isInstalledFlow.value = installed
            _downloadState.value = if (installed) {
                DownloadState.Installed(installedTotalBytes())
            } else {
                DownloadState.Cancelled()
            }
        }
    }

    fun retryDownload() {
        cancelDownloadQuietly()
        startDownload()
    }

    fun deletePackage(onBeforeDelete: () -> Unit = {}) {
        cancelDownloadQuietly()
        onBeforeDelete()
        runCatching {
            modelDir.listFiles()?.forEach { it.delete() }
        }
        _isInstalledFlow.value = false
        _downloadState.value = DownloadState.NotInstalled
    }

    private fun cancelDownloadQuietly() {
        downloadJob?.cancel()
        downloadJob = null
        cleanupTempFiles()
    }

    private fun cleanupTempFiles() {
        runCatching {
            modelDir.listFiles()?.filter { it.name.endsWith(".tmp") }?.forEach { it.delete() }
        }
    }

    private fun computeInitialState(): DownloadState {
        return if (isInstalled()) {
            DownloadState.Installed(installedTotalBytes())
        } else {
            DownloadState.NotInstalled
        }
    }

    private suspend fun downloadSingleAsset(
        asset: VoiceModelAsset,
        tmpFile: File,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Long {
        var connection = openRedirectSafeConnection(asset.url)
        try {
            val code = connection.responseCode
            if (code !in 200..299) {
                throw IOException("Failed to download ${asset.fileName}: HTTP $code")
            }

            val contentLength = connection.contentLengthLong
                .takeIf { it > 0L }
                ?: connection.getHeaderField("Content-Length")?.toLongOrNull()
                ?: asset.estimatedBytes

            var totalRead = 0L
            var lastEmitMs = 0L
            val buffer = ByteArray(32 * 1024)

            connection.inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    while (kotlin.coroutines.coroutineContext.isActive) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        totalRead += read

                        val now = System.currentTimeMillis()
                        if (now - lastEmitMs >= 150L) {
                            lastEmitMs = now
                            onProgress(totalRead, contentLength)
                        }
                    }
                    output.flush()
                }
            }
            onProgress(totalRead, contentLength)
            return totalRead
        } finally {
            connection.disconnect()
        }
    }

    private fun openRedirectSafeConnection(initialUrl: String): HttpURLConnection {
        var currentUrl = initialUrl
        var redirects = 0
        while (redirects < MAX_REDIRECTS) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 20_000
                readTimeout = 45_000
                requestMethod = "GET"
                setRequestProperty("User-Agent", "NOVAKEY-Android/2.0")
            }
            val code = conn.responseCode
            if (code in listOf(301, 302, 303, 307, 308)) {
                val location = conn.getHeaderField("Location")
                conn.disconnect()
                if (location.isNullOrBlank()) {
                    throw IOException("Redirect without Location header for $currentUrl")
                }
                currentUrl = URL(URL(currentUrl), location).toString()
                redirects++
                continue
            }
            return conn
        }
        throw IOException("Too many redirects while downloading $initialUrl")
    }

    companion object {
        const val DIR_NAME = "nara_sar_v1"
        const val FILE_ACOUSTIC = "acoustic.onnx"
        const val FILE_LANGUAGE_LM = "language.lm"
        const val FILE_SAR_JSON = "sar.json"

        const val URL_ACOUSTIC =
            "https://huggingface.co/YeeNyunn/nara-sar/resolve/main/onnx/acoustic.onnx"
        const val URL_LANGUAGE_LM =
            "https://huggingface.co/YeeNyunn/nara-sar/resolve/main/language.lm"
        const val URL_SAR_JSON =
            "https://huggingface.co/YeeNyunn/nara-sar/resolve/main/sar.json"

        private const val EST_ACOUSTIC_BYTES = 366L * 1024L * 1024L
        private const val EST_LM_BYTES = 84L * 1024L * 1024L
        private const val EST_JSON_BYTES = 64L * 1024L
        private const val EXTRA_DISK_BUFFER_BYTES = 25L * 1024L * 1024L
        private const val MIN_ONNX_BYTES = 1024L * 1024L
        private const val MIN_LM_BYTES = 1024L * 1024L
        private const val MAX_REDIRECTS = 8

        val ASSETS = listOf(
            VoiceModelAsset(FILE_SAR_JSON, URL_SAR_JSON, EST_JSON_BYTES),
            VoiceModelAsset(FILE_LANGUAGE_LM, URL_LANGUAGE_LM, EST_LM_BYTES),
            VoiceModelAsset(FILE_ACOUSTIC, URL_ACOUSTIC, EST_ACOUSTIC_BYTES)
        )

        fun isAssetReady(file: File, fileName: String): Boolean {
            if (!file.exists() || file.length() <= 0L) return false
            return when (fileName) {
                FILE_ACOUSTIC -> file.length() > MIN_ONNX_BYTES
                FILE_LANGUAGE_LM -> file.length() > MIN_LM_BYTES && hasMagicHeader(file, "NARALM01")
                FILE_SAR_JSON -> file.length() > 16L
                else -> true
            }
        }

        fun validateTmpAsset(tmpFile: File, fileName: String, writtenBytes: Long): Boolean {
            if (!tmpFile.exists() || writtenBytes <= 0L || tmpFile.length() <= 0L) return false
            return when (fileName) {
                FILE_LANGUAGE_LM -> hasMagicHeader(tmpFile, "NARALM01")
                FILE_SAR_JSON -> runCatching {
                    tmpFile.readText(Charsets.UTF_8).trimStart().startsWith("{")
                }.getOrDefault(false)
                FILE_ACOUSTIC -> tmpFile.length() > MIN_ONNX_BYTES
                else -> true
            }
        }

        private fun hasMagicHeader(file: File, magic: String): Boolean {
            return runCatching {
                val expected = magic.toByteArray(Charsets.US_ASCII)
                val buf = ByteArray(expected.size)
                file.inputStream().use { input ->
                    val read = input.read(buf)
                    read == expected.size && buf.contentEquals(expected)
                }
            }.getOrDefault(false)
        }
    }
}
