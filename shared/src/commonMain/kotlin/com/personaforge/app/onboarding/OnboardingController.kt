package com.personaforge.app.onboarding

import com.personaforge.app.model.DownloadState
import com.personaforge.app.model.InstallResult
import com.personaforge.app.model.ModelManager
import com.personaforge.app.platform.AppDirs
import com.personaforge.core.model.ModelCatalog
import com.personaforge.core.model.ModelSpec
import com.personaforge.core.model.ModelTier
import com.personaforge.core.model.recommendTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okio.FileSystem
import okio.Path

enum class OnboardingStep { CHOOSE, DOWNLOADING, READY, CHAT }

sealed interface ImportResult {
    data object NotGguf : ImportResult
    data object TooLarge : ImportResult
    data class Imported(val path: Path) : ImportResult
}

data class OnboardingState(
    val step: OnboardingStep = OnboardingStep.CHOOSE,
    val tier: ModelTier = ModelTier.STANDARD,
    val models: List<ModelSpec> = emptyList(),
    val selected: ModelSpec? = null,
    val progress: DownloadState = DownloadState.Idle,
    val importedPath: Path? = null,
    val error: String? = null,
)

class OnboardingController(
    totalRamGb: Int,
    private val manager: ModelManager,
    private val dirs: AppDirs,
    private val scope: CoroutineScope,
    catalog: List<ModelSpec> = ModelCatalog.all,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
) {
    private val tier = recommendTier(totalRamGb)
    private val _state = MutableStateFlow(
        OnboardingState(
            tier = tier,
            models = catalog,
        ),
    )
    val state: StateFlow<OnboardingState> = _state

    fun select(spec: ModelSpec) {
        _state.update { it.copy(selected = spec, error = null) }
    }

    fun skip() {
        _state.update { it.copy(step = OnboardingStep.CHAT) }
    }

    fun download(spec: ModelSpec) {
        _state.update {
            it.copy(
                step = OnboardingStep.DOWNLOADING,
                selected = spec,
                progress = DownloadState.Running(0, spec.sizeBytes),
                error = null,
            )
        }
        scope.launch {
            when (val result = manager.install(spec)) {
                is InstallResult.Installed -> _state.update {
                    it.copy(step = OnboardingStep.READY, progress = DownloadState.Completed(result.model.path))
                }
                is InstallResult.NotEnoughSpace -> _state.update {
                    it.copy(
                        step = OnboardingStep.CHOOSE,
                        progress = DownloadState.Failed("Not enough space"),
                        error = "Not enough free space for this model.",
                    )
                }
                is InstallResult.ChecksumMismatch -> _state.update {
                    it.copy(
                        step = OnboardingStep.CHOOSE,
                        progress = DownloadState.Failed("Checksum mismatch"),
                        error = "The download failed checksum verification.",
                    )
                }
                is InstallResult.DownloadFailed -> _state.update {
                    it.copy(
                        step = OnboardingStep.CHOOSE,
                        progress = DownloadState.Failed(result.message),
                        error = result.message,
                    )
                }
            }
        }
    }

    suspend fun importModel(name: String, bytes: ByteArray): ImportResult {
        val safeName = name.substringAfterLast('/').substringAfterLast('\\')
        if (!safeName.endsWith(".gguf", ignoreCase = true)) return ImportResult.NotGguf
        if (bytes.size.toLong() > MAX_MODEL_BYTES) return ImportResult.TooLarge
        if (bytes.size < GGUF_MAGIC.size || !bytes.copyOfRange(0, GGUF_MAGIC.size).contentEquals(GGUF_MAGIC)) {
            return ImportResult.NotGguf
        }
        fileSystem.createDirectories(dirs.models)
        val path = dirs.models / safeName
        fileSystem.write(path) { write(bytes) }
        manager.registerImported(path, bytes.size.toLong())
        _state.update { it.copy(step = OnboardingStep.READY, importedPath = path, error = null) }
        return ImportResult.Imported(path)
    }

    private companion object {
        val GGUF_MAGIC = byteArrayOf(0x47, 0x47, 0x55, 0x46)
        const val MAX_MODEL_BYTES = 32L * 1024 * 1024 * 1024
    }
}
