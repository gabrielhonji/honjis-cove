package com.coveninja.cove.backend.discovery

/** Five explicit levels, on the existing small signal scale. Null is not a neutral rating. */
internal fun preferenceWeight(rating: Double?, status: String): Double = when {
    rating == null -> if (status == "watch_later") 0.15 else 0.0
    rating >= 4.5 -> 2.0
    rating >= 3.5 -> 1.0
    rating >= 3.0 -> 0.0
    rating >= 2.5 -> -0.5
    else -> -2.0 // Explicit legacy zero remains distinct from absent/null; never rewritten.
}
