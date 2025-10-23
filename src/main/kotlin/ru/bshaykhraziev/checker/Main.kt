package ru.bshaykhraziev.checker

import kotlinx.coroutines.*
import java.nio.file.Paths

fun main() = runBlocking {
    val config = try {
        Config.fromEnv()
    } catch (e: Exception) {
        println("[Main] Config error: ${e.message}")
        return@runBlocking
    }

    val repo = SiteRepository(Paths.get(config.storageFile))
    val api = TelegramApi(config.botToken)
    val bot = BotService(api, repo, config.allowedUserId)
    val monitor = MonitoringService(repo, api, config.allowedUserId, config.checkInterval, config.requestTimeout)

    println("[Main] Starting bot and monitoring with interval ${config.checkInterval} and timeout ${config.requestTimeout}")

    val botJob = launch { bot.run() }
    val monitorJob = launch { monitor.run() }

    // Simple shutdown on Ctrl+C
    Runtime.getRuntime().addShutdownHook(Thread {
        println("[Main] Shutting down...")
        botJob.cancel()
        monitorJob.cancel()
    })

    joinAll(botJob, monitorJob)
}