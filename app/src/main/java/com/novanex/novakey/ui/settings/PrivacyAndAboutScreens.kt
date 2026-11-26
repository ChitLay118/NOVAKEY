package com.novanex.novakey.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.novanex.novakey.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyPolicyScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("Privacy & Security") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PrivacyCard(
                    icon = Icons.Default.Shield,
                    title = "Zero Keystroke Telemetry",
                    body = "NOVAKEY never logs, uploads, or transmits what you type to any server. All Myanmar Unicode processing, phonetic conversion, predictions, and themes run 100% locally on your device."
                )
            }
            item {
                PrivacyCard(
                    icon = Icons.Default.Lock,
                    title = "Password & Sensitive Field Protection",
                    body = "When you focus a password, PIN, credit card, or private input field (IME_FLAG_NO_PERSONALIZED_LEARNING), NOVAKEY automatically disables word learning, suggestions, and clipboard capture."
                )
            }
            item {
                PrivacyCard(
                    icon = Icons.Default.VerifiedUser,
                    title = "Minimal Permissions & No Accessibility Abuse",
                    body = "NOVAKEY uses only standard Android InputMethodService APIs, the zero-permission Android Photo Picker for gallery images, and Vibrate feedback. It never requests Accessibility Service or broad storage permissions."
                )
            }
            item {
                PrivacyCard(
                    icon = Icons.Default.Shield,
                    title = "Optional Network Features",
                    body = "Built-in typing, Myanmar Unicode, and the in-keyboard Calculator work 100% offline. Optional Online GIF search is strictly disabled by default and only connects when you explicitly enable it."
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutNovanexScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text("About NOVANEX") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                }
            )
        }
    ) { inner ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(inner),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_novakey_logo_1794809492287),
                            contentDescription = "NOVAKEY icon",
                            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(16.dp))
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("NOVAKEY", style = MaterialTheme.typography.headlineMedium)
                            Text("Powered by NOVANEX", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text("Type Smarter. Express Freely.", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
            item {
                PrivacyCard(
                    icon = Icons.Default.VerifiedUser,
                    title = "Setup & Activation Guide",
                    body = "1. Open Android Settings → System → Languages & input → On-screen keyboard.\n2. Enable NOVAKEY.\n3. Tap the keyboard switcher icon or use Home → Select Keyboard to make NOVAKEY active.\n4. Tap 🌐 on the keyboard to switch between Myanmar Unicode, Myanmar Phonetic, and English."
                )
            }
            item {
                PrivacyCard(
                    icon = Icons.Default.Shield,
                    title = "Rich Content & Compatibility",
                    body = "NOVAKEY supports Android 7.0 (API 24) through Android 16 (API 36), gesture navigation insets, Noto Sans Myanmar typography, and InputConnection.commitContent for inline PNG/WebP sticker insertion with clipboard/share fallback."
                )
            }
        }
    }
}

@Composable
private fun PrivacyCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
