package com.coveninja.cove.backend.content

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertEquals

class FuzzyTitleSearchTest {
    @Test fun `one letter errors match English and Portuguese titles`() {
        assertTrue(isSingleTypo("10 things i hate about yoe", "10 Things I Hate About You"))
        assertTrue(isSingleTypo("10 coisas que odeio em voci", "10 Coisas que Eu Odeio em Você"))
        assertTrue(isSingleTypo("10 things i hate about yo", "10 Things I Hate About You"))
        assertTrue(isSingleTypo("Interstelar", "Interstellar"))
        assertFalse(isSingleTypo("10 things i hate about bob", "10 Things I Hate About You"))
    }

    @Test fun `fallback is bounded and tries omitting the last word first`() {
        val variants = typoFallbackQueries("10 things i hate about yoe")
        assertEquals("10 things i hate about", variants.first())
        assertTrue(variants.size <= 4)
        assertTrue(typoFallbackQueries("alien").isEmpty())
        assertEquals(listOf("Interste", "Interstel"), typoFallbackQueries("Interstelar"))
        assertEquals(listOf("Star", "Wors"), typoFallbackQueries("Star Wors"))
    }
}
