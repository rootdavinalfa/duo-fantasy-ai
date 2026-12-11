package com.personaforge.core.inference

import kotlinx.serialization.Serializable

@Serializable
data class SamplerPreset(
    val id: String,
    val name: String,
    val params: GenerationParams,
    val storyDcDelta: Int,
    val storyDamageDelta: Int,
    val storyRewardDelta: Int,
    val flavorLine: String,
)

object SamplerPresets {
    val balanced = SamplerPreset(
        id = "balanced",
        name = "Balanced",
        params = GenerationParams(
            temperature = 0.8f,
            minP = 0.05f,
            topP = 0.95f,
            repeatPenalty = 1.1f,
            contextLength = 8192,
        ),
        storyDcDelta = 0,
        storyDamageDelta = 0,
        storyRewardDelta = 0,
        flavorLine = "Steady, versatile roleplay.",
    )

    val creative = SamplerPreset(
        id = "creative",
        name = "Creative RP",
        params = GenerationParams(
            temperature = 1.05f,
            minP = 0.02f,
            topP = 0.98f,
            repeatPenalty = 1.05f,
            contextLength = 12288,
        ),
        storyDcDelta = 2,
        storyDamageDelta = 2,
        storyRewardDelta = 2,
        flavorLine = "Bolder prose, wilder swings.",
    )

    val strict = SamplerPreset(
        id = "strict",
        name = "Strict Coherence",
        params = GenerationParams(
            temperature = 0.55f,
            minP = 0.10f,
            topP = 0.90f,
            repeatPenalty = 1.18f,
            contextLength = 4096,
        ),
        storyDcDelta = -1,
        storyDamageDelta = -1,
        storyRewardDelta = -1,
        flavorLine = "Grounded, precise, no drift.",
    )

    val all: List<SamplerPreset> = listOf(balanced, creative, strict)

    fun byId(id: String): SamplerPreset = all.firstOrNull { it.id == id } ?: balanced
}
