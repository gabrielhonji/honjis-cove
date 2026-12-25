package com.coveninja.cove.ui.state

/** Finite offsets in seconds; deliberately no arbitrary ten-second limit. */
internal fun parseTrackDelaySeconds(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

/** Millisecond presentation precision removes binary stepping artifacts. */
internal fun formatTrackDelayInput(value: Double): String {
    if (!value.isFinite()) return ""
    val rounded = if (kotlin.math.abs(value) < 1e12) kotlin.math.round(value * 1000.0) / 1000.0 else value
    return if (rounded == 0.0) "0" else rounded.toString().removeSuffix(".0")
}
