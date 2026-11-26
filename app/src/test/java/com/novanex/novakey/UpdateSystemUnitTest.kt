package com.novanex.novakey.update

import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException

class UpdateSystemUnitTest {

    private fun validJson(
        versionCode: Long = 2,
        versionName: String = "1.2.0",
        forceUpdate: Boolean = false,
        packageName: String = "com.novanex.novakey",
        downloadUrl: String = "https://github.com/ChitLay118/NOVAKEY-android-keyboard/releases/download/v1.2.0/novakey-v1.2.0.apk",
        sha256Line: String = "",
        telegramContactLine: String = "",
        telegramChannelLine: String = ""
    ): String {
        val extras = listOf(sha256Line, telegramContactLine, telegramChannelLine)
            .filter { it.isNotBlank() }
            .joinToString(",\n  ")
        val trailingComma = if (extras.isNotEmpty()) ",\n  $extras" else ""
        return """
        {
          "app_name": "NOVAKEY",
          "package_name": "$packageName",
          "latest_version": "$versionName",
          "latest_version_code": $versionCode,
          "download_url": "$downloadUrl",
          "force_update": $forceUpdate,
          "update_title": "New Update Available",
          "update_message": "A new version of NOVAKEY is ready to download.",
          "release_notes": [
            "Improved Myanmar Bagan typing speed",
            "Updated keyboard UI and stability"
          ]$trailingComma
        }
        """.trimIndent()
    }

    @Test
    fun constantsMatchRequiredEndpointsAndPackage() {
        assertEquals(
            "https://raw.githubusercontent.com/ChitLay118/NOVAKEY-android-keyboard/refs/heads/main/novakey-update.json",
            UpdateConfig.UPDATE_JSON_URL
        )
        assertEquals("com.novanex.novakey", UpdateConfig.EXPECTED_PACKAGE_NAME)
        assertEquals("https://t.me/waiyanfelix", UpdateConfig.DEFAULT_TELEGRAM_CONTACT_URL)
        assertEquals("https://t.me/+-EuNt7sR9hdkYWJl", UpdateConfig.DEFAULT_TELEGRAM_CHANNEL_URL)
    }

    @Test
    fun parserAcceptsValidOptionalManifestWithDefaultTelegramFallbacks() {
        val result = UpdateJsonParser.parse(validJson(versionCode = 2, forceUpdate = false))
        assertTrue(result is UpdateParseResult.Success)
        val info = (result as UpdateParseResult.Success).info
        assertEquals("NOVAKEY", info.appName)
        assertEquals("com.novanex.novakey", info.packageName)
        assertEquals("1.2.0", info.latestVersion)
        assertEquals(2L, info.latestVersionCode)
        assertFalse(info.forceUpdate)
        assertEquals(2, info.releaseNotes.size)
        assertNull(info.apkSha256)
        assertEquals(UpdateConfig.DEFAULT_TELEGRAM_CONTACT_URL, info.telegramContact)
        assertEquals(UpdateConfig.DEFAULT_TELEGRAM_CHANNEL_URL, info.telegramChannel)
    }

    @Test
    fun parserAcceptsOptionalSha256AndValidCustomTelegramLinks() {
        val sha = "A".repeat(64)
        val json = validJson(
            forceUpdate = true,
            sha256Line = "\"apk_sha256\": \"$sha\"",
            telegramContactLine = "\"telegram_contact\": \"https://t.me/novanex_support\"",
            telegramChannelLine = "\"telegram_channel\": \"https://t.me/+CustomInvite123\""
        )
        val result = UpdateJsonParser.parse(json)
        assertTrue(result is UpdateParseResult.Success)
        val info = (result as UpdateParseResult.Success).info
        assertTrue(info.forceUpdate)
        assertEquals("a".repeat(64), info.apkSha256)
        assertEquals("https://t.me/novanex_support", info.telegramContact)
        assertEquals("https://t.me/+CustomInvite123", info.telegramChannel)
    }

    @Test
    fun parserFallsBackToFixedTelegramUrlsWhenRemoteTelegramUrlsInvalid() {
        val json = validJson(
            telegramContactLine = "\"telegram_contact\": \"https://evil.example.com/phish\"",
            telegramChannelLine = "\"telegram_channel\": \"http://t.me/insecure\""
        )
        val result = UpdateJsonParser.parse(json)
        assertTrue(result is UpdateParseResult.Success)
        val info = (result as UpdateParseResult.Success).info
        assertEquals(UpdateConfig.DEFAULT_TELEGRAM_CONTACT_URL, info.telegramContact)
        assertEquals(UpdateConfig.DEFAULT_TELEGRAM_CHANNEL_URL, info.telegramChannel)
    }

    @Test
    fun parserRejectsMismatchedPackageNonHttpsDownloadAndBadSha256() {
        assertTrue(UpdateJsonParser.parse(validJson(packageName = "com.other.keyboard")) is UpdateParseResult.Invalid)
        assertTrue(UpdateJsonParser.parse(validJson(downloadUrl = "http://github.com/a.apk")) is UpdateParseResult.Invalid)
        assertTrue(
            UpdateJsonParser.parse(validJson(sha256Line = "\"apk_sha256\": \"not-hex\""))
                is UpdateParseResult.Invalid
        )
        assertTrue(UpdateJsonParser.parse("{bad json") is UpdateParseResult.Invalid)
        assertTrue(UpdateJsonParser.parse("") is UpdateParseResult.Invalid)
    }

    @Test
    fun repositoryEvaluatesUpdateAvailableUpToDateAndNetworkErrorsSafely() {
        val clientUpdate = fakeClient {
            Response.Builder()
                .request(it)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(validJson(versionCode = 5, versionName = "2.0.0", forceUpdate = true).toResponseBody("application/json".toMediaType()))
                .build()
        }
        val available = UpdateRepository.evaluateRemoteManifest(
            client = clientUpdate,
            url = UpdateConfig.UPDATE_JSON_URL,
            installedVersionName = "1.0",
            installedVersionCode = 1L
        )
        assertTrue(available is UpdateCheckState.UpdateAvailable)
        assertTrue((available as UpdateCheckState.UpdateAvailable).info.forceUpdate)
        assertEquals(5L, available.info.latestVersionCode)

        val upToDate = UpdateRepository.evaluateRemoteManifest(
            client = clientUpdate,
            url = UpdateConfig.UPDATE_JSON_URL,
            installedVersionName = "2.0.0",
            installedVersionCode = 5L
        )
        assertTrue(upToDate is UpdateCheckState.UpToDate)

        val clientHttpErr = fakeClient {
            Response.Builder()
                .request(it)
                .protocol(Protocol.HTTP_1_1)
                .code(503)
                .message("Service Unavailable")
                .body("".toResponseBody("text/plain".toMediaType()))
                .build()
        }
        val errState = UpdateRepository.evaluateRemoteManifest(
            client = clientHttpErr,
            url = UpdateConfig.UPDATE_JSON_URL,
            installedVersionName = "1.0",
            installedVersionCode = 1L
        )
        assertTrue(errState is UpdateCheckState.Error)

        val clientNetworkErr = OkHttpClient.Builder()
            .addInterceptor(Interceptor { throw IOException("No internet") })
            .build()
        val ioErrState = UpdateRepository.evaluateRemoteManifest(
            client = clientNetworkErr,
            url = UpdateConfig.UPDATE_JSON_URL,
            installedVersionName = "1.0",
            installedVersionCode = 1L
        )
        assertTrue(ioErrState is UpdateCheckState.Error)
    }

    @Test
    fun sha256VerificationComputesDeterministicDigest() {
        val tempFile = File.createTempFile("novakey_test_", ".apk")
        try {
            tempFile.writeText("NOVAKEY_TEST_APK_PAYLOAD")
            val hash1 = ApkVerifierAndInstaller.computeSha256(tempFile)
            val hash2 = ApkVerifierAndInstaller.computeSha256(tempFile)
            assertEquals(64, hash1.length)
            assertEquals(hash1, hash2)
        } finally {
            tempFile.delete()
        }
    }

    private fun fakeClient(responder: (okhttp3.Request) -> Response): OkHttpClient {
        return OkHttpClient.Builder()
            .addInterceptor { chain -> responder(chain.request()) }
            .build()
    }
}
