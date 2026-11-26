package com.novanex.novakey.settings

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.novanex.novakey.ui.NovaKeyCompanionRoot
import com.novanex.novakey.ui.NovaRoute

/**
 * Standalone Settings Activity launched directly from Android System IME Settings
 * or from the NOVAKEY keyboard toolbar Settings shortcut.
 */
class SettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            NovaKeyCompanionRoot(initialRoute = NovaRoute.SETTINGS.route)
        }
    }
}
