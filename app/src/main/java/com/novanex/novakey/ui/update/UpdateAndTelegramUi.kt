package com.novanex.novakey.ui.update

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.novanex.novakey.R
import com.novanex.novakey.update.ApkDownloadService
import com.novanex.novakey.update.ApkDownloadState
import com.novanex.novakey.update.ApkVerifierAndInstaller
import com.novanex.novakey.update.RemoteUpdateInfo
import com.novanex.novakey.update.UpdateCheckState
import java.io.File

@Composable
fun UpdateBadgePill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF22D3EE),
        contentColor = Color(0xFF002026),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .testTag("novakey_update_badge")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0F172A))
            )
            Text(
                text = "UPDATE",
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp
            )
        }
    }
}

@Composable
fun TelegramChannelIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF0088CC).copy(alpha = 0.16f),
        shape = CircleShape,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag("telegram_channel_icon_btn")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(id = R.drawable.ic_telegram),
                contentDescription = "NOVAKEY Telegram Channel",
                tint = Color(0xFF29B6F6),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
fun UpdateDetailsDialog(
    updateState: UpdateCheckState.UpdateAvailable,
    downloadState: ApkDownloadState,
    onStartDownload: (RemoteUpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onRetryDownload: () -> Unit,
    onDismiss: () -> Unit,
    onMessage: (String) -> Unit,
    onRecheckInstalled: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .widthIn(max = 520.dp)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(24.dp)
                )
        ) {
            UpdateFlowContent(
                info = updateState.info,
                installedVersionName = updateState.installedVersionName,
                installedVersionCode = updateState.installedVersionCode,
                downloadState = downloadState,
                isMandatory = false,
                onStartDownload = onStartDownload,
                onCancelDownload = onCancelDownload,
                onRetryDownload = onRetryDownload,
                onLater = onDismiss,
                onMessage = onMessage,
                onRecheckInstalled = onRecheckInstalled,
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState())
            )
        }
    }
}

@Composable
fun MandatoryUpdateBlockingScreen(
    updateState: UpdateCheckState.UpdateAvailable,
    downloadState: ApkDownloadState,
    onStartDownload: (RemoteUpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onRetryDownload: () -> Unit,
    onOpenTelegramContact: () -> Unit,
    onOpenTelegramChannel: () -> Unit,
    onMessage: (String) -> Unit,
    onRecheckInstalled: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Prevent dismissing or bypassing mandatory update via Back navigation
    BackHandler(enabled = true) { }

    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .testTag("mandatory_update_screen")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(20.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(24.dp)
                    )
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "REQUIRED UPDATE",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    UpdateFlowContent(
                        info = updateState.info,
                        installedVersionName = updateState.installedVersionName,
                        installedVersionCode = updateState.installedVersionCode,
                        downloadState = downloadState,
                        isMandatory = true,
                        onStartDownload = onStartDownload,
                        onCancelDownload = onCancelDownload,
                        onRetryDownload = onRetryDownload,
                        onLater = null,
                        onMessage = onMessage,
                        onRecheckInstalled = onRecheckInstalled
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onOpenTelegramContact,
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_telegram),
                                contentDescription = null,
                                tint = Color(0xFF29B6F6),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Novanex ကို တိုက်ရိုက်ဆက်သွယ်ရန်", maxLines = 1, fontSize = 12.sp)
                        }
                        TelegramChannelIconButton(onClick = onOpenTelegramChannel)
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateFlowContent(
    info: RemoteUpdateInfo,
    installedVersionName: String,
    installedVersionCode: Long,
    downloadState: ApkDownloadState,
    isMandatory: Boolean,
    onStartDownload: (RemoteUpdateInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onRetryDownload: () -> Unit,
    onLater: (() -> Unit)?,
    onMessage: (String) -> Unit,
    onRecheckInstalled: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var pendingDownloadAfterNotif by remember { mutableStateOf(false) }
    var needsUnknownAppsPermission by remember { mutableStateOf(false) }
    var installStatusError by remember { mutableStateOf<String?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Proceed with download regardless; progress remains visible inside the app UI even if notification denied
        if (pendingDownloadAfterNotif) {
            pendingDownloadAfterNotif = false
            onStartDownload(info)
        }
    }

    val installerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        onRecheckInstalled()
        when (result.resultCode) {
            Activity.RESULT_OK -> Unit
            Activity.RESULT_CANCELED -> {
                installStatusError = "Installation was cancelled. Tap Install to try again."
            }
            else -> {
                installStatusError = "Installation did not complete. Please verify permissions and retry."
            }
        }
    }

    val unknownAppsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val granted = ApkVerifierAndInstaller.canRequestPackageInstalls(context)
        needsUnknownAppsPermission = !granted
        if (granted && downloadState is ApkDownloadState.ReadyToInstall) {
            val installIntent = ApkVerifierAndInstaller.buildInstallApkIntent(
                context,
                File(downloadState.filePath)
            )
            if (installIntent != null) {
                installStatusError = null
                runCatching { installerLauncher.launch(installIntent) }
                    .onFailure { err ->
                        installStatusError = "Could not launch installer: ${err.localizedMessage}"
                    }
            }
        }
    }

    LaunchedEffect(downloadState) {
        if (downloadState is ApkDownloadState.ReadyToInstall) {
            needsUnknownAppsPermission = !ApkVerifierAndInstaller.canRequestPackageInstalls(context)
        }
    }

    val triggerDownload = {
        installStatusError = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendingDownloadAfterNotif = true
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            onStartDownload(info)
        }
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // App identity header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_novakey_logo_1794809492287),
                contentDescription = "${info.appName} icon",
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(info.appName, style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "v$installedVersionName ($installedVersionCode)  →  v${info.latestVersion} (${info.latestVersionCode})",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (!isMandatory && onLater != null && downloadState !is ApkDownloadState.Downloading) {
                IconButton(onClick = onLater) {
                    Icon(Icons.Default.Close, contentDescription = "Close update dialog")
                }
            }
        }

        // Title & Message from remote JSON
        Text(
            text = info.updateTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = info.updateMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Release Notes from remote JSON
        if (info.releaseNotes.isNotEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("What's New", style = MaterialTheme.typography.labelLarge)
                    info.releaseNotes.forEach { note ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("•", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(note, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        // Download / Verification / Install State Panel
        when (downloadState) {
            is ApkDownloadState.Downloading -> {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("update_downloading_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (downloadState.isResuming) "Resuming v${downloadState.info.latestVersion}..." else "Downloading v${downloadState.info.latestVersion}...",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Text(
                                text = if (downloadState.totalBytes > 0L) "${downloadState.progressPercent}%" else "...",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (downloadState.totalBytes > 0L) {
                            LinearProgressIndicator(
                                progress = { (downloadState.progressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                        } else {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                            )
                        }

                        val sizeText = if (downloadState.totalBytes > 0L) {
                            "${ApkDownloadService.formatBytes(downloadState.downloadedBytes)} / ${ApkDownloadService.formatBytes(downloadState.totalBytes)}"
                        } else {
                            "${ApkDownloadService.formatBytes(downloadState.downloadedBytes)} downloaded"
                        }
                        Text(
                            text = "$sizeText · Continues in notification bar if minimized",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        OutlinedButton(
                            onClick = onCancelDownload,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Text("Cancel Download")
                        }
                    }
                }
            }

            is ApkDownloadState.Verifying -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Verifying APK package & SHA-256 checksum...", style = MaterialTheme.typography.bodyMedium)
                }
            }

            is ApkDownloadState.ReadyToInstall -> {
                Surface(
                    color = Color(0xFF10B981).copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("update_ready_install_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.CheckCircle, null, tint = Color(0xFF10B981))
                            Text(
                                text = "Ready to Install · v${downloadState.apkVersionName} (${downloadState.apkVersionCode})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "Package: ${downloadState.apkPackageName} · Size: ${ApkDownloadService.formatBytes(downloadState.fileSizeBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Default.Security, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (downloadState.sha256Verified) {
                                    "SHA-256 checksum verified"
                                } else {
                                    "Package verified (no SHA-256 hash specified in manifest)"
                                },
                                style = MaterialTheme.typography.bodySmall
                            )
                        }

                        if (needsUnknownAppsPermission) {
                            Text(
                                text = "Android requires enabling \"Allow from this source\" to install NOVAKEY APK updates.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        if (!installStatusError.isNullOrBlank()) {
                            Text(
                                text = installStatusError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Spacer(Modifier.height(4.dp))
                        if (needsUnknownAppsPermission) {
                            Button(
                                onClick = {
                                    runCatching {
                                        unknownAppsLauncher.launch(
                                            ApkVerifierAndInstaller.buildUnknownAppSourcesIntent(context)
                                        )
                                    }.onFailure {
                                        onMessage("Please enable 'Install unknown apps' for NOVAKEY in Android Settings.")
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Default.SystemUpdate, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Allow App Installs & Continue")
                            }
                        } else {
                            Button(
                                onClick = {
                                    if (!ApkVerifierAndInstaller.canRequestPackageInstalls(context)) {
                                        needsUnknownAppsPermission = true
                                        runCatching {
                                            unknownAppsLauncher.launch(
                                                ApkVerifierAndInstaller.buildUnknownAppSourcesIntent(context)
                                            )
                                        }
                                        return@Button
                                    }
                                    val intent = ApkVerifierAndInstaller.buildInstallApkIntent(
                                        context,
                                        File(downloadState.filePath)
                                    )
                                    if (intent == null) {
                                        installStatusError = "Downloaded APK file is no longer accessible. Please download again."
                                    } else {
                                        installStatusError = null
                                        runCatching { installerLauncher.launch(intent) }
                                            .onFailure { err ->
                                                installStatusError = "Unable to launch package installer: ${err.localizedMessage}"
                                            }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("update_install_btn")
                            ) {
                                Icon(Icons.Default.InstallMobile, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Install v${downloadState.apkVersionName}")
                            }
                        }
                    }
                }
            }

            is ApkDownloadState.Failed -> {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                            Text("Download Failed", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                        }
                        Text(downloadState.errorMessage, style = MaterialTheme.typography.bodySmall)
                        Button(
                            onClick = onRetryDownload,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (downloadState.canResume) "Resume Download" else "Retry Download")
                        }
                    }
                }
            }

            is ApkDownloadState.VerificationFailed -> {
                Surface(
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.ErrorOutline, null, tint = MaterialTheme.colorScheme.error)
                            Text("APK Verification Failed", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                        }
                        Text(downloadState.reason, style = MaterialTheme.typography.bodySmall)
                        Button(
                            onClick = onRetryDownload,
                            modifier = Modifier.fillMaxWidth().height(48.dp)
                        ) {
                            Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Re-download Update")
                        }
                    }
                }
            }

            is ApkDownloadState.Idle, is ApkDownloadState.Cancelled -> {
                if (downloadState is ApkDownloadState.Cancelled) {
                    Text(
                        text = "Download cancelled.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!isMandatory && onLater != null) {
                        OutlinedButton(
                            onClick = onLater,
                            modifier = Modifier.weight(1f).height(48.dp).testTag("update_later_btn")
                        ) {
                            Text("Later")
                        }
                    }
                    Button(
                        onClick = triggerDownload,
                        modifier = Modifier.weight(1f).height(48.dp).testTag("update_download_btn")
                    ) {
                        Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Download")
                    }
                }
            }
        }

        if (!isMandatory && onLater != null && (downloadState is ApkDownloadState.Downloading || downloadState is ApkDownloadState.Failed || downloadState is ApkDownloadState.ReadyToInstall)) {
            TextButton(
                onClick = onLater,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text(if (downloadState is ApkDownloadState.Downloading) "Continue in Background" else "Later")
            }
        }
    }
}
