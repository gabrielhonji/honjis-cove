package com.coveninja.cove.ui.pages.profile
import kotlin.test.*
class ImportReviewSearchTest {
    @Test fun `season suffix assists search without identifying a title automatically`() {
        assertEquals("Synthetic",parentTitleSearchQuery("Synthetic: Season 2"))
        assertEquals("Synthetic",parentTitleSearchQuery("Synthetic - Temporada 3"))
        assertEquals("Season of the Witch",parentTitleSearchQuery("Season of the Witch"))
    }
}
