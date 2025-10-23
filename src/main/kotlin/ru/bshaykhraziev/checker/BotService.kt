package ru.bshaykhraziev.checker

import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.coroutineScope

class BotService(
    private val api: TelegramApi,
    private val repo: SiteRepository,
    private val allowedUserId: Long,
) {
    private var offset: Long? = null

    private enum class State { Idle, AwaitingAddUrl, AwaitingDeleteSelect }
    private var state: State = State.Idle

    suspend fun run() = coroutineScope {
        while (isActive) {
            try {
                val updates = api.getUpdates(offset, timeoutSeconds = 30)
                for (u in updates) {
                    offset = u.update_id + 1
                    u.message?.let { handleMessage(it) }
                }
            } catch (e: Exception) {
                println("[Bot] getUpdates error: ${e.message}")
                delay(1000)
            }
        }
    }

    private suspend fun handleMessage(message: Message) {
        val chatId = message.chat.id
        if (chatId != allowedUserId) return // игнорируем неразрешенных
        val text = (message.text ?: "").trim()
        when (state) {
            State.Idle -> handleIdle(text, chatId)
            State.AwaitingAddUrl -> handleAddUrl(text, chatId)
            State.AwaitingDeleteSelect -> handleDeleteSelect(text, chatId)
        }
    }

    private suspend fun handleIdle(text: String, chatId: Long) {
        when (text.lowercase()) {
            "/start", "меню" -> sendMainMenu(chatId, "Выберите действие:")
            "сайты" -> sendSitesList(chatId)
            "добавить сайт" -> {
                state = State.AwaitingAddUrl
                api.sendMessage(chatId, "Отправьте URL сайта (начинается с http:// или https://)", api.toJsonElement(BotKeyboards.cancel()))
            }
            "удалить сайт" -> {
                val urls = repo.getAll().map { it.url }
                if (urls.isEmpty()) {
                    api.sendMessage(chatId, "Список пуст", api.toJsonElement(BotKeyboards.main()))
                } else {
                    state = State.AwaitingDeleteSelect
                    api.sendMessage(chatId, "Выберите сайт для удаления", api.toJsonElement(BotKeyboards.deleteSitesKeyboard(urls)))
                }
            }
            else -> sendMainMenu(chatId, "Не понял команду. Выберите действие:")
        }
    }

    private suspend fun handleAddUrl(text: String, chatId: Long) {
        if (text.equals("отмена", ignoreCase = true)) {
            state = State.Idle
            sendMainMenu(chatId, "Отменено")
            return
        }
        val url = normalizeUrl(text)
        if (url == null) {
            api.sendMessage(chatId, "Некорректный URL. Попробуйте снова или нажмите Отмена", api.toJsonElement(BotKeyboards.cancel()))
            return
        }
        val added = repo.add(url)
        state = State.Idle
        if (added) {
            api.sendMessage(chatId, "Добавлено: $url", api.toJsonElement(BotKeyboards.main()))
        } else {
            api.sendMessage(chatId, "Уже есть в списке: $url", api.toJsonElement(BotKeyboards.main()))
        }
    }

    private suspend fun handleDeleteSelect(text: String, chatId: Long) {
        if (text.equals("отмена", ignoreCase = true)) {
            state = State.Idle
            sendMainMenu(chatId, "Отменено")
            return
        }
        val urls = repo.getAll().map { it.url }
        if (urls.any { it.equals(text, ignoreCase = true) }) {
            val removed = repo.remove(urls.first { it.equals(text, ignoreCase = true) })
            state = State.Idle
            if (removed) {
                api.sendMessage(chatId, "Удалено: $text", api.toJsonElement(BotKeyboards.main()))
            } else {
                api.sendMessage(chatId, "Не найдено: $text", api.toJsonElement(BotKeyboards.main()))
            }
        } else {
            // повторно показать клавиатуру
            api.sendMessage(chatId, "Выберите сайт из списка или Отмена", api.toJsonElement(BotKeyboards.deleteSitesKeyboard(urls)))
        }
    }

    private suspend fun sendSitesList(chatId: Long) {
        val sites = repo.getAll()
        if (sites.isEmpty()) {
            api.sendMessage(chatId, "Список пуст", api.toJsonElement(BotKeyboards.main()))
            return
        }
        val sb = StringBuilder()
        sb.append("Текущие сайты (последний статус):\n")
        for ((i, s) in sites.withIndex()) {
            sb.append("${i + 1}. ${s.url} — ")
            sb.append(s.lastStatusCode?.toString() ?: "нет ответа")
            sb.append('\n')
        }
        api.sendMessage(chatId, sb.toString(), api.toJsonElement(BotKeyboards.main()))
    }

    private suspend fun sendMainMenu(chatId: Long, title: String) {
        api.sendMessage(chatId, title, api.toJsonElement(BotKeyboards.main()))
    }

    private fun normalizeUrl(raw: String): String? {
        val t = raw.trim()
        val hasScheme = t.startsWith("http://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true)
        val candidate = if (hasScheme) t else "https://$t"
        return try {
            val u = java.net.URI(candidate)
            if (u.scheme == null || u.host == null) null else u.toString()
        } catch (_: Exception) {
            null
        }
    }
}

