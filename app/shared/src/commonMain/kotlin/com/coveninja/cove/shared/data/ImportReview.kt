package com.coveninja.cove.shared.data

import kotlinx.serialization.Serializable

@Serializable data class ImportCandidate(val id: Int, val title: String, val year: String, val type: String = "movie", val poster: String = "")
@Serializable data class ImportReviewRecord(val id: String, val title: String, val year: String, val status: String, val rating: Double? = null, val reason: String, val candidates: List<ImportCandidate> = emptyList(), val decision: String = "pending")
@Serializable data class ImportReviewBatch(val imported: Int = 0, val ignored: Int = 0, val records: List<ImportReviewRecord> = emptyList())
