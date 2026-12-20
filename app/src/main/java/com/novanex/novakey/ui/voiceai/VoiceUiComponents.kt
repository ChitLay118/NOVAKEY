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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novanex.novakey.data.models.VoiceTypingEngine
import com.novanex.novakey.themes.KeyboardThemeConfig
import com.novanex.novakey.ui.theme.MyanmarKeyboardFontFamily
import com.novanex.novakey.voiceai.DownloadState
import com.novanex.novakey.voiceai.VoiceTypingCoordinator
import com.novanex.novakey.voiceai.VoiceUiState
import java.util.Locale
import kotlin.math.sin

/**
 * Compact inline prompt displayed in the keyboard when the user taps the Mic icon
 * while Nara SAR (Offline AI) is selected and its ~450 MB package is not downloaded yet.
 */
@Composable
fun VoiceDownloadPromptBar(
    theme: KeyboardThemeConfig,
    onOpenDownload: () -> Unit,
    onUseLite: () -> Unit = {},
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
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Default.Mic,
            contentDescription = null,
            tint = theme.accent(),
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "Offline AI (~450 MB) needed",
            color = theme.keyText(),
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Surface(
            color = theme.specialKeyBg(),
            contentColor = theme.keyText(),
            shape = RoundedCornerShape(999.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .border(0.8.dp, theme.border(), RoundedCornerShape(999.dp))
                .clickable(onClick = onUseLite)
                .testTag("voice_prompt_use_lite_btn")
        ) {
            Text(
                text = "Use Lite",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
            )
        }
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
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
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
                .minimumInteractiveComponentSize()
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
 * (`Listening`, `Transcribing`, or `Error`) for both Voice Typing (Lite) and Nara SAR (Offline AI).
 */
@Composable
fun VoiceOverlayPanel(
    voiceState: VoiceUiState,
    voiceEngine: VoiceTypingEngine = VoiceTypingEngine.NARA_SAR,
    partialText: String = "",
    liteLanguageTag: String = VoiceTypingCoordinator.LANG_MYANMAR,
    rmsLevel: Float,
    elapsedMs: Long,
    panelHeight: Dp,
    theme: KeyboardThemeConfig,
    onStopAndTranscribe: () -> Unit,
    onCancel: () -> Unit,
    onRetryMic: () -> Unit,
    onToggleLiteLanguage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isLite = voiceEngine == VoiceTypingEngine.SYSTEM_LITE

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
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444))
                        )
                        Text(
                            text = if (isLite) {
                                "Voice Typing (Lite)..."
                            } else {
                                "Listening (မြန်မာ / English)..."
                            },
                            color = theme.keyText(),
                            fontFamily = MyanmarKeyboardFontFamily,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isLite) {
                            val isMy = liteLanguageTag == VoiceTypingCoordinator.LANG_MYANMAR
                            Surface(
                                color = theme.accent().copy(alpha = 0.18f),
                                contentColor = theme.accent(),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(8.dp))
                                    .border(0.8.dp, theme.accent().copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                                    .clickable(onClick = onToggleLiteLanguage)
                                    .testTag("voice_lite_lang_toggle_btn")
                            ) {
                                Text(
                                    text = if (isMy) "မြန်မာ" else "EN",
                                    fontFamily = MyanmarKeyboardFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = timeStr,
                            color = theme.accent(),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (isLite && partialText.isNotBlank()) {
                    Text(
                        text = partialText,
                        color = theme.keyText(),
                        fontFamily = MyanmarKeyboardFontFamily,
                        fontSize = 14.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_lite_partial_text")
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
                            imageVector = if (isLite) Icons.Default.Check else Icons.Default.Stop,
                            contentDescription = if (isLite) "Done" else "Stop and Transcribe",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (isLite) "Done" else "Stop & Transcribe",
                            fontWeight = FontWeight.Bold
                        )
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
            .height(46.dp),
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
                    .height((42f * heightFraction).dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (rmsLevel > 0.04f) accentColor else trackColor.copy(alpha = 0.7f))
            )
        }
    }
}

/**
 * Companion App & Settings card for selecting between:
 * 1. Voice Typing (Lite) — Android System Speech (zero download, low RAM)
 * 2. Nara SAR (Offline AI) — On-demand offline ONNX model package (~450 MB)
 */
@Composable
fun OfflineVoiceTypingCard(
    downloadState: DownloadState,
    hasMicPermission: Boolean,
    selectedEngine: VoiceTypingEngine = VoiceTypingEngine.SYSTEM_LITE,
    isSystemSpeechAvailable: Boolean = true,
    onSelectEngine: (VoiceTypingEngine) -> Unit = {},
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

    val isNaraInstalled = downloadState is DownloadState.Installed
    val naraStatusText = when (downloadState) {
        is DownloadState.Installed -> "Installed (${downloadState.totalSizeMb})"
        is DownloadState.Downloading -> "Downloading ${downloadState.overallPercent}%"
        is DownloadState.Cancelled -> "Not Installed (Cancelled)"
        is DownloadState.Failed -> "Download Failed"
        DownloadState.NotInstalled -> "Not Installed (~450 MB)"
    }
    val naraStatusColor = when (downloadState) {
        is DownloadState.Installed -> Color(0xFF10B981)
        is DownloadState.Downloading -> MaterialTheme.colorScheme.primary
        is DownloadState.Failed -> Color(0xFFEF4444)
        else -> Color(0xFFF59E0B)
    }

    val liteSelected = selectedEngine == VoiceTypingEngine.SYSTEM_LITE
    val naraSelected = selectedEngine == VoiceTypingEngine.NARA_SAR

    val liteStatusText = if (isSystemSpeechAvailable) {
        "Ready (Android System Speech)"
    } else {
        "Unavailable on this device"
    }
    val liteStatusColor = if (isSystemSpeechAvailable) Color(0xFF10B981) else Color(0xFFF59E0B)

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("offline_voice_typing_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Card Header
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
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Voice Typing",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Voice Typing",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Choose between Lite (no download) or Offline AI",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Option 1: Voice Typing (Lite) — Android System Speech
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (liteSelected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        width = if (liteSelected) 1.5.dp else 0.8.dp,
                        color = if (liteSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable(role = Role.RadioButton) { onSelectEngine(VoiceTypingEngine.SYSTEM_LITE) }
                    .testTag("voice_engine_lite_option")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RadioButton(
                            selected = liteSelected,
                            onClick = { onSelectEngine(VoiceTypingEngine.SYSTEM_LITE) }
                        )
                        Icon(
                            imageVector = Icons.Default.RecordVoiceOver,
                            contentDescription = null,
                            tint = if (liteSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Voice Typing (Lite)",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = liteStatusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = liteStatusColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Text(
                        text = "Uses your device's built-in Android Speech Recognition with zero model downloads or heavy RAM usage.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp)
                    )
                }
            }

            // Option 2: Nara SAR (Offline AI)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (naraSelected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                } else {
                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .border(
                        width = if (naraSelected) 1.5.dp else 0.8.dp,
                        color = if (naraSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable(role = Role.RadioButton) { onSelectEngine(VoiceTypingEngine.NARA_SAR) }
                    .testTag("voice_engine_nara_option")
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RadioButton(
                            selected = naraSelected,
                            onClick = { onSelectEngine(VoiceTypingEngine.NARA_SAR) }
                        )
                        Icon(
                            imageVector = Icons.Default.GraphicEq,
                            contentDescription = null,
                            tint = if (naraSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Nara SAR (Offline AI v2.0)",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = naraStatusText,
                                style = MaterialTheme.typography.bodySmall,
                                color = naraStatusColor,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Text(
                        text = "Speak in Myanmar or English directly from the keyboard Mic icon. Speech is processed 100% on-device with Nara SAR — zero audio leaves your phone.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 12.dp)
                    )

                    if (naraSelected || downloadState is DownloadState.Downloading || isNaraInstalled) {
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
                    }
                }
            }

            // Shared Microphone runtime permission control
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
                            when {
                                liteSelected && isSystemSpeechAvailable -> "Tap the Mic icon on NOVAKEY anytime to dictate with Lite."
                                naraSelected && isNaraInstalled -> "Tap the Mic icon on NOVAKEY anytime to dictate offline."
                                naraSelected -> "Download Nara SAR above or switch to Voice Typing (Lite)."
                                else -> "Switch to Nara SAR (Offline AI) above if system speech is unavailable."
                            }
                        } else {
                            "Needed so NOVAKEY can capture audio for voice typing."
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
