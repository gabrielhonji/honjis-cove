package com.coveninja.cove.desktop

import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/** Reads only known Letterboxd CSV members, with no archive extraction. */
internal object LetterboxdInput {
    private const val MAX_CSV = 10_000_000
    data class Batch(val watched: List<Map<String, String>>, val watchlist: List<Map<String, String>>) {
        val ratings: Int get() = watched.count { !it["Rating"].isNullOrBlank() }
    }
    private fun rows(bytes: ByteArray): List<Map<String, String>> {
        require(bytes.size <= MAX_CSV) { "CSV too large" }
        val parsed = LetterboxdTransfer.parse(bytes.toString(Charsets.UTF_8))
        require(parsed.all { "Name" in it || "Title" in it }) { "Not a Letterboxd CSV" }
        return parsed
    }
    fun read(path: Path): Batch {
        require(Files.isRegularFile(path))
        if (path.fileName.toString().endsWith(".csv", ignoreCase = true)) {
            require(Files.size(path) <= MAX_CSV)
            val parsed = rows(Files.readAllBytes(path))
            return if (path.fileName.toString().equals("watchlist.csv", ignoreCase = true)) Batch(emptyList(), parsed)
                else Batch(parsed, emptyList())
        }
        require(path.fileName.toString().endsWith(".zip", ignoreCase = true)) { "Select a Letterboxd ZIP or CSV" }
        return ZipFile(path.toFile()).use { zip ->
            fun readMember(name: String): List<Map<String, String>> {
                val entry = zip.getEntry(name) ?: return emptyList()
                require(!entry.isDirectory && entry.size in 0..MAX_CSV.toLong()) { "Invalid archive entry" }
                val bytes = zip.getInputStream(entry).use { it.readNBytes(MAX_CSV + 1) }
                return rows(bytes)
            }
            val watched = readMember("watched.csv")
            val rated = readMember("ratings.csv")
            val watchlist = readMember("watchlist.csv")
            require(watched.isNotEmpty() || rated.isNotEmpty() || watchlist.isNotEmpty()) { "No Letterboxd records" }
            fun identity(row: Map<String, String>): String = row["Letterboxd URI"]?.takeIf(String::isNotBlank)
                ?: "${row["Name"] ?: row["Title"].orEmpty()}|${row["Year"].orEmpty()}"
            val merged = linkedMapOf<String, Map<String, String>>()
            watched.forEach { merged[identity(it)] = it }
            rated.forEach { row -> val id = identity(row); merged[id] = merged[id].orEmpty() + row }
            Batch(merged.values.toList(), watchlist)
        }
    }
}
