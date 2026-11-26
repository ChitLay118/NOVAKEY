package com.novanex.novakey.update

object UpdateConfig {
    const val UPDATE_JSON_URL =
        "https://raw.githubusercontent.com/ChitLay118/NOVAKEY-android-keyboard/refs/heads/main/novakey-update.json"

    const val EXPECTED_PACKAGE_NAME = "com.novanex.novakey"

    const val DEFAULT_TELEGRAM_CONTACT_URL = "https://t.me/waiyanfelix"
    const val DEFAULT_TELEGRAM_CHANNEL_URL = "https://t.me/+-EuNt7sR9hdkYWJl"

    const val AUTO_CHECK_COOLDOWN_MS = 6L * 60L * 60L * 1000L // 6 hours

    const val NOTIFICATION_CHANNEL_ID = "novakey_updates"
    const val NOTIFICATION_ID = 7041

    const val MIN_FREE_STORAGE_MARGIN_BYTES = 10L * 1024L * 1024L
}
