package com.personaforge.core.story

import com.personaforge.core.character.Ability
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.inference.SamplerPresets
import com.personaforge.core.seed.SeedCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StoryDirectorTest {
    @Test
    fun travel_changes_location_without_advancing() {
        val result = resolve("Travel to The lower vault", dice = 10, location = START) as TurnResult.Progress
        assertEquals("The lower vault", result.state.location)
        assertEquals(QuestStep.FIND, result.state.steps.first())
        assertFalse("Moonstone Seal" in result.state.acquiredKeyItems)
    }

    @Test
    fun success_grants_item_xp_and_gold_then_use_completes() {
        val found = resolve("Search The lower vault for the Moonstone Seal", dice = 20) as TurnResult.Progress
        assertTrue("moonstone_seal" in found.state.acquiredKeyItems)
        assertEquals(QuestStep.USE, found.state.steps.first())
        assertEquals(2, found.sheet.xp)

        val used = resolveAt("The astral door", "Use the Moonstone Seal at The astral door", dice = 10) as TurnResult.Progress
        assertEquals(QuestStatus.COMPLETE, used.state.questStatuses.first())
        assertEquals(1, used.state.questIndex)
    }

    @Test
    fun failure_damages_and_allows_retry() {
        val fail = resolve("Search The lower vault for the Moonstone Seal", dice = 1) as TurnResult.Progress
        assertTrue(fail.sheet.hp < 10)
        assertEquals(QuestStep.FIND, fail.state.steps.first())
        val retry = resolve("Search The lower vault for the Moonstone Seal", dice = 20)
        assertTrue(retry is TurnResult.Progress)
    }

    @Test
    fun free_play_after_completion_changes_nothing() {
        assertEquals(
            TurnResult.NoProgress,
            StoryDirector(SeededDice()).resolve(completed(), sheet(), preset(), "Use anything", 10),
        )
    }

    private fun resolve(
        input: String,
        dice: Int,
        location: String = FIND_LOCATION,
        step: QuestStep = QuestStep.FIND,
        acquired: Set<String> = emptySet(),
    ): TurnResult = StoryDirector(Dice { dice }).resolve(state(location, step, acquired), sheet(), preset(), input, 10)

    private fun resolveAt(location: String, input: String, dice: Int): TurnResult =
        resolve(input, dice, location = location, step = QuestStep.USE, acquired = setOf(KEY_ITEM_ID))

    private fun state(
        location: String = START,
        step: QuestStep = QuestStep.FIND,
        acquired: Set<String> = emptySet(),
    ): StoryState {
        val pack = SeedCatalog.pack("vault")!!
        val board = Storyboard(
            title = "The Gilded Archive",
            premise = "The archive keeps one lit road.",
            goal = "Light the last lantern before dawn.",
            setting = "vault",
            quests = pack.quests,
        )
        val base = StoryFactory.create(
            id = "s1",
            board = board,
            companion = SeedCatalog.companion("lyra")!!,
            source = StoryboardSource.PREBUILT,
            startLocation = pack.start,
        )
        return base.copy(
            location = location,
            steps = if (step == QuestStep.USE) listOf(QuestStep.USE) + base.steps.drop(1) else base.steps,
            acquiredKeyItems = acquired,
        )
    }

    private fun completed(): StoryState =
        state().copy(status = StoryStatus.COMPLETED, questIndex = 3)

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

    private fun preset() = SamplerPresets.balanced

    private companion object {
        const val START = "The archive's outer gallery"
        const val FIND_LOCATION = "The lower vault"
        const val KEY_ITEM_ID = "moonstone_seal"
    }
}
