package com.personaforge.app.character

import com.personaforge.app.InMemoryGameStore
import com.personaforge.core.character.Ability
import com.personaforge.core.character.CharacterRules
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.character.ClassPresets
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CharacterControllerTest {
    @Test
    fun choosing_a_class_applies_its_abilities_and_derived_stats() = runTest {
        val controller = controller()
        controller.setClass("wizard")
        assertEquals(16, controller.state.value.sheet.abilities[Ability.INT])
        assertEquals(7, controller.state.value.sheet.hp) // 6 + CON mod 1 + 0
        assertEquals(11, controller.state.value.armorClass) // 10 + min(1, 5)
    }

    @Test
    fun long_rest_restores_hp_and_persists() = runTest {
        val controller = controller(hp = 1)
        controller.longRest()
        advanceUntilIdle()
        assertEquals(controller.state.value.maxHp, controller.state.value.sheet.hp)
        assertEquals(1, store.savedCharacters)
    }

    @Test
    fun ability_scores_clamp_to_3_18() = runTest {
        val controller = controller()
        controller.setAbility(Ability.STR, 99)
        assertEquals(18, controller.state.value.sheet.abilities[Ability.STR])
    }

    @Test
    fun loading_picks_up_sheet_saved_by_the_chronicle() = runTest {
        val controller = controller(hp = 1)
        store.character = store.character!!.copy(hp = 3, xp = 30, gold = 40)
        controller.load()
        assertEquals(3, controller.state.value.sheet.hp)
        assertEquals(30, controller.state.value.sheet.xp)
        assertEquals(40, controller.state.value.sheet.gold)
    }

    @Test
    fun lowering_constitution_clamps_hp_to_the_new_max() = runTest {
        val controller = controller(hp = 10)
        controller.setAbility(Ability.CON, 3)
        assertTrue(controller.state.value.sheet.hp <= controller.state.value.maxHp)
    }

    private fun TestScope.controller(hp: Int = 10): CharacterController {
        val preset = ClassPresets.byId("fighter")
        val base = CharacterSheet(
            name = "Rowan Vale",
            classId = preset.id,
            race = "Human",
            background = "Soldier",
            abilities = preset.abilities,
            xp = 0,
            gold = 10,
            hp = hp,
            inventory = preset.kit,
        )
        store = InMemoryGameStore(character = base)
        return CharacterController(store, this, base)
    }

    private lateinit var store: InMemoryGameStore
}
