package com.personaforge.app.setup

import com.personaforge.app.db.GameStore
import com.personaforge.app.platform.nowMillis
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.inference.SamplerPreset
import com.personaforge.core.inference.SamplerPresets
import com.personaforge.core.setup.SetupResult
import com.personaforge.core.setup.SetupState
import com.personaforge.core.setup.SetupWizard
import com.personaforge.core.story.StorySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

sealed interface SetupStartResult {
    data class Started(val storyId: String) : SetupStartResult
    data object Generating : SetupStartResult
    data class Failed(val message: String) : SetupStartResult
}

class SetupController(
    private val store: GameStore,
    val wizard: SetupWizard,
    private val preset: SamplerPreset = SamplerPresets.balanced,
    private val idFactory: () -> String = { "story-${nowMillis()}" },
) {
    private val _state = MutableStateFlow(wizard.state)
    val state: StateFlow<SetupState> = _state

    val toneLine: String get() = preset.flavorLine
    val companions: List<CompanionCard> get() = wizard.companions

    fun chooseTemplate(id: String) = sync { wizard.chooseTemplate(id) }
    fun setCustom(title: String, premise: String, goal: String, setting: String) =
        sync { wizard.setCustom(title, premise, goal, setting) }
    fun importJson(json: String) = sync { wizard.importJson(json) }
    fun setCharacter(sheet: CharacterSheet) = sync { wizard.setCharacter(sheet) }
    fun chooseCompanion(id: String) = sync { wizard.chooseCompanion(id) }
    fun next(): Boolean = wizard.next().also { sync() }
    fun back() = sync { wizard.back() }

    suspend fun prefill() {
        store.loadCharacter()?.let(wizard::setCharacter)
        wizard.addCompanions(store.listCompanions())
        sync()
    }

    suspend fun start(): SetupStartResult {
        return when (val ready = wizard.start()) {
            is SetupResult.Invalid -> SetupStartResult.Failed(ready.errors.joinToString(" "))
            is SetupResult.Ready -> {
                val id = idFactory()
                val story = ready.state.copy(id = id)
                wizard.state.character.let { store.saveCharacter(it) }
                store.saveCompanion(ready.companion)
                store.saveStory(StorySnapshot(story, emptyList()))
                store.saveSetting("active.story", id)
                wizard.reset()
                sync()
                SetupStartResult.Started(id)
            }
        }
    }

    private fun sync(update: () -> Unit = {}) {
        update()
        _state.value = wizard.state
    }
}
