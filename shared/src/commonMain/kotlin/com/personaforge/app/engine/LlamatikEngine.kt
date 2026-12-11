package com.personaforge.app.engine

import com.llamatik.core.platform.LlamaBridge
import com.personaforge.core.inference.EngineStatus
import com.personaforge.core.inference.GenerationEvent
import com.personaforge.core.inference.GenerationParams
import com.personaforge.core.inference.InferenceEngine
import com.personaforge.core.inference.LoadResult
import com.personaforge.core.inference.PromptPayload
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.TimeSource

class LlamatikEngine : InferenceEngine {
    private val dispatcher = Dispatchers.Default.limitedParallelism(1)
    private val mutex = Mutex()
    private val _status = MutableStateFlow<EngineStatus>(EngineStatus.NotLoaded)
    override val status: StateFlow<EngineStatus> = _status

    override suspend fun load(modelPath: String, params: GenerationParams): LoadResult =
        withContext(dispatcher) {
            mutex.withLock {
                val modelId = modelPath.substringAfterLast('/')
                _status.value = EngineStatus.Loading(modelId)
                try {
                    if (!LlamaBridge.initGenerateModel(modelPath)) {
                        _status.value = EngineStatus.Error("Could not load model")
                        if (params.gpuLayers != 0) {
                            LoadResult.Failure("GPU load failed; set GPU layers to 0 to use CPU explicitly")
                        } else {
                            LoadResult.Failure("Could not load model")
                        }
                    } else {
                        // Llamatik 2.6.0 does not expose minP; it is persisted but never applied here.
                        LlamaBridge.updateGenerateParams(
                            temperature = params.temperature,
                            maxTokens = params.maxTokens,
                            topP = params.topP,
                            topK = params.topK,
                            repeatPenalty = params.repeatPenalty,
                            contextLength = params.contextLength,
                            numThreads = params.numThreads,
                            useMmap = true,
                            flashAttention = params.flashAttention,
                            batchSize = params.batchSize,
                            gpuLayers = params.gpuLayers,
                        )
                        _status.value = EngineStatus.Ready(modelId)
                        LoadResult.Ok
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    _status.value = EngineStatus.Error(e.message ?: "Could not load model")
                    LoadResult.Failure(e.message ?: "Could not load model")
                }
            }
        }

    override fun generate(prompt: PromptPayload, params: GenerationParams): Flow<GenerationEvent> =
        channelFlow {
            launch {
                mutex.withLock {
                    val mark = TimeSource.Monotonic.markNow()
                    var tokens = 0
                    LlamaBridge.generateWithContextStream(
                        system = prompt.system,
                        context = prompt.context,
                        user = prompt.user,
                        onDelta = {
                            tokens += 1
                            trySend(GenerationEvent.Delta(it))
                        },
                        onDone = {
                            trySend(
                                GenerationEvent.Done(
                                    tokens = tokens,
                                    elapsedMs = mark.elapsedNow().inWholeMilliseconds,
                                ),
                            )
                        },
                        onError = { trySend(GenerationEvent.Failed(it)) },
                    )
                }
            }
        }.onCompletion { cause ->
            if (cause is CancellationException) LlamaBridge.nativeCancelGenerate()
        }

    override suspend fun generateJson(
        prompt: PromptPayload,
        schema: String,
        params: GenerationParams,
    ): String = withContext(dispatcher) {
        mutex.withLock {
            LlamaBridge.generateJsonWithContext(
                systemPrompt = prompt.system,
                contextBlock = prompt.context,
                userPrompt = prompt.user,
                jsonSchema = schema,
            )
        }
    }

    override fun cancel() {
        LlamaBridge.nativeCancelGenerate()
    }

    override fun unload() {
        LlamaBridge.shutdown()
        _status.value = EngineStatus.NotLoaded
    }
}
