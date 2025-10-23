package ru.bshaykhraziev.checker

import io.ktor.client.*
import io.ktor.client.call.*
import io.ktor.client.plugins.contentnegotiation.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

class TelegramApi(private val token: String) {
    private val baseUrl = "https://api.telegram.org/bot$token"

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        isLenient = true
        // не включаем полиморфные дискриминаторы для клавиатур
        classDiscriminator = "__type__"
    }

    private val client = HttpClient {
        install(ContentNegotiation) {
            json(this@TelegramApi.json)
        }
    }

    suspend fun getUpdates(offset: Long?, timeoutSeconds: Int = 30): List<Update> {
        val resp: TelegramResponse<List<Update>> = client.get("$baseUrl/getUpdates") {
            url {
                parameters.append("timeout", timeoutSeconds.toString())
                if (offset != null) parameters.append("offset", offset.toString())
            }
        }.body()
        if (!resp.ok) error("Telegram getUpdates error: ${resp.description}")
        return resp.result ?: emptyList()
    }

    suspend fun sendMessage(chatId: Long, text: String, replyMarkup: JsonElement? = null, disableNotification: Boolean = false): Message? {
        val payload = buildJsonObject {
            put("chat_id", JsonPrimitive(chatId))
            put("text", JsonPrimitive(text))
            put("parse_mode", JsonPrimitive("Markdown"))
            put("disable_notification", JsonPrimitive(disableNotification))
            if (replyMarkup != null) put("reply_markup", replyMarkup)
        }
        val resp: TelegramResponse<Message> = client.post("$baseUrl/sendMessage") {
            contentType(ContentType.Application.Json)
            setBody(payload)
        }.body()
        if (!resp.ok) error("Telegram sendMessage error: ${resp.description}")
        return resp.result
    }

    fun toJsonElement(markup: ReplyMarkup): JsonElement = when (markup) {
        is ReplyKeyboardMarkup -> json.encodeToJsonElement(ReplyKeyboardMarkup.serializer(), markup)
        is ReplyKeyboardRemove -> json.encodeToJsonElement(ReplyKeyboardRemove.serializer(), markup)
    }
}

@Serializable
data class TelegramResponse<T>(
    val ok: Boolean,
    val result: T? = null,
    val description: String? = null
)

@Serializable
data class Update(
    val update_id: Long,
    val message: Message? = null,
)

@Serializable
data class Message(
    val message_id: Long,
    val chat: Chat,
    val from: User? = null,
    val date: Long? = null,
    val text: String? = null,
)

@Serializable
data class Chat(
    val id: Long,
    val type: String
)

@Serializable
data class User(
    val id: Long,
    @SerialName("is_bot") val isBot: Boolean? = null,
    val first_name: String? = null,
    val last_name: String? = null,
    val username: String? = null,
)

// Reply markup models
@Serializable
sealed interface ReplyMarkup

@Serializable
data class KeyboardButton(val text: String)

@Serializable
data class ReplyKeyboardMarkup(
    val keyboard: List<List<KeyboardButton>>,
    val resize_keyboard: Boolean = true,
    val one_time_keyboard: Boolean = false,
    val selective: Boolean = true
) : ReplyMarkup

@Serializable
data class ReplyKeyboardRemove(
    val remove_keyboard: Boolean = true,
    val selective: Boolean = true
) : ReplyMarkup
