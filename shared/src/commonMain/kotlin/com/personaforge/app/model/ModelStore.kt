package com.personaforge.app.model

import com.personaforge.core.model.ModelSpec
import okio.Path

data class InstalledModel(
    val spec: ModelSpec,
    val path: Path,
    val installedAt: Long,
)

interface ModelStore {
    suspend fun installed(): List<InstalledModel>
    suspend fun find(id: String): InstalledModel?
    suspend fun record(model: InstalledModel)
    suspend fun remove(id: String)
}
