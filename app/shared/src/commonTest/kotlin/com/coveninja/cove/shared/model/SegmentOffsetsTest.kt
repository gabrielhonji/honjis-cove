package com.coveninja.cove.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals

class SegmentOffsetsTest {
    @Test fun `season overrides series without affecting another profile`() {
        val settings = AppSettings(segmentOffsets = mapOf(seriesOffsetKey(99) to SegmentOffsets(creditsSeconds = -30), seasonOffsetKey(99, 1) to SegmentOffsets(creditsSeconds = -169)))
        assertEquals(-169L, settings.offsetsFor(99, 1).creditsSeconds)
        assertEquals(-30L, settings.offsetsFor(99, 2).creditsSeconds)
        assertEquals(0L, AppSettings().offsetsFor(99, 1).creditsSeconds)
    }
}
