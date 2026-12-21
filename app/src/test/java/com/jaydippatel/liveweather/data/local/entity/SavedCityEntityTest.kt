package com.jaydippatel.liveweather.data.local.entity

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class SavedCityEntityTest {

    @Test
    fun cityIdIsStableForSameCoordinates() {
        val first = SavedCityEntity.cityId(21.6417, 69.6293)
        val second = SavedCityEntity.cityId(21.6417, 69.6293)

        assertEquals(first, second)
    }

    @Test
    fun cityIdDiffersForDifferentCoordinates() {
        val porbandar = SavedCityEntity.cityId(21.6417, 69.6293)
        val surat = SavedCityEntity.cityId(21.1702, 72.8311)

        assertNotEquals(porbandar, surat)
    }
}
