package com.coveninja.cove.backend.addons

import com.coveninja.cove.backend.db.DesktopDatabase
import com.coveninja.cove.backend.migration.LegacyMigration
import com.coveninja.cove.backend.store.ActiveProfileSession
import com.coveninja.cove.shared.model.MediaType
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assume.assumeTrue
import kotlin.test.*

/** Explicitly opt-in live service test, never part of the deterministic suite.
 * Sintel © Blender Foundation, CC BY 3.0: https://durian.blender.org/sharing/
 * No film/torrent is downloaded; only its public subtitle listing and one SRT. */
class PublicSubtitleAddonTest {
    @Test fun `OpenSubtitles installs lists Portuguese for licensed Sintel and serves subtitle text`() = runBlocking {
        assumeTrue("Set HONJI_PUBLIC_ADDON_TEST=1 for this bounded network test", System.getenv("HONJI_PUBLIC_ADDON_TEST") == "1")
        val http = HttpClient(CIO) {
            install(HttpTimeout) { requestTimeoutMillis = 15_000; connectTimeoutMillis = 10_000 }
        }
        try {
            DesktopDatabase.inMemory().use { store ->
                LegacyMigration(store.database, Files.createTempDirectory("honji-public-subtitle")) { "primary" }.importIfNeeded()
                val manager = AddonManager(store.database, ActiveProfileSession(store.database), http, { "synthetic-now" })
                val addon = manager.add("https://opensubtitles-v3.strem.io/manifest.json")
                assertEquals(AddonKind.Subtitle, addon.kind)
                val subtitles = manager.subtitles(MediaType.Movie, "tt1727587")
                assertTrue(subtitles.isNotEmpty(), "Live provider returned no Sintel subtitles; not a deterministic product failure")
                val portuguese = subtitles.filter { it.lang.lowercase() in setOf("por", "pob", "pt", "pt-br", "pt-pt") }
                assertTrue(portuguese.isNotEmpty(), "Portuguese coverage unavailable during this live check")
                val selected = portuguese.first()
                BasicAddonUrlPolicy.validate(selected.url)
                val response = http.get(selected.url)
                assertTrue(response.status.isSuccess(), "Subtitle download failed: HTTP ${response.status.value}")
                val text = response.bodyAsText()
                assertTrue(text.length in 20..1_000_000)
                assertTrue(Regex("\\d{2}:\\d{2}:\\d{2}[,.]\\d{3}\\s+-->").containsMatchIn(text), "Response is not timed subtitle text")
                println("PUBLIC_SUBTITLE_CHECK_OK listed=${subtitles.size} portuguese=${portuguese.size} timedText=true noVideo=true noAccount=true")
                manager.setEnabled(addon.id, null, false)
                assertTrue(manager.subtitles(MediaType.Movie, "tt1727587").isEmpty())
            }
        } finally { http.close() }
    }
}
