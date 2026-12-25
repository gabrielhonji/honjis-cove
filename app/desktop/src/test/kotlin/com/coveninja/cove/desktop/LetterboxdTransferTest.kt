package com.coveninja.cove.desktop

import com.coveninja.cove.backend.LocalStoreGraph
import java.nio.file.Files
import java.sql.DriverManager
import kotlin.test.*

class LetterboxdTransferTest {
    @Test fun `CSV quotes BOM ambiguity duplicates profile scope and export round trip`() {
        val root = Files.createTempDirectory("letterboxd-fixture")
        val input=root.resolve("ratings.csv"); val preview=root.resolve("preview.csv")
        Files.writeString(input,"\uFEFFName,Year,Rating,Letterboxd URI,Review\r\n\"A, film\",2020,4.5,https://example.invalid/a,\"line 1\nline \"\"2\"\"\"\r\nUnresolved,2021,3,https://example.invalid/b,\r\n")
        val counts=LetterboxdTransfer.preview(input,"finished",preview) { title,_ -> if(title=="A, film") 101 else null }
        assertEquals(1,counts["matched"]);assertEquals(1,counts["review"])
        assertEquals("line 1\nline \"2\"",LetterboxdTransfer.parse(Files.readString(preview))[0]["Review"])
        LocalStoreGraph.open(root.resolve("data")).close()
        val db=root.resolve("data/cove.db")
        val profile=DriverManager.getConnection("jdbc:sqlite:$db").use { c -> c.createStatement().use { s -> s.executeQuery("SELECT id FROM profiles").use { r -> r.next();r.getString(1) } } }
        assertEquals(1,LetterboxdTransfer.apply(preview,db,profile)["imported"])
        assertEquals(0,LetterboxdTransfer.apply(preview,db,profile)["imported"])
        val tv=root.resolve("tv.csv")
        Files.writeString(tv,"tmdbID,Title,Status,Rating,MediaType\n101,Synthetic series,finished,4.0,tv\n")
        assertEquals(1,LetterboxdTransfer.apply(tv,db,profile)["imported"])
        assertEquals(0,LetterboxdTransfer.apply(tv,db,profile)["imported"])
        kotlinx.coroutines.runBlocking {
            LocalStoreGraph.open(root.resolve("data")).use { graph ->
                val pending=graph.library.importReview(profile).records.single { it.decision=="pending" }
                graph.library.resolveImportReview(profile,pending.id,null,ignore=true)
            }
        }
        assertEquals(0,LetterboxdTransfer.apply(preview,db,profile)["review"])
        val output=root.resolve("out.csv")
        assertEquals(1,LetterboxdTransfer.export(db,profile,"finished",output))
        assertEquals("4.5",LetterboxdTransfer.parse(Files.readString(output))[0]["Rating"])
        assertFails { LetterboxdTransfer.apply(preview,db,"other-profile") }
        com.coveninja.cove.desktop.backend.SingleInstanceLock(db.parent,"honji-data.lock").use { lock ->
            assertTrue(lock.acquired)
            assertFails { LetterboxdTransfer.apply(preview,db,profile) }
        }
        assertFails { LetterboxdTransfer.parse("a,b\n\"unclosed,b") }
    }
}
