package com.novanex.novakey.update

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.concurrent.TimeUnit

private val Context.updateDataStore: DataStore<Preferences> by preferencesDataStore(name = "novakey_update_prefs")

class UpdateRepository(
    private val context: Context,
    private val httpClient: OkHttpClient = defaultUpdateHttpClient()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val checkMutex = Mutex()

    private object Keys {
        val LAST_CHECK_MILLIS = longPreferencesKey("last_check_millis")
        val TELEGRAM_CONTACT = stringPreferencesKey("telegram_contact_url")
        val TELEGRAM_CHANNEL = stringPreferencesKey("telegram_channel_url")
    }

    private val _updateCheckState = MutableStateFlow<UpdateCheckState>(UpdateCheckState.Idle)
    val updateCheckState: StateFlow<UpdateCheckState> = _updateCheckState.asStateFlow()

    private val _downloadState = MutableStateFlow<ApkDownloadState>(ApkDownloadState.Idle)
    val downloadState: StateFlow<ApkDownloadState> = _downloadState.asStateFlow()

    private val _telegramContactUrl = MutableStateFlow(UpdateConfig.DEFAULT_TELEGRAM_CONTACT_URL)
    val telegramContactUrl: StateFlow<String> = _telegramContactUrl.asStateFlow()

    private val _telegramChannelUrl = MutableStateFlow(UpdateConfig.DEFAULT_TELEGRAM_CHANNEL_URL)
    val telegramChannelUrl: StateFlow<String> = _telegramChannelUrl.asStateFlow()

    @Volatile
    private var lastUpdateInfo: RemoteUpdateInfo? = null

    init {
        scope.launch {
            runCatching {
                val prefs = context.updateDataStore.data.first()
                _telegramContactUrl.value = TelegramHelper.sanitizeTelegramUrl(
                    prefs[Keys.TELEGRAM_CONTACT],
                    UpdateConfig.DEFAULT_TELEGRAM_CONTACT_URL
                )
                _telegramChannelUrl.value = TelegramHelper.sanitizeTelegramUrl(
                    prefs[Keys.TELEGRAM_CHANNEL],
                    UpdateConfig.DEFAULT_TELEGRAM_CHANNEL_URL
                )
            }
        }
    }

    fun getInstalledVersion(): Pair<String, Long> = ApkVerifierAndInstaller.getInstalledVersion(context)

    fun updatesDirectory(): File = File(context.filesDir, "updates").apply { mkdirs() }

    fun targetApkFile(versionCode: Long): File = File(updatesDirectory(), "novakey_update_v$versionCode.apk")

    fun partApkFile(versionCode: Long): File = File(updatesDirectory(), "novakey_update_v$versionCode.apk.part")

    fun partMetaFile(versionCode: Long): File = File(updatesDirectory(), "novakey_update_v$versionCode.meta")

    suspend fun checkForUpdates(
        force: Boolean = false,
        overrideUrl: String = UpdateConfig.UPDATE_JSON_URL
    ): UpdateCheckState = checkMutex.withLock {
        val (installedName, installedCode) = getInstalledVersion()

        if (!force) {
            val currentState = _updateCheckState.value
            val prefs = runCatching { context.updateDataStore.data.first() }.getOrNull()
            val lastCheck = prefs?.get(Keys.LAST_CHECK_MILLIS) ?: 0L
            val withinCooldown = (System.currentTimeMillis() - lastCheck) < UpdateConfig.AUTO_CHECK_COOLDOWN_MS
            if (withinCooldown && currentState !is UpdateCheckState.Idle && currentState !is UpdateCheckState.Error) {
                return currentState
            }
        }

        if (!UpdateJsonParser.isValidHttpsUrl(overrideUrl)) {
            val err = UpdateCheckState.Error(
                message = "Invalid update endpoint configuration.",
                installedVersionName = installedName,
                installedVersionCode = installedCode
            )
            _updateCheckState.value = err
            return err
        }

        _updateCheckState.value = UpdateCheckState.Checking

        val fetchOutcome = withContext(Dispatchers.IO) {
            fetchAndParseManifest(overrideUrl)
        }

        return when (fetchOutcome) {
            is FetchOutcome.Failure -> {
                val err = UpdateCheckState.Error(
                    message = fetchOutcome.reason,
                    installedVersionName = installedName,
                    installedVersionCode = installedCode
                )
                _updateCheckState.value = err
                err
            }
            is FetchOutcome.Parsed -> {
                val info = fetchOutcome.info
                lastUpdateInfo = info
                _telegramContactUrl.value = info.telegramContact
                _telegramChannelUrl.value = info.telegramChannel
                val now = System.currentTimeMillis()

                runCatching {
                    context.updateDataStore.edit { prefs ->
                        prefs[Keys.LAST_CHECK_MILLIS] = now
                        prefs[Keys.TELEGRAM_CONTACT] = info.telegramContact
                        prefs[Keys.TELEGRAM_CHANNEL] = info.telegramChannel
                    }
                }

                if (info.latestVersionCode > installedCode) {
                    val available = UpdateCheckState.UpdateAvailable(
                        info = info,
                        installedVersionName = installedName,
                        installedVersionCode = installedCode
                    )
                    _updateCheckState.value = available
                    restoreExistingDownloadedApkIfValid(info)
                    available
                } else {
                    cleanupObsoleteApks(installedCode)
                    if (_downloadState.value !is ApkDownloadState.Downloading) {
                        _downloadState.value = ApkDownloadState.Idle
                    }
                    val upToDate = UpdateCheckState.UpToDate(
                        installedVersionName = installedName,
                        installedVersionCode = installedCode,
                        telegramContact = info.telegramContact,
                        telegramChannel = info.telegramChannel,
                        checkedAtMillis = now
                    )
                    _updateCheckState.value = upToDate
                    upToDate
                }
            }
        }
    }

    /**
     * Re-evaluates whether the currently installed app version now satisfies a pending update
     * (e.g., after the user returns from the Android Package Installer).
     */
    fun recheckInstalledVersion() {
        val (installedName, installedCode) = getInstalledVersion()
        val info = lastUpdateInfo ?: return
        if (installedCode >= info.latestVersionCode) {
            cleanupObsoleteApks(installedCode)
            if (_downloadState.value !is ApkDownloadState.Downloading) {
                _downloadState.value = ApkDownloadState.Idle
            }
            _updateCheckState.value = UpdateCheckState.UpToDate(
                installedVersionName = installedName,
                installedVersionCode = installedCode,
                telegramContact = info.telegramContact,
                telegramChannel = info.telegramChannel,
                checkedAtMillis = System.currentTimeMillis()
            )
        }
    }

    fun startDownload(info: RemoteUpdateInfo) {
        if (!UpdateJsonParser.isValidHttpsUrl(info.downloadUrl)) {
            _downloadState.value = ApkDownloadState.Failed(
                info = info,
                downloadedBytes = 0L,
                totalBytes = -1L,
                errorMessage = "Invalid HTTPS download URL.",
                canResume = false
            )
            return
        }
        lastUpdateInfo = info

        // If already downloaded & verified for this exact version, surface ReadyToInstall immediately
        val existingApk = targetApkFile(info.latestVersionCode)
        if (existingApk.exists() && existingApk.length() > 0L) {
            val check = ApkVerifierAndInstaller.verifyDownloadedApk(context, existingApk, info)
            if (check is ApkVerificationOutcome.Verified) {
                _downloadState.value = ApkDownloadState.ReadyToInstall(
                    info = info,
                    filePath = existingApk.absolutePath,
                    fileSizeBytes = check.fileSizeBytes,
                    apkPackageName = check.packageName,
                    apkVersionCode = check.versionCode,
                    apkVersionName = check.versionName,
                    sha256Verified = check.sha256MatchedExpected,
                    computedSha256 = check.computedSha256
                )
                return
            } else {
                runCatching { existingApk.delete() }
            }
        }

        val intent = ApkDownloadService.createStartIntent(context, info)
        runCatching {
            ContextCompat.startForegroundService(context, intent)
        }.onFailure { err ->
            _downloadState.value = ApkDownloadState.Failed(
                info = info,
                downloadedBytes = partApkFile(info.latestVersionCode).length(),
                totalBytes = -1L,
                errorMessage = "Could not start background download service: ${err.localizedMessage ?: "unknown error"}",
                canResume = partApkFile(info.latestVersionCode).length() > 0L
            )
        }
    }

    fun cancelDownload() {
        val intent = Intent(context, ApkDownloadService::class.java).apply {
            action = ApkDownloadService.ACTION_CANCEL
        }
        runCatching { context.startService(intent) }
    }

    fun retryDownload() {
        val info = when (val ds = _downloadState.value) {
            is ApkDownloadState.Failed -> ds.info
            is ApkDownloadState.VerificationFailed -> ds.info
            is ApkDownloadState.Cancelled -> ds.info
            else -> lastUpdateInfo
        } ?: return
        startDownload(info)
    }

    fun resetDownloadError() {
        if (_downloadState.value is ApkDownloadState.Failed ||
            _downloadState.value is ApkDownloadState.Cancelled ||
            _downloadState.value is ApkDownloadState.VerificationFailed
        ) {
            _downloadState.value = ApkDownloadState.Idle
        }
    }

    internal fun updateDownloadState(state: ApkDownloadState) {
        _downloadState.value = state
    }

    private suspend fun restoreExistingDownloadedApkIfValid(info: RemoteUpdateInfo) {
        if (_downloadState.value is ApkDownloadState.Downloading ||
            _downloadState.value is ApkDownloadState.ReadyToInstall
        ) {
            return
        }
        val apkFile = targetApkFile(info.latestVersionCode)
        if (!apkFile.exists() || apkFile.length() <= 0L) return
        val outcome = withContext(Dispatchers.IO) {
            ApkVerifierAndInstaller.verifyDownloadedApk(context, apkFile, info)
        }
        if (outcome is ApkVerificationOutcome.Verified) {
            _downloadState.value = ApkDownloadState.ReadyToInstall(
                info = info,
                filePath = apkFile.absolutePath,
                fileSizeBytes = outcome.fileSizeBytes,
                apkPackageName = outcome.packageName,
                apkVersionCode = outcome.versionCode,
                apkVersionName = outcome.versionName,
                sha256Verified = outcome.sha256MatchedExpected,
                computedSha256 = outcome.computedSha256
            )
        }
    }

    private fun cleanupObsoleteApks(installedCode: Long) {
        runCatching {
            updatesDirectory().listFiles()?.forEach { file ->
                val name = file.name
                val codeMatch = Regex("novakey_update_v(\\d+)\\.").find(name)
                val code = codeMatch?.groupValues?.getOrNull(1)?.toLongOrNull()
                if (code == null || code <= installedCode) {
                    file.delete()
                }
            }
        }
    }

    private fun fetchAndParseManifest(url: String): FetchOutcome {
        return fetchManifestWithClient(httpClient, url)
    }

    sealed class FetchOutcome {
        data class Parsed(val info: RemoteUpdateInfo) : FetchOutcome()
        data class Failure(val reason: String) : FetchOutcome()
    }

    companion object {
        fun defaultUpdateHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(35, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        fun fetchManifestWithClient(client: OkHttpClient, url: String): FetchOutcome {
            if (!UpdateJsonParser.isValidHttpsUrl(url)) {
                return FetchOutcome.Failure("Invalid update endpoint configuration.")
            }
            val request = Request.Builder()
                .url(url)
                .cacheControl(CacheControl.FORCE_NETWORK)
                .header("Accept", "application/json")
                .get()
                .build()

            return try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        return FetchOutcome.Failure("Update server returned HTTP ${response.code}.")
                    }
                    val body = response.body?.string().orEmpty()
                    when (val parsed = UpdateJsonParser.parse(body)) {
                        is UpdateParseResult.Success -> FetchOutcome.Parsed(parsed.info)
                        is UpdateParseResult.Invalid -> FetchOutcome.Failure(parsed.reason)
                    }
                }
            } catch (_: SocketTimeoutException) {
                FetchOutcome.Failure("Connection timed out while checking for updates.")
            } catch (e: IOException) {
                FetchOutcome.Failure("Network unavailable: ${e.localizedMessage ?: "please check your internet connection."}")
            } catch (e: Exception) {
                FetchOutcome.Failure("Update check failed: ${e.localizedMessage ?: "unexpected error"}")
            }
        }

        fun evaluateRemoteManifest(
            client: OkHttpClient,
            url: String,
            installedVersionName: String,
            installedVersionCode: Long,
            nowMillis: Long = System.currentTimeMillis()
        ): UpdateCheckState {
            return when (val outcome = fetchManifestWithClient(client, url)) {
                is FetchOutcome.Failure -> UpdateCheckState.Error(
                    message = outcome.reason,
                    installedVersionName = installedVersionName,
                    installedVersionCode = installedVersionCode
                )
                is FetchOutcome.Parsed -> {
                    val info = outcome.info
                    if (info.latestVersionCode > installedVersionCode) {
                        UpdateCheckState.UpdateAvailable(
                            info = info,
                            installedVersionName = installedVersionName,
                            installedVersionCode = installedVersionCode
                        )
                    } else {
                        UpdateCheckState.UpToDate(
                            installedVersionName = installedVersionName,
                            installedVersionCode = installedVersionCode,
                            telegramContact = info.telegramContact,
                            telegramChannel = info.telegramChannel,
                            checkedAtMillis = nowMillis
                        )
                    }
                }
            }
        }
    }
}
