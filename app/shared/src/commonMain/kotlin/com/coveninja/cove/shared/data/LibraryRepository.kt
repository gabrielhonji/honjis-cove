package com.coveninja.cove.shared.data

import com.coveninja.cove.shared.model.LibraryEntry
import com.coveninja.cove.shared.model.LibraryStatus
import com.coveninja.cove.shared.model.MediaType
import com.coveninja.cove.shared.model.WatchProgress
import com.coveninja.cove.shared.network.WatchProgressRequest
import kotlinx.coroutines.flow.StateFlow

sealed interface LibraryState {
    data object Loading : LibraryState
    data class Ready(val entries: List<LibraryEntry>) : LibraryState
    data class Failed(val message: String) : LibraryState
}

interface LibraryRepository {
    /** Serializes a desktop import with other library mutations and reloads visible state. */
    suspend fun withExternalImport(profileId: String, write: () -> Unit) {
        throw UnsupportedOperationException("External import unavailable")
    }
    val supportsImportReview: Boolean get() = false
    suspend fun importReview(profileId: String): ImportReviewBatch = ImportReviewBatch()
    suspend fun resolveImportReview(profileId: String, recordId: String, choice: ImportCandidate?, ignore: Boolean = false, replaceConflict: Boolean = false) { throw UnsupportedOperationException("Import review unavailable") }
    val supportsBulkEpisodeWrites: Boolean get() = false
    val supportsProfileWatchlistWrites: Boolean get() = false
    suspend fun addToProfileWatchlist(profileId: String, tmdbId: Int, mediaType: MediaType, title: String, posterPath: String): Boolean =
        throw UnsupportedOperationException("Profile watchlists unavailable on this connection")
    suspend fun markEpisodesWatched(profileId: String, tmdbId: Int, title: String, posterPath: String, episodes: List<EpisodeCompletion>) {
        throw UnsupportedOperationException("Bulk episode writes unavailable on this connection")
    }
    suspend fun markSeasonUnwatched(profileId: String, tmdbId: Int, season: Int) {
        throw UnsupportedOperationException("Bulk episode writes unavailable on this connection")
    }
    val entries: StateFlow<LibraryState>

    /**
     * Resume points for the active profile, newest first.
     *
     * This is observable independently from [entries] because playback updates it
     * repeatedly. Consumers that decorate cards must not use a library reload as a
     * proxy invalidation signal for one changed progress row.
     */
    val watchProgress: StateFlow<List<WatchProgress>>
    suspend fun add(
        tmdbId: Int,
        mediaType: MediaType,
        title: String,
        posterPath: String = "",
        voteAverage: Double = 0.0,
    )
    suspend fun remove(tmdbId: Int, mediaType: MediaType)
    suspend fun setStatus(tmdbId: Int, mediaType: MediaType, status: LibraryStatus)
    suspend fun setRating(tmdbId: Int, mediaType: MediaType, rating: Double?)
    suspend fun setDismissed(tmdbId: Int, mediaType: MediaType, dismissed: Boolean)
    suspend fun episodeWatchStates(
        tmdbId: Int,
        mediaType: MediaType,
    ): Map<Pair<Int, Int>, Boolean>
    suspend fun setEpisodeWatched(
        tmdbId: Int,
        title: String,
        posterPath: String,
        voteAverage: Double,
        season: Int,
        episode: Int,
        runtimeMinutes: Int?,
        watched: Boolean,
    )

    /** Null when the title has never been played. Season and episode are ignored for movies. */
    suspend fun progress(
        tmdbId: Int,
        mediaType: MediaType,
        season: Int? = null,
        episode: Int? = null,
    ): WatchProgress?

    /**
     * Upserts the resume point. Called repeatedly during playback, so implementations
     * must treat it as cheap and idempotent.
     */
    suspend fun recordProgress(request: WatchProgressRequest): WatchProgress
}

data class EpisodeCompletion(val season: Int, val episode: Int, val durationSeconds: Double)
