package com.salsalvia.subsurf.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class SurveyProjectStoreTest {

    private fun sampleProject(id: String = "survey-001"): SurveyProject {
        val validation = ValidationResponse(
            valid = true,
            vertexCount = 4,
            areaSqm = 10_000.0,
            areaHectares = 1.0,
            perimeterM = 400.0,
            centroid = listOf(51.4, 35.7),
            bbox = listOf(51.39, 35.69, 51.41, 35.71),
        )
        val catalog = CatalogResponse(region = validation, totalMatched = 2)
        return SurveyProject(
            id = id,
            title = "North field",
            createdAtUtc = "2026-12-19T10:00:00Z",
            updatedAtUtc = "2026-12-19T10:00:00Z",
            areaLabel = "1.0 ha",
            polygon = listOf(
                SurveyCoordinate(35.69, 51.39),
                SurveyCoordinate(35.69, 51.41),
                SurveyCoordinate(35.71, 51.41),
                SurveyCoordinate(35.71, 51.39),
            ),
            catalogDateFrom = "2026-09-20",
            catalogDateTo = "2026-12-19",
            maxCloudPercent = 30.0,
            validation = validation,
            catalog = catalog,
        )
    }

    private fun store(): Pair<SurveyProjectStore, File> {
        val directory = Files.createTempDirectory("salisurf-project-test").toFile()
        return SurveyProjectStore(File(directory, "survey-projects.json")) to directory
    }

    @Test
    fun upsertAndReloadPreservesTheProject() {
        val (store, directory) = store()
        try {
            val original = sampleProject()
            store.upsert(original)

            val restored = SurveyProjectStore(File(directory, "survey-projects.json")).get(original.id)

            assertNotNull(restored)
            assertEquals(original.title, restored?.title)
            assertEquals(original.polygon, restored?.polygon)
            assertEquals(original.catalog.totalMatched, restored?.catalog?.totalMatched)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun exportAndImportRoundTripRetainsFieldObservations() {
        val (store, directory) = store()
        try {
            val original = sampleProject().copy(
                fieldObservations = listOf(
                    FieldObservation(
                        id = "obs-1",
                        observedAt = "2026-12-18",
                        method = "gpr",
                        outcome = "inconclusive",
                        operator = "Field team",
                        notes = "No conclusion; additional coverage is needed.",
                        recordedAtUtc = "2026-12-19T10:30:00Z",
                    ),
                ),
            )
            val archive = store.exportJson(original)
            val imported = store.importJson(archive)

            assertEquals(original.id, imported.id)
            assertEquals(original.fieldObservations, imported.fieldObservations)
            assertEquals(original.validation.areaHectares, imported.validation.areaHectares, 0.0)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun geoJsonUsesClosedWgs84PolygonAndKeepsEvidenceProvenance() {
        val (store, directory) = store()
        try {
            val geoJson = store.exportGeoJson(sampleProject())
            val root = Json.parseToJsonElement(geoJson)
            val feature = root.jsonObject["features"]!!.jsonArray.first().jsonObject
            val geometry = feature["geometry"]!!.jsonObject
            val ring = geometry["coordinates"]!!.jsonArray.first().jsonArray
            val properties = feature["properties"]!!.jsonObject

            assertEquals("FeatureCollection", root.jsonObject["type"]!!.toString().trim('"'))
            assertEquals("Polygon", geometry["type"]!!.toString().trim('"'))
            assertEquals(ring.first(), ring.last())
            assertEquals("North field", properties["title"]!!.toString().trim('"'))
            assertTrue(properties.containsKey("scientific_scope"))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun rejectsInvalidGeometryAndUnsupportedSchemaVersions() {
        val (store, directory) = store()
        try {
            assertThrows(IllegalArgumentException::class.java) {
                store.upsert(sampleProject().copy(polygon = emptyList()))
            }
            val wrongVersion = """{"schema_version":99,"exported_at_utc":"2026-12-19T00:00:00Z","project":{}}"""
            assertThrows(IllegalArgumentException::class.java) {
                store.importJson(wrongVersion)
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun deleteRemovesOnlyTheSelectedProject() {
        val (store, directory) = store()
        try {
            store.upsert(sampleProject("survey-001"))
            store.upsert(sampleProject("survey-002").copy(title = "South field"))

            val remaining = store.delete("survey-001")

            assertEquals(1, remaining.size)
            assertEquals("survey-002", remaining.single().id)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun atomicUpdatePreservesFieldObservationsAndOtherProjectData() {
        val (store, directory) = store()
        try {
            val original = sampleProject().copy(
                fieldObservations = listOf(
                    FieldObservation(
                        id = "obs-keep",
                        observedAt = "2026-12-18",
                        method = "visual",
                        outcome = "inconclusive",
                        notes = "Retain this note when analysis metadata changes.",
                        recordedAtUtc = "2026-12-19T10:30:00Z",
                    ),
                ),
            )
            store.upsert(original)

            val updated = store.update(original.id) { it.copy(title = "Renamed field") }
            val saved = updated.single()

            assertEquals("Renamed field", saved.title)
            assertEquals(original.fieldObservations, saved.fieldObservations)
            assertEquals(original.polygon, saved.polygon)
            assertEquals(original.catalog.products, saved.catalog.products)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun rejectsUnpairedOrOutOfRangeObservationCoordinates() {
        val (store, directory) = store()
        try {
            val invalid = FieldObservation(
                id = "obs-2",
                observedAt = "2026-12-19",
                method = "visual",
                outcome = "inconclusive",
                latitude = 35.7,
                longitude = null,
                recordedAtUtc = "2026-12-19T11:00:00Z",
            )
            assertThrows(IllegalArgumentException::class.java) {
                store.upsert(sampleProject().copy(fieldObservations = listOf(invalid)))
            }
        } finally {
            directory.deleteRecursively()
        }
    }
}
