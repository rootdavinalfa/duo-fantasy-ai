package com.personaforge.core.character

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

class CharacterRules {
    fun abilityMod(score: Int): Int = floor((score - 10) / 2.0).toInt()

    fun levelFor(xp: Int): Int = 1 + max(0, xp) / 10

    fun proficiencyFor(level: Int): Int = 2 + (level - 1) / 4

    fun maxHp(sheet: CharacterSheet, presets: List<ClassPreset>): Int {
        val preset = presets.firstOrNull { it.id == sheet.classId } ?: presets.first()
        val con = abilityMod(sheet.abilities[Ability.CON] ?: 10)
        return max(1, preset.hitDie + con + 5 * (levelFor(sheet.xp) - 1))
    }

    fun armorClass(sheet: CharacterSheet, presets: List<ClassPreset>): Int {
        val preset = presets.firstOrNull { it.id == sheet.classId } ?: presets.first()
        val dex = abilityMod(sheet.abilities[Ability.DEX] ?: 10)
        return preset.armorBase + min(dex, preset.dexCap)
    }

    fun speed(sheet: CharacterSheet): Int = 30

    fun isDowned(sheet: CharacterSheet): Boolean = sheet.hp <= 0

    fun useConsumable(sheet: CharacterSheet, itemId: String, maxHp: Int): CharacterSheet {
        val index = sheet.inventory.indexOfFirst { it.id == itemId && it.qty > 0 }
        if (index < 0) return sheet
        val heal = Items.heal(itemId)
        if (heal <= 0) return sheet

        val item = sheet.inventory[index]
        val inventory = if (item.qty <= 1) {
            sheet.inventory.filterIndexed { i, _ -> i != index }
        } else {
            sheet.inventory.mapIndexed { i, entry ->
                if (i == index) entry.copy(qty = entry.qty - 1) else entry
            }
        }
        return sheet.copy(hp = min(maxHp, sheet.hp + heal), inventory = inventory)
    }

    fun longRest(sheet: CharacterSheet, presets: List<ClassPreset>): CharacterSheet =
        sheet.copy(hp = maxHp(sheet, presets))
}
