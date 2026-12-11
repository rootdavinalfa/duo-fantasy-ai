package com.personaforge.app.engine

import com.personaforge.app.chat.EngineStats
import com.personaforge.app.db.SettingsStore
import com.personaforge.app.db.jvmDatabaseFactory
import com.personaforge.app.testAppDirs
import com.personaforge.app.testModelManager
import com.personaforge.core.inference.EngineStatus
import com.personaforge.core.inference.GenerationEvent
import com.personaforge.core.inference.GenerationParams
import com.personaforge.core.inference.InferenceEngine
import com.personaforge.core.inference.LoadResult
import com.personaforge.core.inference.PromptPayload
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EngineControllerTest {
    @Test
    fun preset_selection_persists_and_maps_params() = runTest {
        val (c, settings) = controller(this)
        c.selectPreset("strict")
        assertEquals("strict", c.state.value.presetId)
        assertEquals(0.55f, c.state.value.params.temperature)
        assertEquals("strict", settings.get("preset.id"))
    }

    @Test
    fun min_p_is_kept_but_marked_unsupported() = runTest {
        val (c, _) = controller(this)
        c.updateParams(minP = 0.12f)
        assertEquals(0.12f, c.state.value.params.minP)
        assertFalse(c.state.value.minPSupported)
    }

    @Test
    fun gpu_layers_default_to_all_and_cpu_is_explicit() = runTest {
        val (c, _) = controller(this)
        assertEquals(-1, c.state.value.params.gpuLayers)
        c.updateParams(gpuLayers = 0)
        assertEquals(0, c.state.value.params.gpuLayers)
        assertTrue(c.state.value.requiresReload)
        assertTrue(c.state.value.cpuExplicit)
    }

    private fun controller(scope: CoroutineScope): Pair<EngineController, SettingsStore> {
        val settings = settings()
        return EngineController(
            engine = FakeEngine(),
            manager = testModelManager(),
            settings = settings,
            scope = scope,
        ) to settings
    }

    private fun settings(): SettingsStore {
        val dirs = testAppDirs()
        FileSystem.SYSTEM.createDirectories(dirs.db)
        return SettingsStore(jvmDatabaseFactory(dirs.db / "engine-test.db").open())
    }
}

private class FakeEngine : InferenceEngine {
    private val _status = MutableStateFlow<EngineStatus>(EngineStatus.NotLoaded)
    override val status: StateFlow<EngineStatus> = _status

    override suspend fun load(modelPath: String, params: GenerationParams): LoadResult = LoadResult.Ok

    override fun generate(prompt: PromptPayload, params: GenerationParams): Flow<GenerationEvent> =
        flow { emit(GenerationEvent.Done(tokens = 0, elapsedMs = 0)) }

    override suspend fun generateJson(
        prompt: PromptPayload,
        schema: String,
        params: GenerationParams,
    ): String = "{}"

    override fun cancel() = Unit

    override fun unload() = Unit
}
