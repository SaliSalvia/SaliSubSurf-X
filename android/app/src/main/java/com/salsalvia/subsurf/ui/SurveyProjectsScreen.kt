package com.salsalvia.subsurf.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Divider
import com.salsalvia.subsurf.AppViewModel
import com.salsalvia.subsurf.R
import com.salsalvia.subsurf.UiState
import com.salsalvia.subsurf.data.FieldObservation
import com.salsalvia.subsurf.data.SurveyProject
import com.salsalvia.subsurf.data.SurveyProjectStore
import com.salsalvia.subsurf.ui.components.CardHeader
import com.salsalvia.subsurf.ui.components.EmptyState
import com.salsalvia.subsurf.ui.components.Pill
import com.salsalvia.subsurf.ui.components.SubsurfCard
import com.salsalvia.subsurf.ui.icons.SubsurfIcons
import com.salsalvia.subsurf.ui.theme.Dims
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class PendingExport(val content: String, val filename: String)

@Composable
fun SurveyProjectsScreen(
    vm: AppViewModel,
    state: UiState,
    contentPadding: PaddingValues = PaddingValues(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingExport by remember { mutableStateOf<PendingExport?>(null) }
    var renameTarget by remember { mutableStateOf<SurveyProject?>(null) }
    var observationTarget by remember { mutableStateOf<SurveyProject?>(null) }
    var deleteTarget by remember { mutableStateOf<SurveyProject?>(null) }

    val jsonExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        val request = pendingExport
        if (uri != null && request != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(request.content)
                } ?: throw IOException("Could not open the selected destination.")
            }.onSuccess {
                vm.notifyProjectMessage(context.getString(R.string.project_export_saved))
            }.onFailure { error ->
                vm.notifyProjectMessage(
                    context.getString(R.string.project_export_failed, error.message ?: ""),
                )
            }
        }
        pendingExport = null
    }

    val geoJsonExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/geo+json"),
    ) { uri ->
        val request = pendingExport
        if (uri != null && request != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri, "wt")?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(request.content)
                } ?: throw IOException("Could not open the selected destination.")
            }.onSuccess {
                vm.notifyProjectMessage(context.getString(R.string.project_geojson_saved))
            }.onFailure { error ->
                vm.notifyProjectMessage(
                    context.getString(R.string.project_export_failed, error.message ?: ""),
                )
            }
        }
        pendingExport = null
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8 * 1024)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > SurveyProjectStore.MAX_ARCHIVE_BYTES) {
                            throw IOException("The import file is larger than 10 MB.")
                        }
                        output.write(buffer, 0, count)
                    }
                    output.toString(Charsets.UTF_8.name())
                } ?: throw IOException("Could not open the selected file.")
            }.onSuccess(vm::importSurveyProject).onFailure { error ->
                vm.notifyProjectMessage(
                    context.getString(R.string.project_import_failed, error.message ?: ""),
                )
            }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(top = contentPadding.calculateTopPadding()),
    ) {
        ScreenTitle(
            title = stringResource(R.string.projects_title),
            subtitle = stringResource(R.string.projects_subtitle),
            trailing = {
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/json")) },
                ) { Text(stringResource(R.string.project_import)) }
            },
        )

        if (state.projectsLoading && state.surveyProjects.isEmpty()) {
            EmptyState(
                icon = SubsurfIcons.Layers,
                title = stringResource(R.string.projects_loading_title),
                message = stringResource(R.string.projects_loading_body),
                modifier = Modifier.weight(1f),
            )
        } else if (state.surveyProjects.isEmpty()) {
            EmptyState(
                icon = SubsurfIcons.Layers,
                title = stringResource(R.string.projects_empty_title),
                message = stringResource(R.string.projects_empty_body),
                modifier = Modifier.weight(1f),
            )
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    start = Dims.l,
                    end = Dims.l,
                    top = Dims.xs,
                    bottom = contentPadding.calculateBottomPadding() + Dims.xl,
                ),
                verticalArrangement = Arrangement.spacedBy(Dims.m),
            ) {
                item {
                    SubsurfCard {
                        CardHeader(
                            title = stringResource(R.string.projects_library_title),
                            icon = SubsurfIcons.Layers,
                            trailing = { Pill(stringResource(R.string.project_local_badge)) },
                        )
                        Text(
                            stringResource(R.string.projects_library_explainer),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(Dims.s)) {
                            Pill(
                                text = stringResource(
                                    R.string.projects_count_format,
                                    state.surveyProjects.size,
                                ),
                            )
                            Pill(
                                text = stringResource(
                                    R.string.observations_count_format,
                                    state.surveyProjects.sumOf { it.fieldObservations.size },
                                ),
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }
                items(state.surveyProjects, key = { it.id }) { project ->
                    SurveyProjectCard(
                        project = project,
                        onOpen = { vm.openSurveyProject(project.id) },
                        onAddObservation = { observationTarget = project },
                        onRename = { renameTarget = project },
                        onDelete = { deleteTarget = project },
                        onExportJson = {
                            scope.launch {
                                val content = withContext(Dispatchers.IO) {
                                    vm.exportSurveyProjectJson(project)
                                }
                                val filename = safeFilename(project.title) + ".salisurvey.json"
                                pendingExport = PendingExport(content = content, filename = filename)
                                jsonExportLauncher.launch(filename)
                            }
                        },
                        onExportGeoJson = {
                            scope.launch {
                                val content = withContext(Dispatchers.IO) {
                                    vm.exportSurveyProjectGeoJson(project)
                                }
                                val filename = safeFilename(project.title) + ".geojson"
                                pendingExport = PendingExport(content = content, filename = filename)
                                geoJsonExportLauncher.launch(filename)
                            }
                        },
                    )
                }
            }
        }
    }

    renameTarget?.let { project ->
        RenameProjectDialog(
            project = project,
            onDismiss = { renameTarget = null },
            onConfirm = { title ->
                vm.renameSurveyProject(project.id, title)
                renameTarget = null
            },
        )
    }

    observationTarget?.let { project ->
        FieldObservationDialog(
            onDismiss = { observationTarget = null },
            onSave = { observedAt, method, outcome, operator, notes, latitude, longitude ->
                vm.addFieldObservation(
                    projectId = project.id,
                    observation = FieldObservation(
                        id = UUID.randomUUID().toString(),
                        observedAt = observedAt,
                        method = method,
                        outcome = outcome,
                        operator = operator,
                        notes = notes,
                        latitude = latitude,
                        longitude = longitude,
                        recordedAtUtc = Instant.now().toString(),
                    ),
                )
                observationTarget = null
            },
        )
    }

    deleteTarget?.let { project ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(stringResource(R.string.project_delete_title)) },
            text = { Text(stringResource(R.string.project_delete_body, project.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteSurveyProject(project.id)
                        deleteTarget = null
                    },
                ) { Text(stringResource(R.string.project_delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text(stringResource(R.string.action_stay))
                }
            },
        )
    }
}

@Composable
private fun SurveyProjectCard(
    project: SurveyProject,
    onOpen: () -> Unit,
    onAddObservation: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onExportJson: () -> Unit,
    onExportGeoJson: () -> Unit,
) {
    val terrainScore = project.terrain?.surfaceAnomalyScore
    SubsurfCard {
        CardHeader(
            title = project.title,
            icon = SubsurfIcons.Region,
            trailing = {
                Pill(
                    text = if (project.terrain != null) {
                        stringResource(R.string.project_complete)
                    } else {
                        stringResource(R.string.project_partial)
                    },
                    color = if (project.terrain != null) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.tertiary,
                )
            },
        )
        Text(
            "${project.areaLabel} · ${project.polygon.size} " +
                stringResource(R.string.metric_vertices).lowercase(),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            stringResource(
                R.string.project_period_format,
                project.catalogDateFrom,
                project.catalogDateTo,
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Dims.s)) {
            Pill(
                text = stringResource(
                    R.string.project_scenes_format,
                    project.catalog.products.size,
                    project.catalog.totalMatched,
                ),
            )
            terrainScore?.let {
                Pill(
                    text = stringResource(R.string.project_surface_score_format, it),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        if (project.fieldObservations.isNotEmpty()) {
            Divider(color = MaterialTheme.colorScheme.outlineVariant)
            Text(
                stringResource(R.string.project_observations_heading, project.fieldObservations.size),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
            project.fieldObservations.takeLast(2).asReversed().forEach { observation ->
                Text(
                    "${observation.observedAt} · ${observation.method.uppercase()} · ${observation.outcome}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (observation.notes.isNotBlank()) {
                    Text(
                        observation.notes,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                    )
                }
            }
        }
        Divider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(Dims.xs)) {
            TextButton(onClick = onOpen) {
                Text(stringResource(R.string.project_open))
            }
            TextButton(onClick = onAddObservation) {
                Text(stringResource(R.string.project_add_observation))
            }
            TextButton(onClick = onRename) {
                Text(stringResource(R.string.project_rename))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Dims.xs)) {
            OutlinedButton(onClick = onExportJson, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.project_export_json))
            }
            OutlinedButton(onClick = onExportGeoJson, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.project_export_geojson))
            }
        }
        TextButton(onClick = onDelete) {
            Text(
                stringResource(R.string.project_delete),
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun RenameProjectDialog(
    project: SurveyProject,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var title by remember(project.id) { mutableStateOf(project.title) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.project_rename_title)) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(SurveyProjectStore.MAX_TITLE_LENGTH) },
                label = { Text(stringResource(R.string.project_title_label)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(
                enabled = title.isNotBlank(),
                onClick = { onConfirm(title.trim()) },
            ) { Text(stringResource(R.string.settings_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_dismiss)) }
        },
    )
}

@Composable
private fun FieldObservationDialog(
    onDismiss: () -> Unit,
    onSave: (
        observedAt: String,
        method: String,
        outcome: String,
        operator: String,
        notes: String,
        latitude: Double?,
        longitude: Double?,
    ) -> Unit,
) {
    var observedAt by remember { mutableStateOf(LocalDate.now().toString()) }
    var method by remember { mutableStateOf("visual") }
    var outcome by remember { mutableStateOf("inconclusive") }
    var operator by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var latitude by remember { mutableStateOf("") }
    var longitude by remember { mutableStateOf("") }

    val coordinatePairValid = latitude.isBlank() == longitude.isBlank() &&
        (latitude.isBlank() || (
            latitude.toDoubleOrNull()?.let { it.isFinite() && it in -90.0..90.0 } == true &&
                longitude.toDoubleOrNull()?.let { it.isFinite() && it in -180.0..180.0 } == true
            ))
    val dateValid = runCatching { LocalDate.parse(observedAt) }.isSuccess
    val canSave = dateValid && coordinatePairValid && notes.length <= SurveyProjectStore.MAX_OBSERVATION_NOTE

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.project_observation_title)) },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dims.s),
            ) {
                Text(
                    stringResource(R.string.project_observation_scope),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = observedAt,
                    onValueChange = { observedAt = it.take(10) },
                    label = { Text(stringResource(R.string.project_observation_date)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.project_observation_method),
                    style = MaterialTheme.typography.labelMedium,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf("visual", "gpr", "ert", "magnetometer", "other").forEach { value ->
                        FilterChip(
                            selected = method == value,
                            onClick = { method = value },
                            label = { Text(stringResource(methodLabel(value))) },
                        )
                    }
                }
                Text(
                    stringResource(R.string.project_observation_outcome),
                    style = MaterialTheme.typography.labelMedium,
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    listOf("corroborates", "contradicts", "inconclusive").forEach { value ->
                        FilterChip(
                            selected = outcome == value,
                            onClick = { outcome = value },
                            label = { Text(stringResource(outcomeLabel(value))) },
                        )
                    }
                }
                OutlinedTextField(
                    value = operator,
                    onValueChange = { operator = it.take(100) },
                    label = { Text(stringResource(R.string.project_observation_operator)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(SurveyProjectStore.MAX_OBSERVATION_NOTE) },
                    label = { Text(stringResource(R.string.project_observation_notes)) },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(R.string.project_observation_coordinates_optional),
                    style = MaterialTheme.typography.labelMedium,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Dims.s)) {
                    OutlinedTextField(
                        value = latitude,
                        onValueChange = { latitude = it.take(14) },
                        label = { Text(stringResource(R.string.project_latitude)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = longitude,
                        onValueChange = { longitude = it.take(14) },
                        label = { Text(stringResource(R.string.project_longitude)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                if (!dateValid || !coordinatePairValid) {
                    Text(
                        stringResource(R.string.project_observation_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    onSave(
                        observedAt,
                        method,
                        outcome,
                        operator.trim(),
                        notes.trim(),
                        latitude.toDoubleOrNull(),
                        longitude.toDoubleOrNull(),
                    )
                },
            ) { Text(stringResource(R.string.project_observation_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_dismiss)) }
        },
    )
}

@androidx.annotation.StringRes
private fun methodLabel(method: String): Int = when (method) {
    "visual" -> R.string.observation_method_visual
    "gpr" -> R.string.observation_method_gpr
    "ert" -> R.string.observation_method_ert
    "magnetometer" -> R.string.observation_method_magnetometer
    else -> R.string.observation_method_other
}

@androidx.annotation.StringRes
private fun outcomeLabel(outcome: String): Int = when (outcome) {
    "corroborates" -> R.string.observation_outcome_corroborates
    "contradicts" -> R.string.observation_outcome_contradicts
    else -> R.string.observation_outcome_inconclusive
}

private fun safeFilename(value: String): String =
    value.trim().lowercase()
        .replace(Regex("[^a-z0-9._-]+"), "-")
        .trim('-', '.', '_')
        .take(48)
        .ifBlank { "salisurf-survey" }
