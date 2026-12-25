package com.coveninja.cove.desktop

import com.coveninja.cove.backend.LocalStoreGraph
import com.coveninja.cove.shared.model.MediaType
import java.nio.file.Files
import java.sql.DriverManager
import kotlin.test.*
import kotlinx.coroutines.runBlocking

class DataContinuityTest {
    @Test fun `snapshots preserve two profiles progress ratings and idempotence without changing sources`() = runBlocking {
        val root = Files.createTempDirectory("honji-continuity")
        for ((name,id) in listOf("original" to 100,"candidate" to 200)) {
            LocalStoreGraph.open(root.resolve(name)).use { graph ->
                graph.library.add(id,MediaType.Movie,"Synthetic $id")
                graph.library.setRating(id,MediaType.Movie,4.0)
                graph.library.setEpisodeWatched(id+1,"Synthetic series","",0.0,1,2,20,true)
            }
        }
        val original = root.resolve("original/cove.db")
        val candidate = root.resolve("candidate/cove.db")
        DriverManager.getConnection("jdbc:sqlite:$original").use { db ->
            db.createStatement().use { it.executeUpdate("INSERT INTO library_entries(id,profile_id,tmdb_id,media_type,title,status,added_at,updated_at) VALUES('orphan','deleted-profile',300,'movie','Orphan synthetic','finished','','')") }
        }
        val before = Files.readAllBytes(original)
        val destination = root.resolve("stable/cove.db")
        val result = DataContinuity.prepare(original,candidate,destination)
        assertEquals(2L,result["profiles"])
        assertEquals(1L,result["preserved_orphan_rows_in_backup"])
        assertEquals(4L,result["library_entries"])
        assertTrue(Files.readString(root.resolve("stable/CONTINUIDADE.txt")).contains("library_entries=1"))
        assertEquals(2L,result["watch_progress"])
        assertContentEquals(before,Files.readAllBytes(original))
        assertEquals(1L,DataContinuity.prepare(original,candidate,destination)["already_prepared"])
        DriverManager.getConnection("jdbc:sqlite:$destination").use { db ->
            db.createStatement().use { s -> s.executeQuery("SELECT count(*) FROM library_entries WHERE rating=4").use { r -> r.next(); assertEquals(2,r.getInt(1)) } }
        }
        assertFails { DataContinuity.backup(original,destination) }
        DriverManager.getConnection("jdbc:sqlite:$candidate").use { db -> db.createStatement().use { it.execute("PRAGMA user_version=999") } }
        assertFails { DataContinuity.prepare(original,candidate,root.resolve("future/cove.db")) }
        assertFalse(Files.exists(root.resolve("future/cove.db")))
    }
}
