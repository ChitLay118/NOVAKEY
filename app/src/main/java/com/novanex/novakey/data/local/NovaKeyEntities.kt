package com.novanex.novakey.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "custom_emotes")
data class CustomEmoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val category: String,
    val filePath: String,
    val mimeType: String,
    val isSticker: Boolean = false,
    val isFavorite: Boolean = false,
    val useCount: Int = 0,
    val lastUsedAt: Long = 0L,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "clipboard_entries")
data class ClipboardEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val text: String,
    val isPinned: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "personal_words")
data class PersonalWordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val word: String,
    val language: String,
    val shortcut: String = "",
    val isUserShortcut: Boolean = false,
    val frequency: Int = 1,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "custom_themes")
data class CustomThemeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val jsonConfig: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "emoji_stats")
data class EmojiStatEntity(
    @PrimaryKey val emoji: String,
    val useCount: Int = 0,
    val lastUsedAt: Long = 0L,
    val isFavorite: Boolean = false,
    val preferredSkinTone: String = ""
)

@Entity(tableName = "saved_gifs")
data class SavedGifEntity(
    @PrimaryKey val id: String,
    val title: String,
    val filePath: String,
    val remoteUrl: String = "",
    val mimeType: String = "image/gif",
    val isFavorite: Boolean = false,
    val useCount: Int = 0,
    val lastUsedAt: Long = 0L
)
