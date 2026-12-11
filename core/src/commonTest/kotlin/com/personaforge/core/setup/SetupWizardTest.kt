package com.personaforge.core.setup

import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.character.ClassPreset
import com.personaforge.core.character.ClassPresets
import com.personaforge.core.seed.SeedCatalog
import com.personaforge.core.story.Storyboard
import com.personaforge.core.story.StoryboardJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SetupWizardTest {
    @Test
    fun prebuilt_path_fixes_companion_and_starts() {
        val wizard = wizard()
        wizard.chooseTemplate("gilded-archive")
        wizard.next()
        assertEquals(SetupStep.CHARACTER, wizard.state.step)
        wizard.setCharacter(sheetFor(ClassPresets.byId("wizard")))
        wizard.next()
        assertEquals("lyra", wizard.state.companionId)
        wizard.next()
        assertEquals(SetupStep.BEGIN, wizard.state.step)
        val story = wizard.start() as SetupResult.Ready
        assertEquals("The Gilded Archive", story.state.board.title)
    }

    @Test
    fun imported_five_quest_board_cannot_advance() {
        val wizard = wizard()
        wizard.importJson(fiveQuestJson())
        assertEquals(SetupSource.IMPORTED, wizard.state.source)
        assertFalse(wizard.next())
        assertTrue(wizard.state.error!!.contains("at most 4"))
    }

    @Test
    fun custom_story_requires_title_premise_goal() {
        val wizard = wizard()
        wizard.setCustom(title = "", premise = "p", goal = "g", setting = "wood")
        assertFalse(wizard.next())
    }

    private fun wizard() = SetupWizard()

    private fun sheetFor(preset: ClassPreset) = CharacterSheet(
        name = "Rowan Vale",
        classId = preset.id,
        race = "Human",
        background = "Soldier",
        abilities = preset.abilities,
        xp = 0,
        gold = 0,
        hp = 10,
        inventory = preset.kit,
    )

    private fun fiveQuestJson(): String {
        val pack = SeedCatalog.pack("vault")!!
        val quests = (0 until 5).map { index ->
            val base = pack.quests[index % pack.quests.size]
            base.copy(
                id = "quest-$index",
                title = "Quest $index",
                keyItem = base.keyItem.copy(id = "key-$index", name = "Key $index"),
            )
        }
        return StoryboardJson.encode(
            Storyboard(
                title = "Five Quests",
                premise = "premise",
                goal = "goal",
                setting = "vault",
                quests = quests,
            ),
        )
    }
}
