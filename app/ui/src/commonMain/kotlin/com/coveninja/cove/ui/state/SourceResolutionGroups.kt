package com.coveninja.cove.ui.state

internal fun groupSourcesByResolution(sources: List<StreamChoice>): Map<String, List<StreamChoice>> {
    val order = listOf("4K", "1440p", "1080p", "720p", "480p", "Unknown resolution")
    val grouped = sources.groupBy { it.source.qualityLabel() ?: "Unknown resolution" }
    return order.filter { it in grouped }.associateWith { grouped.getValue(it) }
}
