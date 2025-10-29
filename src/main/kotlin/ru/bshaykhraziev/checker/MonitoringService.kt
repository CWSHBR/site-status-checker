package ru.bshaykhraziev.checker

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.engine.cio.*
import io.ktor.client.plugins.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration

class MonitoringService(
    private val repository: SiteRepository,
    private val telegram: TelegramApi,
    private val userId: Long,
    private val interval: Duration,
    private val requestTimeout: Duration
) {
    private val http = HttpClient(CIO) {
        install(HttpTimeout) {
            val ms = requestTimeout.inWholeMilliseconds
            requestTimeoutMillis = ms
            connectTimeoutMillis = ms
            socketTimeoutMillis = ms
        }
        expectSuccess = false
        followRedirects = true
    }

    suspend fun run() = coroutineScope {
        // main loop
        while (isActive) {
            try {
                val sites = repository.getAll()
                for (site in sites) {
                    launch { checkOne(site.url) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("[Monitor] Loop error: ${e.message}")
            }
            delay(interval)
        }
    }

    private suspend fun checkOne(url: String) {
        val newStatus = try {
            val resp: HttpResponse = http.get(url)
            resp.status.value
        } catch (e: Exception) {
            null // unreachable or timeout
        }

        val update = repository.recordStatus(url, newStatus)
        if (update.changed) {
            val prevText = update.prev?.toString() ?: "нет ответа"
            val currText = update.current?.toString() ?: "нет ответа"
            val msg = buildString {
                append("Статус сайта изменен (последние 3 совпали):\n")
                append(url)
                append("\nбыл: ")
                append(prevText)
                append(" → стал: ")
                append(currText)
            }
            try {
                telegram.sendMessage(userId, msg, replyMarkup = telegram.toJsonElement(BotKeyboards.main()))
            } catch (e: Exception) {
                println("[Monitor] Failed to send telegram message: ${e.message}")
            }
        }
    }
}
