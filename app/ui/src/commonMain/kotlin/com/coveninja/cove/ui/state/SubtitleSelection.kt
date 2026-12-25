package com.coveninja.cove.ui.state

import com.coveninja.cove.shared.model.SubtitleSource

internal fun trackLanguageHidden(language: String?, hidden: List<String>): Boolean {
    val tag = canonicalLanguageTag(language.orEmpty())
    return hidden.any { canonicalLanguageTag(it).let { code -> tag == code || (code.isNotEmpty() && tag.startsWith("$code-")) } }
}

/** Apply preferences BEFORE the download budget; one verbose provider must not
 * consume every slot with unrelated languages. Round-robin preferred families
 * keeps English and Portuguese represented without inventing regional metadata. */
internal fun selectExternalSubtitles(
    sources: List<SubtitleSource>, preferred: List<String>, hidden: List<String>, limit: Int,
): List<SubtitleSource> {
    val wanted = (preferred.filter { it != AUDIO_LANGUAGE_ORIGINAL } + listOf("en", "pt")).map(::canonicalLanguageTag).distinct()
    val families = wanted.map { it.substringBefore('-') }.distinct()
    val eligible = sources.filterNot { trackLanguageHidden(it.lang, hidden) }
        .distinctBy { canonicalLanguageTag(it.lang) to it.url }
        .sortedBy { wanted.indexOf(canonicalLanguageTag(it.lang)).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE }
    val grouped = eligible.groupBy { canonicalLanguageTag(it.lang).substringBefore('-') }
    val result = mutableListOf<SubtitleSource>()
    val queues = families.mapNotNull { grouped[it]?.toMutableList() }
    while (result.size < limit && queues.any { it.isNotEmpty() }) {
        for (queue in queues) if (queue.isNotEmpty() && result.size < limit) result += queue.removeAt(0)
    }
    return (result + eligible.filterNot { it in result }).take(limit.coerceAtLeast(0))
}
