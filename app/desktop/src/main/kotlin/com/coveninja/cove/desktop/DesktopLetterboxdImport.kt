package com.coveninja.cove.desktop

import com.coveninja.cove.backend.platform.DesktopConfigPaths
import com.coveninja.cove.shared.data.LibraryRepository
import com.coveninja.cove.ui.state.LetterboxdImportService
import com.coveninja.cove.ui.state.LetterboxdPreview
import com.coveninja.cove.ui.state.LetterboxdResult
import java.nio.file.Files
import java.nio.file.Path
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class DesktopLetterboxdImport(
    private val library: LibraryRepository,
    private val dataDirectory: Path = DesktopConfigPaths.dataDirectory(),
    private val resolverFactory: () -> ((String, String) -> Int?) = { LetterboxdTransfer.tmdbResolver() },
) : LetterboxdImportService {
    private var prepared: Path? = null
    override fun chooseFile(): String? {
        val chooser = JFileChooser().apply {
            dialogTitle = "Letterboxd ZIP / CSV"
            fileFilter = FileNameExtensionFilter("Letterboxd ZIP / CSV", "zip", "csv")
        }
        return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile?.absolutePath else null
    }

    override suspend fun prepare(path: String): LetterboxdPreview = withContext(Dispatchers.IO) {
        prepared = null
        val batch = LetterboxdInput.read(Path.of(path))
        require(batch.watched.isNotEmpty() || batch.watchlist.isNotEmpty()) { "No records" }
        val directory = Files.createTempDirectory(dataDirectory, "letterboxd-preview-")
        val columns = listOf("Name", "Title", "Year", "Rating", "Rating10", "tmdbID", "Letterboxd URI", "Watched Date", "Review", "Liked")
        val resolver = resolverFactory()
        val all = mutableListOf<Map<String, String>>()
        for ((kind, rows) in listOf("finished" to batch.watched, "watch_later" to batch.watchlist)) {
            if (rows.isEmpty()) continue
            val input = directory.resolve("$kind-input.csv")
            val output = directory.resolve("$kind-preview.csv")
            Files.writeString(input, LetterboxdTransfer.csv(listOf(columns) + rows.map { row -> columns.map {
                if (it == "Name") row["Name"]?.takeIf(String::isNotBlank) ?: row["Title"].orEmpty() else row[it].orEmpty()
            } }))
            LetterboxdTransfer.preview(input, kind, output, resolver)
            all += LetterboxdTransfer.parse(Files.readString(output))
        }
        val headers = all.first().keys.toList()
        val result = directory.resolve("combined.csv")
        Files.writeString(result, LetterboxdTransfer.csv(listOf(headers) + all.map { row -> headers.map { row[it].orEmpty() } }))
        prepared = result
        val matched = all.count { it["tmdbID"]?.toIntOrNull()?.let { id -> id > 0 } == true }
        LetterboxdPreview(batch.watched.size, batch.watchlist.size, batch.ratings, matched, all.size - matched)
    }

    override suspend fun apply(profileId: String): LetterboxdResult = withContext(Dispatchers.IO) {
        val input = requireNotNull(prepared) { "Prepare before importing" }
        val database = dataDirectory.resolve("cove.db")
        var counts: Map<String, Int>? = null
        library.withExternalImport(profileId) { counts = LetterboxdTransfer.applyUnlocked(input, database, profileId) }
        prepared = null
        val result = requireNotNull(counts)
        LetterboxdResult(result["imported"] ?: 0, result["ignored"] ?: 0, result["conflicts"] ?: 0, result["review"] ?: 0)
    }
}
