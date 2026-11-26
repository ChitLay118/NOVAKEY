package com.novanex.novakey.typing

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import com.novanex.novakey.data.local.ClipboardDao
import com.novanex.novakey.data.local.ClipboardEntryEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * Privacy-safe Clipboard History Manager.
 * Never records clips marked sensitive (passwords/OTP) or while a password field is focused.
 */
class ClipboardHistoryManager(
    context: Context,
    private val clipboardDao: ClipboardDao
) {
    private val appContext = context.applicationContext
    private val systemClipboard = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    var isEnabled: Boolean = true

    @Volatile
    var isSensitiveContext: Boolean = false

    val entriesFlow: Flow<List<ClipboardEntryEntity>> = clipboardDao.observeAll()

    private val listener = ClipboardManager.OnPrimaryClipChangedListener {
        if (!isEnabled || isSensitiveContext) return@OnPrimaryClipChangedListener
        val clip = systemClipboard?.primaryClip ?: return@OnPrimaryClipChangedListener
        val desc = clip.description ?: return@OnPrimaryClipChangedListener

        // Android 13+ sensitive content check (passwords, credit cards, etc.)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (desc.extras?.getBoolean(ClipDescription.EXTRA_IS_SENSITIVE, false) == true) {
                return@OnPrimaryClipChangedListener
            }
        }

        if (clip.itemCount > 0) {
            val text = clip.getItemAt(0).coerceToText(appContext)?.toString()?.trim()
            if (!text.isNullOrEmpty() && text.length <= 2000) {
                scope.launch {
                    val existing = clipboardDao.findByText(text)
                    if (existing != null) {
                        clipboardDao.insert(existing.copy(createdAt = System.currentTimeMillis()))
                    } else {
                        clipboardDao.insert(ClipboardEntryEntity(text = text))
                    }
                }
            }
        }
    }

    fun startListening() {
        runCatching {
            systemClipboard?.addPrimaryClipChangedListener(listener)
        }
    }

    fun stopListening() {
        runCatching {
            systemClipboard?.removePrimaryClipChangedListener(listener)
        }
    }

    fun copyToSystemClipboard(text: String, isSensitive: Boolean = false) {
        val clip = android.content.ClipData.newPlainText("NOVAKEY", text)
        if (isSensitive && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            clip.description.extras = android.os.PersistableBundle().apply {
                putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
            }
        }
        systemClipboard?.setPrimaryClip(clip)
    }

    suspend fun togglePin(entry: ClipboardEntryEntity) =
        clipboardDao.setPinned(entry.id, !entry.isPinned)

    suspend fun deleteEntry(id: Long) = clipboardDao.deleteById(id)

    suspend fun clearHistory(keepPinned: Boolean = true) {
        if (keepPinned) clipboardDao.clearUnpinned() else clipboardDao.clearAll()
    }

    suspend fun saveManualClip(text: String) {
        if (!isEnabled || isSensitiveContext || text.isBlank()) return
        clipboardDao.insert(ClipboardEntryEntity(text = text))
    }
}
