package com.coveninja.cove.ui.state

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TrackDelayInputTest {
    @Test fun `display removes binary noise and preserves signed large and fine offsets`() {
        assertEquals("-2.7",formatTrackDelayInput(-2.6999999999999997))
        assertEquals("-120",formatTrackDelayInput(-120.0))
        assertEquals("0.15",formatTrackDelayInput(0.15))
        assertEquals("0",formatTrackDelayInput(-0.0))
        assertEquals(1e20,parseTrackDelaySeconds(formatTrackDelayInput(1e20)))
    }
    @Test
    fun `signed decimal offsets accept a dot or comma in seconds`() {
        assertEquals(2.5, parseTrackDelaySeconds(" +2,5 "))
        assertEquals(-0.15, parseTrackDelaySeconds("-0.15"))
        assertEquals(0.0, parseTrackDelaySeconds("0"))
        assertEquals(-10.0, parseTrackDelaySeconds("-10"))
        assertEquals(10.0, parseTrackDelaySeconds("10"))
        assertEquals(120.0, parseTrackDelaySeconds("120"))
        assertEquals(-120.0, parseTrackDelaySeconds("-120"))
    }

    @Test
    fun `invalid and nonfinite values cannot reach the player`() {
        for (input in listOf("", "abc", "1,2.3", "NaN", "Infinity", "1e309")) {
            assertNull(parseTrackDelaySeconds(input), input)
        }
    }
}
