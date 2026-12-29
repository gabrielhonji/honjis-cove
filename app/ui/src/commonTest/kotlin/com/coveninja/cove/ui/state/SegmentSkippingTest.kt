package com.coveninja.cove.ui.state

import com.coveninja.cove.shared.model.AppSettings
import com.coveninja.cove.shared.model.LabelledSegment
import com.coveninja.cove.shared.model.MediaTimestamps
import com.coveninja.cove.shared.model.SegmentKind
import com.coveninja.cove.shared.model.TimestampSegment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SegmentSkippingTest {
    @Test fun `external credit offset moves start and preserves EOF and post credits`() {
        val source = MediaTimestamps(credits = listOf(TimestampSegment(startMs = 2_899_000)))
        val adjusted = shiftedExternalSegments(source, com.coveninja.cove.shared.model.SegmentOffsets(creditsSeconds = -169), 3100.0)
        val segment = playbackSegments(adjusted, emptyList(), 3100.0).single()
        assertEquals(2730.0, segment.startSeconds)
        assertEquals(3100.0, segment.endSeconds)
        assertEquals(2_899_000L, source.credits.single().startMs)
    }

    @Test fun `credit offset does not skip known post credit scenes`() {
        val source = MediaTimestamps(credits = listOf(TimestampSegment(startMs = 100_000)), postCredits = listOf(TimestampSegment(startMs = 150_000, endMs = 160_000)))
        val adjusted = shiftedExternalSegments(source, com.coveninja.cove.shared.model.SegmentOffsets(creditsSeconds = -10), 200.0)
        val segment = playbackSegments(adjusted, emptyList(), 200.0).single()
        assertEquals(90.0, segment.startSeconds)
        assertEquals(150.0, segment.endSeconds)
    }

    @Test fun `embedded chapters are not shifted`() {
        val source = MediaTimestamps(intro = listOf(TimestampSegment(60_000, 90_000)))
        val adjusted = shiftedExternalSegments(source, com.coveninja.cove.shared.model.SegmentOffsets(introSeconds = 10), 600.0)
        val embedded = listOf(MediaChapter(index = 0, title = "Intro", startSeconds = 25.0), MediaChapter(index = 1, title = "Main", startSeconds = 55.0))
        assertEquals(25.0, playbackSegments(adjusted, embedded, 600.0).single().startSeconds)
    }

    @Test
    fun `open ended provider credits appear and can skip to the end`() {
        val timestamps = MediaTimestamps(credits = listOf(TimestampSegment(startMs = 2_899_042)))
        val segments = playbackSegments(timestamps, emptyList(), 3_100.0)
        val credits = segmentAt(2_900.0, segments)!!
        assertEquals(SegmentKind.Credits, credits.kind)
        assertTrue(AppSettings(autoSkipCredits = true).skipsAutomatically(credits.kind))
        assertEquals(3_099.0, skipTarget(credits, 2_903.0, 3_100.0, allowCreditsEnd = true))
    }

    private val intro = LabelledSegment(SegmentKind.Intro, 60.0, 90.0)

    @Test
    fun `the end of a segment is outside it`() {
        assertEquals(intro, segmentAt(60.0, listOf(intro)))
        assertEquals(intro, segmentAt(89.9, listOf(intro)))
        assertNull(segmentAt(90.0, listOf(intro)))
        assertNull(segmentAt(59.9, listOf(intro)))
    }

    @Test
    fun `the most recently started segment wins an overlap`() {
        val recap = LabelledSegment(SegmentKind.Recap, 0.0, 120.0)

        assertEquals(intro, segmentAt(70.0, listOf(recap, intro)))
    }

    // A credits roll that runs to the last frame is the normal case, and seeking
    // to its end just ends the episode.
    @Test
    fun `a segment running to the end of the file is not skipped`() {
        val credits = LabelledSegment(SegmentKind.Credits, 1400.0, 1440.0)

        assertNull(skipTarget(credits, positionSeconds = 1405.0, durationSeconds = 1441.0))
    }

    @Test
    fun `a jump too small to notice is not made`() {
        assertNull(skipTarget(intro, positionSeconds = 89.5, durationSeconds = 1440.0))
        assertEquals(90.0, skipTarget(intro, positionSeconds = 61.0, durationSeconds = 1440.0))
    }

    @Test
    fun `each segment kind reads its own setting`() {
        val onlyCredits = AppSettings(
            autoSkipIntro = false,
            autoSkipRecap = false,
            autoSkipCredits = true,
            autoSkipPreview = false,
        )

        assertTrue(onlyCredits.skipsAutomatically(SegmentKind.Credits))
        assertTrue(!onlyCredits.skipsAutomatically(SegmentKind.Intro))
        assertTrue(!onlyCredits.skipsAutomatically(SegmentKind.Recap))
        assertTrue(!onlyCredits.skipsAutomatically(SegmentKind.Preview))
    }

    // Two segments of the same kind in one episode must be tracked separately, or
    // skipping the first would suppress the second.
    @Test
    fun `segments of the same kind are told apart`() {
        val second = LabelledSegment(SegmentKind.Intro, 600.0, 630.0)

        assertTrue(intro.identity() != second.identity())
    }

    @Test
    fun `common embedded chapter aliases become semantic segments`() {
        assertAliases(
            SegmentKind.Intro,
            "intro", "introduction", "opening", "opening credits", "opening titles", "op",
        )
        assertAliases(
            SegmentKind.Recap,
            "recap", "previously on", "previous episode",
        )
        assertAliases(
            SegmentKind.Credits,
            "credits", "end credits", "ending credits", "closing credits",
            "closing titles", "outro", "ed",
        )
        assertAliases(
            SegmentKind.Preview,
            "preview", "next episode preview", "next episode", "next time", "next on",
        )
    }

    @Test
    fun `chapter title matching ignores case punctuation and numbering`() {
        val segments = playbackSegments(
            timestamps = MediaTimestamps.None,
            chapters = listOf(
                chapter(0, 10.0, "CHAPTER 03: Opening_Titles!!"),
                chapter(1, 40.0, "Main feature"),
            ),
            durationSeconds = 100.0,
        )

        assertEquals(listOf(LabelledSegment(SegmentKind.Intro, 10.0, 40.0)), segments)
    }

    @Test
    fun `embedded ranges end at the next chapter or the media duration`() {
        val segments = playbackSegments(
            timestamps = MediaTimestamps.None,
            chapters = listOf(
                chapter(0, 0.0, "Recap"),
                chapter(1, 30.0, "Story"),
                chapter(2, 90.0, "Next time"),
            ),
            durationSeconds = 120.0,
        )

        assertEquals(
            listOf(
                LabelledSegment(SegmentKind.Recap, 0.0, 30.0),
                LabelledSegment(SegmentKind.Preview, 90.0, 120.0),
            ),
            segments,
        )
    }

    @Test
    fun `embedded timing wins only for the kinds the media identifies`() {
        val timestamps = MediaTimestamps(
            intro = listOf(TimestampSegment(startMs = 60_000, endMs = 90_000)),
            credits = listOf(TimestampSegment(startMs = 500_000, endMs = 600_000)),
        )

        val segments = playbackSegments(
            timestamps = timestamps,
            chapters = listOf(
                chapter(0, 70.0, "Intro"),
                chapter(1, 100.0, "The story"),
            ),
            durationSeconds = 700.0,
        )

        assertEquals(
            listOf(
                LabelledSegment(SegmentKind.Intro, 70.0, 100.0),
                LabelledSegment(SegmentKind.Credits, 500.0, 600.0),
            ),
            segments,
        )
    }

    @Test
    fun `generic and unusable chapters do not become skip ranges`() {
        val segments = playbackSegments(
            timestamps = MediaTimestamps.None,
            chapters = listOf(
                chapter(0, -1.0, "Intro"),
                chapter(1, Double.NaN, "Recap"),
                chapter(2, 50.0, "Credits"),
                chapter(3, 50.0, "Chapter 4"),
                chapter(4, 100.0, "Preview"),
            ),
            durationSeconds = 0.0,
        )

        assertTrue(segments.isEmpty(), "was: $segments")
    }

    private fun assertAliases(kind: SegmentKind, vararg aliases: String) {
        aliases.forEach { alias ->
            val segments = playbackSegments(
                timestamps = MediaTimestamps.None,
                chapters = listOf(chapter(0, 10.0, alias), chapter(1, 20.0, "Story")),
                durationSeconds = 100.0,
            )
            assertEquals(kind, segments.single().kind, "alias: $alias")
        }
    }

    private fun chapter(index: Int, startSeconds: Double, title: String) =
        MediaChapter(index = index, title = title, startSeconds = startSeconds)
}
