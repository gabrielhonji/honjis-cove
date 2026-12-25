package com.coveninja.cove.ui.state

import com.coveninja.cove.shared.model.StreamSource
import kotlin.test.*

class SourceResolutionGroupsTest {
    private fun source(name: String) = StreamChoice(StreamSource(name = name), StreamCompatibility(codecLabel = null, support = VideoDecoderSupport.Hardware))
    @Test fun `resolution step has exact counts keeps ranked order and includes unknown`() {
        val a = source("Synthetic 1080p A")
        val b = source("Synthetic 1080p B")
        val unknown = source("Synthetic unknown")
        val groups = groupSourcesByResolution(listOf(a, unknown, source("Synthetic 4K"), b))
        assertEquals(listOf("4K", "1080p", "Unknown resolution"), groups.keys.toList())
        assertEquals(listOf(a, b), groups["1080p"])
        assertEquals(listOf(unknown), groups["Unknown resolution"])
        assertEquals(4, groups.values.sumOf { it.size })
        assertTrue(groupSourcesByResolution(emptyList()).isEmpty())
    }
    @Test fun `different files in one season pack do not share release identity`() {
        val first = StreamSource(infoHash = "a".repeat(40), fileIdx = 1)
        val second = first.copy(fileIdx = 2)
        assertNotEquals(first.releaseKey(), second.releaseKey())
        assertEquals(first.releaseKey(), first.copy(infoHash = "A".repeat(40)).releaseKey())
    }
}
