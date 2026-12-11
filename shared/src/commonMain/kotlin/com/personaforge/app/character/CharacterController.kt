package com.personaforge.app.character

import com.personaforge.app.db.GameStore
import com.personaforge.core.character.Ability
import com.personaforge.core.character.CharacterRules
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.character.ClassPreset
import com.personaforge.core.character.ClassPresets
import com.personaforge.core.character.DefaultCharacter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class CharacterState(
    val sheet: CharacterSheet,
    val classPreset: ClassPreset,
    val maxHp: Int,
    val armorClass: Int,
    val speed: Int,
    val proficiency: Int,
)

class CharacterController(
    private val store: GameStore,
    private val scope: CoroutineScope,
    initial: CharacterSheet = DefaultCharacter.sheet(),
) {
    private val rules = CharacterRules()
    private val _state = MutableStateFlow(derive(initial))
    val state: StateFlow<CharacterState> = _state

    private var saveJob: Job? = null

    suspend fun load() {
        store.loadCharacter()?.let { _state.value = derive(it) }
    }

    fun setClass(id: String) {
        val preset = ClassPresets.byId(id)
        val sheet = _state.value.sheet.copy(
            classId = preset.id,
            abilities = preset.abilities,
            hp = 0,
            inventory = preset.kit,
        )
        update(sheet.copy(hp = rules.maxHp(sheet, ClassPresets.all)))
    }

    fun setField(name: String? = null, race: String? = null, background: String? = null) {
        val sheet = _state.value.sheet
        update(
            sheet.copy(
                name = name ?: sheet.name,
                race = race ?: sheet.race,
                background = background ?: sheet.background,
            ),
        )
    }

    fun setAbility(ability: Ability, value: Int) {
        val sheet = _state.value.sheet
        update(sheet.copy(abilities = sheet.abilities + (ability to value.coerceIn(3, 18))))
    }

    fun useItem(id: String) {
        update(rules.useConsumable(_state.value.sheet, id, _state.value.maxHp))
    }

    fun longRest() {
        update(rules.longRest(_state.value.sheet, ClassPresets.all))
    }

    fun save() {
        saveJob?.cancel()
        scope.launch { store.saveCharacter(_state.value.sheet) }
    }

    suspend fun saveNow() {
        saveJob?.cancel()
        store.saveCharacter(_state.value.sheet)
    }

    private fun update(sheet: CharacterSheet) {
        val maxHp = rules.maxHp(sheet, ClassPresets.all)
        val clamped = sheet.copy(hp = sheet.hp.coerceIn(0, maxHp))
        _state.value = derive(clamped)
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(SAVE_DEBOUNCE_MS)
            store.saveCharacter(_state.value.sheet)
        }
    }

    private fun derive(sheet: CharacterSheet) = CharacterState(
        sheet = sheet,
        classPreset = ClassPresets.byId(sheet.classId),
        maxHp = rules.maxHp(sheet, ClassPresets.all),
        armorClass = rules.armorClass(sheet, ClassPresets.all),
        speed = rules.speed(sheet),
        proficiency = rules.proficiencyFor(rules.levelFor(sheet.xp)),
    )

    private companion object {
        const val SAVE_DEBOUNCE_MS = 300L
    }
}
