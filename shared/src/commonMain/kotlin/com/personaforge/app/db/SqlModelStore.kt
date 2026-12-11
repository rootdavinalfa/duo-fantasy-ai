package com.personaforge.app.db

import com.personaforge.app.model.InstalledModel
import com.personaforge.app.model.ModelStore
import com.personaforge.core.model.ModelCatalog
import com.personaforge.db.PersonaforgeDb
import okio.Path.Companion.toPath

class SqlModelStore(private val db: PersonaforgeDb) : ModelStore {
    override suspend fun installed(): List<InstalledModel> =
        db.modelsQueries.selectAll().executeAsList().mapNotNull { row ->
            val spec = ModelCatalog.byId(row.id) ?: return@mapNotNull null
            InstalledModel(spec, row.path.toPath(), row.installed_at)
        }

    override suspend fun find(id: String): InstalledModel? {
        val row = db.modelsQueries.selectById(id).executeAsOneOrNull() ?: return null
        val spec = ModelCatalog.byId(row.id) ?: return null
        return InstalledModel(spec, row.path.toPath(), row.installed_at)
    }

    override suspend fun record(model: InstalledModel) {
        db.modelsQueries.upsert(
            model.spec.id,
            model.path.toString(),
            model.installedAt,
        )
    }

    override suspend fun remove(id: String) {
        db.modelsQueries.deleteById(id)
    }
}

class SettingsStore(private val db: PersonaforgeDb) {
    suspend fun get(key: String): String? =
        db.settingsQueries.selectValue(key).executeAsOneOrNull()

    suspend fun put(key: String, value: String) {
        db.settingsQueries.upsert(key, value)
    }
}
