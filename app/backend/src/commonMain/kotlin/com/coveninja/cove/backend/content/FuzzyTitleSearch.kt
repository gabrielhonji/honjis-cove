package com.coveninja.cove.backend.content

/** Bound fallback requests: omit the final word first, then other longer words. */
internal fun typoFallbackQueries(query: String): List<String> {
    val words = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.size == 1) {
        val word = words.singleOrNull().orEmpty()
        return if (word.length >= 7) listOf(word.dropLast(3), word.dropLast(2)).distinct() else emptyList()
    }
    if (words.size == 2) {
        return if (words.all { it.length >= 3 }) listOf(words.first(), words.last()) else emptyList()
    }
    if (query.length < 12) return emptyList()
    val indices = listOf(words.lastIndex) + words.indices.filter { it != words.lastIndex && words[it].length >= 3 }
    return indices.take(4).map { index -> words.filterIndexed { i, _ -> i != index }.joinToString(" ") }.distinct()
}

internal fun normalizedSearchTitle(value: String): String = value.lowercase().map { c ->
    when (c) {
        'á', 'à', 'â', 'ã', 'ä' -> 'a'
        'é', 'ê', 'è', 'ë' -> 'e'
        'í', 'ì', 'î', 'ï' -> 'i'
        'ó', 'ò', 'ô', 'õ', 'ö' -> 'o'
        'ú', 'ù', 'û', 'ü' -> 'u'
        'ç' -> 'c'
        else -> if (c.isLetterOrDigit()) c else ' '
    }
}.joinToString("").split(Regex("\\s+")).filter { it.isNotEmpty() && it != "eu" }.joinToString("")

/** At most one insertion, deletion or replacement, not a broad similarity guess. */
internal fun isSingleTypo(query: String, title: String): Boolean {
    val a = normalizedSearchTitle(query)
    val b = normalizedSearchTitle(title)
    if (a.isEmpty() || kotlin.math.abs(a.length - b.length) > 1) return false
    var i = 0
    var j = 0
    var edits = 0
    while (i < a.length && j < b.length) {
        if (a[i] == b[j]) { i++; j++; continue }
        if (++edits > 1) return false
        if (a.length >= b.length) i++
        if (b.length >= a.length) j++
    }
    if (i < a.length || j < b.length) edits++
    return edits <= 1
}
