package com.jaydippatel.liveweather.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SavedCityPolicyTest {

    @Test
    fun reorderUsesRequestedOrderAndPreservesOmittedCities() {
        val ordered = SavedCityPolicy.reorder(
            existingIds = listOf("surat", "delhi", "tokyo"),
            requestedIds = listOf("tokyo", "unknown", "tokyo")
        )

        assertEquals(listOf("tokyo", "surat", "delhi"), ordered)
    }

    @Test
    fun settingDefaultMovesCityToTopAndPreservesOtherCityOrder() {
        val ordered = SavedCityPolicy.moveToTop(
            existingIds = listOf("surat", "delhi", "tokyo"),
            cityId = "tokyo"
        )

        assertEquals(listOf("tokyo", "surat", "delhi"), ordered)
    }

    @Test
    fun removingDefaultPromotesFirstRemainingCity() {
        val promoted = SavedCityPolicy.defaultIdAfterRemoval(
            removedWasDefault = true,
            remainingIdsInOrder = listOf("delhi", "tokyo")
        )

        assertEquals("delhi", promoted)
    }

    @Test
    fun removingNonDefaultDoesNotChangeDefault() {
        val promoted = SavedCityPolicy.defaultIdAfterRemoval(
            removedWasDefault = false,
            remainingIdsInOrder = listOf("surat", "tokyo")
        )

        assertNull(promoted)
    }

    @Test
    fun removingLastDefaultFallsBackToNoSavedCity() {
        val promoted = SavedCityPolicy.defaultIdAfterRemoval(
            removedWasDefault = true,
            remainingIdsInOrder = emptyList()
        )

        assertNull(promoted)
    }
}
