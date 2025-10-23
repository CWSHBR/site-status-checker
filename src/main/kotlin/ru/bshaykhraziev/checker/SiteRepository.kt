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
            if (content.isBlank()) SitesState() else json.decodeFromString(content)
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
        state = state.copy(sites = state.sites + SiteEntry(url = url, lastStatusCode = null))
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

    suspend fun updateLastStatus(url: String, status: Int?): Boolean = mutex.withLock {
        var changed = false
        val updated = state.sites.map {
            if (it.url.equals(url, ignoreCase = true)) {
                if (it.lastStatusCode != status) changed = true
                it.copy(lastStatusCode = status)
            } else it
        }
        if (changed) {
            state = state.copy(sites = updated)
            save(state)
        }
        changed
    }
}

