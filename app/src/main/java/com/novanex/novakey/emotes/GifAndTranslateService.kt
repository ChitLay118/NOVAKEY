package com.novanex.novakey.emotes

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.novanex.novakey.data.local.SavedGifDao
import com.novanex.novakey.data.local.SavedGifEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class OnlineGifResult(
    val id: String,
    val title: String,
    val previewUrl: String,
    val gifUrl: String
)

sealed class GifSearchState {
    data object OfflineDisabled : GifSearchState()
    data object ApiKeyRequired : GifSearchState()
    data object NoNetwork : GifSearchState()
    data class Success(val items: List<OnlineGifResult>) : GifSearchState()
    data class Error(val message: String) : GifSearchState()
}

sealed class TranslationResult {
    data class Success(
        val translatedText: String,
        val sourceLabel: String,
        val isOnlineEngine: Boolean
    ) : TranslationResult()
    data class RequiresInternet(val message: String) : TranslationResult()
    data class Error(val message: String) : TranslationResult()
}

class GifAndTranslateService(
    private val context: Context,
    private val savedGifDao: SavedGifDao
) {
    val savedGifsFlow: Flow<List<SavedGifEntity>> = savedGifDao.observeAll()

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    fun isNetworkAvailable(): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    suspend fun toggleGifFavorite(gif: SavedGifEntity) {
        savedGifDao.upsert(gif.copy(isFavorite = !gif.isFavorite))
    }

    suspend fun saveLocalGif(title: String, filePath: String, mimeType: String = "image/gif") {
        savedGifDao.upsert(
            SavedGifEntity(
                id = "gif_${System.currentTimeMillis()}",
                title = title,
                filePath = filePath,
                mimeType = mimeType,
                lastUsedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun markGifUsed(gif: SavedGifEntity) {
        savedGifDao.upsert(gif.copy(useCount = gif.useCount + 1, lastUsedAt = System.currentTimeMillis()))
    }

    suspend fun searchOnlineGifs(
        query: String,
        onlineEnabled: Boolean,
        giphyApiKey: String
    ): GifSearchState = withContext(Dispatchers.IO) {
        if (!onlineEnabled) return@withContext GifSearchState.OfflineDisabled
        if (giphyApiKey.isBlank()) return@withContext GifSearchState.ApiKeyRequired
        if (!isNetworkAvailable()) return@withContext GifSearchState.NoNetwork
        if (query.isBlank()) return@withContext GifSearchState.Success(emptyList())

        runCatching {
            val q = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://api.giphy.com/v1/gifs/search?api_key=${giphyApiKey.trim()}&q=$q&limit=18&rating=pg"
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext GifSearchState.Error("GIF provider returned HTTP ${resp.code}")
                }
                val body = resp.body?.string().orEmpty()
                val data = JSONObject(body).optJSONArray("data")
                val list = mutableListOf<OnlineGifResult>()
                if (data != null) {
                    for (i in 0 until data.length()) {
                        val obj = data.getJSONObject(i)
                        val images = obj.getJSONObject("images")
                        val preview = images.optJSONObject("fixed_width_small")?.optString("url").orEmpty()
                        val full = images.optJSONObject("fixed_height")?.optString("url").orEmpty()
                        if (full.isNotEmpty()) {
                            list.add(
                                OnlineGifResult(
                                    id = obj.optString("id"),
                                    title = obj.optString("title", "GIF"),
                                    previewUrl = preview.ifEmpty { full },
                                    gifUrl = full
                                )
                            )
                        }
                    }
                }
                GifSearchState.Success(list)
            }
        }.getOrElse {
            GifSearchState.Error(it.localizedMessage ?: "Network error while searching GIFs")
        }
    }

    suspend fun translate(
        text: String,
        sourceLangCode: String,
        targetLangCode: String,
        onlineTranslateEnabled: Boolean
    ): TranslationResult = withContext(Dispatchers.IO) {
        val clean = text.trim()
        if (clean.isEmpty()) return@withContext TranslationResult.Error("Enter text to translate")

        // 1. Check built-in offline Myanmar <-> English phrasebook first
        val offlineHit = lookupOfflinePhrasebook(clean, sourceLangCode, targetLangCode)
        if (offlineHit != null) {
            return@withContext TranslationResult.Success(
                translatedText = offlineHit,
                sourceLabel = "Offline Phrasebook",
                isOnlineEngine = false
            )
        }

        // 2. Arbitrary sentence translation requires explicit Online mode + internet
        if (!onlineTranslateEnabled) {
            return@withContext TranslationResult.RequiresInternet(
                "No offline translation match for this phrase. Enable 'Online Translation' in Settings (requires internet) for full sentence translation."
            )
        }

        if (!isNetworkAvailable()) {
            return@withContext TranslationResult.RequiresInternet(
                "Internet connection required for online translation of custom sentences."
            )
        }

        runCatching {
            val encoded = URLEncoder.encode(clean, "UTF-8")
            val langPair = "$sourceLangCode|$targetLangCode"
            val url = "https://api.mymemory.translated.net/get?q=$encoded&langpair=$langPair"
            val req = Request.Builder().url(url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext TranslationResult.Error("Translation service HTTP ${resp.code}")
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val translated = json.optJSONObject("responseData")?.optString("translatedText").orEmpty()
                if (translated.isBlank()) {
                    TranslationResult.Error("No translation returned.")
                } else {
                    TranslationResult.Success(
                        translatedText = translated,
                        sourceLabel = "Online Translator",
                        isOnlineEngine = true
                    )
                }
            }
        }.getOrElse {
            TranslationResult.Error(it.localizedMessage ?: "Translation request failed")
        }
    }

    private fun lookupOfflinePhrasebook(text: String, src: String, dst: String): String? {
        val key = text.lowercase().trim()
        if (src == "en" && dst == "my") {
            return enToMyPhrasebook[key]
        }
        if (src == "my" && dst == "en") {
            return enToMyPhrasebook.entries.firstOrNull { it.value == text.trim() }?.key?.replaceFirstChar { it.uppercaseChar() }
        }
        return null
    }

    companion object {
        val supportedLanguages = listOf(
            "my" to "Myanmar (မြန်မာ)",
            "en" to "English",
            "th" to "Thai (ไทย)",
            "ja" to "Japanese (日本語)",
            "ko" to "Korean (한국어)",
            "zh" to "Chinese (中文)",
            "fr" to "French (Français)",
            "es" to "Spanish (Español)"
        )

        private val enToMyPhrasebook = mapOf(
            "hello" to "မင်္ဂလာပါ",
            "hi" to "မင်္ဂလာပါ",
            "good morning" to "မင်္ဂလာနံနက်ခင်းပါ",
            "good night" to "ကောင်းသောညပါ",
            "thank you" to "ကျေးဇူးတင်ပါတယ်",
            "thanks" to "ကျေးဇူးပါ",
            "how are you" to "နေကောင်းလား",
            "i am fine" to "နေကောင်းပါတယ်",
            "yes" to "ဟုတ်ကဲ့",
            "no" to "မဟုတ်ပါဘူး",
            "sorry" to "တောင်းပန်ပါတယ်",
            "excuse me" to "ခွင့်ပြုပါ",
            "i love you" to "ချစ်တယ်",
            "welcome" to "ကြိုဆိုပါတယ်",
            "goodbye" to "သွားတော့မယ်",
            "see you later" to "နောက်မှတွေ့မယ်",
            "have you eaten" to "စားပြီးပြီလား",
            "delicious" to "အရမ်းကောင်းတယ်",
            "where are you" to "ဘယ်မှာလဲ",
            "what is your name" to "နာမည်ဘယ်လိုခေါ်လဲ",
            "ok" to "အိုကေ",
            "help" to "ကူညီပါ",
            "friend" to "သူငယ်ချင်း",
            "family" to "မိသားစု",
            "myanmar" to "မြန်မာ"
        )
    }
}
