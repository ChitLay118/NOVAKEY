package com.novanex.novakey.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CustomEmoteDao {
    @Query("SELECT * FROM custom_emotes ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomEmoteEntity>>

    @Query("SELECT * FROM custom_emotes WHERE isFavorite = 1 ORDER BY lastUsedAt DESC")
    fun observeFavorites(): Flow<List<CustomEmoteEntity>>

    @Query("SELECT * FROM custom_emotes WHERE lastUsedAt > 0 ORDER BY lastUsedAt DESC LIMIT 20")
    fun observeRecent(): Flow<List<CustomEmoteEntity>>

    @Query("SELECT * FROM custom_emotes")
    suspend fun getAllSnapshot(): List<CustomEmoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: CustomEmoteEntity): Long

    @Update
    suspend fun update(entity: CustomEmoteEntity)

    @Query("DELETE FROM custom_emotes WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE custom_emotes SET useCount = useCount + 1, lastUsedAt = :timestamp WHERE id = :id")
    suspend fun markUsed(id: Long, timestamp: Long = System.currentTimeMillis())
}

@Dao
interface ClipboardDao {
    @Query("SELECT * FROM clipboard_entries ORDER BY isPinned DESC, createdAt DESC LIMIT 50")
    fun observeAll(): Flow<List<ClipboardEntryEntity>>

    @Query("SELECT * FROM clipboard_entries WHERE text = :text LIMIT 1")
    suspend fun findByText(text: String): ClipboardEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: ClipboardEntryEntity)

    @Query("UPDATE clipboard_entries SET isPinned = :pinned WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean)

    @Query("DELETE FROM clipboard_entries WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM clipboard_entries WHERE isPinned = 0")
    suspend fun clearUnpinned()

    @Query("DELETE FROM clipboard_entries")
    suspend fun clearAll()
}

@Dao
interface PersonalWordDao {
    @Query("SELECT * FROM personal_words ORDER BY isUserShortcut DESC, frequency DESC, updatedAt DESC")
    fun observeAll(): Flow<List<PersonalWordEntity>>

    @Query("SELECT * FROM personal_words")
    suspend fun getAllSnapshot(): List<PersonalWordEntity>

    @Query("SELECT * FROM personal_words WHERE word = :word AND language = :language AND isUserShortcut = 0 LIMIT 1")
    suspend fun findWord(word: String, language: String): PersonalWordEntity?

    @Query("SELECT * FROM personal_words WHERE shortcut = :shortcut AND isUserShortcut = 1 LIMIT 1")
    suspend fun findShortcut(shortcut: String): PersonalWordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: PersonalWordEntity)

    @Update
    suspend fun update(entity: PersonalWordEntity)

    @Query("DELETE FROM personal_words WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CustomThemeDao {
    @Query("SELECT * FROM custom_themes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CustomThemeEntity>>

    @Query("SELECT * FROM custom_themes WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CustomThemeEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CustomThemeEntity)

    @Query("DELETE FROM custom_themes WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface EmojiStatDao {
    @Query("SELECT * FROM emoji_stats ORDER BY lastUsedAt DESC")
    fun observeAll(): Flow<List<EmojiStatEntity>>

    @Query("SELECT * FROM emoji_stats WHERE emoji = :emoji LIMIT 1")
    suspend fun get(emoji: String): EmojiStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stat: EmojiStatEntity)
}

@Dao
interface SavedGifDao {
    @Query("SELECT * FROM saved_gifs ORDER BY lastUsedAt DESC")
    fun observeAll(): Flow<List<SavedGifEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(gif: SavedGifEntity)

    @Query("DELETE FROM saved_gifs WHERE id = :id")
    suspend fun deleteById(id: String)
}
