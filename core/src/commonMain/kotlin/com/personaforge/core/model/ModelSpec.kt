package com.personaforge.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ModelSpec(
    val id: String,
    val name: String,
    val tier: ModelTier,
    val fileName: String,
    val url: String,
    val sha256: String,
    val sizeBytes: Long,
    val params: String,
    val quant: String,
    val contextLimit: Int,
    val licenseName: String,
    val licenseUrl: String,
    val directOnly: Boolean = false,
)
