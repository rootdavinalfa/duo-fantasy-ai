package com.personaforge.core.character

/** The persistent default sheet: Rowan Vale, Fighter. */
object DefaultCharacter {
    fun sheet(presetId: String = "fighter"): CharacterSheet {
        val preset = ClassPresets.byId(presetId)
        val base = CharacterSheet(
            name = "Rowan Vale",
            classId = preset.id,
            race = "Human",
            background = "Soldier",
            abilities = preset.abilities,
            xp = 0,
            gold = 0,
            hp = 0,
            inventory = preset.kit,
        )
        return base.copy(hp = CharacterRules().maxHp(base, ClassPresets.all))
    }
}
