package com.coveninja.cove.desktop

import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import kotlinx.serialization.json.*

/** UTF-8 CSV, including escaped quotes, commas, CRLF and quoted newlines. */
internal object LetterboxdTransfer {
    fun parse(text: String): List<Map<String,String>> {
        val rows = mutableListOf<List<String>>()
        val row = mutableListOf<String>(); val field = StringBuilder(); var quoted = false; var i = 0
        val input = text.removePrefix("\uFEFF")
        while (i < input.length) {
            val c = input[i++]
            when {
                c == '"' && quoted && i < input.length && input[i] == '"' -> { field.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { row.add(field.toString()); field.clear() }
                (c == '\n' || c == '\r') && !quoted -> {
                    if (c == '\r' && i < input.length && input[i] == '\n') i++
                    row.add(field.toString()); field.clear(); rows.add(row.toList()); row.clear()
                }
                else -> field.append(c)
            }
        }
        require(!quoted) { "Unclosed CSV quote" }
        if (field.isNotEmpty() || row.isNotEmpty()) { row.add(field.toString()); rows.add(row.toList()) }
        if (rows.isEmpty()) return emptyList()
        val headers = rows.first().map(String::trim)
        require(headers.distinct().size == headers.size) { "Duplicate CSV headers" }
        return rows.drop(1).filter { r -> r.any(String::isNotBlank) }.map { r ->
            require(r.size == headers.size) { "CSV column count mismatch" }
            headers.zip(r).toMap()
        }
    }
    fun csv(rows: List<List<String>>): String = rows.joinToString("\r\n", postfix="\r\n") { row -> row.joinToString(",") { "\"${it.replace("\"","\"\"")}\"" } }
    private val headers = listOf("tmdbID","Title","Year","Rating","WatchedDate","Status","Match","Letterboxd URI","Review","Liked","PosterPath","VoteAverage")
    private val resolvedArtwork = mutableMapOf<Int,Pair<String,Double>>()
    fun preview(input: Path, kind: String, output: Path, resolve: (String,String) -> Int?): Map<String,Int> {
        require(kind in setOf("finished","watch_later")); require(!Files.exists(output))
        val rows = parse(Files.readString(input))
        val cache = mutableMapOf<Pair<String,String>,Int?>()
        val prepared = rows.map { row ->
            val title = row["Name"] ?: row["Title"].orEmpty()
            val year = row["Year"].orEmpty()
            val id = row["tmdbID"]?.toIntOrNull()?.takeIf { it > 0 }
                ?: cache.getOrPut(title to year) { if (title.isNotBlank() && year.matches(Regex("[0-9]{4}"))) resolve(title,year) else null }
            val rating = row["Rating"]?.takeIf(String::isNotBlank) ?: row["Rating10"]?.toDoubleOrNull()?.let { (it/2).toString() }.orEmpty()
            require(rating.isEmpty() || rating.toDoubleOrNull()?.let { it.isFinite() && it in 0.0..5.0 } == true) { "Invalid rating" }
            val artwork = id?.let(resolvedArtwork::get)
            listOf(id?.toString().orEmpty(),title,year,rating,row["Watched Date"] ?: row["WatchedDate"].orEmpty(),kind,if(id == null) "REVIEW" else "MATCHED",row["Letterboxd URI"] ?: row["LetterboxdURI"].orEmpty(),row["Review"].orEmpty(),row["Liked"].orEmpty(),artwork?.first.orEmpty(),artwork?.second?.toString().orEmpty())
        }
        Files.writeString(output,csv(listOf(headers)+prepared))
        return mapOf("found" to rows.size,"matched" to prepared.count { it[0].isNotEmpty() },"review" to prepared.count { it[0].isEmpty() })
    }
    fun tmdbResolver(): (String,String) -> Int? {
        val key = com.coveninja.cove.backend.platform.DesktopBackendEnvironment.tmdbApiKey()
        val http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build()
        var failures = 0
        fun normalized(s: String) = java.text.Normalizer.normalize(s,java.text.Normalizer.Form.NFD).replace(Regex("\\p{M}"),"").lowercase().replace(Regex("[^\\p{L}\\p{N}]+")," ").trim()
        return { title,year ->
            if (failures >= 3) null else
            try {
                val query = URLEncoder.encode(title,Charsets.UTF_8)
                val request = HttpRequest.newBuilder(URI.create("https://api.themoviedb.org/3/search/movie?api_key=$key&query=$query&year=$year&language=en-US")).timeout(Duration.ofSeconds(15)).GET().build()
                val response = http.send(request,HttpResponse.BodyHandlers.ofString())
                if (response.statusCode() != 200) { failures += if (response.statusCode() in listOf(401,403,429)) 3 else 1; null } else {
                    failures = 0
                    val matches = Json.parseToJsonElement(response.body()).jsonObject["results"]!!.jsonArray.filter { item ->
                        val obj = item.jsonObject
                        obj["release_date"]?.jsonPrimitive?.content?.startsWith(year) == true && listOf("title","original_title").any { normalized(obj[it]?.jsonPrimitive?.content.orEmpty()) == normalized(title) }
                    }
                    matches.singleOrNull()?.jsonObject?.let { item ->
                        item["id"]?.jsonPrimitive?.intOrNull?.also { id ->
                            resolvedArtwork[id] = item["poster_path"]?.jsonPrimitive?.contentOrNull.orEmpty() to (item["vote_average"]?.jsonPrimitive?.doubleOrNull ?: 0.0)
                        }
                    }
                }
            } catch (_: Exception) { failures++; null } // Never print a request URL or API key.
        }
    }
    fun apply(input: Path, database: Path, profileId: String): Map<String,Int> {
        return com.coveninja.cove.desktop.backend.SingleInstanceLock(requireNotNull(database.parent),"honji-data.lock").use { lock ->
            check(lock.acquired) { "Close the application using this database before importing" }
            applyUnlocked(input,database,profileId)
        }
    }
    internal fun applyUnlocked(input: Path, database: Path, profileId: String): Map<String,Int> {
        val rows = parse(Files.readString(input))
        val root = requireNotNull(database.parent)
        val archive = root.resolveSibling("backups").resolve("letterboxd-${UUID.randomUUID()}")
        DataContinuity.backup(database,archive.resolve("before.db"))
        Files.copy(input,archive.resolve("source.csv")) // Keep reviews/favorites/date evidence not representable in Cove.
        var imported=0; var ignored=0; var conflicts=0; var review=0
        DataContinuity.open(database,false).use { db ->
            DataContinuity.validate(db)
            db.prepareStatement("SELECT 1 FROM profiles WHERE id=?").use { s -> s.setString(1,profileId); s.executeQuery().use { require(it.next()) { "Profile not found" } } }
            val reviewKind = "honji_import_review_v1"
            val oldReview = db.prepareStatement("SELECT json FROM legacy_payloads WHERE profile_id=? AND kind=?").use { st -> st.setString(1,profileId);st.setString(2,reviewKind);st.executeQuery().use { r -> if(r.next()) Json.decodeFromString<com.coveninja.cove.shared.data.ImportReviewBatch>(r.getString(1)) else com.coveninja.cove.shared.data.ImportReviewBatch() } }
            val reviewRecords = oldReview.records.associateBy { it.id }.toMutableMap()
            db.autoCommit=false
            try {
                for (row in rows) {
                    val stable = (row["Letterboxd URI"]?.takeIf(String::isNotBlank) ?: (row["Title"].orEmpty()+"|"+row["Year"].orEmpty()))+"|"+row["Status"].orEmpty()
                    val recordId = java.security.MessageDigest.getInstance("SHA-256").digest(stable.toByteArray()).joinToString("") { "%02x".format(it) }
                    val priorDecision = reviewRecords[recordId]
                    fun record(decision: String, reason: String = "identity") {
                        val candidates = row["ImportCandidates"]?.takeIf(String::isNotBlank)?.let { Json.decodeFromString<List<com.coveninja.cove.shared.data.ImportCandidate>>(it) }.orEmpty()
                        reviewRecords[recordId] = com.coveninja.cove.shared.data.ImportReviewRecord(recordId,row["Title"].orEmpty(),row["Year"].orEmpty(),row["Status"].orEmpty(),row["Rating"]?.toDoubleOrNull(),reason,candidates,decision)
                    }
                    if (priorDecision?.decision == "ignored") {ignored++;continue}
                    val id = row["tmdbID"]?.toIntOrNull()?.takeIf { it > 0 }
                    if (id == null) {
                        if(priorDecision?.decision in listOf("imported","existing")) {ignored++;continue}
                        review++;record("pending",row["ImportReason"] ?: "identity");continue
                    }
                    val type = row["MediaType"]?.takeIf(String::isNotBlank) ?: "movie"
                    require(type in setOf("movie","tv"))
                    val status = row["Status"].orEmpty(); require(status in setOf("finished","watch_later"))
                    val rating = row["Rating"]?.takeIf(String::isNotBlank)?.toDouble()?.also { require(it.isFinite() && it in 0.0..5.0) }
                    val existing = db.prepareStatement("SELECT status,rating FROM library_entries WHERE profile_id=? AND tmdb_id=? AND media_type=?").use { s ->
                        s.setString(1,profileId); s.setInt(2,id);s.setString(3,type); s.executeQuery().use { r -> if(r.next()) r.getString(1) to r.getObject(2)?.let { (it as Number).toDouble() } else null }
                    }
                    if (existing != null) {
                        if(existing.first != status || rating != null && existing.second != null && rating != existing.second) { conflicts++;record("pending","conflict");continue }
                        if(rating != null && existing.second == null) db.prepareStatement("UPDATE library_entries SET rating=?,updated_at=? WHERE profile_id=? AND tmdb_id=? AND media_type=?").use { s -> s.setDouble(1,rating);s.setString(2,Instant.now().toString());s.setString(3,profileId);s.setInt(4,id);s.setString(5,type);s.executeUpdate() }
                        ignored++;record("existing");continue
                    }
                    val now = Instant.now().toString()
                    val date = row["WatchedDate"]?.takeIf { it.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")) }?.let { java.time.LocalDate.parse(it).toString()+"T00:00:00Z" }
                    db.prepareStatement("INSERT INTO library_entries(id,profile_id,tmdb_id,media_type,title,status,rating,added_at,updated_at,last_watched_at,poster_path,vote_average) VALUES(?,?,?,?,?,?,?,?,?,?,?,?)").use { s ->
                        s.setString(1,UUID.randomUUID().toString());s.setString(2,profileId);s.setInt(3,id);s.setString(4,type);s.setString(5,row["Title"].orEmpty());s.setString(6,status);s.setObject(7,rating);s.setString(8,now);s.setString(9,now);s.setString(10,date);s.setString(11,row["PosterPath"].orEmpty());s.setDouble(12,row["VoteAverage"]?.toDoubleOrNull()?.takeIf { it.isFinite() && it in 0.0..10.0 } ?: 0.0);s.executeUpdate()
                    }
                    imported++;record("imported")
                }
                val reviewBatch = com.coveninja.cove.shared.data.ImportReviewBatch(records=reviewRecords.values.toList())
                db.prepareStatement("INSERT OR REPLACE INTO legacy_payloads(profile_id,kind,json,updated_at)VALUES(?,?,?,?)").use { st -> st.setString(1,profileId);st.setString(2,reviewKind);st.setString(3,Json.encodeToString(reviewBatch));st.setString(4,Instant.now().toString());st.executeUpdate() }
                db.commit()
            } catch(error: Exception) { db.rollback(); throw error }
        }
        return mapOf("found" to rows.size,"imported" to imported,"ignored" to ignored,"conflicts" to conflicts,"review" to review)
    }
    fun export(database: Path, profileId: String, kind: String, output: Path): Int {
        require(kind in setOf("finished","watch_later"));require(!Files.exists(output))
        val rows = DataContinuity.open(database).use { db ->
            DataContinuity.validate(db)
            db.prepareStatement("SELECT tmdb_id,title,rating,last_watched_at FROM library_entries WHERE profile_id=? AND media_type='movie' AND status=? ORDER BY tmdb_id").use { s ->
                s.setString(1,profileId);s.setString(2,kind);s.executeQuery().use { r -> buildList { while(r.next()) add(listOf(r.getString(1),r.getString(2),r.getString(3).orEmpty(),r.getString(4).orEmpty().take(10))) } }
            }
        }
        Files.writeString(output,csv(listOf(listOf("tmdbID","Title","Rating","WatchedDate"))+rows));return rows.size
    }
}
