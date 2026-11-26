package com.novanex.novakey.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CustomEmoteEntity::class,
        ClipboardEntryEntity::class,
        PersonalWordEntity::class,
        CustomThemeEntity::class,
        EmojiStatEntity::class,
        SavedGifEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NovaKeyDatabase : RoomDatabase() {
    abstract fun customEmoteDao(): CustomEmoteDao
    abstract fun clipboardDao(): ClipboardDao
    abstract fun personalWordDao(): PersonalWordDao
    abstract fun customThemeDao(): CustomThemeDao
    abstract fun emojiStatDao(): EmojiStatDao
    abstract fun savedGifDao(): SavedGifDao

    companion object {
        @Volatile
        private var INSTANCE: NovaKeyDatabase? = null

        fun getInstance(context: Context): NovaKeyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NovaKeyDatabase::class.java,
                    "novakey_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
