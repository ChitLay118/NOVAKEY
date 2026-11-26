package com.novanex.novakey.voiceai

import com.squareup.moshi.JsonReader
import okio.Buffer
import java.io.File

/**
 * Character vocabulary loaded from `sar.json` (`blankId` and `id2char`).
 */
class NaraVocab(
    val blankId: Int,
    val idToChar: Array<String>
) {
    val vocabSize: Int get() = idToChar.size

    fun charForId(id: Int): String = if (id in idToChar.indices) idToChar[id] else ""

    companion object {
        fun fromFile(file: File): NaraVocab = fromJson(file.readText(Charsets.UTF_8))

        fun fromJson(rawJson: String): NaraVocab {
            var blankId = 0
            val idMap = HashMap<Int, String>(2048)
            var maxId = 0

            val reader = JsonReader.of(Buffer().writeUtf8(rawJson))
            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "blankId" -> {
                        if (reader.peek() == JsonReader.Token.NUMBER) {
                            blankId = reader.nextInt()
                        } else {
                            reader.skipValue()
                        }
                    }
                    "id2char" -> {
                        reader.beginObject()
                        while (reader.hasNext()) {
                            val key = reader.nextName()
                            val value = when (reader.peek()) {
                                JsonReader.Token.STRING -> reader.nextString()
                                else -> {
                                    reader.skipValue()
                                    ""
                                }
                            }
                            val id = key.toIntOrNull()
                            if (id != null && id >= 0) {
                                idMap[id] = value
                                if (id > maxId) maxId = id
                            }
                        }
                        reader.endObject()
                    }
                    else -> reader.skipValue()
                }
            }
            reader.endObject()

            val dense = Array(maxId + 1) { idx -> idMap[idx].orEmpty() }
            return NaraVocab(blankId = blankId, idToChar = dense)
        }
    }
}
