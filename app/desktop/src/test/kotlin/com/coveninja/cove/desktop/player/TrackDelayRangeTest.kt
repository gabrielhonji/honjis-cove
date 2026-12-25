package com.coveninja.cove.desktop.player

import kotlin.test.Test
import kotlin.test.assertEquals

class TrackDelayRangeTest {
    @Test fun `large finite offsets reach the host without ten second clipping`() {
        assertEquals(120.0, clampTrackDelay(120.0))
        assertEquals(-120.0, clampTrackDelay(-120.0))
        assertEquals(0.0, clampTrackDelay(Double.NaN))
        assertEquals(0.0, clampTrackDelay(Double.POSITIVE_INFINITY))
    }
}
