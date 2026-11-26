package com.novanex.novakey

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.novanex.novakey.ui.NovaKeyCompanionRoot
import com.novanex.novakey.update.ApkDownloadService

class MainActivity : ComponentActivity() {
    private val openUpdateSignal = mutableStateOf(0)
    private val openVoiceSettingsSignal = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (intent?.getBooleanExtra(ApkDownloadService.EXTRA_OPEN_UPDATE_SHEET, false) == true) {
            openUpdateSignal.value++
        }
        if (intent?.getBooleanExtra(EXTRA_OPEN_VOICE_SETTINGS, false) == true) {
            openVoiceSettingsSignal.value++
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            NovaKeyCompanionRoot(
                openUpdateTrigger = openUpdateSignal.value,
                openVoiceSettingsTrigger = openVoiceSettingsSignal.value
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(ApkDownloadService.EXTRA_OPEN_UPDATE_SHEET, false)) {
            openUpdateSignal.value++
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_VOICE_SETTINGS, false)) {
            openVoiceSettingsSignal.value++
        }
    }

    companion object {
        const val EXTRA_OPEN_VOICE_SETTINGS = "extra_open_voice_settings"
    }
}
