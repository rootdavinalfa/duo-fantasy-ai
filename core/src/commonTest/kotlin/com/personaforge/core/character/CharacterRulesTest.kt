package com.personaforge.core.character

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CharacterRulesTest {
    private val rules = CharacterRules()

    @Test
    fun derived_stats_match_the_prototype() {
        val fighter = ClassPresets.byId("fighter")
        assertEquals(2, rules.abilityMod(14))
        assertEquals(-1, rules.abilityMod(8))
        assertEquals(2, rules.levelFor(10))
        assertEquals(3, rules.proficiencyFor(5))
        assertEquals(12, rules.maxHp(sheet(fighter, hp = 12), ClassPresets.all))
        assertEquals(16, rules.armorClass(sheet(fighter), ClassPresets.all))
        assertEquals(14, rules.armorClass(sheet(ClassPresets.byId("rogue")), ClassPresets.all))
        assertEquals(30, rules.speed(sheet(fighter)))
    }

    @Test
    fun consumable_heals_once_and_is_removed_at_zero() {
        val healed = rules.useConsumable(
            sheet(hp = 2, item = InventoryItem("potion", 1)),
            "potion",
            maxHp = 12,
        )
        assertEquals(9, healed.hp)
        assertTrue(healed.inventory.none { it.id == "potion" })
    }

    @Test
    fun healing_never_exceeds_max_hp() {
        val healed = rules.useConsumable(
            sheet(hp = 10, item = InventoryItem("potion", 2)),
            "potion",
            maxHp = 12,
        )
        assertEquals(12, healed.hp)
        assertEquals(1, healed.inventory.single { it.id == "potion" }.qty)
    }

    private fun sheet(
        preset: ClassPreset = ClassPresets.byId("fighter"),
        hp: Int = 10,
        item: InventoryItem? = null,
    ) = CharacterSheet(
        name = "Test",
        classId = preset.id,
        race = "Human",
        background = "Soldier",
        abilities = preset.abilities,
        xp = 0,
        gold = 10,
        hp = hp,
        inventory = listOfNotNull(item),
    )
}
