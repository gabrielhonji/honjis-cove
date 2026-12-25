package com.coveninja.cove.ui.state

import com.coveninja.cove.ui.model.MediaEpisode
import com.coveninja.cove.ui.model.MediaSeason

/** Resolve the entire range before any write; missing metadata cannot produce a partial mark. */
internal suspend fun episodeCompletionsThrough(
    seasons: List<MediaSeason>, targetSeason: Int, targetEpisode: Int,
    load: suspend (MediaSeason) -> List<MediaEpisode>,
): List<Pair<Int,MediaEpisode>> {
    require(targetSeason > 0 && targetEpisode > 0)
    return (1..targetSeason).flatMap { number ->
        val season=seasons.singleOrNull { it.number==number } ?: error("Missing season metadata")
        val episodes=load(season)
        require(episodes.isNotEmpty()) { "Missing episode metadata" }
        if (number==targetSeason) require(episodes.any { it.number==targetEpisode }) { "Unknown target episode" }
        episodes.filter { number < targetSeason || it.number<=targetEpisode }.map { number to it }
    }.distinctBy { it.first to it.second.number }
}
