package ru.bshaykhraziev.checker

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption

class SiteRepository(private val storagePath: Path) {
    private val mutex = Mutex()
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private var state: SitesState = SitesState()

    init {
        ensureDirs()
        state = load()
    }

    private fun ensureDirs() {
        val parent = storagePath.parent
        if (parent != null && !Files.exists(parent)) {
            Files.createDirectories(parent)
        }
        if (!Files.exists(storagePath)) {
            Files.createFile(storagePath)
            save(SitesState())
        }
    }

    private fun load(): SitesState {
        return try {
            val content = Files.readString(storagePath, StandardCharsets.UTF_8)
            val decoded = if (content.isBlank()) SitesState() else json.decodeFromString<SitesState>(content)
            // normalize/migrate entries for new fields
            val normalized = decoded.copy(
                sites = decoded.sites.map { e ->
                    if (e.recentStatuses.isEmpty() && e.lastStableStatus == null && e.lastStatusCode != null) {
                        e.copy(
                            lastStableStatus = e.lastStatusCode,
                            recentStatuses = listOf(e.lastStatusCode, e.lastStatusCode, e.lastStatusCode)
                        )
                    } else e
                }
            )
            normalized
        } catch (e: Exception) {
            println("[SiteRepository] Failed to read storage: ${e.message}. Using empty state.")
            SitesState()
        }
    }

    private fun save(newState: SitesState) {
        try {
            val content = json.encodeToString(newState)
            Files.writeString(
                storagePath,
                content,
                StandardCharsets.UTF_8,
                StandardOpenOption.TRUNCATE_EXISTING,
                StandardOpenOption.CREATE
            )
        } catch (e: Exception) {
            println("[SiteRepository] Failed to write storage: ${e.message}")
        }
    }

    suspend fun getAll(): List<SiteEntry> = mutex.withLock { state.sites }

    suspend fun add(url: String): Boolean = mutex.withLock {
        if (state.sites.any { it.url.equals(url, ignoreCase = true) }) return@withLock false
        state = state.copy(sites = state.sites + SiteEntry(url = url, lastStatusCode = null, lastStableStatus = null, recentStatuses = emptyList()))
        save(state)
        true
    }

    suspend fun remove(url: String): Boolean = mutex.withLock {
        val newList = state.sites.filterNot { it.url.equals(url, ignoreCase = true) }
        val changed = newList.size != state.sites.size
        if (changed) {
            state = state.copy(sites = newList)
            save(state)
        }
        changed
    }

    data class StableUpdate(val changed: Boolean, val prev: Int?, val current: Int?)

    // Записать новый наблюденный статус и, если последние 3 одинаковы, обновить стабильный статус
    suspend fun recordStatus(url: String, status: Int?): StableUpdate = mutex.withLock {
        var result = StableUpdate(changed = false, prev = null, current = null)
        val updated = state.sites.map { entry ->
            if (!entry.url.equals(url, ignoreCase = true)) return@map entry

            val prevStable = entry.lastStableStatus
            val newRecent = (entry.recentStatuses + status).takeLast(3)
            val isStableCandidate = newRecent.size >= 3 && newRecent.all { it == newRecent.last() }
            val candidateStable = if (isStableCandidate) newRecent.last() else entry.lastStableStatus
            val stableChanged = candidateStable != entry.lastStableStatus

            if (stableChanged) {
                result = StableUpdate(true, prevStable, candidateStable)
            } else {
                result = StableUpdate(false, prevStable, candidateStable)
            }

            entry.copy(
                lastStatusCode = status,
                recentStatuses = newRecent,
                lastStableStatus = candidateStable
            )
        }
        state = state.copy(sites = updated)
        save(state)
        result
    }
}
