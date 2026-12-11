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
import kotlinx.coroutines.delay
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
        assertEquals(1, store.saveTurns)
        assertTrue(prompts.single().context.contains("[Scene: The lower vault"))
    }

    @Test
    fun not_ready_engine_uses_canned_anchor() = runTest {
        val c = controller(engineReady = false)
        c.load("s1")
        c.send("Hello")
        advanceUntilIdle()
        assertEquals(card().voice.guarded, c.state.value.messages.last().text)
        assertEquals(1, store.saveTurns)
    }

    @Test
    fun intent_delta_is_applied_once_and_clamped() = runTest {
        val c = controller(bond = Bond(99, 40, 10))
        c.load("s1")
        c.send("*Take his hand*")
        advanceUntilIdle()
        assertEquals(Bond(100, 40, 10), c.state.value.story!!.bond)
    }

    @Test
    fun downed_character_rests_then_retries() = runTest {
        val c = controller(hp = 0)
        c.load("s1")
        c.send("Hello")
        advanceUntilIdle()
        assertEquals(emptyList(), c.state.value.messages)

        c.longRest()
        advanceUntilIdle()
        assertTrue(c.state.value.sheet!!.hp > 0)
        c.send("Hello")
        advanceUntilIdle()
        assertEquals(listOf(MessageRole.YOU, MessageRole.THEM), c.state.value.messages.map { it.role })
    }

    @Test
    fun loading_another_story_abandons_the_in_flight_reply() = runTest {
        val c = controller(twoStories = true, slowEngine = true)
        c.load("s1")
        c.send("Hello")
        c.load("s2")
        advanceUntilIdle()
        assertEquals("s2", c.state.value.story!!.id)
        assertEquals(emptyList(), c.state.value.messages)
    }

    private fun TestScope.controller(
        dice: Int = 20,
        engineReady: Boolean = true,
        bond: Bond = Bond(40, 35, 20),
        hp: Int = 10,
        twoStories: Boolean = false,
        slowEngine: Boolean = false,
    ): ChronicleController {
        store = FakeStore(
            stories = if (twoStories) listOf(state("s1", bond), state("s2", Bond(55, 50, 20), setting = "keep")) else listOf(state("s1", bond)),
            companion = card(),
            character = sheet(hp),
        )
        prompts = mutableListOf()
        return ChronicleController(
            engine = FakeEngine(ready = engineReady, prompts = prompts, delayMs = if (slowEngine) 100 else 0),
            store = store,
            scope = this,
            storyDirector = com.personaforge.core.story.StoryDirector(
                com.personaforge.core.story.Dice { dice },
            ),
        )
    }

    private fun state(id: String, bond: Bond, setting: String = "vault"): StoryState {
        val pack = SeedCatalog.pack(setting)!!
        val board = Storyboard("Story $id", "premise", "goal", setting, pack.quests)
        return StoryFactory.create(
            id = id,
            board = board,
            companion = card(),
            source = StoryboardSource.PREBUILT,
            startLocation = pack.start,
        ).copy(bond = bond)
    }

    private fun card(): CompanionCard = SeedCatalog.companion("lyra")!!

    private fun sheet(hp: Int = 10) = CharacterSheet(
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
        hp = hp,
        inventory = emptyList(),
    )

    private lateinit var store: FakeStore
    private lateinit var prompts: MutableList<PromptPayload>
}

private class FakeEngine(
    ready: Boolean,
    private val prompts: MutableList<PromptPayload>,
    private val delayMs: Long = 0,
) : InferenceEngine {
    private val _status = MutableStateFlow<EngineStatus>(
        if (ready) EngineStatus.Ready("test") else EngineStatus.NotLoaded,
    )
    override val status: StateFlow<EngineStatus> = _status

    override suspend fun load(modelPath: String, params: GenerationParams): LoadResult = LoadResult.Ok

    override fun generate(prompt: PromptPayload, params: GenerationParams): Flow<GenerationEvent> = flow {
        prompts += prompt
        if (delayMs > 0) delay(delayMs)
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
    stories: List<StoryState>,
    private val companion: CompanionCard,
    private var character: CharacterSheet,
) : GameStore {
    private val saved = stories.associateBy { it.id }.toMutableMap()
    var saveTurns = 0

    override suspend fun loadCharacter(): CharacterSheet = character

    override suspend fun saveCharacter(sheet: CharacterSheet) {
        character = sheet
    }

    override suspend fun listCompanions(): List<CompanionCard> = listOf(companion)

    override suspend fun saveCompanion(card: CompanionCard) = Unit

    override suspend fun deleteCompanion(id: String) = Unit

    override suspend fun listStories(): List<StorySummary> = emptyList()

    override suspend fun loadStory(id: String): StorySnapshot {
        val state = saved[id] ?: error("missing story $id")
        return StorySnapshot(state, emptyList())
    }

    override suspend fun saveStory(snapshot: StorySnapshot) {
        saved[snapshot.state.id] = snapshot.state
    }

    override suspend fun saveTurn(snapshot: StorySnapshot, sheet: CharacterSheet, turn: Int) {
        saved[snapshot.state.id] = snapshot.state
        character = sheet
        saveTurns += 1
    }

    override suspend fun deleteStory(id: String) = Unit

    override suspend fun saveSnapshot(storyId: String, turn: Int, state: StoryState) = Unit

    override suspend fun loadSnapshot(storyId: String, turn: Int): StoryState? = null

    override suspend fun clearSnapshots(storyId: String) = Unit

    override suspend fun saveSetting(key: String, value: String) = Unit

    override suspend fun setting(key: String): String? = null
}
