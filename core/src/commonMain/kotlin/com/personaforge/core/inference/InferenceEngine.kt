package com.personaforge.core.inference

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

data class PromptPayload(val system: String, val context: String, val user: String)

sealed interface EngineStatus {
    data object NotLoaded : EngineStatus
    data class Loading(val modelId: String) : EngineStatus
    data class Ready(val modelId: String) : EngineStatus
    data class Error(val message: String) : EngineStatus
}

sealed interface GenerationEvent {
    data class Delta(val text: String) : GenerationEvent
    data class Done(val tokens: Int, val elapsedMs: Long) : GenerationEvent
    data class Failed(val message: String) : GenerationEvent
}

interface InferenceEngine {
    val status: StateFlow<EngineStatus>

    suspend fun load(modelPath: String, params: GenerationParams): LoadResult
    fun generate(prompt: PromptPayload, params: GenerationParams): Flow<GenerationEvent>
    suspend fun generateJson(prompt: PromptPayload, schema: String, params: GenerationParams): String
    fun cancel()
    fun unload()
}

sealed interface LoadResult {
    data object Ok : LoadResult
    data class Failure(val message: String) : LoadResult
}
