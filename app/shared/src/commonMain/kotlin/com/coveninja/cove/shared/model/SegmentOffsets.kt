package com.coveninja.cove.shared.model

import kotlinx.serialization.Serializable

@Serializable
data class SegmentOffsets(val introSeconds: Long = 0, val recapSeconds: Long = 0, val creditsSeconds: Long = 0)

fun seriesOffsetKey(tmdbId: Int): String = "tv:$tmdbId"
fun seasonOffsetKey(tmdbId: Int, season: Int): String = "tv:$tmdbId:season:$season"

fun AppSettings.offsetsFor(tmdbId: Int, season: Int?): SegmentOffsets =
    season?.let { segmentOffsets[seasonOffsetKey(tmdbId, it)] }
        ?: segmentOffsets[seriesOffsetKey(tmdbId)] ?: SegmentOffsets()
