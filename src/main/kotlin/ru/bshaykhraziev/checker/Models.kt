package ru.bshaykhraziev.checker

import kotlinx.serialization.Serializable

@Serializable
data class SiteEntry(
    val url: String,
    val lastStatusCode: Int? = null,
    // последний стабильный статус, по которому отправлялось уведомление
    val lastStableStatus: Int? = null,
    // последние наблюденные статусы (храним до 3 для определения стабильности)
    val recentStatuses: List<Int?> = emptyList(),
)

@Serializable
data class SitesState(
    val sites: List<SiteEntry> = emptyList()
)
