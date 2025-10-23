package ru.bshaykhraziev.checker

import kotlinx.serialization.Serializable

@Serializable
data class SiteEntry(
    val url: String,
    val lastStatusCode: Int? = null,
)

@Serializable
data class SitesState(
    val sites: List<SiteEntry> = emptyList()
)

