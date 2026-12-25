package com.coveninja.cove.ui.state

import androidx.compose.runtime.staticCompositionLocalOf

data class LetterboxdPreview(val watched: Int, val watchlist: Int, val ratings: Int, val matched: Int, val review: Int)
data class LetterboxdResult(val imported: Int, val ignored: Int, val conflicts: Int, val review: Int)

/** The desktop host supplies the file picker and local importer. */
interface LetterboxdImportService {
    fun chooseFile(): String?
    suspend fun prepare(path: String): LetterboxdPreview
    suspend fun apply(profileId: String): LetterboxdResult
}

val LocalLetterboxdImportService = staticCompositionLocalOf<LetterboxdImportService?> { null }
