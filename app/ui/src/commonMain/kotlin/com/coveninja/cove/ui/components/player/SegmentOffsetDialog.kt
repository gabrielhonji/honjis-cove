package com.coveninja.cove.ui.components.player

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.coveninja.cove.shared.model.SegmentOffsets
import kotlin.math.abs

internal fun parseSegmentOffset(value: String): Long? {
    val text = value.trim()
    val match = Regex("^([+-]?)([0-9]{1,5})(?::([0-9]{1,2}))?$").matchEntire(text) ?: return null
    val first = match.groupValues[2].toLongOrNull() ?: return null
    val tail = match.groupValues[3]
    val seconds = if (tail.isEmpty()) first else {
        val part = tail.toLongOrNull() ?: return null
        if (part >= 60) return null
        first * 60 + part
    }
    if (seconds > 86_400) return null
    return if (match.groupValues[1] == "-") -seconds else seconds
}

internal fun formatSegmentOffset(seconds: Long): String {
    val value = seconds.coerceIn(-86_400, 86_400)
    val magnitude = abs(value)
    return (if (value < 0) "-" else "") + "${magnitude / 60}:${(magnitude % 60).toString().padStart(2, '0')}"
}

@Composable
internal fun SegmentOffsetDialog(
    season: Int,
    seriesValue: SegmentOffsets,
    seasonValue: SegmentOffsets?,
    error: String?,
    onSave: (Boolean, SegmentOffsets) -> Unit,
    onResetSeason: () -> Unit,
    onDismiss: () -> Unit,
) {
    var seasonScope by remember { mutableStateOf(false) }
    val current = if (seasonScope) seasonValue ?: seriesValue else seriesValue
    var intro by remember(seasonScope, current) { mutableStateOf(formatSegmentOffset(current.introSeconds)) }
    var recap by remember(seasonScope, current) { mutableStateOf(formatSegmentOffset(current.recapSeconds)) }
    var credits by remember(seasonScope, current) { mutableStateOf(formatSegmentOffset(current.creditsSeconds)) }
    val values = listOf(parseSegmentOffset(intro), parseSegmentOffset(recap), parseSegmentOffset(credits))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Segment timing") },
        text = {
            Column {
                Text("Negative starts earlier; positive starts later. Use minutes:seconds, for example -2:49. Adjusts provider timings; labelled file chapters take priority.")
                if (error != null) Text(error, color = androidx.compose.material3.MaterialTheme.colorScheme.error)
                Row {
                    TextButton(onClick = { seasonScope = false }) { Text(if (!seasonScope) "✓ Series" else "Series") }
                    TextButton(onClick = { seasonScope = true }) { Text(if (seasonScope) "✓ Season $season" else "Season $season") }
                }
                OutlinedTextField(value = intro, onValueChange = { intro = it }, label = { Text("Intro") }, singleLine = true, isError = values[0] == null)
                OutlinedTextField(value = recap, onValueChange = { recap = it }, label = { Text("Recap") }, singleLine = true, isError = values[1] == null)
                OutlinedTextField(value = credits, onValueChange = { credits = it }, label = { Text("Credits") }, singleLine = true, isError = values[2] == null)
                if (seasonScope && seasonValue != null) TextButton(onClick = onResetSeason) { Text("Use series timing") }
            }
        },
        confirmButton = { TextButton(enabled = values.all { it != null }, onClick = { onSave(seasonScope, SegmentOffsets(values[0]!!, values[1]!!, values[2]!!)) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
