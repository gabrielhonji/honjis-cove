package com.coveninja.cove.desktop

import com.coveninja.cove.backend.LocalStoreGraph
import com.coveninja.cove.shared.data.*
import com.coveninja.cove.shared.model.*
import java.nio.file.Files
import java.sql.DriverManager
import kotlinx.coroutines.runBlocking
import kotlin.test.*

class ImportReviewTest {
    @Test fun `review decisions persist and cannot affect another profile`() = runBlocking {
        val root=Files.createTempDirectory("import-review")
        lateinit var target:String
        LocalStoreGraph.open(root).use { g ->
            target=(g.profiles.profiles.value as ProfilesState.Ready).activeProfileId
            g.profiles.rename(target,"Honji")
            g.profiles.create("Synthetic B");g.profiles.create("Synthetic C");val test=g.profiles.create("Teste")
            assertEquals(listOf("Honji","Synthetic B","Synthetic C","Teste"),(g.profiles.profiles.value as ProfilesState.Ready).profiles.map{it.name})
            val json="""{"imported":2,"records":[{"id":"one","title":"Synthetic","year":"2020","status":"finished","rating":4.5,"reason":"identity"},{"id":"two","title":"Ignored","year":"2021","status":"watch_later","reason":"identity"}]}"""
            DriverManager.getConnection("jdbc:sqlite:${root.resolve("cove.db")}").use { db ->
                db.prepareStatement("INSERT INTO legacy_payloads(profile_id,kind,json,updated_at) VALUES(?,'honji_import_review_v1',?,'')").use {s ->s.setString(1,target);s.setString(2,json);s.executeUpdate()}
            }
            g.library.resolveImportReview(target,"one",ImportCandidate(123,"Synthetic","2020"))
            g.library.resolveImportReview(target,"one",ImportCandidate(123,"Synthetic","2020"))
            g.library.resolveImportReview(target,"two",null,ignore=true)
            assertEquals(listOf("imported","ignored"),g.library.importReview(target).records.map{it.decision})
            val entry=(g.library.entries.value as LibraryState.Ready).entries.single()
            assertEquals(4.5,entry.rating);assertEquals(LibraryStatus.Finished,entry.status)
            g.library.setEpisodeWatched(999,"Series","",0.0,1,1,20,true)
            g.library.setEpisodeWatched(999,"Series","",0.0,2,1,20,true)
            val later=g.library.progress(999,MediaType.Tv,2,1)
            g.library.markSeasonUnwatched(target,999,1)
            assertEquals(later,g.library.progress(999,MediaType.Tv,2,1))
            assertFalse(g.library.episodeWatchStates(999,MediaType.Tv).getValue(1 to 1))
            g.library.markSeasonUnwatched(target,999,2)
            val cleared=(g.library.entries.value as LibraryState.Ready).entries.single {it.tmdbId==999}
            assertNull(cleared.lastWatchedSeason);assertNull(cleared.lastWatchedEpisode)
            g.profiles.activate(test.id)
            assertFails {g.library.resolveImportReview(target,"two",null,ignore=true)}
            assertTrue(g.library.importReview(test.id).records.isEmpty())
            assertFails {g.library.markSeasonUnwatched(target,999,2)}
        }
        LocalStoreGraph.open(root).use {g ->g.profiles.activate(target);assertEquals("imported",g.library.importReview(target).records.first().decision)}
    }
}
