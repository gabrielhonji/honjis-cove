package com.coveninja.cove.desktop

import com.coveninja.cove.backend.LocalStoreGraph
import com.coveninja.cove.shared.data.LibraryState
import com.coveninja.cove.shared.data.ProfilesState
import com.coveninja.cove.shared.data.SettingsState
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue

class DesktopLetterboxdImportTest {
    @Test fun `zip preview combines watched ratings and watchlist before confirmation`() = runBlocking {
        val root = Files.createTempDirectory("letterboxd-zip-app-test")
        val data = root.resolve("data")
        val zip = root.resolve("letterboxd.zip")
        java.util.zip.ZipOutputStream(Files.newOutputStream(zip)).use { archive ->
            fun entry(name: String, value: String) { archive.putNextEntry(java.util.zip.ZipEntry(name)); archive.write(value.toByteArray()); archive.closeEntry() }
            entry("watched.csv", "Name,Year,Letterboxd URI,tmdbID\nWatched,2020,https://example.invalid/a,101\n")
            entry("ratings.csv", "Name,Year,Letterboxd URI,Rating,tmdbID\nWatched,2020,https://example.invalid/a,4.5,101\n")
            entry("watchlist.csv", "Name,Year,tmdbID\nLater,2021,102\n")
        }
        LocalStoreGraph.open(data).use { store ->
            val profile = (store.profiles.profiles.value as ProfilesState.Ready).activeProfileId
            val importer = DesktopLetterboxdImport(store.library, data) { { _, _ -> null } }
            val preview = importer.prepare(zip.toString())
            assertEquals(1, preview.watched); assertEquals(1, preview.watchlist); assertEquals(1, preview.ratings)
            assertEquals(2, preview.matched)
            assertTrue((store.library.entries.value as LibraryState.Ready).entries.isEmpty())
            assertEquals(2, importer.apply(profile).imported)
            val entries = (store.library.entries.value as LibraryState.Ready).entries
            assertEquals(4.5, entries.single { it.tmdbId == 101 }.rating)
            assertEquals(com.coveninja.cove.shared.model.LibraryStatus.WatchLater, entries.single { it.tmdbId == 102 }.status)
        }
    }
    @Test fun `language survives closing and reopening the local profile`() = runBlocking {
        val data = Files.createTempDirectory("honji-language-store")
        LocalStoreGraph.open(data).use { store ->
            val settings = (store.settings.settings.value as SettingsState.Ready).settings
            store.settings.update(settings.copy(uiLanguage = "pt"))
        }
        LocalStoreGraph.open(data).use { store ->
            assertEquals("pt", (store.settings.settings.value as SettingsState.Ready).settings.uiLanguage)
        }
    }
    @Test fun `preview does not write and confirmed import updates only the selected profile`() = runBlocking {
        val root = Files.createTempDirectory("letterboxd-app-test")
        val data = root.resolve("data")
        val csv = root.resolve("ratings.csv")
        Files.writeString(csv, "Name,Year,Rating,tmdbID\nSynthetic,2020,4.5,101\nUnknown,2021,3.0,\n")
        LocalStoreGraph.open(data).use { store ->
            val profile = (store.profiles.profiles.value as ProfilesState.Ready).activeProfileId
            val importer = DesktopLetterboxdImport(store.library, data) { { _, _ -> null } }
            val preview = importer.prepare(csv.toString())
            assertEquals(2, preview.watched)
            assertEquals(2, preview.ratings)
            assertEquals(1, preview.matched)
            assertEquals(1, preview.review)
            assertTrue((store.library.entries.value as LibraryState.Ready).entries.isEmpty())
            assertFails { importer.apply("other-profile") }
            val result = importer.apply(profile)
            assertEquals(1, result.imported)
            assertEquals(1, result.review)
            val entry = (store.library.entries.value as LibraryState.Ready).entries.single()
            assertEquals(4.5, entry.rating)
            assertEquals("Synthetic", entry.title)
            assertEquals(1, store.library.importReview(profile).records.count { it.decision == "pending" })
            assertTrue(Files.isDirectory(root.resolve("backups")))
        }
    }
}
