package com.salsalvia.subsurf.data

import com.salsalvia.subsurf.geo.GeoMath
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.time.Instant
import java.time.LocalDate

/**
 * Atomic, bounded local project storage. Nothing is uploaded automatically:
 * imports are validated before they are accepted, and exports contain only the selected project.
 */
class SurveyProjectStore(private val file: File) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
        prettyPrint = true
    }

    @Synchronized
    fun list(): List<SurveyProject> {
        if (!file.exists()) return emptyList()
        val content = try {
            file.readText(Charsets.UTF_8)
        } catch (e: Exception) {
            throw IOException("Could not read the local survey library.", e)
        }
        if (content.toByteArray(Charsets.UTF_8).size > MAX_LIBRARY_BYTES) {
            throw IOException("The local survey library exceeds the supported size.")
        }
        return try {
            val projects = json.decodeFromString<List<SurveyProject>>(content)
            require(projects.map { it.id }.distinct().size == projects.size) {
                "Duplicate survey project identifiers."
            }
            projects.forEach(::validateProject)
            projects.sortedByDescending { it.updatedAtUtc }
        } catch (e: Exception) {
            throw IOException("The local survey library is damaged or incompatible.", e)
        }
    }

    @Synchronized
    fun get(id: String): SurveyProject? = list().firstOrNull { it.id == id }

    @Synchronized
    fun upsert(project: SurveyProject): List<SurveyProject> {
        validateProject(project)
        val current = list().filterNot { it.id == project.id }
        if (current.size >= MAX_PROJECTS) {
            throw IllegalStateException("The survey library is full. Export and remove older projects first.")
        }
        val updated = (current + project.copy(updatedAtUtc = Instant.now().toString()))
            .sortedByDescending { it.updatedAtUtc }
        writeAtomically(updated)
        return updated
    }

    /**
     * Applies one update while holding the same lock used by every library mutation.
     * This prevents a catalog refresh from overwriting a field note or a rename that was
     * saved concurrently.
     */
    @Synchronized
    fun update(id: String, transform: (SurveyProject) -> SurveyProject): List<SurveyProject> {
        val current = list()
        val existing = current.firstOrNull { it.id == id }
            ?: throw IllegalArgumentException("Project not found.")
        val changed = transform(existing)
        require(changed.id == id) { "A project update cannot change its identifier." }
        validateProject(changed)
        val updated = (current.filterNot { it.id == id } +
            changed.copy(updatedAtUtc = Instant.now().toString()))
            .sortedByDescending { it.updatedAtUtc }
        writeAtomically(updated)
        return updated
    }

    @Synchronized
    fun delete(id: String): List<SurveyProject> {
        val updated = list().filterNot { it.id == id }
        writeAtomically(updated)
        return updated
    }

    fun exportJson(project: SurveyProject): String {
        validateProject(project)
        val archive = SurveyProjectArchive(
            exportedAtUtc = Instant.now().toString(),
            project = project,
        )
        return json.encodeToString(archive)
    }

    @Synchronized
    fun importJson(content: String): SurveyProject {
        if (content.toByteArray(Charsets.UTF_8).size > MAX_ARCHIVE_BYTES) {
            throw IllegalArgumentException("The import file is larger than 10 MB.")
        }
        val archive = try {
            json.decodeFromString<SurveyProjectArchive>(content)
        } catch (e: Exception) {
            throw IllegalArgumentException("This is not a valid SaliSurf-X survey archive.", e)
        }
        if (archive.schemaVersion != SCHEMA_VERSION) {
            throw IllegalArgumentException("Unsupported survey archive version: ${archive.schemaVersion}.")
        }
        validateProject(archive.project)
        val projects = list().filterNot { it.id == archive.project.id }
        if (projects.size >= MAX_PROJECTS) {
            throw IllegalStateException("The survey library is full. Export and remove older projects first.")
        }
        val imported = archive.project.copy(updatedAtUtc = Instant.now().toString())
        writeAtomically((projects + imported).sortedByDescending { it.updatedAtUtc })
        return imported
    }

    fun exportGeoJson(project: SurveyProject): String {
        validateProject(project)
        val ring = project.polygon.map { listOf(it.lon, it.lat) }.let { points ->
            if (points.first() == points.last()) points else points + listOf(points.first())
        }
        val properties = buildJsonObject {
            put("project_id", JsonPrimitive(project.id))
            put("title", JsonPrimitive(project.title))
            put("created_at_utc", JsonPrimitive(project.createdAtUtc))
            put("updated_at_utc", JsonPrimitive(project.updatedAtUtc))
            put("area_label", JsonPrimitive(project.areaLabel))
            put("area_hectares", JsonPrimitive(project.validation.areaHectares))
            put("perimeter_m", JsonPrimitive(project.validation.perimeterM))
            put("catalog_date_from", JsonPrimitive(project.catalogDateFrom))
            put("catalog_date_to", JsonPrimitive(project.catalogDateTo))
            put("max_cloud_percent", JsonPrimitive(project.maxCloudPercent))
            put("catalog_total_matched", JsonPrimitive(project.catalog.totalMatched))
            put("catalog_products_kept", JsonPrimitive(project.catalog.products.size))
            put("terrain_surface_anomaly_score", project.terrain?.surfaceAnomalyScore?.let { JsonPrimitive(it) }
                ?: kotlinx.serialization.json.JsonNull)
            put("provenance", JsonArray(
                (project.catalog.provenance + project.terrain?.provenance.orEmpty())
                    .distinctBy { "${it.provider}|${it.collection.orEmpty()}" }
                    .map { JsonPrimitive(it.provider) },
            ))
            put("field_observations", JsonArray(
                project.fieldObservations.map { observation ->
                    json.parseToJsonElement(json.encodeToString(observation))
                },
            ))
            put("scientific_scope", JsonPrimitive(
                "Surface-change and terrain indicators only. Not a buried-target probability or depth estimate.",
            ))
        }
        val collection = GeoJsonFeatureCollection(
            features = listOf(
                GeoJsonFeature(
                    geometry = GeoJsonPolygon(coordinates = listOf(ring)),
                    properties = properties,
                ),
            ),
        )
        return json.encodeToString(collection)
    }

    private fun validateProject(project: SurveyProject) {
        require(project.id.matches(Regex("[A-Za-z0-9._-]{1,64}"))) { "Invalid project identifier." }
        require(project.title.isNotBlank() && project.title.length <= MAX_TITLE_LENGTH) {
            "Project title must contain 1–100 characters."
        }
        require(project.areaLabel.isNotBlank() && project.areaLabel.length <= 80) { "Invalid area label." }
        require(runCatching { Instant.parse(project.createdAtUtc) }.isSuccess &&
            runCatching { Instant.parse(project.updatedAtUtc) }.isSuccess
        ) { "Project timestamps must be valid UTC instants." }
        require(project.polygon.size in GeoMath.MIN_VERTICES..GeoMath.MAX_VERTICES) {
            "A survey polygon must contain 3–10 vertices."
        }
        require(project.polygon.all {
            it.lat.isFinite() && it.lon.isFinite() &&
                it.lat in -90.0..90.0 && it.lon in -180.0..180.0
        }) { "The survey polygon contains invalid coordinates." }
        val payload = project.polygon.map { listOf(it.lon, it.lat) }
        require(GeoMath.localCheck(payload)) { "The survey polygon is not geometrically valid." }
        require(project.validation.valid) { "Only server-validated regions can be stored as survey projects." }
        require(project.catalog.products.size <= MAX_PRODUCTS_PER_PROJECT) {
            "The project contains too many catalog products."
        }
        require(project.fieldObservations.size <= MAX_OBSERVATIONS) {
            "The project contains too many field observations."
        }
        val dateFrom = runCatching { LocalDate.parse(project.catalogDateFrom) }.getOrNull()
        val dateTo = runCatching { LocalDate.parse(project.catalogDateTo) }.getOrNull()
        require(dateFrom != null && dateTo != null && !dateFrom.isAfter(dateTo)) {
            "Invalid catalog date range."
        }
        require(project.maxCloudPercent.isFinite() && project.maxCloudPercent in 0.0..100.0) {
            "Invalid cloud-cover filter."
        }
        require(project.fieldObservations.map { it.id }.distinct().size == project.fieldObservations.size) {
            "Field observation identifiers must be unique within a project."
        }
        project.fieldObservations.forEach(::validateObservation)
    }

    private fun validateObservation(observation: FieldObservation) {
        require(observation.id.matches(Regex("[A-Za-z0-9._-]{1,64}"))) { "Invalid observation identifier." }
        require(runCatching { LocalDate.parse(observation.observedAt) }.isSuccess) {
            "Observation date must be a real date in YYYY-MM-DD format."
        }
        require(observation.method in METHODS) { "Unsupported field observation method." }
        require(observation.outcome in OUTCOMES) { "Unsupported field observation outcome." }
        require(observation.operator.length <= 100) { "Operator name is too long." }
        require(observation.notes.length <= MAX_OBSERVATION_NOTE) { "Observation notes exceed 2,000 characters." }
        require(runCatching { Instant.parse(observation.recordedAtUtc) }.isSuccess) {
            "The field-observation recording timestamp must be a valid UTC instant."
        }
        val hasLat = observation.latitude != null
        val hasLon = observation.longitude != null
        require(hasLat == hasLon) { "Both observation coordinates must be supplied together." }
        if (hasLat && hasLon) {
            val latitude = observation.latitude ?: throw IllegalArgumentException("Invalid observation latitude.")
            val longitude = observation.longitude ?: throw IllegalArgumentException("Invalid observation longitude.")
            require(latitude.isFinite() && latitude in -90.0..90.0) {
                "Invalid observation latitude."
            }
            require(longitude.isFinite() && longitude in -180.0..180.0) {
                "Invalid observation longitude."
            }
        }
    }

    private fun writeAtomically(projects: List<SurveyProject>) {
        if (projects.size > MAX_PROJECTS) {
            throw IllegalStateException("The survey library is full.")
        }
        val encoded = json.encodeToString(projects)
        if (encoded.toByteArray(Charsets.UTF_8).size > MAX_LIBRARY_BYTES) {
            throw IllegalStateException("The local survey library exceeds the supported size.")
        }
        val parent = file.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            throw IOException("Could not create the local survey library directory.")
        }
        val temporary = File(file.parentFile, file.name + ".tmp")
        try {
            temporary.writeText(encoded, Charsets.UTF_8)
            try {
                Files.move(temporary.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporary.toPath(), file.toPath(), REPLACE_EXISTING)
            }
        } catch (e: Exception) {
            temporary.delete()
            throw IOException("Could not safely save the survey library.", e)
        }
    }

    companion object {
        const val SCHEMA_VERSION = 1
        const val MAX_PROJECTS = 300
        const val MAX_ARCHIVE_BYTES = 10 * 1024 * 1024
        const val MAX_LIBRARY_BYTES = 40 * 1024 * 1024
        const val MAX_TITLE_LENGTH = 100
        const val MAX_OBSERVATIONS = 300
        const val MAX_PRODUCTS_PER_PROJECT = 500
        const val MAX_OBSERVATION_NOTE = 2_000

        val METHODS = setOf("visual", "gpr", "ert", "magnetometer", "other")
        val OUTCOMES = setOf("corroborates", "contradicts", "inconclusive")
    }
}
