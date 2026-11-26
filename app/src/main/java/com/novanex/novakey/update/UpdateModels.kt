package com.novanex.novakey.update

data class RemoteUpdateInfo(
    val appName: String,
    val packageName: String,
    val latestVersion: String,
    val latestVersionCode: Long,
    val downloadUrl: String,
    val forceUpdate: Boolean,
    val updateTitle: String,
    val updateMessage: String,
    val releaseNotes: List<String>,
    val apkSha256: String?,
    val telegramContact: String,
    val telegramChannel: String
)

sealed class UpdateParseResult {
    data class Success(val info: RemoteUpdateInfo) : UpdateParseResult()
    data class Invalid(val reason: String) : UpdateParseResult()
}

sealed class UpdateCheckState {
    data object Idle : UpdateCheckState()
    data object Checking : UpdateCheckState()
    data class UpToDate(
        val installedVersionName: String,
        val installedVersionCode: Long,
        val telegramContact: String,
        val telegramChannel: String,
        val checkedAtMillis: Long
    ) : UpdateCheckState()

    data class UpdateAvailable(
        val info: RemoteUpdateInfo,
        val installedVersionName: String,
        val installedVersionCode: Long
    ) : UpdateCheckState()

    data class Error(
        val message: String,
        val installedVersionName: String,
        val installedVersionCode: Long
    ) : UpdateCheckState()
}

sealed class ApkDownloadState {
    data object Idle : ApkDownloadState()
    data class Downloading(
        val info: RemoteUpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val progressPercent: Int,
        val isResuming: Boolean = false
    ) : ApkDownloadState()

    data class Failed(
        val info: RemoteUpdateInfo,
        val downloadedBytes: Long,
        val totalBytes: Long,
        val errorMessage: String,
        val canResume: Boolean
    ) : ApkDownloadState()

    data class Cancelled(
        val info: RemoteUpdateInfo
    ) : ApkDownloadState()

    data class Verifying(
        val info: RemoteUpdateInfo,
        val filePath: String
    ) : ApkDownloadState()

    data class ReadyToInstall(
        val info: RemoteUpdateInfo,
        val filePath: String,
        val fileSizeBytes: Long,
        val apkPackageName: String,
        val apkVersionCode: Long,
        val apkVersionName: String,
        val sha256Verified: Boolean,
        val computedSha256: String
    ) : ApkDownloadState()

    data class VerificationFailed(
        val info: RemoteUpdateInfo,
        val reason: String
    ) : ApkDownloadState()
}
