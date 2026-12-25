package com.coveninja.cove.desktop

import com.coveninja.cove.backend.LocalStoreGraph
import com.coveninja.cove.shared.data.EpisodeCompletion
import com.coveninja.cove.shared.data.ProfilesState
import com.coveninja.cove.shared.data.LibraryState
import com.coveninja.cove.shared.model.MediaType
import java.nio.file.Files
import kotlin.test.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout

class BulkEpisodeCompletionTest {
    @Test fun `bulk completion preserves later progress deduplicates and rejects changed profile`() = runBlocking {
        LocalStoreGraph.open(Files.createTempDirectory("bulk-episodes")).use { graph ->
            val profile=(graph.profiles.profiles.value as ProfilesState.Ready).activeProfileId
            graph.library.setEpisodeWatched(101,"Synthetic series","",0.0,4,8,20,true)
            val prior=graph.library.progress(101,MediaType.Tv,4,8)
            val selection=listOf(EpisodeCompletion(1,1,1200.0),EpisodeCompletion(1,2,1200.0),EpisodeCompletion(1,2,1200.0))
            graph.library.markEpisodesWatched(profile,101,"Synthetic series","",selection)
            graph.library.markEpisodesWatched(profile,101,"Synthetic series","",selection)
            assertEquals(3,graph.library.episodeWatchStates(101,MediaType.Tv).size)
            assertEquals(prior,graph.library.progress(101,MediaType.Tv,4,8))
            val first=graph.library.progress(101,MediaType.Tv,1,1)
            graph.library.markEpisodesWatched(profile,101,"Synthetic series","",listOf(EpisodeCompletion(1,1,1.0)))
            assertEquals(first,graph.library.progress(101,MediaType.Tv,1,1))
            val entry=(graph.library.entries.value as LibraryState.Ready).entries.single()
            assertEquals(4,entry.lastWatchedSeason);assertEquals(8,entry.lastWatchedEpisode)
            val other=graph.profiles.create("Other synthetic profile")
            assertTrue(graph.library.addToProfileWatchlist(other.id,202,MediaType.Movie,"Synthetic movie",""))
            assertFalse(graph.library.addToProfileWatchlist(other.id,202,MediaType.Movie,"Synthetic movie",""))
            assertEquals(profile,(graph.profiles.profiles.value as ProfilesState.Ready).activeProfileId)
            assertEquals(1,(graph.library.entries.value as LibraryState.Ready).entries.size)
            graph.profiles.activate(other.id)
            withTimeout(5_000) { graph.library.entries.first { it is LibraryState.Ready && it.entries.singleOrNull()?.tmdbId == 202 } }
            assertFails { graph.library.markEpisodesWatched(profile,101,"Synthetic series","",selection) }
            assertTrue(graph.library.episodeWatchStates(101,MediaType.Tv).isEmpty())
        }
    }
}
