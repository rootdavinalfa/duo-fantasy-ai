package com.personaforge.app.stories

import com.personaforge.app.InMemoryGameStore
import com.personaforge.app.chronicle.ChronicleController
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.companion.Bond
import com.personaforge.core.inference.EngineStatus
import com.personaforge.core.inference.GenerationEvent
import com.personaforge.core.inference.GenerationParams
import com.personaforge.core.inference.InferenceEngine
import com.personaforge.core.inference.LoadResult
import com.personaforge.core.inference.PromptPayload
import com.personaforge.core.seed.SeedCatalog
import com.personaforge.core.story.Dice
import com.personaforge.core.story.QuestStep
import com.personaforge.core.story.StoryDirector
import com.personaforge.core.story.StoryFactory
import com.personaforge.core.story.StorySnapshot
import com.personaforge.core.story.StoryState
import com.personaforge.core.story.StoryStatus
import com.personaforge.core.story.Storyboard
import com.personaforge.core.story.StoryboardSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StoriesControllerTest {
    @Test
    fun restart_resets_story_but_preserves_character() = runTest {
        val c = controller(completedStory = true, sheet = sheet(hp = 4, xp = 23, gold = 40))
        c.restart("s1")
        advanceUntilIdle()
        val state = c.state.value
        assertEquals(StoryStatus.ACTIVE, state.stories.first().status)
        assertEquals(QuestStep.FIND, state.snapshots["s1"]!!.state.steps.first())
        assertEquals(0, state.snapshots["s1"]!!.state.questIndex)
        assertEquals(4, state.sheet.hp)
        assertEquals(23, state.sheet.xp)
        assertEquals(40, state.sheet.gold)
        assertEquals(4, store.character!!.hp)
    }

    @Test
    fun sending_in_story_b_does_not_touch_story_a() = runTest {
        val c = controller(twoStories = true)
        val shell = ChronicleController(
            engine = OfflineEngine(),
            store = store,
            scope = this,
            storyDirector = StoryDirector(Dice { 20 }),
        )
        c.switchTo("s2")
        shell.load("s2")
        shell.send("Hello")
        advanceUntilIdle()
        c.load()
        assertEquals(BOND_A, c.state.value.snapshots["s1"]!!.state.bond)
    }

    @Test
    fun load_restores_the_saved_active_story() = runTest {
        val c = controller(twoStories = true)
        c.switchTo("s2")
        advanceUntilIdle()
        c.load()
        assertEquals("s2", c.state.value.activeStoryId)
    }

    @Test
    fun load_sees_stories_saved_after_app_start() = runTest {
        val c = controller()
        store.saveStory(StorySnapshot(state("s3", "wood", BOND_B), emptyList()))
        c.load()
        assertTrue(c.state.value.stories.any { it.id == "s3" })
    }

    private fun TestScope.controller(
        completedStory: Boolean = false,
        sheet: CharacterSheet = sheet(),
        twoStories: Boolean = false,
    ): StoriesController {
        val first = state("s1", "vault", BOND_A).let {
            if (completedStory) it.copy(status = StoryStatus.COMPLETED) else it
        }
        val stories = if (twoStories) {
            listOf(StorySnapshot(first, emptyList()), StorySnapshot(state("s2", "keep", BOND_B), emptyList()))
        } else {
            listOf(StorySnapshot(first, emptyList()))
        }
        store = InMemoryGameStore(
            character = sheet,
            initialCompanions = SeedCatalog.companions,
            initialStories = stories,
        )
        return StoriesController(store, this)
    }

    private fun state(id: String, setting: String, bond: Bond): StoryState {
        val pack = SeedCatalog.pack(setting)!!
        val board = Storyboard("Story $id", "premise", "goal", setting, pack.quests)
        return StoryFactory.create(
            id = id,
            board = board,
            companion = SeedCatalog.companion("lyra")!!,
            source = StoryboardSource.PREBUILT,
            startLocation = pack.start,
        ).copy(bond = bond)
    }

    private fun sheet(hp: Int = 10, xp: Int = 0, gold: Int = 0) = CharacterSheet(
        name = "Rowan Vale",
        classId = "fighter",
        race = "Human",
        background = "Soldier",
        abilities = com.personaforge.core.character.ClassPresets.byId("fighter").abilities,
        xp = xp,
        gold = gold,
        hp = hp,
        inventory = emptyList(),
    )

    private lateinit var store: InMemoryGameStore

    private companion object {
        val BOND_A = Bond(20, 30, 40)
        val BOND_B = Bond(70, 60, 10)
    }
}

private class OfflineEngine : InferenceEngine {
    override val status: StateFlow<EngineStatus> = MutableStateFlow(EngineStatus.NotLoaded)

    override suspend fun load(modelPath: String, params: GenerationParams): LoadResult = LoadResult.Ok

    override fun generate(prompt: PromptPayload, params: GenerationParams): Flow<GenerationEvent> = emptyFlow()

    override suspend fun generateJson(
        prompt: PromptPayload,
        schema: String,
        params: GenerationParams,
    ): String = "{}"

    override fun cancel() = Unit

    override fun unload() = Unit
}
