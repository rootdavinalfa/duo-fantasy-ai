package com.personaforge.app.model

import com.personaforge.app.platform.AppDirs
import com.personaforge.core.model.ModelCatalog
import com.personaforge.core.model.ModelSpec
import com.personaforge.core.model.ModelTier
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import okio.FileSystem
import okio.Path

sealed interface InstallResult {
    data class Installed(val model: InstalledModel) : InstallResult
    data class NotEnoughSpace(val required: Long, val available: Long) : InstallResult
    data object ChecksumMismatch : InstallResult
    data class DownloadFailed(val message: String) : InstallResult
}

class ModelManager(
    private val downloader: ResumableDownloader,
    private val store: ModelStore,
    private val dirs: AppDirs,
    private val freeBytes: () -> Long,
    private val now: () -> Long,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
    private val jobs = MutableStateFlow<Map<String, Job>>(emptyMap())
    private val states = MutableStateFlow<Map<String, MutableStateFlow<DownloadState>>>(emptyMap())
    private var currentModelsDir: Path = dirs.models

    val modelsDir: Path
        get() = currentModelsDir

    fun setModelsDir(path: Path) {
        fileSystem.createDirectories(path)
        currentModelsDir = path
    }

    fun state(id: String): StateFlow<DownloadState> = stateFlow(id)

    private fun stateFlow(id: String): MutableStateFlow<DownloadState> {
        states.value[id]?.let { return it }
        val flow = MutableStateFlow<DownloadState>(DownloadState.Idle)
        states.update { if (it.containsKey(id)) it else it + (id to flow) }
        return states.value.getValue(id)
    }

    suspend fun install(spec: ModelSpec): InstallResult {
        val required = spec.sizeBytes + spec.sizeBytes / 10
        val available = freeBytes()
        if (available <= required) {
            return InstallResult.NotEnoughSpace(required = required, available = available)
        }
        return coroutineScope {
            val job = async { performInstall(spec) }
            jobs.update { it + (spec.id to job) }
            try {
                job.await()
            } finally {
                jobs.update { it - spec.id }
            }
        }
    }

    fun cancel(id: String) {
        jobs.value[id]?.cancel()
    }

    suspend fun installed(): List<InstalledModel> = store.installed()

    suspend fun remove(id: String) {
        cancel(id)
        val model = store.find(id)
        store.remove(id)
        if (model != null) fileSystem.delete(model.path, mustExist = false)
    }

    suspend fun discover(): List<InstalledModel> {
        if (!fileSystem.exists(currentModelsDir)) return store.installed()
        val known = store.installed().associateBy { it.path }
        return fileSystem.list(currentModelsDir).mapNotNull { path ->
            if (!path.name.endsWith(".gguf", ignoreCase = true)) return@mapNotNull null
            val meta = fileSystem.metadataOrNull(path)
            if (meta?.isRegularFile != true) return@mapNotNull null
            known[path] ?: registerImported(path, meta.size ?: 0L)
        }
    }

    suspend fun registerImported(path: Path, sizeBytes: Long): InstalledModel {        val known = ModelCatalog.all.firstOrNull { it.fileName == path.name }
        val spec = known ?: ModelSpec(
            id = "byom-${path.name.lowercase()}",
            name = path.name.removeSuffix(".gguf"),
            tier = ModelTier.STANDARD,
            fileName = path.name,
            url = "",
            sha256 = "",
            sizeBytes = sizeBytes,
            params = "BYOM",
            quant = "local",
            contextLimit = 8192,
            licenseName = "User-supplied",
            licenseUrl = "",
        )
        val model = InstalledModel(spec = spec, path = path, installedAt = now())
        store.record(model)
        return model
    }

    private suspend fun performInstall(spec: ModelSpec): InstallResult {
        val state = stateFlow(spec.id)
        state.value = DownloadState.Running(0, spec.sizeBytes)
        val result = downloader.download(spec, currentModelsDir) { downloaded, total ->
            state.value = DownloadState.Running(downloaded, total)
        }
        return result.fold(
            onSuccess = { path ->
                val model = InstalledModel(spec = spec, path = path, installedAt = now())
                store.record(model)
                state.value = DownloadState.Completed(path)
                InstallResult.Installed(model)
            },
            onFailure = { error ->
                state.value = DownloadState.Failed(error.message ?: "download failed")
                when (error) {
                    is DownloadException.ChecksumMismatch -> InstallResult.ChecksumMismatch
                    is DownloadException.NoSpace ->
                        InstallResult.NotEnoughSpace(required = error.required, available = error.available)
                    else -> InstallResult.DownloadFailed(error.message ?: "download failed")
                }
            },
        )
    }
}
