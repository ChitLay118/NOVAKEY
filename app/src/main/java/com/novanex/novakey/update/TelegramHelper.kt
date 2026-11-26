package com.novanex.novakey.update

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build

import java.net.URI

sealed class TelegramOpenResult {
    data object OpenedInTelegram : TelegramOpenResult()
    data object OpenedInBrowser : TelegramOpenResult()
    data class Failed(val message: String) : TelegramOpenResult()
}

object TelegramHelper {

    private val ALLOWED_TELEGRAM_HOSTS = setOf(
        "t.me",
        "www.t.me",
        "telegram.me",
        "www.telegram.me",
        "telegram.dog"
    )

    private val TELEGRAM_PACKAGES = listOf(
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.thunderdog.challegram",
        "tw.nekomimi.nekogram"
    )

    fun sanitizeTelegramUrl(raw: String?, fallback: String): String {
        val candidate = raw?.trim().orEmpty()
        if (candidate.isEmpty() || candidate.any { it.isWhitespace() }) return fallback
        val uri = runCatching { URI(candidate) }.getOrNull() ?: return fallback
        val scheme = uri.scheme?.lowercase() ?: return fallback
        val host = uri.host?.lowercase() ?: return fallback
        val path = uri.rawPath.orEmpty()
        return if (scheme == "https" && host in ALLOWED_TELEGRAM_HOSTS && path.length > 1) {
            candidate
        } else {
            fallback
        }
    }

    fun openTelegramLink(
        context: Context,
        url: String?,
        fallback: String
    ): TelegramOpenResult {
        val safeUrl = sanitizeTelegramUrl(url, fallback)
        val uri = runCatching { Uri.parse(safeUrl) }.getOrNull()
            ?: return TelegramOpenResult.Failed("Invalid Telegram URL")

        val pm = context.packageManager
        for (pkg in TELEGRAM_PACKAGES) {
            val pkgIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage(pkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (isIntentResolvable(pm, pkgIntent)) {
                val launched = runCatching { context.startActivity(pkgIntent) }.isSuccess
                if (launched) return TelegramOpenResult.OpenedInTelegram
            }
        }

        val browserIntent = Intent(Intent.ACTION_VIEW, uri).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(browserIntent)
            TelegramOpenResult.OpenedInBrowser
        }.getOrElse { err ->
            TelegramOpenResult.Failed("Unable to open link: ${err.localizedMessage ?: "No browser available"}")
        }
    }

    @Suppress("DEPRECATION")
    private fun isIntentResolvable(pm: PackageManager, intent: Intent): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0)) != null
            } else {
                pm.resolveActivity(intent, 0) != null
            }
        }.getOrDefault(false)
    }
}
