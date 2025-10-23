package ru.bshaykhraziev.checker

object BotKeyboards {
    fun main(): ReplyKeyboardMarkup = ReplyKeyboardMarkup(
        keyboard = listOf(
            listOf(KeyboardButton("Сайты")),
            listOf(KeyboardButton("Добавить сайт"), KeyboardButton("Удалить сайт"))
        ),
        resize_keyboard = true,
        one_time_keyboard = false,
        selective = true
    )

    fun cancel(): ReplyKeyboardMarkup = ReplyKeyboardMarkup(
        keyboard = listOf(listOf(KeyboardButton("Отмена"))),
        resize_keyboard = true,
        one_time_keyboard = false,
        selective = true
    )

    fun deleteSitesKeyboard(urls: List<String>): ReplyKeyboardMarkup {
        val rows = mutableListOf<List<KeyboardButton>>()
        val row = mutableListOf<KeyboardButton>()
        for (u in urls) {
            row.add(KeyboardButton(u))
            if (row.size >= 2) { // 2 кнопки в ряд
                rows.add(row.toList())
                row.clear()
            }
        }
        if (row.isNotEmpty()) rows.add(row.toList())
        rows.add(listOf(KeyboardButton("Отмена")))
        return ReplyKeyboardMarkup(rows, resize_keyboard = true, one_time_keyboard = false, selective = true)
    }
}

