package com.coveninja.cove.ui.components.player

import com.coveninja.cove.ui.state.MediaTrack
import com.coveninja.cove.ui.state.UNKNOWN_LANGUAGE
import com.coveninja.cove.ui.state.languageName
import com.coveninja.cove.ui.state.canonicalLanguageTag

/** Tracks sharing a language, in the order the file lists them. */
internal data class TrackGroup(
    val languageLabel: String,
    val tracks: List<MediaTrack>,
    val languageCode: String = "",
)

/**
 * Groups tracks by language for the picker.
 *
 * A release can carry several subtitles in one language — full, signs-and-songs,
 * SDH, or regional cuts like es-419 next to es-ES — and a flat list of those is
 * unreadable. Regional variants collapse into their base language so they sit
 * together, with whatever distinguishes them left on the individual entries.
 *
 * Profile preferences lead the groups; other groups are alphabetical and unknown
 * languages stay last. Explicit Brazilian variants lead Portuguese unless a
 * different region was requested. Selection never changes the menu's order.
 */
internal fun groupTracksByLanguage(tracks: List<MediaTrack>, preferredLanguages: List<String> = emptyList()): List<TrackGroup> {
    val preferred = (preferredLanguages + listOf("en", "pt")).map(::canonicalLanguageTag).distinct()
    val bases = preferred.map { it.substringBefore('-') }.distinct()
    fun rank(code: String): Int = bases.indexOf(code).takeIf { it >= 0 } ?: Int.MAX_VALUE
    return tracks
        .groupBy { it.baseLanguage() }
        .map { (code, grouped) ->
            val ordered = grouped.sortedBy { track ->
                val tag = canonicalLanguageTag(track.language.orEmpty())
                if (code == "pt") {
                    val regions = (preferredLanguages.map(::canonicalLanguageTag).filter { it == "pt" || it.startsWith("pt-") } + listOf("pt-br", "pt", "pt-pt")).distinct()
                    regions.indexOf(tag).takeIf { it >= 0 } ?: Int.MAX_VALUE
                } else preferred.indexOf(tag).takeIf { it >= 0 } ?: Int.MAX_VALUE
            }
            TrackGroup(languageName(code), ordered, code)
        }
        .sortedWith(
            compareBy(
                { it.languageLabel == UNKNOWN_LANGUAGE },
                { rank(it.languageCode) },
                { it.languageLabel.lowercase() },
            ),
        )
}

/**
 * The part before any region subtag, lowercased. `es-419` and `es-ES` are both
 * Spanish; keeping them apart would defeat the grouping.
 */
internal fun MediaTrack.baseLanguage(): String =
    canonicalLanguageTag(language.orEmpty()).substringBefore('-')

/**
 * What to show for a track inside its language group.
 *
 * The track's own title is the useful thing — "Signs & Songs", "Latin America",
 * "SDH". Plenty of releases title nothing at all, though, and the fallback used to be
 * the track's position in the file: a menu offering "Track 2" and "Track 3" tells a
 * viewer nothing about which one to pick. The codec and channel layout do, and they
 * are the difference that usually matters between two tracks of the same language —
 * the 5.1 original against the stereo downmix.
 */
internal fun MediaTrack.detailLabel(): String {
    val trackTitle = title.replace(Regex("[\\p{Cc}\\s]+"), " ").trim().takeIf { it.isNotEmpty() }
    val name = trackTitle
        ?: language?.trim()?.takeIf { it.contains('-') }
        ?: language?.takeIf { canonicalLanguageTag(it) == "pt-br" }?.let { languageName(it) }
    val technical = listOfNotNull(
        canonicalLanguageTag(language.orEmpty()).takeIf {
            trackTitle != null && (it == "pt-br" || it == "pt-pt")
        }?.uppercase(),
        codec.trim().takeIf { it.isNotEmpty() },
        channels.trim().takeIf { it.isNotEmpty() && it != "unknown" }?.let(::channelLabel),
    )
    return when {
        name != null && technical.isEmpty() -> name
        name != null -> "$name · ${technical.joinToString(" ")}"
        technical.isNotEmpty() -> technical.joinToString(" ")
        // Nothing is known about it beyond that it exists. Still better than nothing:
        // the id is at least stable within this file.
        else -> "Track $id"
    }
}

/**
 * mpv's channel layout names, tidied for a menu.
 *
 * It reports layouts the way FFmpeg spells them — "5.1(side)", "7.1(wide)" — where the
 * qualifier in brackets describes speaker placement nobody chooses a track by. "mono"
 * and "stereo" are left as words because that is how people say them.
 */
private fun channelLabel(channels: String): String =
    channels.substringBefore('(').trim().ifEmpty { channels }

/**
 * The short words that say what a track is *for*, beyond its language.
 *
 * These are the facts a release encodes in flags rather than in the title, and until now
 * Cove read none of them: a forced subtitle track carrying only the alien dialogue looked
 * identical in the menu to the full one beside it, and picking wrong meant missing every
 * line of the film. Ordered by how much they change what the viewer would get.
 *
 * [MediaTrack.isDefault] is deliberately last and deliberately included — on its own it is
 * weak information, but it is what explains why a particular track was already selected.
 */
internal fun MediaTrack.badges(): List<String> = buildList {
    if (forced) add("Forced")
    if (hearingImpaired) add("SDH")
    if (visualImpaired) add("Audio description")
    if (external) add("Add-on")
    // Only worth saying for subtitles, and only because it explains why the appearance
    // settings do nothing to them: mpv can move and scale a picture but not restyle it.
    if (bitmap) add("Image")
    if (isDefault) add("Default")
}
