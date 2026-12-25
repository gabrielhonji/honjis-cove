package com.coveninja.cove.ui.pages.home

import com.coveninja.cove.shared.model.AppSettings
import com.coveninja.cove.shared.model.Media
import com.coveninja.cove.shared.model.MediaType
import com.coveninja.cove.shared.model.homeRecommendationRowKey
import com.coveninja.cove.shared.model.withHomeRecommendationRowHidden
import com.coveninja.cove.ui.model.toUiMedia
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HomeRowVisibilityTest {
    private val items = (1..6).map { Media(it, title = "Synthetic $it", mediaType = MediaType.Movie).toUiMedia() }
    private fun row(id: String) = HomeRail(id, id, "Synthetic row", "lucide:heart", items, section = HomeSectionKind.BecauseYouWatched.key)

    @Test
    fun `hiding a source row preserves another row in the same family before deduplication`() {
        val settings = AppSettings().withHomeRecommendationRowHidden("because-1", true)
        val visible = settings.homeLayout().visibleRails(listOf(row("because-1"), row("because-2")))
        assertEquals(listOf("because-2"), visible.map { it.id })
        assertEquals(items, visible.single().media)
        assertTrue(!settings.homeLayout().isHidden(HomeSectionKind.BecauseYouWatched))
    }

    @Test
    fun `restoring one row preserves other hidden rows and the existing family switch`() {
        val settings = AppSettings(homeSectionsHidden = listOf(HomeSectionKind.BecauseYouWatched.key))
            .withHomeRecommendationRowHidden("because-1", true)
            .withHomeRecommendationRowHidden("because-2", true)
            .withHomeRecommendationRowHidden("because-1", false)
        assertTrue(homeRecommendationRowKey("because-2") in settings.homeSectionsHidden)
        assertTrue(homeRecommendationRowKey("because-1") !in settings.homeSectionsHidden)
        assertTrue(settings.homeLayout().visibleRails(listOf(row("because-1"), row("because-2"))).isEmpty())
    }
}
