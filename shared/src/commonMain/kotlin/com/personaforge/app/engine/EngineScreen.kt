package com.personaforge.app.engine

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personaforge.app.model.InstalledModel
import com.personaforge.app.ui.AppColors
import kotlinx.coroutines.launch
import okio.Path.Companion.toPath
import kotlin.math.roundToInt

@Composable
fun EngineScreen(
    state: EngineUiState,
    models: List<InstalledModel>,
    modelsDir: String,
    onSelectPreset: (String) -> Unit,
    onUpdateParams: (temperature: Float?, minP: Float?, topP: Float?, repeatPenalty: Float?, contextLength: Int?, gpuLayers: Int?) -> Unit,
    onSelectModel: (InstalledModel) -> Unit,
    onChangeModelsDir: (String) -> Unit,
    onLoad: () -> Unit,
    onUnload: () -> Unit,
    onImportLegacy: (suspend (String) -> com.personaforge.app.legacy.ImportReport)? = null,
    onInspectLegacy: (suspend (String) -> com.personaforge.app.legacy.ImportReport)? = null,
) {
    val picker = com.personaforge.app.platform.rememberDocumentPicker()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var legacySummary by remember { mutableStateOf<String?>(null) }
    var pendingImport by remember {
        mutableStateOf<Pair<String, com.personaforge.app.legacy.ImportReport>?>(null)
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.ground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Engine", style = MaterialTheme.typography.titleLarge, color = AppColors.text)
        Text(state.status.toString(), color = AppColors.faint)

        models.forEach { model ->
            OutlinedButton(onClick = { onSelectModel(model) }, modifier = Modifier.fillMaxWidth()) {
                Text("${model.spec.name} · ${model.spec.quant}")
            }
        }

        var folder by remember(modelsDir) { mutableStateOf(modelsDir) }
        OutlinedTextField(
            value = folder,
            onValueChange = { folder = it },
            label = { Text("Model folder") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )
        OutlinedButton(
            onClick = { onChangeModelsDir(folder.trim()) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Apply folder") }

        if (onImportLegacy != null) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val file = picker.pick() ?: return@launch
                        val text = file.sourcePath
                            ?.let { path ->
                                runCatching {
                                    okio.FileSystem.SYSTEM.read(path.toPath()) { readUtf8() }
                                }.getOrNull()
                            }
                            ?: file.bytes.decodeToString()
                        if (onInspectLegacy != null) {
                            pendingImport = text to onInspectLegacy(text)
                        } else {
                            legacySummary = importSummary(onImportLegacy(text))
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Import prototype save") }
            if (legacySummary != null) Text(legacySummary!!, color = AppColors.muted)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onLoad) { Text("Load") }
            OutlinedButton(onClick = onUnload) { Text("Unload") }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("balanced", "creative", "strict").forEach { id ->
                AssistChip(
                    onClick = { onSelectPreset(id) },
                    label = { Text(id.replaceFirstChar { it.uppercase() }) },
                )
            }
        }

        SliderRow(
            label = "Temperature",
            value = state.params.temperature,
            range = 0.1f..1.5f,
            onChange = { onUpdateParams(it, null, null, null, null, null) },
        )
        SliderRow(
            label = "Min-P (saved, unsupported)",
            value = state.params.minP,
            range = 0f..0.5f,
            enabled = false,
            onChange = {},
        )
        Text(
            "Not supported by Llamatik 2.6.0; value is saved for future engines.",
            color = AppColors.faint,
        )
        SliderRow(
            label = "Top-P",
            value = state.params.topP,
            range = 0.5f..1f,
            onChange = { onUpdateParams(null, null, it, null, null, null) },
        )
        SliderRow(
            label = "Repeat penalty",
            value = state.params.repeatPenalty,
            range = 1f..1.5f,
            onChange = { onUpdateParams(null, null, null, it, null, null) },
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(2048, 4096, 8192, 12288, 16384).forEach { length ->
                AssistChip(
                    onClick = { onUpdateParams(null, null, null, null, length, null) },
                    label = { Text(length.toString()) },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(
                onClick = { onUpdateParams(null, null, null, null, null, -1) },
                label = { Text("GPU layers: All") },
            )
            AssistChip(
                onClick = { onUpdateParams(null, null, null, null, null, 0) },
                label = { Text("CPU only (0)") },
            )
        }
        if (state.cpuExplicit) {
            Text("CPU only is an explicit choice; GPU offload is the default.", color = AppColors.negative)
        }
        if (state.requiresReload) {
            Text("Reload the model to apply these settings.", color = AppColors.accent)
        }
        if (state.stats != null) {
            Text(
                "First token ${state.stats!!.firstTokenMs}ms · ${state.stats!!.tokens} tokens",
                color = AppColors.faint,
            )
        }
    }

    pendingImport?.let { (json, preview) ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Import prototype save?") },
            text = {
                Text(
                    "${preview.stories.size} stories, ${preview.companions.size} companions, " +
                        "character ${preview.character?.name ?: "none"}. " +
                        (preview.warnings.joinToString(" ") ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingImport = null
                        if (onImportLegacy != null) {
                            scope.launch { legacySummary = importSummary(onImportLegacy(json)) }
                        }
                    },
                ) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) { Text("Cancel") }
            },
        )
    }
}

private fun importSummary(report: com.personaforge.app.legacy.ImportReport): String = buildString {
    append("Imported ${report.stories.size} stories, ${report.companions.size} companions")
    append(if (report.character != null) ", character ${report.character.name}" else "")
    append(".")
    if (report.warnings.isNotEmpty()) append(" ${report.warnings.joinToString(" ")}")
}

@Composable
private fun SliderRow(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    enabled: Boolean = true,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text("$label: ${(value * 100).roundToInt() / 100f}", color = AppColors.muted)
        Slider(
            value = value.coerceIn(range),
            onValueChange = onChange,
            valueRange = range,
            enabled = enabled,
        )
    }
}
