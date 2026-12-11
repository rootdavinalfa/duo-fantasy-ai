package com.personaforge.app

import com.personaforge.app.model.ModelManager
import com.personaforge.app.model.ModelStore
import com.personaforge.app.model.InstalledModel
import com.personaforge.app.model.ResumableDownloader
import com.personaforge.app.platform.AppDirs
import com.personaforge.app.platform.appDirsAt
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import okio.FileSystem
import okio.Path.Companion.toOkioPath
import java.nio.file.Files

fun testAppDirs(): AppDirs {
    val root = Files.createTempDirectory("personaforge-test").toOkioPath()
    return appDirsAt(root)
}

fun testModelManager(dirs: AppDirs = testAppDirs()): ModelManager {
    val engine = MockEngine { respond("", HttpStatusCode.OK) }
    return ModelManager(
        downloader = ResumableDownloader(HttpClient(engine), FileSystem.SYSTEM),
        store = InMemoryModelStore(),
        dirs = dirs,
        freeBytes = { Long.MAX_VALUE },
        now = { 0L },
    )
}

class InMemoryModelStore : ModelStore {
    private val models: MutableMap<String, InstalledModel> = mutableMapOf()

    override suspend fun installed(): List<InstalledModel> = models.values.toList()

    override suspend fun find(id: String): InstalledModel? = models[id]

    override suspend fun record(model: InstalledModel) {
        models[model.spec.id] = model
    }

    override suspend fun remove(id: String) {
        models.remove(id)
    }
}
