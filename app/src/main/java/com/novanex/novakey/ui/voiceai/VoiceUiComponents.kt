package com.novanex.novakey.ui.voiceai

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novanex.novakey.themes.KeyboardThemeConfig
import com.novanex.novakey.ui.theme.MyanmarKeyboardFontFamily
import com.novanex.novakey.voiceai.DownloadState
import com.novanex.novakey.voiceai.VoiceUiState
import java.util.Locale
import kotlin.math.sin

/**
 * Compact inline prompt displayed in the keyboard when the user taps the Mic icon
 * before the Nara SAR offline voice package (~450 MB) is downloaded.
 */
@Composable
fun VoiceDownloadPromptBar(
    theme: KeyboardThemeConfig,
    onOpenDownload: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(theme.toolbarBg().copy(alpha = 0.96f))
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .testTag("voice_prompt_bar"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Mic,
            contentDescription = null,
            tint = theme.accent(),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "Offline Voice AI (~450 MB) required",
            color = theme.keyText(),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Surface(
            color = theme.accent(),
            contentColor = theme.popupText(),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClick = onOpenDownload)
                .testTag("voice_prompt_download_btn")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = "Download Voice AI",
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Download",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .clickable(onClick = onDismiss)
                .testTag("voice_prompt_dismiss_btn"),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Dismiss prompt",
                tint = theme.specialKeyText(),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Overlay panel displayed inside the IME keyboard area during active Voice Typing
 * (`Listening`, `Transcribing`, or `Error`).
 */
@Composable
fun VoiceOverlayPanel(
    voiceState: VoiceUiState,
    rmsLevel: Float,
    elapsedMs: Long,
    panelHeight: Dp,
    theme: KeyboardThemeConfig,
    onStopAndTranscribe: () -> Unit,
    onCancel: () -> Unit,
    onRetryMic: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .height(panelHeight)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(theme.specialKeyBg().copy(alpha = 0.92f))
            .border(1.dp, theme.accent().copy(alpha = 0.45f), RoundedCornerShape(18.dp))
            .padding(16.dp)
            .testTag("voice_overlay_panel"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        when (voiceState) {
            is VoiceUiState.Listening -> {
                val secs = (elapsedMs / 1000L).toInt()
                val timeStr = String.format(Locale.US, "%02d:%02d", secs / 60, secs % 60)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444))
                        )
                        Text(
                            text = "Listening (မြန်မာ / English)...",
                            color = theme.keyText(),
                            fontFamily = MyanmarKeyboardFontFamily,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Text(
                        text = timeStr,
                        color = theme.accent(),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                VoiceWaveformMeter(
                    rmsLevel = rmsLevel,
                    elapsedMs = elapsedMs,
                    accentColor = theme.accent(),
                    trackColor = theme.keyBg()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("voice_cancel_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Cancel",
                            tint = theme.specialKeyText(),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Cancel", color = theme.specialKeyText())
                    }

                    Button(
                        onClick = onStopAndTranscribe,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.accent(),
                            contentColor = theme.popupText()
                        ),
                        modifier = Modifier
                            .weight(1.6f)
                            .height(48.dp)
                            .testTag("voice_stop_transcribe_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Stop,
                            contentDescription = "Stop and Transcribe",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Stop & Transcribe", fontWeight = FontWeight.Bold)
                    }
                }
            }

            is VoiceUiState.Transcribing -> {
                Spacer(Modifier.height(4.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = theme.accent(),
                        modifier = Modifier.size(34.dp),
                        strokeWidth = 3.dp
                    )
                    Text(
                        text = "Transcribing offline with Nara SAR...",
                        color = theme.keyText(),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("voice_cancel_btn"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Cancel", color = theme.specialKeyText())
                }
            }

            is VoiceUiState.Error -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = voiceState.message,
                        color = theme.keyText(),
                        fontSize = 13.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Close", color = theme.specialKeyText())
                    }
                    Button(
                        onClick = onRetryMic,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = theme.accent(),
                            contentColor = theme.popupText()
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Mic, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Try Again", fontWeight = FontWeight.Bold)
                    }
                }
            }

            else -> Unit
        }
    }
}

@Composable
private fun VoiceWaveformMeter(
    rmsLevel: Float,
    elapsedMs: Long,
    accentColor: Color,
    trackColor: Color
) {
    val smoothedRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0.06f, 1f),
        animationSpec = tween(durationMillis = 80),
        label = "rmsAnim"
    )
    val phase = (elapsedMs / 95.0)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val barCount = 15
        for (i in 0 until barCount) {
            val centerDist = kotlin.math.abs(i - barCount / 2) / (barCount / 2f)
            val envelope = 1f - (centerDist * 0.48f)
            val ripple = (0.65f + 0.35f * sin(phase + i * 0.7).toFloat())
            val heightFraction = (smoothedRms * envelope * ripple).coerceIn(0.14f, 1f)
            Box(
                modifier = Modifier
                    .width(7.dp)
                    .height((48f * heightFraction).dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (rmsLevel > 0.04f) accentColor else trackColor.copy(alpha = 0.7f))
            )
        }
    }
}

/**
 * Companion App & Settings card for managing the Nara SAR Offline Voice Typing model package,
 * microphone permission, download progress, and Apache-2.0 open-source attribution.
 */
@Composable
fun OfflineVoiceTypingCard(
    downloadState: DownloadState,
    hasMicPermission: Boolean,
    onStartDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onRetryDownload: () -> Unit,
    onDeletePackage: () -> Unit,
    onMicPermissionUpdated: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onMicPermissionUpdated(granted)
    }

    val isInstalled = downloadState is DownloadState.Installed
    val statusText = when (downloadState) {
        is DownloadState.Installed -> "Installed (${downloadState.totalSizeMb})"
        is DownloadState.Downloading -> "Downloading ${downloadState.overallPercent}%"
        is DownloadState.Cancelled -> "Not Installed (Cancelled)"
        is DownloadState.Failed -> "Download Failed"
        DownloadState.NotInstalled -> "Not Installed (~450 MB)"
    }
    val statusColor = when (downloadState) {
        is DownloadState.Installed -> Color(0xFF10B981)
        is DownloadState.Downloading -> MaterialTheme.colorScheme.primary
        is DownloadState.Failed -> Color(0xFFEF4444)
        else -> Color(0xFFF59E0B)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_voice_typing_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = "Offline Voice Typing",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Offline Voice Typing (v2.0)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Text(
                text = "Speak in Myanmar or English directly from the keyboard Mic icon. Speech is processed 100% on-device with Nara SAR — zero audio leaves your phone.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when (downloadState) {
                is DownloadState.Downloading -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { (downloadState.overallPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp))
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "File ${downloadState.currentFileIndex}/${downloadState.totalFiles}: ${downloadState.currentFileName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${downloadState.downloadedMb} / ${downloadState.totalMb}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        OutlinedButton(
                            onClick = onCancelDownload,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("voice_cancel_download_btn")
                        ) {
                            Icon(Icons.Default.Close, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel Download")
                        }
                    }
                }

                is DownloadState.Installed -> {
                    OutlinedButton(
                        onClick = onDeletePackage,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("voice_delete_pkg_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Delete Package (${downloadState.totalSizeMb})", color = Color(0xFFEF4444))
                    }
                }

                is DownloadState.Failed -> {
                    Text(
                        text = downloadState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFEF4444)
                    )
                    Button(
                        onClick = onRetryDownload,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("voice_download_pkg_btn")
                    ) {
                        Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Retry Download (~450 MB)")
                    }
                }

                DownloadState.NotInstalled, is DownloadState.Cancelled -> {
                    Button(
                        onClick = onStartDownload,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("voice_download_pkg_btn")
                    ) {
                        Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Download Offline Voice AI (~450 MB)")
                    }
                }
            }

            // Microphone runtime permission control
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (hasMicPermission) Icons.Default.CheckCircle else Icons.Default.Mic,
                    contentDescription = null,
                    tint = if (hasMicPermission) Color(0xFF10B981) else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (hasMicPermission) "Microphone Permission Granted" else "Microphone Permission Required",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = if (hasMicPermission) {
                            if (isInstalled) "Tap the Mic icon on NOVAKEY anytime to dictate." else "Download the voice package above to start dictating."
                        } else {
                            "Needed so NOVAKEY can capture audio locally for transcription."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (!hasMicPermission) {
                    OutlinedButton(
                        onClick = { micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("voice_grant_mic_btn")
                    ) {
                        Text("Grant")
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            // Open-Source Attribution footer
            Text(
                text = "Open-Source Attribution: Offline speech recognition powered by Nara SAR (YeeNyunn/nara-sar) and Meta Omnilingual ASR (facebook/omniASR-CTC-300M), licensed under Apache-2.0.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
