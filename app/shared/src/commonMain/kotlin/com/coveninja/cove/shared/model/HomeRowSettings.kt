package com.coveninja.cove.shared.model

private const val RECOMMENDATION_ROW_PREFIX = "recommendation-row:"

fun homeRecommendationRowKey(rowId: String): String = RECOMMENDATION_ROW_PREFIX + rowId

fun AppSettings.hiddenHomeRecommendationRows(): List<String> = homeSectionsHidden
    .filter { it.startsWith(RECOMMENDATION_ROW_PREFIX) }
    .map { it.removePrefix(RECOMMENDATION_ROW_PREFIX) }.distinct()

fun AppSettings.withHomeRecommendationRowHidden(rowId: String, hidden: Boolean): AppSettings {
    val key = homeRecommendationRowKey(rowId)
    return copy(homeSectionsHidden = (if (hidden) homeSectionsHidden + key else homeSectionsHidden - key).distinct())
}
