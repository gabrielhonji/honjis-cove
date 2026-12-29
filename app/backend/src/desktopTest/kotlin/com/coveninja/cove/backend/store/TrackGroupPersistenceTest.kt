package com.coveninja.cove.backend.store

import com.coveninja.cove.backend.db.DesktopDatabase
import com.coveninja.cove.backend.migration.LegacyMigration
import com.coveninja.cove.shared.model.AppSettings
import com.coveninja.cove.shared.network.CoveJson
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString

@OptIn(ExperimentalCoroutinesApi::class)
class TrackGroupPersistenceTest {
    @Test fun `segment offsets and recommendation feedback stay with their profile`() = runTest {
        val dir = Files.createTempDirectory("honji-profile-segments")
        DesktopDatabase.inMemory().use { store ->
            LegacyMigration(store.database, dir) { "primary" }.importIfNeeded()
            val session = ActiveProfileSession(store.database)
            val profiles = LocalProfileRepository(store.database, session, { "B" }, { "now" })
            val settings = LocalSettingsRepository(store.database, session, backgroundScope, { "now" }, { "synthetic-token" })
            runCurrent()
            val value = com.coveninja.cove.shared.model.SegmentOffsets(creditsSeconds = -169)
            assertTrue(settings.setSegmentOffsets("primary", "tv:99:season:1", value))
            assertTrue(settings.setRecommendationLike("primary", "movie:10", true))
            profiles.create("Other")
            profiles.activate("B")
            runCurrent()
            assertFalse(settings.setSegmentOffsets("primary", "tv:99", value))
            assertFalse(settings.setRecommendationLike("primary", "movie:11", true))
            assertTrue(settings.current().segmentOffsets.isEmpty())
            assertTrue(settings.current().recommendationLikes.isEmpty())
            profiles.activate("primary")
            runCurrent()
            assertEquals(value, settings.current().segmentOffsets["tv:99:season:1"])
            assertEquals(listOf("movie:10"), settings.current().recommendationLikes)
            settings.update(settings.current().copy(recommendationRatingThresholds = listOf(1.5, 2.5, 3.5, 5.0)))
            settings.mergeFromRemote(AppSettings(updatedAt = "zzzz"))
            assertEquals(value, settings.current().segmentOffsets["tv:99:season:1"])
            assertEquals(listOf("movie:10"), settings.current().recommendationLikes)
            assertEquals(listOf(1.5, 2.5, 3.5, 5.0), settings.current().recommendationRatingThresholds)
            assertTrue(settings.snapshotForSync().segmentOffsets.isEmpty())
            assertTrue(settings.snapshotForSync().recommendationLikes.isEmpty())
        }
    }

    @Test
    fun `group choices persist across reopening and stay independent by profile and kind`() = runTest {
        val dir = Files.createTempDirectory("honji-track-groups")
        val file = dir.resolve("test.db")
        DesktopDatabase.open(file).use { store ->
            LegacyMigration(store.database, dir) { "primary" }.importIfNeeded()
            val session = ActiveProfileSession(store.database)
            val profiles = LocalProfileRepository(store.database, session, { "B" }, { "now" })
            val settings = LocalSettingsRepository(store.database, session, backgroundScope, { "now" }, { "synthetic-token" })
            runCurrent()
            settings.update(settings.current().copy(defaultVolume = 0.3, remoteAccessEnabled = true, remoteAccessToken = "synthetic-local-only", onboardingDone = true))
            assertTrue(settings.setTrackGroupCollapsed("primary", true, "pt", true))
            assertTrue(settings.setTrackLanguageHidden("primary", true, "fr", true))
            assertTrue(settings.setTrackLanguageHidden("primary", false, "es", true))
            assertTrue(settings.setTrackGroupCollapsed("primary", true, "en", true))
            assertTrue(settings.current().collapsedAudioLanguages.isEmpty())
            assertEquals(listOf("en", "pt"), settings.current().collapsedSubtitleLanguages)
            assertEquals(0.3, settings.current().defaultVolume)
            assertEquals("synthetic-local-only", settings.current().remoteAccessToken)
            assertTrue(settings.current().onboardingDone)
            profiles.create("Synthetic B")
            profiles.activate("B")
            runCurrent()
            assertFalse(settings.setTrackGroupCollapsed("primary", true, "fr", true), "stale UI cannot write to B")
            assertFalse(settings.setTrackLanguageHidden("primary", true, "en", true))
            assertTrue(settings.current().hiddenAudioLanguages.isEmpty())
            assertTrue(settings.current().collapsedSubtitleLanguages.isEmpty())
            assertTrue(settings.setTrackGroupCollapsed("B", false, "ja", true))
            profiles.activate("primary")
            runCurrent()
            assertEquals(listOf("en", "pt"), settings.current().collapsedSubtitleLanguages)
            assertEquals(listOf("fr"), settings.current().hiddenSubtitleLanguages)
            assertEquals(listOf("es"), settings.current().hiddenAudioLanguages)
        }
        DesktopDatabase.open(file).use { store ->
            val session = ActiveProfileSession(store.database)
            val settings = LocalSettingsRepository(store.database, session, backgroundScope, { "later" }, { "synthetic-token" })
            runCurrent()
            assertEquals(listOf("en", "pt"), settings.current().collapsedSubtitleLanguages)
            assertTrue(settings.setTrackGroupCollapsed("primary", true, "pt", false))
            assertEquals(listOf("fr"), settings.current().hiddenSubtitleLanguages)
            assertTrue(settings.setTrackLanguageHidden("primary", true, "fr", false))
            assertTrue(settings.current().hiddenSubtitleLanguages.isEmpty())
            assertEquals(listOf("en"), settings.current().collapsedSubtitleLanguages)
            session.activate("B")
            runCurrent()
            assertEquals(listOf("ja"), settings.current().collapsedAudioLanguages)
            assertTrue(settings.current().collapsedSubtitleLanguages.isEmpty())
        }
    }

    @Test
    fun `old settings default to expanded and new fields survive JSON round trip`() {
        val old = CoveJson.decodeFromString<AppSettings>("{}")
        assertTrue(old.collapsedAudioLanguages.isEmpty())
        assertTrue(old.collapsedSubtitleLanguages.isEmpty())
        val configured = old.copy(collapsedAudioLanguages = listOf("ja"), collapsedSubtitleLanguages = listOf("pt"))
        assertEquals(configured, CoveJson.decodeFromString<AppSettings>(CoveJson.encodeToString(configured)))
    }
}
