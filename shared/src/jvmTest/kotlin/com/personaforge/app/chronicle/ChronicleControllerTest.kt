package com.personaforge.app.chronicle

import com.personaforge.app.db.GameStore
import com.personaforge.core.character.Ability
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.chat.MessageRole
import com.personaforge.core.companion.Bond
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.inference.EngineStatus
import com.personaforge.core.inference.GenerationEvent
import com.personaforge.core.inference.GenerationParams
import com.personaforge.core.inference.InferenceEngine
import com.personaforge.core.inference.LoadResult
import com.personaforge.core.inference.PromptPayload
import com.personaforge.core.seed.SeedCatalog
import com.personaforge.core.story.StoryFactory
import com.personaforge.core.story.StorySnapshot
import com.personaforge.core.story.StoryState
import com.personaforge.core.story.StorySummary
import com.personaforge.core.story.Storyboard
import com.personaforge.core.story.StoryboardSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChronicleControllerTest {
    @Test
    fun progress_turn_appends_scene_then_reply_and_saves_once() = runTest {
        val c = controller(dice = 20)
        c.load("s1")
        c.send("*Travel to The lower vault*")
        advanceUntilIdle()
        val s = c.state.value
        assertEquals(listOf(MessageRole.YOU, MessageRole.SCENE, MessageRole.THEM), s.messages.map { it.role })
        assertEquals("The lower vault", s.story!!.location)
        assertEquals(1, store.saves)
        assertTrue(prompts.single().context.contains("[Scene: The lower vault"))
    }

    @Test
    fun not_ready_engine_uses_canned_anchor() = runTest {
        val c = controller(engineReady = false)
        c.load("s1")
        c.send("Hello")
        advanceUntilIdle()
        assertEquals(card().voice.guarded, c.state.value.messages.last().text)
        assertEquals(1, store.saves)
    }

    @Test
    fun intent_delta_is_applied_once_and_clamped() = runTest {
        val c = controller(bond = Bond(99, 40, 10))
        c.load("s1")
        c.send("*Take his hand*")
        advanceUntilIdle()
        assertEquals(Bond(100, 40, 10), c.state.value.story!!.bond)
    }

    private fun TestScope.controller(
        dice: Int = 20,
        engineReady: Boolean = true,
        bond: Bond = Bond(40, 35, 20),
    ): ChronicleController {
        val initial = state(bond)
        store = FakeStore(initial, card(), sheet())
        prompts = mutableListOf()
        return ChronicleController(
            engine = FakeEngine(ready = engineReady, prompts = prompts),
            store = store,
            scope = this,
            storyDirector = com.personaforge.core.story.StoryDirector(
                com.personaforge.core.story.Dice { dice },
            ),
        )
    }

    private fun state(bond: Bond): StoryState {
        val pack = SeedCatalog.pack("vault")!!
        val board = Storyboard("The Gilded Archive", "premise", "goal", "vault", pack.quests)
        return StoryFactory.create(
            id = "s1",
            board = board,
            companion = card(),
            source = StoryboardSource.PREBUILT,
            startLocation = pack.start,
        ).copy(bond = bond)
    }

    private fun card(): CompanionCard = SeedCatalog.companion("lyra")!!

    private fun sheet() = CharacterSheet(
        name = "Rowan Vale",
        classId = "fighter",
        race = "Human",
        background = "Soldier",
        abilities = mapOf(
            Ability.STR to 16,
            Ability.DEX to 14,
            Ability.CON to 14,
            Ability.INT to 10,
            Ability.WIS to 10,
            Ability.CHA to 10,
        ),
        xp = 0,
        gold = 0,
        hp = 10,
        inventory = emptyList(),
    )

    private lateinit var store: FakeStore
    private lateinit var prompts: MutableList<PromptPayload>
}

private class FakeEngine(
    ready: Boolean,
    private val prompts: MutableList<PromptPayload>,
) : InferenceEngine {
    private val _status = MutableStateFlow<EngineStatus>(
        if (ready) EngineStatus.Ready("test") else EngineStatus.NotLoaded,
    )
    override val status: StateFlow<EngineStatus> = _status

    override suspend fun load(modelPath: String, params: GenerationParams): LoadResult = LoadResult.Ok

    override fun generate(prompt: PromptPayload, params: GenerationParams): Flow<GenerationEvent> = flow {
        prompts += prompt
        emit(GenerationEvent.Delta("A reply."))
        emit(GenerationEvent.Done(tokens = 2, elapsedMs = 5))
    }

    override suspend fun generateJson(
        prompt: PromptPayload,
        schema: String,
        params: GenerationParams,
    ): String = "{}"

    override fun cancel() = Unit

    override fun unload() = Unit
}

private class FakeStore(
    private val initial: StoryState,
    private val companion: CompanionCard,
    private var character: CharacterSheet,
) : GameStore {
    var saves = 0

    override suspend fun loadCharacter(): CharacterSheet = character

    override suspend fun saveCharacter(sheet: CharacterSheet) {
        character = sheet
    }

    override suspend fun listCompanions(): List<CompanionCard> = listOf(companion)

    override suspend fun saveCompanion(card: CompanionCard) = Unit

    override suspend fun deleteCompanion(id: String) = Unit

    override suspend fun listStories(): List<StorySummary> = emptyList()

    override suspend fun loadStory(id: String): StorySnapshot = StorySnapshot(initial, emptyList())

    override suspend fun saveStory(snapshot: StorySnapshot) {
        saves += 1
    }

    override suspend fun deleteStory(id: String) = Unit

    override suspend fun saveSnapshot(storyId: String, turn: Int, state: StoryState) = Unit

    override suspend fun loadSnapshot(storyId: String, turn: Int): StoryState? = null

    override suspend fun clearSnapshots(storyId: String) = Unit

    override suspend fun saveSetting(key: String, value: String) = Unit

    override suspend fun setting(key: String): String? = null
}
