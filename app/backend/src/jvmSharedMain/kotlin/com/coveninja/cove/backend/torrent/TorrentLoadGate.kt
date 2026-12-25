package com.coveninja.cove.backend.torrent

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Metadata for a speculative torrent must not hold up a different selected source. */
internal class TorrentLoadGate {
    private class Entry(val mutex: Mutex = Mutex(), var users: Int = 0)
    private val entries = mutableMapOf<String, Entry>()

    suspend fun <T> withLoad(hash: String, load: suspend () -> T): T {
        val entry = synchronized(entries) {
            entries.getOrPut(hash) { Entry() }.also { it.users++ }
        }
        try {
            return entry.mutex.withLock { load() }
        } finally {
            synchronized(entries) {
                entry.users--
                if (entry.users == 0) entries.remove(hash)
            }
        }
    }
}
