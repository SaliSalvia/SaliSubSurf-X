package com.salsalvia.subsurf

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.salsalvia.subsurf.data.ApiClient
import com.salsalvia.subsurf.data.CatalogRequest
import com.salsalvia.subsurf.data.SettingsStore
import com.salsalvia.subsurf.data.ThemeMode
import com.salsalvia.subsurf.data.RegionRequest
import com.salsalvia.subsurf.data.CatalogResponse
import com.salsalvia.subsurf.data.TerrainResponse
import com.salsalvia.subsurf.data.ValidationResponse
import com.salsalvia.subsurf.data.FieldObservation
import com.salsalvia.subsurf.data.SurveyCoordinate
import com.salsalvia.subsurf.data.SurveyProject
import com.salsalvia.subsurf.data.SurveyProjectStore
import com.salsalvia.subsurf.geo.GeoMath
import com.salsalvia.subsurf.geo.RegionDraftStore
import com.salsalvia.subsurf.geo.Vertex
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.util.Locale
import java.time.Instant
import java.util.UUID

data class UiState(
    val vertices: List<Vertex> = emptyList(),
    val apiBaseUrl: String = "",
    val busy: Boolean = false,
    val terrainBusy: Boolean = false,
    val message: String? = null,
    val validation: ValidationResponse? = null,
    val catalog: CatalogResponse? = null,
    val catalogQuery: CatalogRequest? = null,
    val catalogLoadingMore: Boolean = false,
    val catalogNextPageError: String? = null,
    val terrain: TerrainResponse? = null,
    /** Purely presentational: how the user wants light/dark resolved. */
    val themeMode: ThemeMode = ThemeMode.DARK,
    /** Default acquisition window for the next Sentinel-2 catalog search. */
    val catalogLookbackDays: Int = SettingsStore.DEFAULT_CATALOG_LOOKBACK_DAYS,
    /** Maximum scene-level cloud cover percentage for the next catalog search. */
    val catalogMaxCloudPercent: Int = SettingsStore.DEFAULT_CATALOG_MAX_CLOUD_PERCENT,
    /** Human-readable failure of the last collection step, if any (drives the retry UI). */
    val runError: String? = null,
    /** Area text captured when the run started, so the report can echo it. */
    val runAreaLabel: String? = null,
    /** Increments on every collection run, so the UI can tell "same area, run again" apart. */
    val runId: Int = 0,
    /**
     * Resolved light/dark flag. Written by the activity once per composition so that screens
     * (and the map basemap) follow the user's theme choice, not just the system setting.
     */
    val isDark: Boolean = true,
    /** Result of the startup reachability probe (`null` = still checking / not run yet). */
    val backendOnline: Boolean? = null,
    /**
     * Monotonic counter bumped whenever a validation report is ready. The UI navigates on a
     * change of this value, so returning to the Map tab does not immediately bounce the user
     * back to Results (the report itself stays in [validation]).
     */
    val analysisSeq: Int = 0,
    /** Locally persisted analyses; no project data is uploaded automatically. */
    val surveyProjects: List<SurveyProject> = emptyList(),
    val projectsLoading: Boolean = true,
    /** Project created by the current run, if the current result is still attached to it. */
    val activeProjectId: String? = null,
) {
    /** True while either network stage of a run is in flight. */
    val isCollecting: Boolean get() = busy || terrainBusy
}

class AppViewModel(app: Application, savedStateHandle: SavedStateHandle) : AndroidViewModel(app) {

    private val settings = SettingsStore(app)
    private val surveyProjectStore = SurveyProjectStore(java.io.File(app.filesDir, "survey-projects.json"))
    private val regionDraftStore = RegionDraftStore(savedStateHandle)
    private val _state = MutableStateFlow(
        UiState(
            vertices = regionDraftStore.restore(),
            apiBaseUrl = settings.apiBaseUrl,
            themeMode = settings.themeMode,
            catalogLookbackDays = settings.catalogLookbackDays,
            catalogMaxCloudPercent = settings.catalogMaxCloudPercent,
        ),
    )
    val state: StateFlow<UiState> = _state

    init {
        refreshSurveyProjects()
    }

    private fun ctx() = getApplication<Application>()
    private fun res(id: Int): String = ctx().getString(id)
    private fun res(id: Int, vararg args: Any?): String = ctx().getString(id, *args)

    fun consumeMessage() = _state.update { it.copy(message = null) }

    /**
     * Probes the configured backend once at startup so the UI can explain itself when nothing is
     * reachable instead of failing later on the first collection run.
     */
    fun probeBackend() {
        viewModelScope.launch {
            try {
                ApiClient.api(_state.value.apiBaseUrl).health()
                _state.update { it.copy(backendOnline = true) }
            } catch (e: Exception) {
                _state.update { it.copy(backendOnline = false) }
            }
        }
    }

    /** Stores the resolved appearance so the map can pick its basemap. */
    fun applyResolvedTheme(dark: Boolean) {
        if (_state.value.isDark != dark) _state.update { it.copy(isDark = dark) }
    }

    /** Clears a failed run so the retry button can be pressed again. */
    fun dismissError() = _state.update { it.copy(runError = null) }

    /** Retries just the terrain step after the rest of the run succeeded. */
    fun retryTerrain() {
        dismissError()
        computeTerrain()
    }

    fun addVertex(lat: Double, lon: Double) {
        _state.update { state ->
            when {
                state.vertices.size >= GeoMath.MAX_VERTICES ->
                    state.copy(message = res(R.string.max_vertices))
                else -> state.copy(
                    vertices = state.vertices + Vertex(lat, lon),
                    validation = null,
                    catalog = null,
                    catalogQuery = null,
                    catalogLoadingMore = false,
                    catalogNextPageError = null,
                    terrain = null,
                    activeProjectId = null,
                )
            }
        }
        // Keep SavedStateHandle writes outside StateFlow's retryable update lambda.
        regionDraftStore.save(_state.value.vertices)
    }

    fun undo() {
        _state.update { state ->
            state.copy(
                vertices = state.vertices.dropLast(1),
                validation = null,
                catalog = null,
                catalogQuery = null,
                catalogLoadingMore = false,
                catalogNextPageError = null,
                terrain = null,
                activeProjectId = null,
            )
        }
        regionDraftStore.save(_state.value.vertices)
    }

    fun clear() {
        _state.update {
            it.copy(
                vertices = emptyList(),
                validation = null,
                catalog = null,
                catalogQuery = null,
                catalogLoadingMore = false,
                catalogNextPageError = null,
                terrain = null,
                activeProjectId = null,
            )
        }
        regionDraftStore.save(_state.value.vertices)
    }

    /** Cycles / selects the appearance mode; the choice is remembered locally. */
    fun setThemeMode(mode: ThemeMode) {
        settings.themeMode = mode
        _state.update { it.copy(themeMode = mode) }
    }

    /** Persist the acquisition lookback used by the next collection run. */
    fun setCatalogLookbackDays(days: Int) {
        val normalized = SettingsStore.normalizeCatalogLookbackDays(days)
        settings.catalogLookbackDays = normalized
        _state.update { it.copy(catalogLookbackDays = normalized) }
    }

    /** Persist the scene-level maximum cloud cover used by the next collection run. */
    fun setCatalogMaxCloudPercent(percent: Int) {
        val normalized = SettingsStore.normalizeCatalogMaxCloudPercent(percent)
        settings.catalogMaxCloudPercent = normalized
        _state.update { it.copy(catalogMaxCloudPercent = normalized) }
    }

    fun saveBaseUrl(url: String) {
        val normalized = if (url.endsWith("/")) url else "$url/"
        settings.apiBaseUrl = normalized
        // Re-probe immediately: changing the address should visibly refresh the online pill
        // instead of leaving a stale "Offline" badge next to the new URL.
        _state.update { it.copy(apiBaseUrl = normalized, backendOnline = null) }
        probeBackend()
    }

    private fun polygonPayload(): List<List<Double>> =
        _state.value.vertices.map { listOf(it.lon, it.lat) }

    fun analyze() {
        val current = _state.value
        // Guard against a double tap landing before recomposition disables the button.
        if (current.busy) return
        if (current.vertices.size < GeoMath.MIN_VERTICES) {
            _state.update { it.copy(message = res(R.string.need_three_vertices)) }
            return
        }
        val payload = current.vertices.map { listOf(it.lon, it.lat) }

        // Offline guard first — no network request for a broken sketch.
        if (!GeoMath.localCheck(payload)) {
            _state.update {
                it.copy(
                    runError = res(R.string.offline_valid_bad),
                    message = res(R.string.offline_valid_bad),
                )
            }
            return
        }

        // Mark busy before launching: two taps in the same frame would otherwise both pass
        // the guard above, because the coroutine only flips the flag once it starts running.
        _state.update {
            it.copy(
                busy = true,
                message = null,
                runError = null,
                terrain = null,
                catalog = null,
                catalogQuery = null,
                catalogLoadingMore = false,
                catalogNextPageError = null,
                runAreaLabel = formatArea(current.vertices),
                runId = it.runId + 1,
            )
        }
        viewModelScope.launch {
            try {
                val api = ApiClient.api(_state.value.apiBaseUrl)
                val validation = api.validate(RegionRequest(polygon = payload))
                // The user may have edited the sketch while the request was in flight; a late
                // report must never be attached to a different ring.
                if (!isCurrentSketch(payload)) {
                    _state.update { it.copy(busy = false) }
                    return@launch
                }
                if (!validation.valid) {
                    _state.update {
                        it.copy(
                            busy = false,
                            validation = validation,
                            // A rejected region keeps the user on the map with the retry
                            // affordance (Results is only for successful runs), but the first
                            // issue is surfaced verbatim instead of a generic "failed".
                            runError = validation.issues.firstOrNull()
                                ?: res(R.string.invalid_region),
                        )
                    }
                    return@launch
                }
                val today = LocalDate.now()
                val catalogQuery = CatalogRequest(
                    polygon = payload,
                    dateFrom = today.minusDays(current.catalogLookbackDays.toLong()).toString(),
                    dateTo = today.toString(),
                    maxCloudPercent = current.catalogMaxCloudPercent.toDouble(),
                    maxResults = 12,
                )
                val catalog = api.catalogSearch(catalogQuery)
                if (!isCurrentSketch(payload)) {
                    _state.update { it.copy(busy = false) }
                    return@launch
                }
                val createdAt = Instant.now().toString()
                val projectId = UUID.randomUUID().toString()
                val project = SurveyProject(
                    id = projectId,
                    title = res(R.string.project_default_title, LocalDate.now().toString()),
                    createdAtUtc = createdAt,
                    updatedAtUtc = createdAt,
                    areaLabel = formatArea(current.vertices),
                    polygon = payload.map { point ->
                        SurveyCoordinate(lat = point[1], lon = point[0])
                    },
                    catalogDateFrom = catalogQuery.dateFrom,
                    catalogDateTo = catalogQuery.dateTo,
                    maxCloudPercent = catalogQuery.maxCloudPercent,
                    validation = validation,
                    catalog = catalog,
                )
                // Write the first durable snapshot before publishing catalog readiness.
                // AppRoot may start the terrain request as soon as catalog becomes non-null.
                val projectSaved = persistSurveyProject(project)
                _state.update {
                    it.copy(
                        busy = false,
                        validation = validation,
                        catalog = catalog,
                        catalogQuery = catalogQuery,
                        catalogLoadingMore = false,
                        catalogNextPageError = null,
                        activeProjectId = projectId.takeIf { projectSaved },
                        analysisSeq = it.analysisSeq + 1,
                    )
                }
            } catch (e: Exception) {
                val detail = userMessage(e)
                _state.update {
                    it.copy(
                        busy = false,
                        runError = detail,
                        message = res(R.string.error_format, detail),
                    )
                }
            }
        }
    }

    private fun isCurrentSketch(payload: List<List<Double>>): Boolean =
        polygonPayload() == payload

    /** Fetch the next Copernicus OData page without changing the original search filters. */
    fun loadMoreCatalogProducts() {
        val current = _state.value
        val query = current.catalogQuery ?: return
        val nextSkip = current.catalog?.nextSkip ?: return
        if (current.catalogLoadingMore) return

        val payload = current.vertices.map { listOf(it.lon, it.lat) }
        if (payload.size < GeoMath.MIN_VERTICES || query.polygon != payload) return

        _state.update { it.copy(catalogLoadingMore = true, catalogNextPageError = null) }
        viewModelScope.launch {
            try {
                val page = ApiClient.api(_state.value.apiBaseUrl)
                    .catalogSearch(query.copy(skip = nextSkip))
                _state.update { state ->
                    val currentPayload = state.vertices.map { listOf(it.lon, it.lat) }
                    // A previous page response must never be attached to a newer catalog query,
                    // even when the user has kept the same polygon but changed its filters.
                    if (state.catalogQuery != query || currentPayload != payload) {
                        return@update state
                    }
                    val existing = state.catalog
                        ?: return@update state.copy(catalogLoadingMore = false)
                    state.copy(
                        catalog = existing.copy(
                            products = (existing.products + page.products).distinctBy { it.id },
                            totalMatched = page.totalMatched,
                            nextSkip = page.nextSkip,
                            provenance = page.provenance.ifEmpty { existing.provenance },
                            warnings = (existing.warnings + page.warnings).distinct(),
                        ),
                        catalogLoadingMore = false,
                        catalogNextPageError = null,
                    )
                }
                persistActiveProjectSnapshot()
            } catch (e: Exception) {
                val detail = userMessage(e)
                _state.update { state ->
                    val currentPayload = state.vertices.map { listOf(it.lon, it.lat) }
                    if (state.catalogQuery != query || currentPayload != payload) {
                        state
                    } else {
                        state.copy(
                            catalogLoadingMore = false,
                            catalogNextPageError = detail,
                        )
                    }
                }
            }
        }
    }

    fun computeTerrain() {
        if (_state.value.terrainBusy) return
        val payload = polygonPayload()
        if (payload.size < GeoMath.MIN_VERTICES) return
        _state.update { it.copy(terrainBusy = true, message = null) }
        viewModelScope.launch {
            try {
                val terrain = ApiClient.api(_state.value.apiBaseUrl)
                    .terrainIndicators(RegionRequest(polygon = payload))
                if (!isCurrentSketch(payload)) {
                    _state.update { it.copy(terrainBusy = false) }
                    return@launch
                }
                _state.update { it.copy(terrainBusy = false, terrain = terrain) }
                persistActiveProjectSnapshot()
            } catch (e: Exception) {
                val detail = userMessage(e)
                _state.update {
                    it.copy(
                        terrainBusy = false,
                        runError = detail,
                        message = res(R.string.error_format, detail),
                    )
                }
            }
        }
    }

    fun testConnection(onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            try {
                val health = ApiClient.api(_state.value.apiBaseUrl).health()
                onResult(true, health.version)
            } catch (e: Exception) {
                onResult(false, userMessage(e))
            }
        }
    }

    /** Reload the local-only project library. A damaged library is reported, not silently overwritten. */
    fun refreshSurveyProjects() {
        viewModelScope.launch {
            try {
                val projects = withContext(Dispatchers.IO) { surveyProjectStore.list() }
                _state.update { state ->
                    if (state.projectsLoading) {
                        state.copy(surveyProjects = projects, projectsLoading = false)
                    } else {
                        state
                    }
                }
            } catch (e: Exception) {
                _state.update { state ->
                    if (state.projectsLoading) {
                        state.copy(
                            projectsLoading = false,
                            message = res(R.string.project_library_read_error, e.message ?: ""),
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    private suspend fun persistSurveyProject(project: SurveyProject): Boolean {
        return try {
            val projects = withContext(Dispatchers.IO) { surveyProjectStore.upsert(project) }
            _state.update { it.copy(surveyProjects = projects, projectsLoading = false) }
            true
        } catch (e: Exception) {
            _state.update {
                it.copy(message = res(R.string.project_save_failed, e.message ?: ""))
            }
            false
        }
    }

    /** Persist catalog pagination and terrain updates without overwriting concurrent field notes. */
    private fun persistActiveProjectSnapshot() {
        val snapshot = _state.value
        val projectId = snapshot.activeProjectId ?: return
        viewModelScope.launch {
            try {
                val projects = withContext(Dispatchers.IO) {
                    surveyProjectStore.update(projectId) { existing ->
                        existing.copy(
                            validation = snapshot.validation ?: existing.validation,
                            catalog = snapshot.catalog ?: existing.catalog,
                            terrain = snapshot.terrain ?: existing.terrain,
                        )
                    }
                }
                _state.update { state ->
                    if (state.activeProjectId == projectId) state.copy(surveyProjects = projects) else state
                }
            } catch (e: Exception) {
                _state.update { it.copy(message = res(R.string.project_save_failed, e.message ?: "")) }
            }
        }
    }

    /** Restore one saved survey onto the map and results screens without re-running remote analysis. */
    fun openSurveyProject(projectId: String) {
        viewModelScope.launch {
            try {
                val project = withContext(Dispatchers.IO) { surveyProjectStore.get(projectId) }
                    ?: throw IllegalArgumentException("Project not found.")
                val vertices = project.polygon.map { Vertex(lat = it.lat, lon = it.lon) }
                val payload = vertices.map { listOf(it.lon, it.lat) }
                val query = CatalogRequest(
                    polygon = payload,
                    dateFrom = project.catalogDateFrom,
                    dateTo = project.catalogDateTo,
                    maxCloudPercent = project.maxCloudPercent,
                    maxResults = 12,
                )
                regionDraftStore.save(vertices)
                _state.update {
                    it.copy(
                        vertices = vertices,
                        busy = false,
                        terrainBusy = false,
                        message = null,
                        validation = project.validation,
                        catalog = project.catalog,
                        catalogQuery = query,
                        catalogLoadingMore = false,
                        catalogNextPageError = null,
                        terrain = project.terrain,
                        runError = null,
                        runAreaLabel = project.areaLabel,
                        runId = it.runId + 1,
                        activeProjectId = project.id,
                        analysisSeq = it.analysisSeq + 1,
                    )
                }
            } catch (e: Exception) {
                _state.update {
                    it.copy(message = res(R.string.project_open_failed, e.message ?: ""))
                }
            }
        }
    }

    fun renameSurveyProject(projectId: String, title: String) {
        val normalized = title.trim()
        if (normalized.isBlank() || normalized.length > SurveyProjectStore.MAX_TITLE_LENGTH) {
            _state.update { it.copy(message = res(R.string.project_invalid_title)) }
            return
        }
        viewModelScope.launch {
            try {
                val projects = withContext(Dispatchers.IO) {
                    surveyProjectStore.update(projectId) { existing ->
                        existing.copy(title = normalized)
                    }
                }
                _state.update { it.copy(surveyProjects = projects, message = res(R.string.project_renamed)) }
            } catch (e: Exception) {
                _state.update { it.copy(message = res(R.string.project_save_failed, e.message ?: "")) }
            }
        }
    }

    fun deleteSurveyProject(projectId: String) {
        viewModelScope.launch {
            try {
                val projects = withContext(Dispatchers.IO) { surveyProjectStore.delete(projectId) }
                _state.update {
                    it.copy(
                        surveyProjects = projects,
                        activeProjectId = if (it.activeProjectId == projectId) null else it.activeProjectId,
                        message = res(R.string.project_deleted),
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(message = res(R.string.project_delete_failed, e.message ?: "")) }
            }
        }
    }

    fun addFieldObservation(projectId: String, observation: FieldObservation) {
        viewModelScope.launch {
            try {
                val projects = withContext(Dispatchers.IO) {
                    surveyProjectStore.update(projectId) { existing ->
                        existing.copy(fieldObservations = existing.fieldObservations + observation)
                    }
                }
                _state.update { it.copy(surveyProjects = projects, message = res(R.string.project_observation_added)) }
            } catch (e: Exception) {
                _state.update { it.copy(message = res(R.string.project_observation_failed, e.message ?: "")) }
            }
        }
    }

    fun importSurveyProject(content: String) {
        viewModelScope.launch {
            try {
                val imported = withContext(Dispatchers.IO) { surveyProjectStore.importJson(content) }
                val projects = withContext(Dispatchers.IO) { surveyProjectStore.list() }
                _state.update {
                    it.copy(
                        surveyProjects = projects,
                        message = res(R.string.project_imported, imported.title),
                    )
                }
            } catch (e: Exception) {
                _state.update { it.copy(message = res(R.string.project_import_failed, e.message ?: "")) }
            }
        }
    }

    fun exportSurveyProjectJson(project: SurveyProject): String =
        surveyProjectStore.exportJson(project)

    fun exportSurveyProjectGeoJson(project: SurveyProject): String =
        surveyProjectStore.exportGeoJson(project)

    fun notifyProjectMessage(message: String) {
        _state.update { it.copy(message = message) }
    }

    /** Resolve UI messages through the application context, outside Compose LocalContext lookups. */
    fun notifyProjectMessage(resourceId: Int, vararg arguments: Any?) {
        _state.update { it.copy(message = res(resourceId, *arguments)) }
    }

    fun formatArea(vertices: List<Vertex>): String {
        val areaSqm = GeoMath.sphericalAreaM2(GeoMath.normalizeRing(vertices))
        return if (areaSqm >= 10_000.0) {
            String.format(Locale.US, "%.1f ha", areaSqm / 10_000.0)
        } else {
            String.format(Locale.US, "%.0f m²", areaSqm)
        }
    }

    /**
     * Turns transport-level exceptions into something a user can act on, instead of raw
     * "Failed to connect to /10.0.2.2:8000" strings.
     */
    private fun userMessage(e: Exception): String = when (e) {
        is java.net.UnknownHostException -> res(R.string.error_no_host, e.message ?: "")
        is java.net.SocketTimeoutException -> res(R.string.error_timeout)
        is java.net.ConnectException -> res(R.string.error_unreachable)
        is java.io.IOException -> e.message ?: res(R.string.error_network)
        else -> e.message ?: e.javaClass.simpleName
    }
}
