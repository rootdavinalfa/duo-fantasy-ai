package com.personaforge.core.inference

import kotlinx.serialization.Serializable

@Serializable
data class GenerationParams(
    val temperature: Float = 0.8f,
    val minP: Float = 0.05f,
    val topP: Float = 0.95f,
    val topK: Int = 40,
    val repeatPenalty: Float = 1.1f,
    val contextLength: Int = 8192,
    val maxTokens: Int = 256,
    val numThreads: Int = -1,
    val gpuLayers: Int = -1,
    val batchSize: Int = 512,
    val flashAttention: Boolean = false,
)
