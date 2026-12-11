package com.personaforge.core.setup

import com.personaforge.core.character.Ability
import com.personaforge.core.character.CharacterRules
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.character.ClassPresets
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.seed.SeedCatalog
import com.personaforge.core.seed.SettingPack
import com.personaforge.core.seed.StoryTemplate
import com.personaforge.core.story.StoryFactory
import com.personaforge.core.story.StoryState
import com.personaforge.core.story.Storyboard
import com.personaforge.core.story.StoryboardJson
import com.personaforge.core.story.StoryboardSource
import com.personaforge.core.story.StoryboardValidator

enum class SetupSource { PREBUILT, CUSTOM, IMPORTED }

enum class SetupStep { STORY, CHARACTER, COMPANION, BEGIN }

data class SetupState(
    val step: SetupStep = SetupStep.STORY,
    val source: SetupSource = SetupSource.PREBUILT,
    val templateId: String? = null,
    val customTitle: String = "",
    val customPremise: String = "",
    val customGoal: String = "",
    val customSetting: String = "vault",
    val importedBoard: Storyboard? = null,
    val character: CharacterSheet = defaultCharacter(),
    val companionId: String? = null,
    val error: String? = null,
)

sealed interface SetupResult {
    data class Ready(val state: StoryState, val companion: CompanionCard) : SetupResult
    data class Invalid(val errors: List<String>) : SetupResult
}

class SetupWizard(
    val templates: List<StoryTemplate> = SeedCatalog.templates,
    private val baseCompanions: List<CompanionCard> = SeedCatalog.companions,
    private val packs: List<SettingPack> = SeedCatalog.packs,
) {
    private var extraCompanions: List<CompanionCard> = emptyList()
    val companions: List<CompanionCard> get() = (baseCompanions + extraCompanions).distinctBy { it.id }

    var state = SetupState()
        private set

    fun chooseTemplate(id: String) {
        val template = templates.firstOrNull { it.id == id }
        state = state.copy(
            source = SetupSource.PREBUILT,
            templateId = template?.id,
            importedBoard = null,
            companionId = template?.companionId,
            error = null,
        )
    }

    fun setCustom(title: String, premise: String, goal: String, setting: String) {
        state = state.copy(
            source = SetupSource.CUSTOM,
            templateId = null,
            importedBoard = null,
            customTitle = title,
            customPremise = premise,
            customGoal = goal,
            customSetting = setting,
            companionId = null,
            error = null,
        )
    }

    fun importJson(json: String) {
        val board = StoryboardJson.decode(json).getOrElse { error ->
            state = state.copy(
                source = SetupSource.IMPORTED,
                templateId = null,
                importedBoard = null,
                companionId = null,
                error = error.message ?: "Could not read that storyboard.",
            )
            return
        }
        val errors = StoryboardValidator.validate(board)
        state = state.copy(
            source = SetupSource.IMPORTED,
            templateId = null,
            importedBoard = if (errors.isEmpty()) board else null,
            companionId = null,
            error = if (errors.isEmpty()) null else errors.joinToString(" ") { it.message },
        )
    }

    fun setCharacter(sheet: CharacterSheet) {
        state = state.copy(character = sheet, error = null)
    }

    fun chooseCompanion(id: String) {
        state = if (companions.any { it.id == id }) {
            state.copy(companionId = id, error = null)
        } else {
            state.copy(error = "Choose a companion from the roster.")
        }
    }

    fun addCompanions(cards: List<CompanionCard>) {
        extraCompanions = (extraCompanions + cards).distinctBy { it.id }
    }

    fun next(): Boolean = when (state.step) {
        SetupStep.STORY -> {
            val error = when (state.source) {
                SetupSource.PREBUILT ->
                    if (templates.any { it.id == state.templateId }) null else "Choose a prebuilt story."
                SetupSource.CUSTOM -> when {
                    state.customTitle.isBlank() -> "A custom story needs a title."
                    state.customPremise.isBlank() -> "A custom story needs a premise."
                    state.customGoal.isBlank() -> "A custom story needs a goal."
                    packs.none { it.id == state.customSetting } -> "Choose a setting."
                    else -> null
                }
                SetupSource.IMPORTED ->
                    if (state.importedBoard != null) null else state.error ?: "Import a storyboard first."
            }
            if (error != null) {
                state = state.copy(error = error)
                false
            } else {
                state = state.copy(step = SetupStep.CHARACTER, error = null)
                true
            }
        }
        SetupStep.CHARACTER -> {
            val sheet = state.character
            val error = when {
                sheet == null -> "Create a character first."
                sheet.abilities.size != Ability.entries.size -> "Set all six ability scores."
                sheet.abilities.values.any { it !in 3..18 } -> "Ability scores must be between 3 and 18."
                else -> null
            }
            if (error != null) {
                state = state.copy(error = error)
                false
            } else {
                val designed = if (state.source == SetupSource.PREBUILT) {
                    templates.firstOrNull { it.id == state.templateId }?.companionId
                } else {
                    state.companionId
                }
                state = state.copy(step = SetupStep.COMPANION, companionId = designed, error = null)
                true
            }
        }
        SetupStep.COMPANION -> {
            if (state.companionId == null || companions.none { it.id == state.companionId }) {
                state = state.copy(error = "Choose a companion.")
                false
            } else {
                state = state.copy(step = SetupStep.BEGIN, error = null)
                true
            }
        }
        SetupStep.BEGIN -> false
    }

    fun back() {
        state = state.copy(
            step = when (state.step) {
                SetupStep.STORY -> SetupStep.STORY
                SetupStep.CHARACTER -> SetupStep.STORY
                SetupStep.COMPANION -> SetupStep.CHARACTER
                SetupStep.BEGIN -> SetupStep.COMPANION
            },
            error = null,
        )
    }

    fun start(): SetupResult {
        if (state.step != SetupStep.BEGIN) {
            return SetupResult.Invalid(listOf("Finish the story, character and companion steps first."))
        }
        val companion = companions.firstOrNull { it.id == state.companionId }
            ?: return SetupResult.Invalid(listOf("Choose a companion."))
        val (board, source) = when (state.source) {
            SetupSource.PREBUILT -> {
                val template = templates.firstOrNull { it.id == state.templateId }
                    ?: return SetupResult.Invalid(listOf("Choose a prebuilt story."))
                Storyboard(template.title, template.premise, template.goal, template.setting, questsFor(template.setting)) to
                    StoryboardSource.PREBUILT
            }
            SetupSource.CUSTOM -> Storyboard(
                state.customTitle.trim(),
                state.customPremise.trim(),
                state.customGoal.trim(),
                state.customSetting,
                questsFor(state.customSetting),
            ) to StoryboardSource.CUSTOM_PACK
            SetupSource.IMPORTED -> (state.importedBoard
                ?: return SetupResult.Invalid(listOf("Import a storyboard first."))) to StoryboardSource.IMPORTED
        }
        val errors = StoryboardValidator.validate(board)
        if (errors.isNotEmpty()) return SetupResult.Invalid(errors.map { it.message })
        val startLocation = if (source == StoryboardSource.IMPORTED) {
            board.quests.first().findLocation
        } else {
            packs.first { it.id == board.setting }.start
        }
        return SetupResult.Ready(
            StoryFactory.create("draft", board, companion, source, startLocation),
            companion,
        )
    }

    private fun questsFor(setting: String) =
        packs.firstOrNull { it.id == setting }?.quests.orEmpty()
}

private fun defaultCharacter(): CharacterSheet {
    val preset = ClassPresets.byId("fighter")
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
