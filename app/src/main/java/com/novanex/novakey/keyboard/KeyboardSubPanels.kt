package com.novanex.novakey.keyboard

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novanex.novakey.ui.theme.MyanmarKeyboardFontFamily
import com.novanex.novakey.NovaKeyApplication
import com.novanex.novakey.data.local.ClipboardEntryEntity
import com.novanex.novakey.data.local.CustomEmoteEntity
import com.novanex.novakey.data.local.EmojiStatEntity
import com.novanex.novakey.data.local.SavedGifEntity
import com.novanex.novakey.data.models.KeyboardSettings
import com.novanex.novakey.data.models.OneHandedMode
import com.novanex.novakey.emoji.EmojiCategory
import com.novanex.novakey.emoji.EmojiItem
import com.novanex.novakey.emoji.EmojiManager
import com.novanex.novakey.emotes.GifSearchState
import com.novanex.novakey.myanmar.ZawgyiConverter
import com.novanex.novakey.themes.KeyboardThemeConfig
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun KeyboardSubPanelHost(
    panel: KeyboardPanel,
    panelHeight: Dp,
    state: KeyboardState,
    settings: KeyboardSettings,
    theme: KeyboardThemeConfig,
    allThemes: List<KeyboardThemeConfig>,
    emotes: List<CustomEmoteEntity>,
    clipboardEntries: List<ClipboardEntryEntity>,
    emojiStats: List<EmojiStatEntity>,
    savedGifs: List<SavedGifEntity>,
    app: NovaKeyApplication,
    controller: KeyboardController
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(panelHeight)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        if (state.statusBanner != null) {
            Surface(
                color = theme.accent().copy(alpha = 0.18f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.statusBanner,
                        color = theme.keyText(),
                        fontSize = 11.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (state.pendingShareUri != null) {
                        IconButton(
                            onClick = { controller.sharePendingMedia() },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Share, "Share image", tint = theme.accent(), modifier = Modifier.size(16.dp))
                        }
                    }
                    IconButton(
                        onClick = { controller.dismissBanner() },
                        modifier = Modifier.size(28.dp)
                    ) {
                        Icon(Icons.Default.Clear, "Dismiss", tint = theme.specialKeyText(), modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        when (panel) {
            KeyboardPanel.EMOJI -> EmojiPanel(theme, emojiStats, app, controller)
            KeyboardPanel.EMOTES -> EmotesAndStickersPanel(
                showStickersOnly = false,
                theme = theme,
                emotes = emotes,
                supportsDirectInsert = state.supportsImageCommit,
                controller = controller
            )
            KeyboardPanel.STICKERS -> EmotesAndStickersPanel(
                showStickersOnly = true,
                theme = theme,
                emotes = emotes,
                supportsDirectInsert = state.supportsImageCommit,
                controller = controller
            )
            KeyboardPanel.GIFS -> GifBrowserPanel(theme, settings, savedGifs, app, controller)
            KeyboardPanel.CLIPBOARD -> ClipboardPanel(theme, settings, clipboardEntries, app, controller)
            KeyboardPanel.THEMES -> QuickThemesPanel(theme, allThemes, app, controller)
            KeyboardPanel.CALCULATOR -> CalculatorPanel(theme, app, controller)
            KeyboardPanel.MORE_TOOLS -> MoreToolsPanel(state, theme, settings, app, controller)
            KeyboardPanel.KEYS -> Unit
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmojiPanel(
    theme: KeyboardThemeConfig,
    stats: List<EmojiStatEntity>,
    app: NovaKeyApplication,
    controller: KeyboardController
) {
    var selectedCategory by remember { mutableStateOf(EmojiCategory.SMILEYS) }
    var searchQuery by remember { mutableStateOf("") }
    var skinToneTarget by remember { mutableStateOf<EmojiItem?>(null) }
    val scope = rememberCoroutineScope()

    val displayItems: List<EmojiItem> = remember(selectedCategory, searchQuery, stats) {
        if (searchQuery.isNotBlank()) {
            app.emojiManager.search(searchQuery)
        } else {
            when (selectedCategory) {
                EmojiCategory.RECENT -> stats.filter { it.lastUsedAt > 0 }.sortedByDescending { it.lastUsedAt }.map { EmojiItem(it.emoji, "") }
                EmojiCategory.FREQUENT -> stats.filter { it.useCount > 0 }.sortedByDescending { it.useCount }.map { EmojiItem(it.emoji, "") }
                EmojiCategory.FAVORITES -> stats.filter { it.isFavorite }.map { EmojiItem(it.emoji, "") }
                else -> EmojiManager.catalog[selectedCategory].orEmpty()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Search + Back row
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { controller.togglePanel(KeyboardPanel.KEYS) },
                modifier = Modifier.size(36.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back to keys", tint = theme.keyText(), modifier = Modifier.size(18.dp))
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(theme.keyBg())
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Search, null, tint = theme.specialKeyText(), modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(6.dp))
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = theme.keyText(), fontSize = 13.sp),
                        cursorBrush = SolidColor(theme.accent()),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (searchQuery.isEmpty()) Text("Search emoji...", color = theme.specialKeyText(), fontSize = 12.sp)
                            inner()
                        }
                    )
                }
            }
        }

        // Skin tone selector bar if user long-pressed a skin-tone emoji
        if (skinToneTarget != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(theme.specialKeyBg())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                EmojiManager.skinTones.forEach { (modifier, _) ->
                    val toned = app.emojiManager.applySkinTone(skinToneTarget!!.emoji, modifier)
                    Text(
                        text = toned,
                        fontSize = 22.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                controller.insertEmoji(toned)
                                skinToneTarget = null
                            }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }

        // Emoji grid
        Box(modifier = Modifier.weight(1f)) {
            if (displayItems.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (searchQuery.isNotBlank()) "No matching emojis" else "Tap & hold any emoji to favorite",
                        color = theme.specialKeyText(),
                        fontSize = 12.sp
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 42.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(2.dp)
                ) {
                    items(displayItems, key = { it.emoji }) { item ->
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .combinedClickable(
                                    onClick = { controller.insertEmoji(item.emoji) },
                                    onLongClick = {
                                        if (item.supportsSkinTone) {
                                            skinToneTarget = item
                                        } else {
                                            scope.launch { app.emojiManager.toggleFavorite(item.emoji) }
                                        }
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = item.emoji, fontSize = 22.sp)
                        }
                    }
                }
            }
        }

        // Category strip
        LazyRow(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(EmojiCategory.entries) { cat ->
                val selected = cat == selectedCategory && searchQuery.isEmpty()
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) theme.accent().copy(alpha = 0.25f) else Color.Transparent)
                        .clickable {
                            searchQuery = ""
                            selectedCategory = cat
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(text = cat.icon, fontSize = 16.sp)
                }
            }
        }
    }
}

@Composable
private fun EmotesAndStickersPanel(
    showStickersOnly: Boolean,
    theme: KeyboardThemeConfig,
    emotes: List<CustomEmoteEntity>,
    supportsDirectInsert: Boolean,
    controller: KeyboardController
) {
    var filter by remember { mutableStateOf("All") }
    val filtered = remember(emotes, showStickersOnly, filter) {
        val base = if (showStickersOnly) emotes.filter { it.isSticker } else emotes
        when (filter) {
            "Favorites" -> base.filter { it.isFavorite }
            "Recent" -> base.filter { it.lastUsedAt > 0 }.sortedByDescending { it.lastUsedAt }
            "All" -> base
            else -> base.filter { it.category == filter }
        }
    }
    val categories = remember(emotes) {
        listOf("All", "Favorites", "Recent") + emotes.map { it.category }.distinct()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { controller.togglePanel(KeyboardPanel.KEYS) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.keyText(), modifier = Modifier.size(18.dp))
            }
            Text(
                text = if (showStickersOnly) "Stickers" else "Custom Emotes",
                color = theme.keyText(),
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = if (supportsDirectInsert) "Direct Insert Ready" else "Clipboard/Share Fallback",
                color = if (supportsDirectInsert) theme.accent() else theme.specialKeyText(),
                fontSize = 10.sp,
                modifier = Modifier.padding(end = 6.dp)
            )
            Surface(
                color = theme.accent().copy(alpha = 0.2f),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable { controller.openAppSettings() }
            ) {
                Text(
                    "+ Manage",
                    color = theme.accent(),
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { cat ->
                val active = cat == filter
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) theme.accent() else theme.specialKeyBg())
                        .clickable { filter = cat }
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = cat,
                        color = if (active) theme.popupText() else theme.keyText(),
                        fontSize = 11.sp
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "No emotes yet. Tap '+ Manage' to import PNG, WebP, or JPG.",
                    color = theme.specialKeyText(),
                    fontSize = 12.sp
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 66.dp),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.keyBg())
                            .clickable { controller.insertCustomEmote(item) }
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AsyncImage(
                            model = File(item.filePath),
                            contentDescription = item.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = item.name,
                            color = theme.keyText(),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GifBrowserPanel(
    theme: KeyboardThemeConfig,
    settings: KeyboardSettings,
    savedGifs: List<SavedGifEntity>,
    app: NovaKeyApplication,
    controller: KeyboardController
) {
    var query by remember { mutableStateOf("") }
    var searchState by remember { mutableStateOf<GifSearchState?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { controller.togglePanel(KeyboardPanel.KEYS) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.keyText(), modifier = Modifier.size(18.dp))
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(34.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(theme.keyBg())
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = theme.keyText(), fontSize = 13.sp),
                    cursorBrush = SolidColor(theme.accent()),
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (query.isEmpty()) Text("Search GIFs...", color = theme.specialKeyText(), fontSize = 12.sp)
                        inner()
                    }
                )
            }
            Spacer(Modifier.width(6.dp))
            Button(
                onClick = {
                    scope.launch {
                        isLoading = true
                        searchState = app.gifAndTranslateService.searchOnlineGifs(
                            query = query,
                            onlineEnabled = settings.onlineGifSearchEnabled,
                            giphyApiKey = settings.giphyApiKey
                        )
                        isLoading = false
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = theme.accent()),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                modifier = Modifier.height(34.dp)
            ) {
                Text("Go", color = theme.popupText(), fontSize = 12.sp)
            }
        }

        if (isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = theme.accent(), modifier = Modifier.size(28.dp))
            }
        } else if (searchState != null) {
            when (val s = searchState!!) {
                is GifSearchState.OfflineDisabled -> {
                    OfflineNoticeBox(
                        title = "Offline Mode Active",
                        message = "Online GIF search is off by default for privacy. Enable it in NOVAKEY Settings to search Giphy.",
                        theme = theme,
                        onOpenSettings = { controller.openAppSettings() }
                    )
                }
                is GifSearchState.ApiKeyRequired -> {
                    OfflineNoticeBox(
                        title = "Giphy API Key Needed",
                        message = "Add your optional Giphy API key in NOVAKEY Settings to enable live GIF search.",
                        theme = theme,
                        onOpenSettings = { controller.openAppSettings() }
                    )
                }
                is GifSearchState.NoNetwork -> {
                    OfflineNoticeBox(
                        title = "No Internet Connection",
                        message = "Online GIF search requires internet access. Your saved local GIFs and stickers remain available offline.",
                        theme = theme,
                        onOpenSettings = null
                    )
                }
                is GifSearchState.Error -> {
                    OfflineNoticeBox("GIF Search Error", s.message, theme, null)
                }
                is GifSearchState.Success -> {
                    if (s.items.isEmpty()) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No GIFs found for '$query'", color = theme.specialKeyText(), fontSize = 12.sp)
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(3),
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(s.items, key = { it.id }) { gif ->
                                Box(
                                    modifier = Modifier
                                        .height(74.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(theme.keyBg())
                                        .clickable { controller.insertDirectText(gif.gifUrl) }
                                ) {
                                    AsyncImage(
                                        model = gif.previewUrl,
                                        contentDescription = gif.title,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (savedGifs.isEmpty()) {
            OfflineNoticeBox(
                title = "Local GIF Library",
                message = if (settings.onlineGifSearchEnabled) {
                    "Type a keyword above and tap Go to search GIFs."
                } else {
                    "Offline-first mode: import local GIFs in Emotes Studio or enable optional online GIF search in Settings."
                },
                theme = theme,
                onOpenSettings = { controller.openAppSettings() }
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(savedGifs, key = { it.id }) { gif ->
                    Box(
                        modifier = Modifier
                            .height(74.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(theme.keyBg())
                            .clickable {
                                scope.launch { app.gifAndTranslateService.markGifUsed(gif) }
                                if (gif.filePath.isNotBlank()) {
                                    controller.insertCustomEmote(
                                        CustomEmoteEntity(
                                            name = gif.title,
                                            category = "GIF",
                                            filePath = gif.filePath,
                                            mimeType = gif.mimeType
                                        )
                                    )
                                } else {
                                    controller.insertDirectText(gif.remoteUrl)
                                }
                            }
                    ) {
                        AsyncImage(
                            model = if (gif.filePath.isNotBlank()) File(gif.filePath) else gif.remoteUrl,
                            contentDescription = gif.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineNoticeBox(
    title: String,
    message: String,
    theme: KeyboardThemeConfig,
    onOpenSettings: (() -> Unit)?
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(theme.keyBg().copy(alpha = 0.7f))
            .padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(title, color = theme.keyText(), fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        Text(message, color = theme.specialKeyText(), fontSize = 11.sp)
        if (onOpenSettings != null) {
            Spacer(Modifier.height(8.dp))
            Surface(
                color = theme.accent(),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.clickable(onClick = onOpenSettings)
            ) {
                Text(
                    "Open Settings",
                    color = theme.popupText(),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun ClipboardPanel(
    theme: KeyboardThemeConfig,
    settings: KeyboardSettings,
    entries: List<ClipboardEntryEntity>,
    app: NovaKeyApplication,
    controller: KeyboardController
) {
    val scope = rememberCoroutineScope()
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { controller.togglePanel(KeyboardPanel.KEYS) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.keyText(), modifier = Modifier.size(18.dp))
            }
            Text("Clipboard History", color = theme.keyText(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            if (entries.isNotEmpty()) {
                Text(
                    text = "Clear Unpinned",
                    color = theme.accent(),
                    fontSize = 11.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { scope.launch { app.clipboardHistoryManager.clearHistory(keepPinned = true) } }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }

        if (!settings.clipboardHistoryEnabled) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Clipboard history is paused in Settings.", color = theme.specialKeyText(), fontSize = 12.sp)
            }
        } else if (entries.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Copied text appears here (passwords excluded).", color = theme.specialKeyText(), fontSize = 12.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(entries, key = { it.id }) { entry ->
                    val zgDetect = remember(entry.text) { ZawgyiConverter.detect(entry.text) }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(theme.keyBg())
                            .clickable { controller.insertDirectText(entry.text) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.text,
                                color = theme.keyText(),
                                fontFamily = MyanmarKeyboardFontFamily,
                                fontSize = 12.sp,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (zgDetect.isLikelyZawgyi) {
                                Text(
                                    text = "Zawgyi detected · Tap 'ZG→Uni' to paste Unicode",
                                    color = theme.accent(),
                                    fontSize = 10.sp
                                )
                            }
                        }
                        if (zgDetect.isLikelyZawgyi) {
                            Surface(
                                color = theme.accent().copy(alpha = 0.2f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .clickable {
                                        controller.insertDirectText(ZawgyiConverter.zawgyiToUnicode(entry.text))
                                    }
                            ) {
                                Text(
                                    "ZG→Uni",
                                    color = theme.accent(),
                                    fontSize = 10.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = { scope.launch { app.clipboardHistoryManager.togglePin(entry) } },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(
                                Icons.Default.PushPin,
                                "Pin",
                                tint = if (entry.isPinned) theme.accent() else theme.specialKeyText(),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        IconButton(
                            onClick = { scope.launch { app.clipboardHistoryManager.deleteEntry(entry.id) } },
                            modifier = Modifier.size(30.dp)
                        ) {
                            Icon(Icons.Default.Delete, "Delete", tint = theme.specialKeyText(), modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickThemesPanel(
    activeTheme: KeyboardThemeConfig,
    allThemes: List<KeyboardThemeConfig>,
    app: NovaKeyApplication,
    controller: KeyboardController
) {
    val scope = rememberCoroutineScope()
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { controller.togglePanel(KeyboardPanel.KEYS) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = activeTheme.keyText(), modifier = Modifier.size(18.dp))
            }
            Text("Quick Theme Switcher", color = activeTheme.keyText(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            Spacer(Modifier.weight(1f))
            Text(
                "Studio →",
                color = activeTheme.accent(),
                fontSize = 11.sp,
                modifier = Modifier
                    .clickable { controller.openAppSettings() }
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(allThemes, key = { it.id }) { t ->
                val isSelected = t.id == activeTheme.id
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(t.bgStart())
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) activeTheme.accent() else t.border(),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable {
                            scope.launch { app.themeRepository.applyTheme(t.id) }
                        }
                        .padding(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(t.keyBg()))
                            Box(Modifier.size(12.dp).clip(CircleShape).background(t.accent()))
                        }
                        if (isSelected) {
                            Icon(Icons.Default.Check, null, tint = activeTheme.accent(), modifier = Modifier.size(14.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = t.name,
                        color = t.keyText(),
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun MoreToolsPanel(
    state: KeyboardState,
    theme: KeyboardThemeConfig,
    settings: KeyboardSettings,
    app: NovaKeyApplication,
    controller: KeyboardController
) {
    val scope = rememberCoroutineScope()
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = { controller.togglePanel(KeyboardPanel.KEYS) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = theme.keyText(), modifier = Modifier.size(18.dp))
            }
            Text("Power Tools", color = theme.keyText(), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolActionTile("◀ Cursor", theme, Modifier.weight(1f)) { controller.moveCursorLeft() }
            ToolActionTile("Cursor ▶", theme, Modifier.weight(1f)) { controller.moveCursorRight() }
            ToolActionTile("Undo", theme, Modifier.weight(1f)) { controller.performUndo() }
            ToolActionTile("Redo", theme, Modifier.weight(1f)) { controller.performRedo() }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolActionTile("Calculator", theme, Modifier.weight(1f)) {
                controller.togglePanel(KeyboardPanel.CALCULATOR)
            }
            ToolActionTile("Numpad 123", theme, Modifier.weight(1f)) {
                controller.switchToNumpad()
            }
            ToolActionTile(
                label = if (state.topStripMode == TopStripMode.NUMBERS) "Num Row: ON" else "Num Row: OFF",
                theme = theme,
                modifier = Modifier.weight(1f)
            ) {
                controller.toggleNumberRow()
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToolActionTile("Zawgyi → Unicode", theme, Modifier.weight(1f)) {
                controller.convertTextBeforeCursorZawgyiToUnicode()
            }
            ToolActionTile(
                label = "Hand: ${settings.oneHandedMode.label}",
                theme = theme,
                modifier = Modifier.weight(1f)
            ) {
                val modes = OneHandedMode.entries
                val next = modes[(modes.indexOf(settings.oneHandedMode) + 1) % modes.size]
                scope.launch {
                    app.preferencesRepository.updateSettings {
                        it.copy(
                            oneHandedMode = next,
                            keyboardWidthScale = if (next == OneHandedMode.OFF) 1.0f else 0.85f
                        )
                    }
                }
            }
            ToolActionTile("NOVAKEY App", theme, Modifier.weight(1f)) {
                controller.openAppSettings()
            }
        }
    }
}

@Composable
private fun ToolActionTile(
    label: String,
    theme: KeyboardThemeConfig,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = theme.keyBg(),
        shape = RoundedCornerShape(10.dp),
        modifier = modifier
            .height(44.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 6.dp)) {
            Text(label, color = theme.keyText(), fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
