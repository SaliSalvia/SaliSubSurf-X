package com.salsalvia.subsurf.geo

import androidx.lifecycle.SavedStateHandle

/**
 * Persists the in-progress map boundary through Android saved-instance-state restoration.
 *
 * The bundle stores primitive strings rather than custom Vertex objects, avoiding Parcelable
 * coupling while preserving Double precision. Invalid/stale entries are ignored defensively.
 */
class RegionDraftStore(private val savedStateHandle: SavedStateHandle) {

    fun restore(): List<Vertex> =
        savedStateHandle.get<ArrayList<String>>(KEY_VERTICES)
            .orEmpty()
            .mapNotNull(::decode)
            .take(GeoMath.MAX_VERTICES)

    fun save(vertices: List<Vertex>) {
        savedStateHandle[KEY_VERTICES] = ArrayList(
            vertices.take(GeoMath.MAX_VERTICES).map(::encode),
        )
    }

    private fun encode(vertex: Vertex): String = "${vertex.lat},${vertex.lon}"

    private fun decode(value: String): Vertex? {
        val parts = value.split(",", limit = 2)
        if (parts.size != 2) return null
        val latitude = parts[0].toDoubleOrNull() ?: return null
        val longitude = parts[1].toDoubleOrNull() ?: return null
        if (!latitude.isFinite() || !longitude.isFinite()) return null
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return null
        return Vertex(latitude, longitude)
    }

    private companion object {
        const val KEY_VERTICES = "region_draft_vertices"
    }
}
