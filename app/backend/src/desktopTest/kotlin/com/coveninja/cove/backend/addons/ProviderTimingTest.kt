package com.coveninja.cove.backend.addons

import com.coveninja.cove.backend.db.DesktopDatabase
import com.coveninja.cove.backend.migration.LegacyMigration
import com.coveninja.cove.backend.store.ActiveProfileSession
import com.coveninja.cove.shared.model.MediaType
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.*
import java.nio.file.Files
import kotlinx.coroutines.*
import kotlin.test.*

class ProviderTimingTest {
    @Test fun `timing distinguishes provider slots without serializing fanout or bypassing cache`() = runBlocking {
        val fastStarted = CompletableDeferred<Unit>()
        val events = mutableListOf<Triple<Int, Long, Int>>()
        val http = HttpClient(MockEngine { request ->
            val name = if (request.url.host == "slow.test") "slow" else "fast"
            val body = if (request.url.encodedPath.endsWith("manifest.json")) {
                """{"id":"$name","name":"Synthetic $name","resources":["stream"],"types":["movie"]}"""
            } else {
                if (name == "slow") { fastStarted.await(); delay(30) } else fastStarted.complete(Unit)
                """{"streams":[{"name":"Synthetic $name","infoHash":"${if(name == "slow") "a".repeat(40) else "b".repeat(40)}"}]}"""
            }
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        })
        try {
            DesktopDatabase.inMemory().use { store ->
                LegacyMigration(store.database, Files.createTempDirectory("honji-timing")) { "primary" }.importIfNeeded()
                val manager = AddonManager(store.database, ActiveProfileSession(store.database), http, { "now" },
                    onProviderTiming = { slot, millis, count -> events += Triple(slot, millis, count) })
                manager.add("https://slow.test/manifest.json")
                manager.add("https://fast.test/manifest.json")
                val result = withTimeout(5000) { manager.streams(MediaType.Movie, "synthetic") }
                assertEquals(2, result.size)
                assertEquals(listOf(1,2), events.map { it.first }.sorted())
                assertTrue(events.all { it.second >= 0 && it.third == 1 })
                assertTrue(events.single { it.first == 1 }.second >= 30)
                assertEquals(result, manager.streams(MediaType.Movie, "synthetic"))
                assertEquals(2, events.size, "cache hits must not be reported as new network measurements")
            }
        } finally { http.close() }
    }
}
