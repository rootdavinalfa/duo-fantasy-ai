package com.personaforge.app.chat

import com.personaforge.core.chat.MessageRole
import com.personaforge.core.companion.Bond
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.companion.CompanionVoice
import com.personaforge.core.companion.ContentRating
import com.personaforge.core.companion.Pronouns
import com.personaforge.core.inference.EngineStatus
import com.personaforge.core.inference.GenerationEvent
import com.personaforge.core.inference.GenerationParams
import com.personaforge.core.inference.InferenceEngine
import com.personaforge.core.inference.LoadResult
import com.personaforge.core.inference.PromptPayload
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class ChatControllerTest {
    @Test
    fun streaming_appends_one_assistant_message() = runTest {
        val controller = ChatController(
            engine = FakeEngine(deltas = listOf("Hel", "lo"), doneTokens = 2),
            card = testCard,
            scope = this,
        )
        controller.send("Hi")
        advanceUntilIdle()
        val state = controller.state.value
        assertEquals(null, state.error)
        assertEquals(listOf(MessageRole.YOU, MessageRole.THEM), state.messages.map { it.role })
        assertEquals("Hello", state.messages.last().text)
        assertFalse(state.streaming)
    }

    private val testCard = CompanionCard(
        id = "wren",
        name = "Wren Ash",
        pronouns = Pronouns.SHE_HER,
        archetype = "Rogue",
        sigil = "W",
        custom = false,
        avatarPath = null,
        scenario = "A rain-soaked alley outside the Gilded Archive.",
        location = "Gilded Archive",
        outfit = "Hooded leathers",
        mood = "Wary",
        voice = CompanionVoice(
            welcome = "You're late.",
            guarded = "Stay where I can see you.",
            open = "I'm glad you came.",
        ),
        exampleDialogue = "*She checks the lock twice.*",
        startingBond = Bond(affection = 10, trust = 20, tension = 30),
        rating = ContentRating.SFW,
    )
}

private class FakeEngine(
    private val deltas: List<String>,
    private val doneTokens: Int,
) : InferenceEngine {
    private val _status = MutableStateFlow<EngineStatus>(EngineStatus.Ready("test"))
    override val status: StateFlow<EngineStatus> = _status

    override suspend fun load(modelPath: String, params: GenerationParams): LoadResult = LoadResult.Ok

    override fun generate(prompt: PromptPayload, params: GenerationParams): Flow<GenerationEvent> = flow {
        deltas.forEach { emit(GenerationEvent.Delta(it)) }
        emit(GenerationEvent.Done(tokens = doneTokens, elapsedMs = 5))
    }

    override suspend fun generateJson(
        prompt: PromptPayload,
        schema: String,
        params: GenerationParams,
    ): String = "{}"

    override fun cancel() = Unit

    override fun unload() = Unit
}
