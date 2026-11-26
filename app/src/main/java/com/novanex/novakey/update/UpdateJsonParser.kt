package com.novanex.novakey.update

import com.squareup.moshi.JsonDataException
import com.squareup.moshi.JsonEncodingException
import com.squareup.moshi.JsonReader
import okio.Buffer
import java.io.EOFException
import java.net.URI

/**
 * Safely parses and validates the remote NOVAKEY update JSON manifest using Moshi's JsonReader
 * (100% pure JVM & Android compatible).
 * Enforces HTTPS download URLs, strict package identity, integer latest_version_code,
 * boolean force_update, and optional 64-hex SHA-256 format validation.
 */
object UpdateJsonParser {

    private val SHA256_REGEX = Regex("^[0-9a-fA-F]{64}$")

    fun parse(rawJson: String): UpdateParseResult {
        if (rawJson.isBlank()) {
            return UpdateParseResult.Invalid("Empty update response.")
        }

        val reader = JsonReader.of(Buffer().writeUtf8(rawJson.trim()))
        return try {
            if (reader.peek() != JsonReader.Token.BEGIN_OBJECT) {
                return UpdateParseResult.Invalid("Update manifest must be a JSON object.")
            }

            var appName: String? = null
            var packageName: String? = null
            var latestVersion: String? = null
            var latestVersionCode: Long? = null
            var hasVersionCode = false
            var downloadUrl: String? = null
            var forceUpdate: Boolean? = null
            var hasForceUpdate = false
            var updateTitle: String? = null
            var updateMessage: String? = null
            var releaseNotes: List<String>? = null
            var rawSha256: String? = null
            var telegramContactRaw: String? = null
            var telegramChannelRaw: String? = null

            reader.beginObject()
            while (reader.hasNext()) {
                when (reader.nextName()) {
                    "app_name" -> appName = reader.readNonBlankStringOrNull()
                    "package_name" -> packageName = reader.readNonBlankStringOrNull()
                    "latest_version" -> latestVersion = reader.readNonBlankStringOrNull()
                    "latest_version_code" -> {
                        hasVersionCode = true
                        latestVersionCode = when (reader.peek()) {
                            JsonReader.Token.NUMBER -> reader.nextString().trim().toLongOrNull()
                            else -> {
                                reader.skipValue()
                                return UpdateParseResult.Invalid("latest_version_code must be an integer")
                            }
                        } ?: return UpdateParseResult.Invalid("Invalid latest_version_code value")
                    }
                    "download_url" -> downloadUrl = reader.readNonBlankStringOrNull()
                    "force_update" -> {
                        hasForceUpdate = true
                        if (reader.peek() == JsonReader.Token.BOOLEAN) {
                            forceUpdate = reader.nextBoolean()
                        } else {
                            reader.skipValue()
                            return UpdateParseResult.Invalid("Missing or invalid boolean field: force_update")
                        }
                    }
                    "update_title" -> updateTitle = reader.readNonBlankStringOrNull()
                    "update_message" -> updateMessage = reader.readNonBlankStringOrNull()
                    "release_notes" -> {
                        if (reader.peek() == JsonReader.Token.BEGIN_ARRAY) {
                            val list = mutableListOf<String>()
                            reader.beginArray()
                            while (reader.hasNext()) {
                                if (reader.peek() == JsonReader.Token.STRING) {
                                    val entry = reader.nextString().trim()
                                    if (entry.isNotEmpty()) list.add(entry)
                                } else {
                                    reader.skipValue()
                                }
                            }
                            reader.endArray()
                            releaseNotes = list
                        } else {
                            reader.skipValue()
                            return UpdateParseResult.Invalid("Missing required array: release_notes")
                        }
                    }
                    "apk_sha256" -> rawSha256 = reader.readNonBlankStringOrNull()
                    "telegram_contact" -> telegramContactRaw = reader.readNonBlankStringOrNull()
                    "telegram_channel" -> telegramChannelRaw = reader.readNonBlankStringOrNull()
                    else -> reader.skipValue()
                }
            }
            reader.endObject()

            if (reader.peek() != JsonReader.Token.END_DOCUMENT) {
                return UpdateParseResult.Invalid("Unexpected trailing JSON content.")
            }

            val validAppName = appName
                ?: return UpdateParseResult.Invalid("Missing required field: app_name")
            val validPkg = packageName
                ?: return UpdateParseResult.Invalid("Missing required field: package_name")
            if (validPkg != UpdateConfig.EXPECTED_PACKAGE_NAME) {
                return UpdateParseResult.Invalid("Package mismatch in update manifest: $validPkg")
            }

            val validVersion = latestVersion
                ?: return UpdateParseResult.Invalid("Missing required field: latest_version")
            if (!hasVersionCode || latestVersionCode == null) {
                return UpdateParseResult.Invalid("Missing required field: latest_version_code")
            }
            if (latestVersionCode <= 0L) {
                return UpdateParseResult.Invalid("latest_version_code must be positive")
            }

            val validDownloadUrl = downloadUrl
                ?: return UpdateParseResult.Invalid("Missing required field: download_url")
            if (!isValidHttpsUrl(validDownloadUrl)) {
                return UpdateParseResult.Invalid("Invalid or insecure download_url (HTTPS required)")
            }

            if (!hasForceUpdate || forceUpdate == null) {
                return UpdateParseResult.Invalid("Missing or invalid boolean field: force_update")
            }

            val validTitle = updateTitle
                ?: return UpdateParseResult.Invalid("Missing required field: update_title")
            val validMessage = updateMessage
                ?: return UpdateParseResult.Invalid("Missing required field: update_message")
            val validNotes = releaseNotes
                ?: return UpdateParseResult.Invalid("Missing required array: release_notes")

            val normalizedSha256 = if (rawSha256 != null) {
                if (!SHA256_REGEX.matches(rawSha256)) {
                    return UpdateParseResult.Invalid("Invalid apk_sha256 format (expected 64 hex characters)")
                }
                rawSha256.lowercase()
            } else {
                null
            }

            val telegramContact = TelegramHelper.sanitizeTelegramUrl(
                raw = telegramContactRaw,
                fallback = UpdateConfig.DEFAULT_TELEGRAM_CONTACT_URL
            )
            val telegramChannel = TelegramHelper.sanitizeTelegramUrl(
                raw = telegramChannelRaw,
                fallback = UpdateConfig.DEFAULT_TELEGRAM_CHANNEL_URL
            )

            UpdateParseResult.Success(
                RemoteUpdateInfo(
                    appName = validAppName,
                    packageName = validPkg,
                    latestVersion = validVersion,
                    latestVersionCode = latestVersionCode,
                    downloadUrl = validDownloadUrl,
                    forceUpdate = forceUpdate,
                    updateTitle = validTitle,
                    updateMessage = validMessage,
                    releaseNotes = validNotes,
                    apkSha256 = normalizedSha256,
                    telegramContact = telegramContact,
                    telegramChannel = telegramChannel
                )
            )
        } catch (e: JsonEncodingException) {
            UpdateParseResult.Invalid("Malformed update JSON: ${e.localizedMessage ?: "syntax error"}")
        } catch (e: JsonDataException) {
            UpdateParseResult.Invalid("Invalid update JSON structure: ${e.localizedMessage ?: "data error"}")
        } catch (_: EOFException) {
            UpdateParseResult.Invalid("Truncated update JSON response.")
        } catch (e: Exception) {
            UpdateParseResult.Invalid("Unable to parse update manifest: ${e.localizedMessage ?: "unknown error"}")
        }
    }

    fun isValidHttpsUrl(url: String): Boolean {
        if (url.isBlank() || url.any { it.isWhitespace() }) return false
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        val host = uri.host?.lowercase() ?: return false
        return scheme == "https" && host.isNotBlank()
    }

    private fun JsonReader.readNonBlankStringOrNull(): String? {
        return when (peek()) {
            JsonReader.Token.STRING -> nextString().trim().takeIf { it.isNotEmpty() }
            JsonReader.Token.NULL -> {
                nextNull<Unit>()
                null
            }
            else -> {
                skipValue()
                null
            }
        }
    }
}
