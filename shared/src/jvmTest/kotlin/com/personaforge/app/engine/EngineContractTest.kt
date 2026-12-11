package com.personaforge.app.engine

import com.personaforge.core.inference.EngineStatus
import com.personaforge.core.inference.GenerationEvent
import com.personaforge.core.inference.GenerationParams
import com.personaforge.core.inference.InferenceEngine
import com.personaforge.core.inference.LoadResult
import com.personaforge.core.inference.PromptPayload
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals

class EngineContractTest {
    @Test
    fun cancel_emits_no_done_event() = runTest {
        val fake = FakeInferenceEngine()
        val events = mutableListOf<GenerationEvent>()
        val job = launch { fake.generate(prompt(), params()).collect { events += it } }
        fake.emit(GenerationEvent.Delta("Hel"))
        advanceUntilIdle()
        fake.cancel()
        job.cancelAndJoin()
        assertEquals(listOf<GenerationEvent>(GenerationEvent.Delta("Hel")), events)
    }

    private fun prompt() = PromptPayload(system = "s", context = "c", user = "u")

    private fun params() = GenerationParams()
}

private class FakeInferenceEngine : InferenceEngine {
    private val events = MutableSharedFlow<GenerationEvent>(replay = 1, extraBufferCapacity = 16)
    private val _status = MutableStateFlow<EngineStatus>(EngineStatus.NotLoaded)
    override val status: StateFlow<EngineStatus> = _status

    override suspend fun load(modelPath: String, params: GenerationParams): LoadResult = LoadResult.Ok

    override fun generate(prompt: PromptPayload, params: GenerationParams): Flow<GenerationEvent> = events

    override suspend fun generateJson(
        prompt: PromptPayload,
        schema: String,
        params: GenerationParams,
    ): String = "{}"

    override fun cancel() = Unit

    override fun unload() = Unit

    fun emit(event: GenerationEvent) {
        events.tryEmit(event)
    }
}
