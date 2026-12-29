package com.coveninja.cove.ui.components.player

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SegmentOffsetDialogTest {
    @Test fun `signed minutes and seconds parse and format`() {
        assertEquals(-169L, parseSegmentOffset("-2:49"))
        assertEquals(169L, parseSegmentOffset("+2:49"))
        assertEquals("-2:49", formatSegmentOffset(-169))
        assertNull(parseSegmentOffset(listOf("2", "60").joinToString(":")))
        assertNull(parseSegmentOffset("not a time"))
    }
}
