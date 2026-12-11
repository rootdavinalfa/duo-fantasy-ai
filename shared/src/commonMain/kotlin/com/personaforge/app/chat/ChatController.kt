package com.personaforge.app.chat

import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.chat.MessageRole
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.inference.GenerationEvent
import com.personaforge.core.inference.GenerationParams
import com.personaforge.core.inference.InferenceEngine
import com.personaforge.core.prompt.PromptBuilder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeSource

class ChatController(
    private val engine: InferenceEngine,
    private val card: CompanionCard,
    private val scope: CoroutineScope,
    private val promptBuilder: PromptBuilder = PromptBuilder(),
    private val params: GenerationParams = GenerationParams(),
) {
    private val _state = MutableStateFlow(ChatState())
    val state: StateFlow<ChatState> = _state

    private val mutex = Mutex()
    private var job: Job? = null

    fun send(text: String) {
        val input = text.trim()
        if (input.isEmpty() || _state.value.streaming) return

        val history = _state.value.messages
        val turn = history.count { it.role == MessageRole.YOU } + 1
        _state.update {
            it.copy(
                messages = it.messages + ChatMessage(turn = turn, role = MessageRole.YOU, text = input),
                streaming = true,
                streamingText = "",
                error = null,
            )
        }

        job = scope.launch {
            mutex.withLock {
                val mark = TimeSource.Monotonic.markNow()
                var firstTokenMs: Long? = null
                val buffer = StringBuilder()
                try {
                    engine.generate(promptBuilder.chat(card, history, input), params).collect { event ->
                        when (event) {
                            is GenerationEvent.Delta -> {
                                if (firstTokenMs == null) {
                                    firstTokenMs = mark.elapsedNow().inWholeMilliseconds
                                }
                                buffer.append(event.text)
                                _state.update { it.copy(streamingText = buffer.toString()) }
                            }
                            is GenerationEvent.Done -> {
                                val reply = buffer.toString()
                                _state.update {
                                    it.copy(
                                        messages = if (reply.isNotBlank()) {
                                            it.messages + ChatMessage(turn = turn, role = MessageRole.THEM, text = reply)
                                        } else {
                                            it.messages
                                        },
                                        streaming = false,
                                        streamingText = "",
                                        stats = EngineStats(
                                            firstTokenMs = firstTokenMs ?: 0,
                                            tokens = event.tokens,
                                            elapsedMs = event.elapsedMs,
                                        ),
                                    )
                                }
                            }
                            is GenerationEvent.Failed -> _state.update {
                                it.copy(streaming = false, streamingText = "", error = event.message)
                            }
                        }
                    }
                } catch (cancelled: CancellationException) {
                    val partial = buffer.toString()
                    _state.update {
                        it.copy(
                            messages = if (partial.isNotBlank()) {
                                it.messages + ChatMessage(turn = turn, role = MessageRole.THEM, text = partial)
                            } else {
                                it.messages
                            },
                            streaming = false,
                            streamingText = "",
                        )
                    }
                    throw cancelled
                } catch (error: Exception) {
                    _state.update {
                        it.copy(streaming = false, streamingText = "", error = error.message ?: "Generation failed")
                    }
                }
            }
        }
    }

    fun stop() {
        job?.cancel()
        engine.cancel()
    }
}
