package com.coveninja.cove.ui.state

import com.coveninja.cove.ui.model.MediaEpisode
import com.coveninja.cove.ui.model.MediaSeason
import kotlin.test.*
import kotlinx.coroutines.test.runTest

class EpisodeCompletionSelectionTest {
    @Test fun `range includes prior seasons and stops at target without writing partial metadata`() = runTest {
        val seasons=listOf(MediaSeason(1,"One",episodeCount=3),MediaSeason(2,"Two",episodeCount=3))
        val loaded=mutableListOf<Int>()
        val selected=episodeCompletionsThrough(seasons,2,2) { season ->
            loaded.add(season.number)
            (1..3).map { MediaEpisode("${season.number}-$it",it,"Synthetic") }
        }
        assertEquals(listOf(1,2),loaded)
        assertEquals(listOf(1 to 1,1 to 2,1 to 3,2 to 1,2 to 2),selected.map { it.first to it.second.number })
        assertFails { episodeCompletionsThrough(seasons.drop(1),2,2) { emptyList() } }
        assertFails { episodeCompletionsThrough(seasons,2,2) { emptyList() } }
    }
}
