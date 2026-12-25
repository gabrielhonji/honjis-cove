package com.coveninja.cove.backend.addons

import com.coveninja.cove.backend.db.DesktopDatabase
import com.coveninja.cove.backend.migration.LegacyMigration
import com.coveninja.cove.backend.store.ActiveProfileSession
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.*
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlin.test.*

class MoviePostCreditsTest {
    @Test fun `v4 media request parses episode segments without authentication`() = runBlocking {
        var requested = false
        val http = HttpClient(MockEngine { request ->
            assertEquals("api.theintrodb.org", request.url.host)
            assertEquals("/v4/media", request.url.encodedPath)
            assertEquals("1396", request.url.parameters["tmdb_id"])
            assertEquals("1", request.url.parameters["season"])
            assertEquals("2", request.url.parameters["episode"])
            assertNull(request.headers[HttpHeaders.Authorization])
            requested = true
            respond("""{"tvdb_id":81189,"type":"tv","intro":[{"start_ms":1000,"end_ms":35000}],"credits":[{"start_ms":2400000,"end_ms":2450000}],"recap":[],"preview":[]}""",
                HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        })
        DesktopDatabase.inMemory().use { store ->
            LegacyMigration(store.database, Files.createTempDirectory("honji-intro-v4")) { "primary" }.importIfNeeded()
            val manager = AddonManager(store.database, ActiveProfileSession(store.database), http, { "now" },
                imdbLookup = { "" })
            val result = manager.timestamps(1396, 1, 2)
            assertTrue(requested)
            assertEquals(1000L, result.intro.single().startMs)
            assertEquals(35000L, result.intro.single().endMs)
            assertEquals(2400000L, result.credits.single().startMs)
        }
        http.close()
    }

    @Test fun `movie fallback requests movie segments and retains reported post credits`() = runBlocking {
        var movieRequest = false
        val http = HttpClient(MockEngine { request ->
            val body = if (request.url.host == "secondary.test") {
                movieRequest = request.url.parameters["is_movie"] == "true" && request.url.parameters["season"] == null
                """{"outro":{"start_ms":100000,"end_ms":120000},"post_credits":{"start_ms":110000,"end_ms":115000}}"""
            } else "{}"
            respond(body, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
        })
        DesktopDatabase.inMemory().use { store ->
            LegacyMigration(store.database, Files.createTempDirectory("honji-movie")) { "primary" }.importIfNeeded()
            val manager = AddonManager(store.database, ActiveProfileSession(store.database), http, { "now" },
                movieImdbLookup = { "tt0000000" }, imdbLookup = { error("must not use TV lookup for a movie") }, introDbBaseUrl = "https://primary.test", introDbAppBaseUrl = "https://secondary.test")
            val result = manager.timestamps(1, null, null)
            assertTrue(movieRequest)
            assertEquals(110000L, result.postCredits.single().startMs)
            assertEquals(100000L, result.credits.single().startMs)
        }
        http.close()
    }
}
