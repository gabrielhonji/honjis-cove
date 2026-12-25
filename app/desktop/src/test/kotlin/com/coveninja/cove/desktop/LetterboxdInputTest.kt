package com.coveninja.cove.desktop

import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails

class LetterboxdInputTest {
    @Test fun `archive merges ratings by identity and leaves watchlist separate`() {
        val zip = Files.createTempFile("letterboxd", ".zip")
        ZipOutputStream(Files.newOutputStream(zip)).use { z ->
            fun entry(name: String, content: String) { z.putNextEntry(ZipEntry(name)); z.write(content.toByteArray()); z.closeEntry() }
            entry("watched.csv", "Name,Year,Letterboxd URI\nA,2020,https://example.invalid/a\n")
            entry("ratings.csv", "Name,Year,Letterboxd URI,Rating\nA,2020,https://example.invalid/a,4.5\n")
            entry("watchlist.csv", "Name,Year\nB,2021\n")
            entry("../unrelated.txt", "ignored")
        }
        val result = LetterboxdInput.read(zip)
        assertEquals(1, result.watched.size)
        assertEquals("4.5", result.watched.single()["Rating"])
        assertEquals(1, result.ratings)
        assertEquals(1, result.watchlist.size)
        assertEquals(false, Files.exists(zip.parent.resolve("unrelated.txt")))
    }
    @Test fun `csv recognizes watchlist and rejects unrelated formats`() {
        val root = Files.createTempDirectory("letterboxd-input")
        val list = root.resolve("watchlist.csv")
        Files.writeString(list, "Name,Year\nB,2021\n")
        assertEquals(1, LetterboxdInput.read(list).watchlist.size)
        val bad = root.resolve("bad.csv")
        Files.writeString(bad, "Wrong,Header\na,b\n")
        assertFails { LetterboxdInput.read(bad) }
    }
}
