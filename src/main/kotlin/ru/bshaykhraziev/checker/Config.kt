package ru.bshaykhraziev.checker

import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

data class Config(
    val botToken: String,
    val allowedUserId: Long,
    val checkInterval: Duration,
    val requestTimeout: Duration,
    val storageFile: String
) {
    companion object {
        fun fromEnv(): Config {
            val env = System.getenv()
            val token = env["TELEGRAM_BOT_TOKEN"] ?: error("TELEGRAM_BOT_TOKEN is required")
            val userId = env["TELEGRAM_USER_ID"]?.toLongOrNull() ?: error("TELEGRAM_USER_ID is required and must be a number")
            val intervalSec = env["CHECK_INTERVAL_SECONDS"]?.toLongOrNull() ?: 30L
            val timeoutSec = env["REQUEST_TIMEOUT_SECONDS"]?.toLongOrNull() ?: 10L
            val storage = env["SITES_FILE"] ?: "data/sites.json"
            return Config(
                botToken = token,
                allowedUserId = userId,
                checkInterval = intervalSec.seconds,
                requestTimeout = timeoutSec.seconds,
                storageFile = storage
            )
        }
    }
}

