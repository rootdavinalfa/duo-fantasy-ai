package com.personaforge.app.engine

import com.personaforge.app.chat.EngineStats
import com.personaforge.app.db.SettingsStore
import com.personaforge.app.model.InstalledModel
import com.personaforge.app.model.ModelManager
import com.personaforge.core.inference.EngineStatus
import com.personaforge.core.inference.GenerationParams
import com.personaforge.core.inference.InferenceEngine
import com.personaforge.core.inference.LoadResult
import com.personaforge.core.inference.SamplerPresets
import com.personaforge.core.model.ModelSpec
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class EngineUiState(
    val presetId: String = "balanced",
    val params: GenerationParams = SamplerPresets.balanced.params,
    val minPSupported: Boolean = false,
    val requiresReload: Boolean = false,
    val cpuExplicit: Boolean = false,
    val model: InstalledModel? = null,
    val status: EngineStatus = EngineStatus.NotLoaded,
    val stats: EngineStats? = null,
)

class EngineController(
    private val engine: InferenceEngine,
    private val manager: ModelManager,
    private val settings: SettingsStore,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(restore())
    val state: StateFlow<EngineUiState> = _state

    fun selectPreset(id: String) {
        val preset = SamplerPresets.byId(id)
        _state.update {
            it.copy(
                presetId = preset.id,
                params = preset.params,
                cpuExplicit = preset.params.gpuLayers == 0,
            )
        }
        persist()
    }

    fun updateParams(
        temperature: Float? = null,
        minP: Float? = null,
        topP: Float? = null,
        repeatPenalty: Float? = null,
        contextLength: Int? = null,
        maxTokens: Int? = null,
        gpuLayers: Int? = null,
    ) {
        _state.update { state ->
            val params = state.params
            val updated = params.copy(
                temperature = temperature ?: params.temperature,
                minP = minP ?: params.minP,
                topP = topP ?: params.topP,
                repeatPenalty = repeatPenalty ?: params.repeatPenalty,
                contextLength = contextLength ?: params.contextLength,
                maxTokens = maxTokens ?: params.maxTokens,
                gpuLayers = gpuLayers ?: params.gpuLayers,
            )
            state.copy(
                presetId = "custom",
                params = updated,
                requiresReload = state.requiresReload ||
                    gpuLayers != null || contextLength != null || maxTokens != null,
                cpuExplicit = updated.gpuLayers == 0,
            )
        }
        persist()
    }

    fun selectModel(spec: ModelSpec) {
        settings.put("model.id", spec.id)
        scope.launch {
            val installed = manager.installed().firstOrNull { it.spec.id == spec.id }
            _state.update { it.copy(model = installed) }
        }
    }

    fun load() {
        scope.launch {
            val model = _state.value.model ?: manager.installed().firstOrNull()
            if (model == null) {
                _state.update { it.copy(status = EngineStatus.Error("No installed model")) }
            } else {
                _state.update {
                    it.copy(model = model, status = EngineStatus.Loading(model.spec.id))
                }
                val result = engine.load(model.path.toString(), _state.value.params)
                _state.update {
                    it.copy(
                        status = when (result) {
                            is LoadResult.Ok -> EngineStatus.Ready(model.spec.id)
                            is LoadResult.Failure -> EngineStatus.Error(result.message)
                        },
                        requiresReload = false,
                    )
                }
            }
        }
    }

    fun unload() {
        engine.unload()
        _state.update { it.copy(status = EngineStatus.NotLoaded, stats = null) }
    }

    private fun persist() {
        settings.put("preset.id", _state.value.presetId)
        settings.put("params.json", Json.encodeToString(_state.value.params))
    }

    private fun restore(): EngineUiState {
        val preset = SamplerPresets.byId(settings.get("preset.id") ?: "balanced")
        val params = settings.get("params.json")?.let {
            runCatching { Json.decodeFromString<GenerationParams>(it) }.getOrNull()
        } ?: preset.params
        return EngineUiState(
            presetId = settings.get("preset.id") ?: preset.id,
            params = params,
            cpuExplicit = params.gpuLayers == 0,
        )
    }
}
