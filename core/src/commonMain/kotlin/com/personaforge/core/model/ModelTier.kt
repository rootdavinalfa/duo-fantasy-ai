package com.personaforge.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class ModelTier { LITE, STANDARD, PRO }

fun recommendTier(totalRamGb: Int): ModelTier = when {
    totalRamGb < 6 -> ModelTier.LITE
    totalRamGb < 12 -> ModelTier.STANDARD
    else -> ModelTier.PRO
}
