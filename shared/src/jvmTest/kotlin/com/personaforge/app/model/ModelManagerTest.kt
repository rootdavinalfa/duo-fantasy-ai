package com.personaforge.app.model

import com.personaforge.core.model.ModelSpec
import com.personaforge.core.model.ModelTier
import com.personaforge.app.platform.AppDirs
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ModelManagerTest {
    @Test
    fun refuses_install_without_headroom() = runBlocking {
        val manager = manager(freeBytes = { 1_000 })
        assertEquals(
            InstallResult.NotEnoughSpace(required = 2_200, available = 1_000),
            manager.install(spec(size = 2_000)),
        )
    }

    @Test
    fun successful_install_records_path() = runBlocking {
        val manager = manager(freeBytes = { 10_000_000 })
        val result = manager.install(spec(size = 8, sha = goodSha("abcdefgh")))
        assertTrue(result is InstallResult.Installed)
        assertEquals(listOf("test-model"), manager.installed().map { it.spec.id })
    }

    @Test
    fun installs_into_changed_models_dir() = runBlocking {
        val manager = manager(freeBytes = { 10_000_000 })
        val target = Files.createTempDirectory("personaforge-models").toOkioPath()
        manager.setModelsDir(target)
        val result = manager.install(spec(size = 8, sha = goodSha("abcdefgh")))
        assertTrue(result is InstallResult.Installed)
        assertTrue(FileSystem.SYSTEM.exists(target / "model.gguf"))
    }

    @Test
    fun discovers_gguf_files_in_models_dir() = runBlocking {
        val manager = manager(freeBytes = { 10_000_000 })
        val dir = Files.createTempDirectory("personaforge-discover").toOkioPath()
        FileSystem.SYSTEM.write(dir / "local.gguf") {
            write(byteArrayOf(0x47, 0x47, 0x55, 0x46))
        }
        manager.setModelsDir(dir)
        assertEquals(listOf("local.gguf"), manager.discover().map { it.path.name })
    }

    @Test
    fun register_imported_records_path() = runBlocking {
        val manager = manager(freeBytes = { 10_000_000 })
        val path = Files.createTempDirectory("personaforge-import").resolve("custom.gguf").toOkioPath()
        manager.registerImported(path, sizeBytes = 4)
        assertEquals(path, manager.installed().single().path)
    }

    private fun manager(freeBytes: () -> Long): ModelManager {
        val dir = Files.createTempDirectory("personaforge-manager").toOkioPath()
        val engine = MockEngine {
            respond(
                content = ByteReadChannel("abcdefgh".encodeToByteArray()),
                headers = headersOf(HttpHeaders.ContentLength, "8"),
            )
        }
        val dirs = AppDirs(root = dir, models = dir / "models", db = dir / "db", backups = dir / "backups")
        return ModelManager(
            downloader = ResumableDownloader(HttpClient(engine), FileSystem.SYSTEM),
            store = InMemoryModelStore(),
            dirs = dirs,
            freeBytes = freeBytes,
            now = { 123L },
        )
    }

    private fun spec(size: Long, sha: String = "00".repeat(32)) = ModelSpec(
        id = "test-model",
        name = "Test Model",
        tier = ModelTier.LITE,
        fileName = "model.gguf",
        url = "https://example.test/model.gguf",
        sha256 = sha,
        sizeBytes = size,
        params = "test",
        quant = "Q4_K_M",
        contextLimit = 2048,
        licenseName = "Apache-2.0",
        licenseUrl = "https://example.test/LICENSE",
    )

    private fun goodSha(text: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(text.encodeToByteArray())
            .joinToString("") { "%02x".format(it) }
}

private class InMemoryModelStore : ModelStore {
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
