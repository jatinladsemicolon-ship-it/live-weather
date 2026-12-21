package com.jaydippatel.liveweather.domain.model

object SavedCityPolicy {
    fun reorder(existingIds: List<String>, requestedIds: List<String>): List<String> {
        val existing = existingIds.toSet()
        val orderedRequested = requestedIds.filter { it in existing }.distinct()
        return orderedRequested + existingIds.filterNot { it in orderedRequested }
    }

    fun moveToTop(existingIds: List<String>, cityId: String): List<String> =
        if (cityId in existingIds) {
            listOf(cityId) + existingIds.filterNot { it == cityId }
        } else {
            existingIds
        }

    fun defaultIdAfterRemoval(
        removedWasDefault: Boolean,
        remainingIdsInOrder: List<String>
    ): String? = if (removedWasDefault) remainingIdsInOrder.firstOrNull() else null
}
