package com.novanex.novakey.emotes

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.core.content.FileProvider
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import java.io.File

/**
 * Handles Android Rich Content insertion via InputConnectionCompat.commitContent
 * and provides safe clipboard/share fallbacks when the host editor does not accept images.
 */
object RichContentHelper {

    sealed class InsertOutcome {
        data object CommittedDirectly : InsertOutcome()
        data class FallbackCopiedAndShareReady(val uri: Uri, val mimeType: String, val reason: String) : InsertOutcome()
        data class Failed(val message: String) : InsertOutcome()
    }

    fun getSupportedImageMimeTypes(editorInfo: EditorInfo?): Array<String> {
        if (editorInfo == null) return emptyArray()
        return EditorInfoCompat.getContentMimeTypes(editorInfo)
    }

    fun isMimeSupported(editorInfo: EditorInfo?, mimeType: String): Boolean {
        val supported = getSupportedImageMimeTypes(editorInfo)
        return supported.any { ClipDescription.compareMimeTypes(it, mimeType) || ClipDescription.compareMimeTypes(it, "image/*") }
    }

    fun commitOrFallback(
        context: Context,
        inputConnection: InputConnection?,
        editorInfo: EditorInfo?,
        filePath: String,
        mimeType: String,
        description: String
    ): InsertOutcome {
        val file = File(filePath)
        if (!file.exists()) {
            return InsertOutcome.Failed("Image file not found on device.")
        }

        val authority = "${context.packageName}.fileprovider"
        val contentUri = runCatching {
            FileProvider.getUriForFile(context, authority, file)
        }.getOrElse {
            return InsertOutcome.Failed("Could not prepare image URI: ${it.localizedMessage}")
        }

        if (inputConnection != null && editorInfo != null && isMimeSupported(editorInfo, mimeType)) {
            // Never call commitContent while composing text
            inputConnection.finishComposingText()

            val infoCompat = InputContentInfoCompat(
                contentUri,
                ClipDescription(description, arrayOf(mimeType)),
                null
            )
            var flags = 0
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N_MR1) {
                flags = flags or InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION
            } else {
                val targetPkg = editorInfo.packageName
                if (!targetPkg.isNullOrBlank()) {
                    runCatching {
                        context.grantUriPermission(targetPkg, contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
            }
            val ok = runCatching {
                InputConnectionCompat.commitContent(inputConnection, editorInfo, infoCompat, flags, null)
            }.getOrDefault(false)

            if (ok) {
                return InsertOutcome.CommittedDirectly
            }
        }

        // Practical fallback: copy image URI to system clipboard so user can paste in apps that support paste,
        // and offer direct share sheet launch!
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = ClipData.newUri(context.contentResolver, description, contentUri)
            clipboard?.setPrimaryClip(clip)
        }

        val appName = editorInfo?.packageName ?: "this app"
        return InsertOutcome.FallbackCopiedAndShareReady(
            uri = contentUri,
            mimeType = mimeType,
            reason = "$appName doesn't accept direct keyboard images — copied to clipboard & ready to share."
        )
    }

    fun launchShareIntent(context: Context, uri: Uri, mimeType: String, title: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(shareIntent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }
}
