package com.coveninja.cove.backend.store

import com.coveninja.cove.backend.LocalStoreGraph
import com.coveninja.cove.shared.data.ProfilesState
import com.coveninja.cove.shared.model.MediaType
import com.coveninja.cove.shared.model.hiddenHomeRecommendationRows
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class HomeRowVisibilityTest {
    @Test
    fun `row visibility persists by profile without modifying ratings or layout order`() = runBlocking {
        val directory = Files.createTempDirectory("honji-home-row")
        var a = ""
        var b = ""
        LocalStoreGraph.open(directory).use { stores ->
            a = (stores.profiles.profiles.value as ProfilesState.Ready).activeProfileId
            b = stores.profiles.create("Synthetic B").id
            stores.settings.update(stores.settings.current().copy(homeSectionsHidden = listOf("greeting"), homeSectionOrder = listOf("hero")))
            stores.library.add(999001, MediaType.Movie, "Synthetic rated title")
            stores.library.setRating(999001, MediaType.Movie, 4.0)
            val before = stores.databaseHandle.coveQueries.selectLibraryEntries(a).executeAsList()
            assertEquals(1, before.size)
            assertTrue(stores.settings.setHomeRecommendationRowHidden(a, "because-1", true))
            assertTrue(stores.settings.setHomeRecommendationRowHidden(a, "because-2", true))
            stores.profiles.activate(b)
            assertFalse(stores.settings.setHomeRecommendationRowHidden(a, "because-3", true))
            assertTrue(stores.settings.current().hiddenHomeRecommendationRows().isEmpty())
            assertTrue(stores.settings.setHomeRecommendationRowHidden(b, "because-1", true))
            stores.profiles.activate(a)
            assertTrue(stores.settings.setHomeRecommendationRowHidden(a, "because-1", false))
            assertEquals(listOf("because-2"), stores.settings.current().hiddenHomeRecommendationRows())
            assertTrue("greeting" in stores.settings.current().homeSectionsHidden)
            assertEquals(listOf("hero"), stores.settings.current().homeSectionOrder)
            assertEquals(before, stores.databaseHandle.coveQueries.selectLibraryEntries(a).executeAsList())
        }
        LocalStoreGraph.open(directory).use { stores ->
            stores.profiles.activate(a)
            assertEquals(listOf("because-2"), stores.settings.current().hiddenHomeRecommendationRows())
            stores.profiles.activate(b)
            assertEquals(listOf("because-1"), stores.settings.current().hiddenHomeRecommendationRows())
        }
    }
}
