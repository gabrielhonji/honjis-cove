package com.coveninja.cove.backend.discovery

/** Five explicit levels, on the existing small signal scale. Null is not a neutral rating. */
internal fun preferenceWeight(rating: Double?, status: String, thresholds: List<Double> = listOf(2.5, 3.0, 4.0, 4.5)): Double = when {
    rating == null -> if (status == "watch_later") 0.15 else 0.0
    rating >= thresholds[3] -> 2.0
    rating >= thresholds[2] -> 1.0
    rating >= thresholds[1] -> 0.0
    rating >= thresholds[0] -> -0.5
    else -> -2.0 // Explicit legacy zero remains distinct from absent/null; never rewritten.
}
