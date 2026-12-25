package com.coveninja.cove.ui.state

import com.coveninja.cove.shared.model.SubtitleSource
import kotlin.test.*

class SubtitleSelectionTest {
    private fun subtitle(language: String, index: Int) = SubtitleSource("synthetic-$index", "https://example.test/$language/$index.srt", language)
    @Test fun `portuguese behind a large unrelated provider listing survives the download budget`() {
        val french = (1..30).map { subtitle("fr", it) }
        val portuguese = subtitle("pob", 31)
        assertTrue(portuguese in selectExternalSubtitles(french + portuguese, emptyList(), emptyList(), 12))
    }
    @Test fun `english and portuguese share budget and hidden languages consume no slots`() {
        val offered = (1..20).map { subtitle("eng", it) } + (1..20).map { subtitle("por", it) }
        val chosen = selectExternalSubtitles(offered, listOf("en", "pt"), emptyList(), 12)
        assertEquals(6, chosen.count { it.lang == "eng" })
        assertEquals(6, chosen.count { it.lang == "por" })
        assertTrue(selectExternalSubtitles(offered, emptyList(), listOf("pt"), 12).all { it.lang == "eng" })
        assertTrue(selectExternalSubtitles(offered, emptyList(), emptyList(), 0).isEmpty())
    }
    @Test fun `regional hiding is specific and generic portuguese is not relabelled`() {
        assertTrue(trackLanguageHidden("POB", listOf("pt-br")))
        assertFalse(trackLanguageHidden("por", listOf("pt-br")))
        assertTrue(trackLanguageHidden("pt-PT", listOf("pt")))
        assertFalse(trackLanguageHidden(null, listOf("fr")))
        val generic = subtitle("por", 1)
        assertEquals(listOf(generic), selectExternalSubtitles(listOf(generic), listOf("pt-br"), emptyList(), 12))
    }
}
