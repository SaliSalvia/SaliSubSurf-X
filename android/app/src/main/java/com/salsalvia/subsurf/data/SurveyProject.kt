package com.salsalvia.subsurf.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/**
 * A durable, locally-owned survey record. The automatic analysis values remain exactly as
 * returned by the backend; field observations are stored separately and are always attributed
 * to a human-entered method and date.
 */
@Serializable
data class SurveyCoordinate(
    @SerialName("lat") val lat: Double,
    @SerialName("lon") val lon: Double,
)

@Serializable
data class FieldObservation(
    @SerialName("id") val id: String,
    @SerialName("observed_at") val observedAt: String,
    @SerialName("method") val method: String,
    @SerialName("outcome") val outcome: String,
    @SerialName("operator") val operator: String = "",
    @SerialName("notes") val notes: String = "",
    @SerialName("latitude") val latitude: Double? = null,
    @SerialName("longitude") val longitude: Double? = null,
    @SerialName("recorded_at_utc") val recordedAtUtc: String,
)

@Serializable
data class SurveyProject(
    @SerialName("id") val id: String,
    @SerialName("title") val title: String,
    @SerialName("created_at_utc") val createdAtUtc: String,
    @SerialName("updated_at_utc") val updatedAtUtc: String,
    @SerialName("area_label") val areaLabel: String,
    @SerialName("polygon") val polygon: List<SurveyCoordinate>,
    @SerialName("catalog_date_from") val catalogDateFrom: String,
    @SerialName("catalog_date_to") val catalogDateTo: String,
    @SerialName("max_cloud_percent") val maxCloudPercent: Double,
    @SerialName("validation") val validation: ValidationResponse,
    @SerialName("catalog") val catalog: CatalogResponse,
    @SerialName("terrain") val terrain: TerrainResponse? = null,
    @SerialName("field_observations") val fieldObservations: List<FieldObservation> = emptyList(),
)

@Serializable
data class SurveyProjectArchive(
    @SerialName("schema_version") val schemaVersion: Int = SurveyProjectStore.SCHEMA_VERSION,
    @SerialName("exported_at_utc") val exportedAtUtc: String,
    @SerialName("project") val project: SurveyProject,
)

@Serializable
data class GeoJsonFeatureCollection(
    @SerialName("type") val type: String = "FeatureCollection",
    @SerialName("features") val features: List<GeoJsonFeature>,
)

@Serializable
data class GeoJsonFeature(
    @SerialName("type") val type: String = "Feature",
    @SerialName("geometry") val geometry: GeoJsonPolygon,
    @SerialName("properties") val properties: JsonObject,
)

@Serializable
data class GeoJsonPolygon(
    @SerialName("type") val type: String = "Polygon",
    @SerialName("coordinates") val coordinates: List<List<List<Double>>>,
)
