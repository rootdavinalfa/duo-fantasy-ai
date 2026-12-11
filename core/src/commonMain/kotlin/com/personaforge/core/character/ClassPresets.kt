package com.personaforge.core.character

import kotlinx.serialization.Serializable

@Serializable
enum class Ability { STR, DEX, CON, INT, WIS, CHA }

@Serializable
data class InventoryItem(val id: String, val qty: Int)

@Serializable
data class ClassPreset(
    val id: String,
    val name: String,
    val sigil: String,
    val hitDie: Int,
    val primary: Ability,
    val armorBase: Int,
    val dexCap: Int,
    val saves: Set<Ability>,
    val skills: List<Pair<String, Ability>>,
    val abilities: Map<Ability, Int>,
    val kit: List<InventoryItem>,
    val blurb: String,
)

@Serializable
data class CharacterSheet(
    val name: String,
    val classId: String,
    val race: String,
    val background: String,
    val abilities: Map<Ability, Int>,
    val xp: Int,
    val gold: Int,
    val hp: Int,
    val inventory: List<InventoryItem>,
)

object ClassPresets {
    val all: List<ClassPreset> = listOf(
        ClassPreset(
            id = "fighter",
            name = "Fighter",
            sigil = "sword",
            hitDie = 10,
            primary = Ability.STR,
            armorBase = 16,
            dexCap = 0,
            saves = setOf(Ability.STR, Ability.CON),
            skills = listOf("Athletics" to Ability.STR, "Intimidation" to Ability.CHA),
            abilities = mapOf(
                Ability.STR to 16, Ability.DEX to 12, Ability.CON to 14,
                Ability.INT to 10, Ability.WIS to 11, Ability.CHA to 10,
            ),
            kit = listOf(
                InventoryItem("potion", 2), InventoryItem("rations", 2),
                InventoryItem("whetstone", 1),
            ),
            blurb = "A wall with a sword. Hold the line and make the hit count.",
        ),
        ClassPreset(
            id = "rogue",
            name = "Rogue",
            sigil = "dagger",
            hitDie = 8,
            primary = Ability.DEX,
            armorBase = 11,
            dexCap = 5,
            saves = setOf(Ability.DEX, Ability.INT),
            skills = listOf("Stealth" to Ability.DEX, "Perception" to Ability.WIS),
            abilities = mapOf(
                Ability.STR to 10, Ability.DEX to 16, Ability.CON to 12,
                Ability.INT to 13, Ability.WIS to 12, Ability.CHA to 12,
            ),
            kit = listOf(
                InventoryItem("potion", 1), InventoryItem("rations", 1),
                InventoryItem("thieves_tools", 1),
            ),
            blurb = "Find the unguarded edge, then make it an exit.",
        ),
        ClassPreset(
            id = "cleric",
            name = "Cleric",
            sigil = "sun",
            hitDie = 8,
            primary = Ability.WIS,
            armorBase = 14,
            dexCap = 2,
            saves = setOf(Ability.WIS, Ability.CHA),
            skills = listOf("Insight" to Ability.WIS, "Medicine" to Ability.WIS),
            abilities = mapOf(
                Ability.STR to 12, Ability.DEX to 10, Ability.CON to 14,
                Ability.INT to 10, Ability.WIS to 16, Ability.CHA to 12,
            ),
            kit = listOf(
                InventoryItem("potion", 2), InventoryItem("holy_water", 1),
                InventoryItem("prayer_book", 1),
            ),
            blurb = "Carry the light into places that have forgotten the word.",
        ),
        ClassPreset(
            id = "wizard",
            name = "Wizard",
            sigil = "wand",
            hitDie = 6,
            primary = Ability.INT,
            armorBase = 10,
            dexCap = 5,
            saves = setOf(Ability.INT, Ability.WIS),
            skills = listOf("Arcana" to Ability.INT, "Investigation" to Ability.INT),
            abilities = mapOf(
                Ability.STR to 8, Ability.DEX to 13, Ability.CON to 12,
                Ability.INT to 16, Ability.WIS to 12, Ability.CHA to 10,
            ),
            kit = listOf(
                InventoryItem("potion", 1), InventoryItem("spellbook", 1),
                InventoryItem("chalk", 1),
            ),
            blurb = "Read the pattern before it reads you.",
        ),
        ClassPreset(
            id = "ranger",
            name = "Ranger",
            sigil = "leaf",
            hitDie = 10,
            primary = Ability.DEX,
            armorBase = 12,
            dexCap = 3,
            saves = setOf(Ability.STR, Ability.DEX),
            skills = listOf("Survival" to Ability.WIS, "Perception" to Ability.WIS),
            abilities = mapOf(
                Ability.STR to 12, Ability.DEX to 16, Ability.CON to 13,
                Ability.INT to 10, Ability.WIS to 14, Ability.CHA to 10,
            ),
            kit = listOf(
                InventoryItem("potion", 1), InventoryItem("poultice", 2),
                InventoryItem("signal_whistle", 1),
            ),
            blurb = "The wild keeps its own accounts. Learn the ledger.",
        ),
        ClassPreset(
            id = "bard",
            name = "Bard",
            sigil = "lute",
            hitDie = 8,
            primary = Ability.CHA,
            armorBase = 11,
            dexCap = 5,
            saves = setOf(Ability.DEX, Ability.CHA),
            skills = listOf("Performance" to Ability.CHA, "Persuasion" to Ability.CHA),
            abilities = mapOf(
                Ability.STR to 8, Ability.DEX to 14, Ability.CON to 12,
                Ability.INT to 11, Ability.WIS to 10, Ability.CHA to 16,
            ),
            kit = listOf(
                InventoryItem("potion", 1), InventoryItem("lute", 1),
                InventoryItem("sealed_letter", 1),
            ),
            blurb = "A room has a rhythm. Find it, then change it.",
        ),
    )

    fun byId(id: String): ClassPreset = all.firstOrNull { it.id == id } ?: all.first()
}
