package com.novanex.novakey.update

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.StatFs
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.novanex.novakey.MainActivity
import com.novanex.novakey.NovaKeyApplication
import com.novanex.novakey.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.Call
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Persistent foreground service (`dataSync`) that downloads NOVAKEY APK updates to app-specific
 * storage with HTTP Range resume support, disk space validation, SHA-256 + PackageInfo checks,
 * and live notification progress + retry/install actions.
 */
class ApkDownloadService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var downloadJob: Job? = null
    @Volatile
    private var activeCall: Call? = null
    @Volatile
    private var cancelledByUser: Boolean = false

    private val downloadClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private val app: NovaKeyApplication
        get() = applicationContext as NovaKeyApplication

    private val notificationManager: NotificationManager
        get() = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                cancelledByUser = true
                activeCall?.cancel()
                downloadJob?.cancel()
                val info = extractInfoFromIntent(intent)
                info?.let {
                    runCatching {
                        app.updateRepository.partApkFile(it.latestVersionCode).delete()
                        app.updateRepository.partMetaFile(it.latestVersionCode).delete()
                    }
                    app.updateRepository.updateDownloadState(ApkDownloadState.Cancelled(it))
                } ?: run {
                    val cur = app.updateRepository.downloadState.value
                    if (cur is ApkDownloadState.Downloading) {
                        runCatching {
                            app.updateRepository.partApkFile(cur.info.latestVersionCode).delete()
                            app.updateRepository.partMetaFile(cur.info.latestVersionCode).delete()
                        }
                        app.updateRepository.updateDownloadState(ApkDownloadState.Cancelled(cur.info))
                    }
                }
                stopForegroundCompat(removeNotification = true)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, ACTION_RETRY -> {
                val info = extractInfoFromIntent(intent)
                if (info == null || !UpdateJsonParser.isValidHttpsUrl(info.downloadUrl)) {
                    stopForegroundCompat(removeNotification = true)
                    stopSelf()
                    return START_NOT_STICKY
                }
                startDownloadTask(info)
                return START_NOT_STICKY
            }
            else -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
    }

    private fun startDownloadTask(info: RemoteUpdateInfo) {
        if (downloadJob?.isActive == true) {
            return
        }
        cancelledByUser = false
        val initialNotif = buildDownloadingNotification(
            info = info,
            downloadedBytes = 0L,
            totalBytes = -1L,
            progressPercent = 0,
            isResuming = false
        )
        startForegroundCompat(initialNotif)

        downloadJob = serviceScope.launch {
            executeDownload(info)
        }
    }

    private suspend fun executeDownload(info: RemoteUpdateInfo) {
        val repo = app.updateRepository
        val partFile = repo.partApkFile(info.latestVersionCode)
        val metaFile = repo.partMetaFile(info.latestVersionCode)
        val finalApkFile = repo.targetApkFile(info.latestVersionCode)

        val expectedMetaKey = "${info.downloadUrl}|${info.latestVersionCode}|${info.apkSha256.orEmpty()}"
        val canAttemptResume = partFile.exists() &&
            partFile.length() > 0L &&
            metaFile.exists() &&
            runCatching { metaFile.readText() }.getOrNull() == expectedMetaKey

        val existingBytes = if (canAttemptResume) partFile.length() else {
            runCatching { partFile.delete() }
            runCatching { metaFile.writeText(expectedMetaKey) }
            0L
        }

        repo.updateDownloadState(
            ApkDownloadState.Downloading(
                info = info,
                downloadedBytes = existingBytes,
                totalBytes = -1L,
                progressPercent = 0,
                isResuming = existingBytes > 0L
            )
        )

        try {
            val availableBefore = getAvailableStorageBytes(repo.updatesDirectory())
            if (availableBefore < UpdateConfig.MIN_FREE_STORAGE_MARGIN_BYTES) {
                throw InsufficientStorageException(
                    "Insufficient storage space (${formatBytes(availableBefore)} free). Please free up space and retry."
                )
            }

            val reqBuilder = Request.Builder()
                .url(info.downloadUrl)
                .get()
            if (existingBytes > 0L) {
                reqBuilder.header("Range", "bytes=$existingBytes-")
            }

            val call = downloadClient.newCall(reqBuilder.build())
            activeCall = call

            call.execute().use { response ->
                val isPartial = response.code == 206 && existingBytes > 0L
                if (!response.isSuccessful && response.code != 416) {
                    throw IOException("Server returned HTTP ${response.code} while downloading APK.")
                }

                // Handle 416 Range Not Satisfiable by restarting clean
                if (response.code == 416) {
                    runCatching { partFile.delete() }
                    runCatching { metaFile.writeText(expectedMetaKey) }
                    throw IOException("Server rejected resume offset; tap Retry to restart download.")
                }

                val body = response.body ?: throw IOException("Empty download response body.")
                val contentLength = body.contentLength()
                val startOffset = if (isPartial) existingBytes else 0L
                val totalBytes = if (contentLength > 0L) startOffset + contentLength else -1L

                if (!isPartial && existingBytes > 0L) {
                    runCatching { partFile.delete() }
                    runCatching { metaFile.writeText(expectedMetaKey) }
                }

                if (totalBytes > 0L) {
                    val remainingNeeded = (totalBytes - startOffset).coerceAtLeast(0L)
                    val freeBytes = getAvailableStorageBytes(repo.updatesDirectory())
                    if (freeBytes < remainingNeeded + (4L * 1024L * 1024L)) {
                        throw InsufficientStorageException(
                            "Not enough storage space for ${formatBytes(totalBytes)} APK (${formatBytes(freeBytes)} free)."
                        )
                    }
                }

                val buffer = ByteArray(16 * 1024)
                var downloaded = startOffset
                var lastUiUpdateMs = 0L
                var lastNotifPercent = -1

                body.byteStream().use { input ->
                    FileOutputStream(partFile, isPartial).use { output ->
                        while (serviceScope.isActive && !cancelledByUser) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            val percent = if (totalBytes > 0L) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                -1
                            }

                            if (now - lastUiUpdateMs >= 250L || (percent >= 0 && percent != lastNotifPercent && percent % 2 == 0)) {
                                lastUiUpdateMs = now
                                repo.updateDownloadState(
                                    ApkDownloadState.Downloading(
                                        info = info,
                                        downloadedBytes = downloaded,
                                        totalBytes = totalBytes,
                                        progressPercent = percent.coerceAtLeast(0),
                                        isResuming = isPartial
                                    )
                                )
                                if (percent != lastNotifPercent || percent < 0) {
                                    lastNotifPercent = percent
                                    notificationManager.notify(
                                        UpdateConfig.NOTIFICATION_ID,
                                        buildDownloadingNotification(info, downloaded, totalBytes, percent, isPartial)
                                    )
                                }
                            }
                        }
                        output.flush()
                    }
                }

                if (cancelledByUser) {
                    return
                }

                if (partFile.length() <= 0L) {
                    throw IOException("Downloaded file is empty.")
                }

                if (finalApkFile.exists()) {
                    finalApkFile.delete()
                }
                if (!partFile.renameTo(finalApkFile)) {
                    partFile.copyTo(finalApkFile, overwrite = true)
                    partFile.delete()
                }
                runCatching { metaFile.delete() }

                repo.updateDownloadState(ApkDownloadState.Verifying(info, finalApkFile.absolutePath))

                when (val verification = ApkVerifierAndInstaller.verifyDownloadedApk(this@ApkDownloadService, finalApkFile, info)) {
                    is ApkVerificationOutcome.Verified -> {
                        repo.updateDownloadState(
                            ApkDownloadState.ReadyToInstall(
                                info = info,
                                filePath = finalApkFile.absolutePath,
                                fileSizeBytes = verification.fileSizeBytes,
                                apkPackageName = verification.packageName,
                                apkVersionCode = verification.versionCode,
                                apkVersionName = verification.versionName,
                                sha256Verified = verification.sha256MatchedExpected,
                                computedSha256 = verification.computedSha256
                            )
                        )
                        stopForegroundCompat(removeNotification = false)
                        notificationManager.notify(
                            UpdateConfig.NOTIFICATION_ID,
                            buildCompletedNotification(info, verification.fileSizeBytes)
                        )
                    }
                    is ApkVerificationOutcome.Failed -> {
                        repo.updateDownloadState(
                            ApkDownloadState.VerificationFailed(info, verification.reason)
                        )
                        stopForegroundCompat(removeNotification = false)
                        notificationManager.notify(
                            UpdateConfig.NOTIFICATION_ID,
                            buildFailedNotification(info, verification.reason, canResume = false)
                        )
                    }
                }
            }
        } catch (e: Exception) {
            if (cancelledByUser) {
                repo.updateDownloadState(ApkDownloadState.Cancelled(info))
                stopForegroundCompat(removeNotification = true)
            } else {
                val downloadedNow = partFile.length()
                val msg = when (e) {
                    is InsufficientStorageException -> e.message ?: "Insufficient storage space."
                    is SocketTimeoutException -> "Download timed out. Tap Retry to resume."
                    else -> e.localizedMessage ?: "Download interrupted. Tap Retry to continue."
                }
                val canResume = downloadedNow > 0L
                repo.updateDownloadState(
                    ApkDownloadState.Failed(
                        info = info,
                        downloadedBytes = downloadedNow,
                        totalBytes = -1L,
                        errorMessage = msg,
                        canResume = canResume
                    )
                )
                stopForegroundCompat(removeNotification = false)
                notificationManager.notify(
                    UpdateConfig.NOTIFICATION_ID,
                    buildFailedNotification(info, msg, canResume)
                )
            }
        } finally {
            activeCall = null
            stopSelf()
        }
    }

    private fun startForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceCompat.startForeground(
                this,
                UpdateConfig.NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(UpdateConfig.NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundCompat(removeNotification: Boolean) {
        val flags = if (removeNotification) {
            ServiceCompat.STOP_FOREGROUND_REMOVE
        } else {
            ServiceCompat.STOP_FOREGROUND_DETACH
        }
        ServiceCompat.stopForeground(this, flags)
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                UpdateConfig.NOTIFICATION_CHANNEL_ID,
                "NOVAKEY Updates",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Background APK download progress and update status"
                setShowBadge(false)
            }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun buildOpenUpdatePendingIntent(): PendingIntent {
        val openIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_UPDATE_SHEET, true)
        }
        return PendingIntent.getActivity(
            this,
            101,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildDownloadingNotification(
        info: RemoteUpdateInfo,
        downloadedBytes: Long,
        totalBytes: Long,
        progressPercent: Int,
        isResuming: Boolean
    ): Notification {
        val cancelIntent = Intent(this, ApkDownloadService::class.java).apply {
            action = ACTION_CANCEL
            putInfoExtras(this, info)
        }
        val cancelPending = PendingIntent.getService(
            this,
            102,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val statusPrefix = if (isResuming && downloadedBytes > 0L) "Resuming" else "Downloading"
        val text = if (totalBytes > 0L && progressPercent >= 0) {
            "$statusPrefix v${info.latestVersion} · $progressPercent% (${formatBytes(downloadedBytes)} / ${formatBytes(totalBytes)})"
        } else {
            "$statusPrefix v${info.latestVersion} · ${formatBytes(downloadedBytes)}"
        }

        return NotificationCompat.Builder(this, UpdateConfig.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_novakey_update)
            .setContentTitle("NOVAKEY Update")
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(100, progressPercent.coerceIn(0, 100), totalBytes <= 0L || progressPercent < 0)
            .setContentIntent(buildOpenUpdatePendingIntent())
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Cancel", cancelPending)
            .build()
    }

    private fun buildCompletedNotification(info: RemoteUpdateInfo, fileSizeBytes: Long): Notification {
        return NotificationCompat.Builder(this, UpdateConfig.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_novakey_update)
            .setContentTitle("NOVAKEY Update Ready")
            .setContentText("v${info.latestVersion} downloaded (${formatBytes(fileSizeBytes)}). Tap to install.")
            .setAutoCancel(true)
            .setOngoing(false)
            .setProgress(0, 0, false)
            .setContentIntent(buildOpenUpdatePendingIntent())
            .build()
    }

    private fun buildFailedNotification(info: RemoteUpdateInfo, reason: String, canResume: Boolean): Notification {
        val retryIntent = Intent(this, ApkDownloadService::class.java).apply {
            action = ACTION_RETRY
            putInfoExtras(this, info)
        }
        val retryPending = PendingIntent.getService(
            this,
            103,
            retryIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val actionLabel = if (canResume) "Resume" else "Retry"

        return NotificationCompat.Builder(this, UpdateConfig.NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_novakey_update)
            .setContentTitle("NOVAKEY Update Failed")
            .setContentText("v${info.latestVersion}: $reason")
            .setStyle(NotificationCompat.BigTextStyle().bigText("v${info.latestVersion}: $reason"))
            .setAutoCancel(true)
            .setOngoing(false)
            .setProgress(0, 0, false)
            .setContentIntent(buildOpenUpdatePendingIntent())
            .addAction(android.R.drawable.stat_notify_sync, actionLabel, retryPending)
            .build()
    }

    private fun getAvailableStorageBytes(dir: File): Long {
        return runCatching {
            val stat = StatFs(dir.absolutePath)
            stat.availableBytes
        }.getOrDefault(Long.MAX_VALUE)
    }

    override fun onDestroy() {
        activeCall?.cancel()
        downloadJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private class InsufficientStorageException(message: String) : IOException(message)

    companion object {
        const val ACTION_START = "com.novanex.novakey.update.ACTION_START"
        const val ACTION_RETRY = "com.novanex.novakey.update.ACTION_RETRY"
        const val ACTION_CANCEL = "com.novanex.novakey.update.ACTION_CANCEL"
        const val EXTRA_OPEN_UPDATE_SHEET = "extra_open_update_sheet"

        private const val EXTRA_APP_NAME = "extra_app_name"
        private const val EXTRA_PACKAGE_NAME = "extra_package_name"
        private const val EXTRA_LATEST_VERSION = "extra_latest_version"
        private const val EXTRA_LATEST_VERSION_CODE = "extra_latest_version_code"
        private const val EXTRA_DOWNLOAD_URL = "extra_download_url"
        private const val EXTRA_FORCE_UPDATE = "extra_force_update"
        private const val EXTRA_UPDATE_TITLE = "extra_update_title"
        private const val EXTRA_UPDATE_MESSAGE = "extra_update_message"
        private const val EXTRA_RELEASE_NOTES = "extra_release_notes"
        private const val EXTRA_APK_SHA256 = "extra_apk_sha256"
        private const val EXTRA_TELEGRAM_CONTACT = "extra_telegram_contact"
        private const val EXTRA_TELEGRAM_CHANNEL = "extra_telegram_channel"

        fun createStartIntent(context: Context, info: RemoteUpdateInfo): Intent {
            return Intent(context, ApkDownloadService::class.java).apply {
                action = ACTION_START
                putInfoExtras(this, info)
            }
        }

        private fun putInfoExtras(intent: Intent, info: RemoteUpdateInfo) {
            intent.putExtra(EXTRA_APP_NAME, info.appName)
            intent.putExtra(EXTRA_PACKAGE_NAME, info.packageName)
            intent.putExtra(EXTRA_LATEST_VERSION, info.latestVersion)
            intent.putExtra(EXTRA_LATEST_VERSION_CODE, info.latestVersionCode)
            intent.putExtra(EXTRA_DOWNLOAD_URL, info.downloadUrl)
            intent.putExtra(EXTRA_FORCE_UPDATE, info.forceUpdate)
            intent.putExtra(EXTRA_UPDATE_TITLE, info.updateTitle)
            intent.putExtra(EXTRA_UPDATE_MESSAGE, info.updateMessage)
            intent.putStringArrayListExtra(EXTRA_RELEASE_NOTES, ArrayList(info.releaseNotes))
            intent.putExtra(EXTRA_APK_SHA256, info.apkSha256)
            intent.putExtra(EXTRA_TELEGRAM_CONTACT, info.telegramContact)
            intent.putExtra(EXTRA_TELEGRAM_CHANNEL, info.telegramChannel)
        }

        private fun extractInfoFromIntent(intent: Intent): RemoteUpdateInfo? {
            val url = intent.getStringExtra(EXTRA_DOWNLOAD_URL) ?: return null
            val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME) ?: return null
            val vCode = intent.getLongExtra(EXTRA_LATEST_VERSION_CODE, -1L)
            if (vCode <= 0L) return null
            return RemoteUpdateInfo(
                appName = intent.getStringExtra(EXTRA_APP_NAME) ?: "NOVAKEY",
                packageName = pkg,
                latestVersion = intent.getStringExtra(EXTRA_LATEST_VERSION) ?: "",
                latestVersionCode = vCode,
                downloadUrl = url,
                forceUpdate = intent.getBooleanExtra(EXTRA_FORCE_UPDATE, false),
                updateTitle = intent.getStringExtra(EXTRA_UPDATE_TITLE) ?: "NOVAKEY Update",
                updateMessage = intent.getStringExtra(EXTRA_UPDATE_MESSAGE) ?: "",
                releaseNotes = intent.getStringArrayListExtra(EXTRA_RELEASE_NOTES).orEmpty(),
                apkSha256 = intent.getStringExtra(EXTRA_APK_SHA256),
                telegramContact = intent.getStringExtra(EXTRA_TELEGRAM_CONTACT)
                    ?: UpdateConfig.DEFAULT_TELEGRAM_CONTACT_URL,
                telegramChannel = intent.getStringExtra(EXTRA_TELEGRAM_CHANNEL)
                    ?: UpdateConfig.DEFAULT_TELEGRAM_CHANNEL_URL
            )
        }

        fun formatBytes(bytes: Long): String {
            if (bytes < 1024L) return "$bytes B"
            val kb = bytes / 1024.0
            if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
            val mb = kb / 1024.0
            return String.format(Locale.US, "%.1f MB", mb)
        }
    }
}
