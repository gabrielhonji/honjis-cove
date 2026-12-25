package com.coveninja.cove.ui.state

import com.coveninja.cove.shared.model.MediaTimestamps
import com.coveninja.cove.shared.model.TimestampSegment
import kotlin.test.*

class SegmentSkipTimerTest {
    @Test fun `cancel applies only to this segment and this playback`() {
        val timer = SegmentSkipTimer(3)
        timer.enter("intro-at-0")
        assertFalse(timer.advance(2000, true))
        timer.cancel("intro-at-0")
        assertFalse(timer.advance(10000, true))
        timer.enter("credits-at-100")
        assertFalse(timer.advance(2999, true))
        assertTrue(timer.advance(1, true))
        timer.enter("intro-at-0")
        assertFalse(timer.advance(10000, true))
        val nextPlayback = SegmentSkipTimer(3)
        nextPlayback.enter("intro-at-0")
        assertTrue(nextPlayback.advance(3000, true))
    }

    @Test fun `pause and buffering do not spend the countdown`() {
        val timer = SegmentSkipTimer(3)
        timer.enter("intro")
        assertFalse(timer.advance(60000, false))
        assertEquals(3000L, timer.remainingMillis)
        assertFalse(timer.advance(1000, true))
        timer.enter("intro") // a status refresh must not reset the countdown
        assertEquals(2000L, timer.remainingMillis)
        assertTrue(timer.advance(2000, true))
    }

    @Test fun `credits skip cannot cross a known post credits scene`() {
        val segments = playbackSegments(MediaTimestamps(
            credits = listOf(TimestampSegment(100000, 120000)),
            postCredits = listOf(TimestampSegment(110000, 115000)),
        ), emptyList(), 120.0)
        assertEquals(110.0, segments.single().endSeconds)
        assertEquals(110.0, skipTarget(segments.single(), 103.0, 120.0))
    }
    @Test fun `explicit credits skip reaches the natural end without parking at eof`() {
        val credits = com.coveninja.cove.shared.model.LabelledSegment(com.coveninja.cove.shared.model.SegmentKind.Credits, 100.0, 120.0)
        assertNull(skipTarget(credits, 103.0, 120.0))
        assertEquals(119.0, skipTarget(credits, 103.0, 120.0, allowCreditsEnd = true))
        assertNull(skipTarget(credits.copy(kind = com.coveninja.cove.shared.model.SegmentKind.Intro), 103.0, 120.0, allowCreditsEnd = true))
    }
}
