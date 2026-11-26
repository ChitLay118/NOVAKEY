package com.novanex.novakey.emotes

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Build
import android.util.Base64
import com.novanex.novakey.data.local.CustomEmoteDao
import com.novanex.novakey.data.local.CustomEmoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class CustomEmoteManager(
    private val context: Context,
    private val dao: CustomEmoteDao
) {
    val allEmotesFlow: Flow<List<CustomEmoteEntity>> = dao.observeAll()
    val favoritesFlow: Flow<List<CustomEmoteEntity>> = dao.observeFavorites()
    val recentFlow: Flow<List<CustomEmoteEntity>> = dao.observeRecent()

    private val emotesDir: File
        get() = File(context.filesDir, "emotes").apply { if (!exists()) mkdirs() }

    private val stickersDir: File
        get() = File(context.filesDir, "stickers").apply { if (!exists()) mkdirs() }

    private val backgroundsDir: File
        get() = File(context.filesDir, "backgrounds").apply { if (!exists()) mkdirs() }

    /**
     * Imports an image URI (PNG, WebP, JPG), crops to normalized `cropRect`, resizes to `targetSizePx`,
     * preserves alpha transparency for PNG/WebP, saves locally, and inserts into Room.
     */
    suspend fun importImage(
        uri: Uri,
        name: String,
        category: String,
        isSticker: Boolean = false,
        cropRect: RectF = RectF(0f, 0f, 1f, 1f),
        targetSizePx: Int = 256,
        preserveAlphaFormat: Boolean = true
    ): CustomEmoteEntity? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri)?.lowercase().orEmpty()
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream)
        } ?: return@withContext null

        val safeCrop = Rect(
            (cropRect.left.coerceIn(0f, 0.95f) * decoded.width).toInt(),
            (cropRect.top.coerceIn(0f, 0.95f) * decoded.height).toInt(),
            (cropRect.right.coerceIn(0.05f, 1f) * decoded.width).toInt().coerceAtLeast(1),
            (cropRect.bottom.coerceIn(0.05f, 1f) * decoded.height).toInt().coerceAtLeast(1)
        )
        val cropW = (safeCrop.width()).coerceAtLeast(1)
        val cropH = (safeCrop.height()).coerceAtLeast(1)

        val cropped = Bitmap.createBitmap(decoded, safeCrop.left, safeCrop.top, cropW, cropH)
        if (cropped != decoded) decoded.recycle()

        val size = targetSizePx.coerceIn(96, 512)
        val scaled = Bitmap.createScaledBitmap(cropped, size, size, true)
        if (scaled != cropped) cropped.recycle()

        val useWebP = rawMime.contains("webp")
        val usePng = preserveAlphaFormat || rawMime.contains("png") || scaled.hasAlpha()
        val ext = when {
            useWebP -> "webp"
            usePng -> "png"
            else -> "jpg"
        }
        val mime = when (ext) {
            "webp" -> "image/webp"
            "png" -> "image/png"
            else -> "image/jpeg"
        }

        val targetDir = if (isSticker) stickersDir else emotesDir
        val file = File(targetDir, "${if (isSticker) "stk" else "emt"}_${UUID.randomUUID().toString().take(8)}.$ext")
        FileOutputStream(file).use { out ->
            when (ext) {
                "webp" -> {
                    @Suppress("DEPRECATION")
                    val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        Bitmap.CompressFormat.WEBP_LOSSLESS
                    } else {
                        Bitmap.CompressFormat.WEBP
                    }
                    scaled.compress(format, 95, out)
                }
                "png" -> scaled.compress(Bitmap.CompressFormat.PNG, 100, out)
                else -> scaled.compress(Bitmap.CompressFormat.JPEG, 92, out)
            }
        }
        scaled.recycle()

        val entity = CustomEmoteEntity(
            name = name.ifBlank { "Emote" },
            category = category.ifBlank { if (isSticker) "Stickers" else "Custom" },
            filePath = file.absolutePath,
            mimeType = mime,
            isSticker = isSticker
        )
        val insertedId = dao.insert(entity)
        entity.copy(id = insertedId)
    }

    /**
     * Copies a selected gallery image to internal backgrounds storage so it persists independently
     * of temporary photo picker URI permissions.
     */
    suspend fun saveBackgroundPhoto(uri: Uri): String? = withContext(Dispatchers.IO) {
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeStream(stream, null, opts)
            val maxDim = maxOf(opts.outWidth, opts.outHeight)
            val sample = if (maxDim > 1440) (maxDim / 1440).coerceAtLeast(1) else 1
            context.contentResolver.openInputStream(uri)?.use { s2 ->
                BitmapFactory.decodeStream(s2, null, BitmapFactory.Options().apply { inSampleSize = sample })
            }
        } ?: return@withContext null

        val outFile = File(backgroundsDir, "bg_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { out ->
            decoded.compress(Bitmap.CompressFormat.JPEG, 90, out)
        }
        decoded.recycle()
        outFile.absolutePath
    }

    suspend fun updateEmote(entity: CustomEmoteEntity) = dao.update(entity)

    suspend fun toggleFavorite(entity: CustomEmoteEntity) =
        dao.update(entity.copy(isFavorite = !entity.isFavorite))

    suspend fun markUsed(id: Long) = dao.markUsed(id)

    suspend fun deleteEmote(entity: CustomEmoteEntity) = withContext(Dispatchers.IO) {
        runCatching { File(entity.filePath).delete() }
        dao.deleteById(entity.id)
    }

    /**
     * Exports all custom emotes/stickers (with base64 image payloads) as a portable JSON backup.
     */
    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val all = dao.getAllSnapshot()
        val arr = JSONArray()
        for (item in all) {
            val file = File(item.filePath)
            if (!file.exists()) continue
            val bytes = file.readBytes()
            val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
            arr.put(JSONObject().apply {
                put("name", item.name)
                put("category", item.category)
                put("mimeType", item.mimeType)
                put("isSticker", item.isSticker)
                put("isFavorite", item.isFavorite)
                put("data", encoded)
            })
        }
        JSONObject().apply {
            put("format", "novakey_emotes_v1")
            put("count", arr.length())
            put("items", arr)
        }.toString()
    }

    /**
     * Imports a previously exported JSON backup into local storage & Room.
     */
    suspend fun importBackupJson(json: String): Int = withContext(Dispatchers.IO) {
        val root = JSONObject(json)
        val arr = root.optJSONArray("items") ?: return@withContext 0
        var imported = 0
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            val name = obj.optString("name", "Emote")
            val category = obj.optString("category", "Imported")
            val mime = obj.optString("mimeType", "image/png")
            val isSticker = obj.optBoolean("isSticker", false)
            val isFav = obj.optBoolean("isFavorite", false)
            val data = obj.optString("data", "")
            if (data.isBlank()) continue
            val bytes = Base64.decode(data, Base64.DEFAULT)
            val ext = when {
                mime.contains("webp") -> "webp"
                mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                else -> "png"
            }
            val dir = if (isSticker) stickersDir else emotesDir
            val file = File(dir, "imp_${UUID.randomUUID().toString().take(8)}.$ext")
            file.writeBytes(bytes)
            dao.insert(
                CustomEmoteEntity(
                    name = name,
                    category = category,
                    filePath = file.absolutePath,
                    mimeType = mime,
                    isSticker = isSticker,
                    isFavorite = isFav
                )
            )
            imported++
        }
        imported
    }

    /**
     * Generates a clean set of starter Myanmar & NOVANEX PNG stickers with transparent backgrounds
     * on first launch so the sticker tray works offline out of the box.
     */
    suspend fun ensureStarterStickersSeeded() = withContext(Dispatchers.IO) {
        if (dao.getAllSnapshot().isNotEmpty()) return@withContext
        val starters = listOf(
            Triple("Mingalaba", "Myanmar", 0xFF0E7490.toInt() to "မင်္ဂလာပါ"),
            Triple("Kyayzu", "Myanmar", 0xFF7C3AED.toInt() to "ကျေးဇူး"),
            Triple("Chit Tal", "Reactions", 0xFFE11D48.toInt() to "ချစ်တယ် ❤️"),
            Triple("OK Na", "Reactions", 0xFF059669.toInt() to "OK နော် ✨")
        )
        for ((name, category, style) in starters) {
            val (bgColor, label) = style
            val bmp = Bitmap.createBitmap(256, 256, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
            canvas.drawRoundRect(RectF(12f, 44f, 244f, 212f), 44f, 44f, bgPaint)

            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = 0x55FFFFFF
                this.style = Paint.Style.STROKE
                strokeWidth = 5f
            }
            canvas.drawRoundRect(RectF(14f, 46f, 242f, 210f), 42f, 42f, borderPaint)

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                textAlign = Paint.Align.CENTER
                textSize = 36f
                isFakeBoldText = true
            }
            val textY = 128f - (textPaint.descent() + textPaint.ascent()) / 2f
            canvas.drawText(label, 128f, textY, textPaint)

            val file = File(stickersDir, "starter_${name.lowercase().replace(" ", "_")}.png")
            FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()

            dao.insert(
                CustomEmoteEntity(
                    name = name,
                    category = category,
                    filePath = file.absolutePath,
                    mimeType = "image/png",
                    isSticker = true
                )
            )
        }
    }
}
