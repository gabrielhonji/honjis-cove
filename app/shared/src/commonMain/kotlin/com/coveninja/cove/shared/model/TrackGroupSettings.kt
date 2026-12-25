package com.coveninja.cove.shared.model

fun AppSettings.withTrackLanguageHidden(language: String, subtitles: Boolean, hidden: Boolean): AppSettings {
    val current = if (subtitles) hiddenSubtitleLanguages else hiddenAudioLanguages
    val next = (if (hidden) current + language else current - language).distinct().sorted()
    return if (subtitles) copy(hiddenSubtitleLanguages = next) else copy(hiddenAudioLanguages = next)
}

fun AppSettings.withTrackGroupCollapsed(language: String, subtitles: Boolean, collapsed: Boolean): AppSettings {
    val current = if (subtitles) collapsedSubtitleLanguages else collapsedAudioLanguages
    val next = (if (collapsed) current + language else current.filterNot { it == language }).distinct().sorted()
    return if (subtitles) copy(collapsedSubtitleLanguages = next) else copy(collapsedAudioLanguages = next)
}
