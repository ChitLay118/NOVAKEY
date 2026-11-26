package com.novanex.novakey.voiceai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.novanex.novakey.NovaKeyApplication

/**
 * Translucent runtime permission bridge launched from InputMethodService when RECORD_AUDIO
 * is not yet granted. Immediately finishes after returning the user's permission decision.
 */
class VoicePermissionActivity : ComponentActivity() {

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        (application as? NovaKeyApplication)?.voiceTypingCoordinator?.onPermissionResult(granted)
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (granted) {
            (application as? NovaKeyApplication)?.voiceTypingCoordinator?.onPermissionResult(true)
            finish()
        } else {
            requestPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
}
