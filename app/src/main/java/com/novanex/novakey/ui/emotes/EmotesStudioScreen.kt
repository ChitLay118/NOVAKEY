package com.novanex.novakey.ui.emotes

import android.graphics.RectF
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.novanex.novakey.data.local.CustomEmoteEntity
import java.io.File

@Composable
fun EmotesStudioScreen(
    emotes: List<CustomEmoteEntity>,
    onImportEmote: (Uri, String, String, Boolean, RectF, Int) -> Unit,
    onUpdateEmote: (CustomEmoteEntity) -> Unit,
    onToggleFavorite: (CustomEmoteEntity) -> Unit,
    onDeleteEmote: (CustomEmoteEntity) -> Unit,
    onExportBackup: ((String) -> Unit) -> Unit,
    onImportBackup: (String) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var editingEmote by remember { mutableStateOf<CustomEmoteEntity?>(null) }
    var pendingExportPayload by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) pendingUri = uri
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val json = pendingExportPayload
        if (uri != null && json != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
            }
            onNotify("Emote collection exported")
        }
        pendingExportPayload = null
    }

    val importBackupLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val json = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (!json.isNullOrBlank()) onImportBackup(json)
        }
    }

    val categories = remember(emotes) {
        listOf("All", "Favorites", "Recent", "Stickers") + emotes.map { it.category }.distinct()
    }

    val filtered = remember(emotes, search, selectedCategory) {
        emotes.filter { e ->
            val matchesQuery = search.isBlank() ||
                e.name.contains(search, ignoreCase = true) ||
                e.category.contains(search, ignoreCase = true)
            val matchesCat = when (selectedCategory) {
                "All" -> true
                "Favorites" -> e.isFavorite
                "Recent" -> e.lastUsedAt > 0
                "Stickers" -> e.isSticker
                else -> e.category == selectedCategory
            }
            matchesQuery && matchesCat
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.testTag("import_emote_fab")
            ) {
                Icon(Icons.Default.AddPhotoAlternate, "Import emote or sticker")
            }
        }
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Custom Emotes & Stickers", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Supports PNG, WebP (transparent), & JPG · Local offline storage",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        onExportBackup { payload ->
                            pendingExportPayload = payload
                            exportBackupLauncher.launch("novakey_emotes_backup.json")
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Download, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Export Backup")
                }
                OutlinedButton(
                    onClick = { importBackupLauncher.launch(arrayOf("application/json", "text/*")) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Upload, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import Backup")
                }
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Default.Search, null) },
                placeholder = { Text("Search personal emotes & categories...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = cat == selectedCategory,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) }
                    )
                }
            }

            if (filtered.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Tap + to import a PNG, WebP, or JPG emote from Gallery.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 140.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 80.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentAlignment = Alignment.Center
                                ) {
                                    AsyncImage(
                                        model = File(item.filePath),
                                        contentDescription = item.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier.size(76.dp)
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(item.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${item.category} · ${if (item.isSticker) "Sticker" else "Emote"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly
                                ) {
                                    IconButton(onClick = { onToggleFavorite(item) }) {
                                        Icon(
                                            if (item.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                                            "Favorite",
                                            tint = if (item.isFavorite) Color(0xFFF59E0B) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(onClick = { editingEmote = item }) {
                                        Icon(Icons.Default.Edit, "Edit")
                                    }
                                    IconButton(onClick = { onDeleteEmote(item) }) {
                                        Icon(Icons.Default.Delete, "Delete", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingUri?.let { uri ->
        ImportCropDialog(
            uri = uri,
            onDismiss = { pendingUri = null },
            onConfirm = { name, cat, isSticker, cropRect, sizePx ->
                onImportEmote(uri, name, cat, isSticker, cropRect, sizePx)
                pendingUri = null
            }
        )
    }

    editingEmote?.let { target ->
        EditEmoteDialog(
            emote = target,
            onDismiss = { editingEmote = null },
            onSave = { updated ->
                onUpdateEmote(updated)
                editingEmote = null
            }
        )
    }
}

@Composable
private fun ImportCropDialog(
    uri: Uri,
    onDismiss: () -> Unit,
    onConfirm: (String, String, Boolean, RectF, Int) -> Unit
) {
    var name by remember { mutableStateOf("My Emote") }
    var category by remember { mutableStateOf("Custom") }
    var isSticker by remember { mutableStateOf(false) }
    var cropPadding by remember { mutableFloatStateOf(0f) } // 0..0.35 inward crop
    var targetSize by remember { mutableIntStateOf(256) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Crop, Resize & Label") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = uri,
                        contentDescription = "Selected image",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().padding((cropPadding * 90).dp)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding((cropPadding * 60).dp)
                            .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                    )
                }
                Text("Crop Inset: ${(cropPadding * 100).toInt()}%", style = MaterialTheme.typography.labelLarge)
                Slider(value = cropPadding, onValueChange = { cropPadding = it }, valueRange = 0f..0.3f)

                Text("Output Size: ${targetSize}px", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(128, 256, 384, 512).forEach { sz ->
                        FilterChip(
                            selected = targetSize == sz,
                            onClick = { targetSize = sz },
                            label = { Text("${sz}px") }
                        )
                    }
                }

                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Emote Name") }, singleLine = true)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Save as Sticker")
                    Switch(checked = isSticker, onCheckedChange = { isSticker = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val rect = RectF(cropPadding, cropPadding, 1f - cropPadding, 1f - cropPadding)
                onConfirm(name, category, isSticker, rect, targetSize)
            }) {
                Text("Import")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun EditEmoteDialog(
    emote: CustomEmoteEntity,
    onDismiss: () -> Unit,
    onSave: (CustomEmoteEntity) -> Unit
) {
    var name by remember { mutableStateOf(emote.name) }
    var category by remember { mutableStateOf(emote.category) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Emote") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("Category") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(emote.copy(name = name.ifBlank { emote.name }, category = category.ifBlank { emote.category }))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
