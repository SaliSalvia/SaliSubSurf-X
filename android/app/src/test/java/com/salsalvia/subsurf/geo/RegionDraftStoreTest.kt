package com.salsalvia.subsurf.geo

import androidx.lifecycle.SavedStateHandle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RegionDraftStoreTest {

    @Test
    fun restoresCoordinatesWithoutPrecisionLoss() {
        val handle = SavedStateHandle()
        val original = listOf(
            Vertex(lat = 35.68948712345678, lon = 51.3890123456789),
            Vertex(lat = 35.70123456789012, lon = 51.40123456789012),
            Vertex(lat = 35.71234567890123, lon = 51.41234567890123),
        )

        RegionDraftStore(handle).save(original)

        assertEquals(original, RegionDraftStore(handle).restore())
    }

    @Test
    fun ignoresMalformedAndOutOfRangeSavedCoordinates() {
        val handle = SavedStateHandle(
            mapOf(
                "region_draft_vertices" to arrayListOf(
                    "not-a-coordinate",
                    "91.0,0.0",
                    "10.0,181.0",
                    "NaN,1.0",
                    "12.5,35.6",
                ),
            ),
        )

        assertEquals(
            listOf(Vertex(lat = 12.5, lon = 35.6)),
            RegionDraftStore(handle).restore(),
        )
    }

    @Test
    fun saveNeverPersistsMoreThanTheSupportedVertexLimit() {
        val handle = SavedStateHandle()
        val vertices = (0..12).map { index ->
            Vertex(lat = index.toDouble(), lon = index.toDouble())
        }

        RegionDraftStore(handle).save(vertices)

        val restored = RegionDraftStore(handle).restore()
        assertEquals(GeoMath.MAX_VERTICES, restored.size)
        assertTrue(restored.all { it.lat in 0.0..9.0 })
    }

    @Test
    fun clearingTheDraftPersistsAnEmptyList() {
        val handle = SavedStateHandle()
        val store = RegionDraftStore(handle)
        store.save(listOf(Vertex(lat = 35.6, lon = 51.4)))

        store.save(emptyList())

        assertTrue(store.restore().isEmpty())
    }
}
