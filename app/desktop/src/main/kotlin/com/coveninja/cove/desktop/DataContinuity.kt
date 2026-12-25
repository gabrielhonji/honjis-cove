package com.coveninja.cove.desktop

import com.coveninja.cove.backend.db.CoveDatabase
import java.nio.file.Files
import java.nio.file.Path
import java.sql.Connection
import java.sql.DriverManager
import java.time.Instant
import java.util.UUID

/** Local snapshots only. Never opens either source with write access. */
internal object DataContinuity {
    internal fun open(path: Path, readOnly: Boolean = true): Connection {
        Class.forName("org.sqlite.JDBC")
        require(Files.isRegularFile(path)) { "Database not found" }
        return DriverManager.getConnection("jdbc:sqlite:${path.toAbsolutePath().toUri()}${if (readOnly) "?mode=ro" else ""}")
    }
    private fun scalar(db: Connection, sql: String): Long = db.createStatement().use { s ->
        s.executeQuery(sql).use { r -> check(r.next()); r.getLong(1) }
    }
    internal fun validate(db: Connection) {
        check(scalar(db,"PRAGMA user_version") == CoveDatabase.Schema.version) { "Incompatible database version; no migration performed" }
        db.createStatement().use { s -> s.executeQuery("PRAGMA integrity_check").use { r -> check(r.next() && r.getString(1) == "ok") { "Database integrity check failed" } } }
    }
    fun inspect(path: Path): Map<String,Long> = open(path).use { db ->
        validate(db)
        listOf("profiles","library_entries","watch_progress","track_memory","source_memory").associateWith { scalar(db,"SELECT count(*) FROM $it") }
    }
    fun activeProfile(path: Path): String = open(path).use { db ->
        validate(db)
        db.createStatement().use { s -> s.executeQuery("SELECT profile_id FROM active_profile WHERE singleton=1").use { r -> check(r.next());r.getString(1) } }
    }
    fun backup(source: Path, destination: Path): Map<String,Long> {
        require(!Files.exists(destination)) { "Backup destination already exists" }
        destination.parent?.let(Files::createDirectories)
        open(source).use { db ->
            validate(db)
            db.prepareStatement("VACUUM main INTO ?").use { s -> s.setString(1,destination.toAbsolutePath().toString()); s.execute() }
        }
        return inspect(destination)
    }
    /** Prepares a NEW database; conflicts never overwrite existing personal records. */
    fun prepare(original: Path, candidate: Path, destination: Path): Map<String,Long> {
        if (Files.exists(destination)) return inspect(destination) + ("already_prepared" to 1L)
        require(destination.toAbsolutePath().normalize() != original.toAbsolutePath().normalize())
        require(destination.toAbsolutePath().normalize() != candidate.toAbsolutePath().normalize())
        val root = requireNotNull(destination.parent)
        Files.createDirectories(root)
        val backups = root.resolveSibling("backups").resolve(Instant.now().toString().replace(':','-')+"-"+UUID.randomUUID())
        val originalBackup = backups.resolve("original.db")
        val candidateBackup = backups.resolve("candidate.db")
        backup(original,originalBackup)
        backup(candidate,candidateBackup)
        val excludedOrphans = linkedMapOf<String,Long>()
        val stage = root.resolve("continuity-${UUID.randomUUID()}.staging")
        Files.copy(candidateBackup,stage)
        try {
            open(stage,false).use { db ->
                db.createStatement().use { it.execute("PRAGMA foreign_keys=ON") }
                db.prepareStatement("ATTACH DATABASE ? AS incoming").use { s -> s.setString(1,originalBackup.toString()); s.execute() }
                check(scalar(db,"SELECT count(*) FROM incoming.profiles i JOIN main.profiles p ON i.id=p.id") == 0L) { "Profile IDs conflict; both backups retained; no data overwritten" }
                val tables = db.createStatement().use { s -> s.executeQuery("SELECT name FROM incoming.sqlite_master WHERE type='table'").use { r -> buildList { while(r.next()) add(r.getString(1)) } } }
                fun columns(schema: String, table: String): List<String> = db.createStatement().use { s ->
                    s.executeQuery("PRAGMA $schema.table_info(\"$table\")").use { r -> buildList { while(r.next()) add(r.getString("name")) } }
                }
                val scoped = tables.filter { "profile_id" in columns("incoming",it) && it !in setOf("active_profile","tracker_sessions","calendar_cache","insights_cache") }
                for (table in scoped + "profiles") check(columns("main",table) == columns("incoming",table)) { "Incompatible table layout; no data overwritten" }
                db.autoCommit = false
                try {
                    // Keep imported profiles distinct; only the candidate's primary remains primary.
                    db.createStatement().use { it.executeUpdate("INSERT INTO main.profiles SELECT id,name,0,NULL,name_updated_at FROM incoming.profiles") }
                    for (table in scoped) {
                        // Deleted-profile remnants stay in the source backup, never
                        // assigned to another person or inserted with foreign keys off.
                        val orphanCount = scalar(db,"SELECT count(*) FROM incoming.\"$table\" WHERE profile_id NOT IN (SELECT id FROM incoming.profiles)")
                        if (orphanCount > 0) excludedOrphans[table] = orphanCount
                        db.createStatement().use { it.executeUpdate("INSERT INTO main.\"$table\" SELECT * FROM incoming.\"$table\" WHERE profile_id IN (SELECT id FROM incoming.profiles)") }
                    }
                    db.createStatement().use { s -> s.executeQuery("PRAGMA foreign_key_check").use { r -> check(!r.next()) { "Foreign key conflict; no data overwritten" } } }
                    db.commit()
                } catch(error: Exception) { db.rollback(); throw error }
            }
            inspect(stage)
            Files.move(stage,destination) // No REPLACE_EXISTING, including competing preparations.
            Files.writeString(root.resolve("CONTINUIDADE.txt"),"Prepared ${Instant.now()}\nBackups: $backups\nOriginal and candidate preserved. Imported profiles remain distinct. Account/tracker sessions and caches are not imported.\nDeleted-profile remnants preserved only in original.db backup: $excludedOrphans\n")
            return inspect(destination) + ("preserved_orphan_rows_in_backup" to excludedOrphans.values.sum())
        } finally { Files.deleteIfExists(stage) }
    }
}
