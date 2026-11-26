package com.novanex.novakey.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

sealed class ApkVerificationOutcome {
    data class Verified(
        val packageName: String,
        val versionCode: Long,
        val versionName: String,
        val fileSizeBytes: Long,
        val computedSha256: String,
        val sha256MatchedExpected: Boolean
    ) : ApkVerificationOutcome()

    data class Failed(val reason: String) : ApkVerificationOutcome()
}

object ApkVerifierAndInstaller {

    fun getInstalledVersion(context: Context): Pair<String, Long> {
        return runCatching {
            val info = getPackageInfoCompat(context.packageManager, context.packageName)
            val vName = info.versionName ?: "1.0"
            val vCode = PackageInfoCompat.getLongVersionCode(info)
            vName to vCode
        }.getOrDefault("1.0" to 1L)
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(16 * 1024)
        FileInputStream(file).use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifyDownloadedApk(
        context: Context,
        apkFile: File,
        expectedInfo: RemoteUpdateInfo
    ): ApkVerificationOutcome {
        if (!apkFile.exists() || apkFile.length() <= 0L) {
            return ApkVerificationOutcome.Failed("Downloaded APK file is missing or empty.")
        }

        val computedSha256 = runCatching { computeSha256(apkFile) }.getOrElse {
            return ApkVerificationOutcome.Failed("Failed to compute APK SHA-256 checksum.")
        }

        val expectedSha = expectedInfo.apkSha256?.lowercase()
        val shaMatched = if (expectedSha != null) {
            if (computedSha256 != expectedSha) {
                runCatching { apkFile.delete() }
                return ApkVerificationOutcome.Failed(
                    "APK security check failed: SHA-256 checksum does not match the release manifest."
                )
            }
            true
        } else {
            false
        }

        val archiveInfo = getPackageArchiveInfoCompat(context.packageManager, apkFile.absolutePath)
            ?: return ApkVerificationOutcome.Failed("Downloaded file is not a valid Android APK package.")

        val apkPackage = archiveInfo.packageName.orEmpty()
        if (apkPackage != UpdateConfig.EXPECTED_PACKAGE_NAME) {
            runCatching { apkFile.delete() }
            return ApkVerificationOutcome.Failed(
                "APK package mismatch ($apkPackage). Expected ${UpdateConfig.EXPECTED_PACKAGE_NAME}."
            )
        }

        val apkVersionCode = PackageInfoCompat.getLongVersionCode(archiveInfo)
        val apkVersionName = archiveInfo.versionName ?: expectedInfo.latestVersion
        val (_, installedVersionCode) = getInstalledVersion(context)

        if (apkVersionCode < expectedInfo.latestVersionCode || apkVersionCode <= installedVersionCode) {
            return ApkVerificationOutcome.Failed(
                "Downloaded APK version ($apkVersionCode) is older than expected (${expectedInfo.latestVersionCode})."
            )
        }

        return ApkVerificationOutcome.Verified(
            packageName = apkPackage,
            versionCode = apkVersionCode,
            versionName = apkVersionName,
            fileSizeBytes = apkFile.length(),
            computedSha256 = computedSha256,
            sha256MatchedExpected = shaMatched
        )
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching { context.packageManager.canRequestPackageInstalls() }.getOrDefault(false)
        } else {
            true
        }
    }

    fun buildUnknownAppSourcesIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun buildInstallApkIntent(context: Context, apkFile: File): Intent? {
        if (!apkFile.exists() || apkFile.length() <= 0L) return null
        val authority = "${context.packageName}.fileprovider"
        val contentUri = runCatching {
            FileProvider.getUriForFile(context, authority, apkFile)
        }.getOrNull() ?: return null

        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            putExtra(Intent.EXTRA_RETURN_RESULT, true)
            putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
        }
    }

    @Suppress("DEPRECATION")
    private fun getPackageInfoCompat(pm: PackageManager, packageName: String): PackageInfo {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            pm.getPackageInfo(packageName, 0)
        }
    }

    @Suppress("DEPRECATION")
    private fun getPackageArchiveInfoCompat(pm: PackageManager, archivePath: String): PackageInfo? {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(archivePath, PackageManager.PackageInfoFlags.of(0))
            } else {
                pm.getPackageArchiveInfo(archivePath, 0)
            }
        }.getOrNull()
    }
}
