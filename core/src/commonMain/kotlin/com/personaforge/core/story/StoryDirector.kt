package com.personaforge.core.story

import com.personaforge.core.character.CharacterRules
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.character.ClassPresets
import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.chat.MessageMeta
import com.personaforge.core.chat.MessageRole
import com.personaforge.core.inference.SamplerPreset
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.time.Clock

/** Prototype `app.js:593-700`: the deterministic quest/key-item state machine. */
class StoryDirector(private val dice: Dice) {
    private val rules = CharacterRules()

    fun resolve(
        state: StoryState,
        sheet: CharacterSheet,
        preset: SamplerPreset,
        input: String,
        turn: Int,
    ): TurnResult {
        if (state.status == StoryStatus.COMPLETED) return TurnResult.NoProgress
        val quest = state.board.quests.getOrNull(state.questIndex) ?: return TurnResult.NoProgress
        return when (parseStoryAction(input)) {
            StoryAction.TRAVEL -> travel(state, sheet, input, turn)
            StoryAction.SEARCH -> search(state, sheet, preset, quest, turn)
            StoryAction.USE -> use(state, sheet, preset, quest, turn)
            StoryAction.OTHER -> TurnResult.NoProgress
        }
    }

    private fun travel(state: StoryState, sheet: CharacterSheet, input: String, turn: Int): TurnResult {
        val destination = targetLocationIn(input, state) ?: return TurnResult.NoProgress
        if (destination == state.location) return TurnResult.NoProgress
        return TurnResult.Progress(
            state = state.copy(location = destination),
            sheet = sheet,
            scene = scene(turn, "On the way", "You make your way to $destination.", effects = "Location: $destination"),
        )
    }

    private fun search(
        state: StoryState,
        sheet: CharacterSheet,
        preset: SamplerPreset,
        quest: Quest,
        turn: Int,
    ): TurnResult {
        if (state.steps.getOrNull(state.questIndex) != QuestStep.FIND) return TurnResult.NoProgress
        if (state.location != quest.findLocation) return TurnResult.NoProgress
        if (quest.keyItem.id in state.acquiredKeyItems) return TurnResult.NoProgress

        val level = rules.levelFor(sheet.xp)
        val mod = rules.abilityMod(sheet.abilities[quest.ability] ?: 10)
        val proficiency = if (quest.ability == ClassPresets.byId(sheet.classId).primary) {
            rules.proficiencyFor(level)
        } else {
            0
        }
        val dc = quest.dc + preset.storyDcDelta
        val roll = dice.d20("${state.id}|${sheet.name.ifBlank { "wanderer" }}|${quest.id}|$turn|find")
        val success = if (roll == 20) true else if (roll == 1) false else roll + mod + proficiency >= dc
        val checkText = "${quest.ability} check · d20 $roll + $mod" +
            (if (proficiency != 0) " + $proficiency prof" else "") +
            " = ${roll + mod + proficiency} vs DC $dc · ${if (success) "success" else "failure"}"

        if (success) {
            val xp = max(1, quest.reward.xp + preset.storyRewardDelta)
            val gold = max(0, quest.reward.gold + preset.storyRewardDelta * 2)
            var updatedSheet = sheet.copy(xp = sheet.xp + xp, gold = sheet.gold + gold)
            val levelUp = rules.levelFor(updatedSheet.xp) > level
            if (levelUp) {
                updatedSheet = updatedSheet.copy(
                    hp = min(rules.maxHp(updatedSheet, ClassPresets.all), updatedSheet.hp + 5),
                )
            }
            val effects = mutableListOf("Key item: ${quest.keyItem.name}", "XP +$xp")
            if (gold > 0) effects += "Gold +$gold"
            if (levelUp) effects += "Level ${rules.levelFor(updatedSheet.xp)}"
            effects += "Use it at ${quest.useLocation}"
            return TurnResult.Progress(
                state = state.copy(
                    acquiredKeyItems = state.acquiredKeyItems + quest.keyItem.id,
                    steps = state.steps.replaced(state.questIndex, QuestStep.USE),
                    bond = state.bond.copy(trust = (state.bond.trust + 1).coerceIn(0, 100)),
                ),
                sheet = updatedSheet,
                scene = scene(turn, quest.title, quest.findSuccess, check = checkText, effects = effects.joinToString(" · "), roll = roll),
            )
        }

        val armor = max(0, floor((rules.armorClass(sheet, ClassPresets.all) - 12) / 4.0).toInt())
        val damage = max(0, quest.damage + preset.storyDamageDelta - armor)
        val updatedSheet = sheet.copy(hp = max(0, sheet.hp - damage))
        val effects = mutableListOf<String>()
        if (damage > 0) effects += "HP −$damage"
        effects += "Tension +2"
        if (updatedSheet.hp <= 0) effects += "Downed"
        effects += "Try again when you are ready"
        return TurnResult.Progress(
            state = state.copy(
                bond = state.bond.copy(tension = (state.bond.tension + 2).coerceIn(0, 100)),
            ),
            sheet = updatedSheet,
            scene = scene(turn, quest.title, quest.findFail, check = checkText, effects = effects.joinToString(" · "), roll = roll),
        )
    }

    private fun use(
        state: StoryState,
        sheet: CharacterSheet,
        preset: SamplerPreset,
        quest: Quest,
        turn: Int,
    ): TurnResult {
        if (state.steps.getOrNull(state.questIndex) != QuestStep.USE) return TurnResult.NoProgress
        if (state.location != quest.useLocation) return TurnResult.NoProgress
        if (quest.keyItem.id !in state.acquiredKeyItems) return TurnResult.NoProgress

        val xp = max(1, quest.reward.xp + preset.storyRewardDelta)
        val gold = max(0, quest.reward.gold + preset.storyRewardDelta * 2)
        val levelBefore = rules.levelFor(sheet.xp)
        var updatedSheet = sheet.copy(xp = sheet.xp + xp, gold = sheet.gold + gold)
        val levelUp = rules.levelFor(updatedSheet.xp) > levelBefore
        if (levelUp) {
            updatedSheet = updatedSheet.copy(
                hp = min(rules.maxHp(updatedSheet, ClassPresets.all), updatedSheet.hp + 5),
            )
        }
        val bond = state.bond.copy(trust = (state.bond.trust + 1).coerceIn(0, 100))
        val statuses = state.questStatuses.replaced(state.questIndex, QuestStatus.COMPLETE)
        val steps = state.steps.replaced(state.questIndex, QuestStep.DONE)
        val effects = mutableListOf("XP +$xp")
        if (gold > 0) effects += "Gold +$gold"
        effects += "Key item: ${quest.keyItem.name}"
        val nextIndex = state.questIndex + 1
        val next = state.board.quests.getOrNull(nextIndex)
        if (next != null) {
            effects += "Next quest: ${next.title}"
            effects += "Find it at ${next.findLocation}"
            return TurnResult.Progress(
                state = state.copy(
                    questIndex = nextIndex,
                    questStatuses = statuses.replaced(nextIndex, QuestStatus.ACTIVE),
                    steps = steps.replaced(nextIndex, QuestStep.FIND),
                    bond = bond,
                ),
                sheet = updatedSheet,
                scene = scene(
                    turn,
                    quest.title,
                    "${quest.useSuccess} ${next.description}",
                    check = "Key item used · ${quest.keyItem.name}",
                    effects = effects.joinToString(" · "),
                ),
            )
        }

        effects += "Story complete"
        effects += "World flag: completed"
        return TurnResult.Progress(
            state = state.copy(
                questStatuses = List(state.questStatuses.size) { QuestStatus.COMPLETE },
                steps = steps,
                bond = bond,
                status = StoryStatus.COMPLETED,
                completedAt = Clock.System.now().toEpochMilliseconds(),
                flags = state.flags + ("completed" to "true"),
            ),
            sheet = updatedSheet,
            scene = scene(
                turn,
                "The story ends",
                "${quest.useSuccess} The goal is met: ${state.board.goal}",
                check = "Key item used · ${quest.keyItem.name}",
                effects = effects.joinToString(" · "),
            ),
        )
    }

    private fun scene(
        turn: Int,
        title: String,
        text: String,
        check: String? = null,
        effects: String? = null,
        roll: Int? = null,
    ): ChatMessage = ChatMessage(
        turn = turn,
        role = MessageRole.SCENE,
        text = text,
        meta = MessageMeta(title = title, check = check, effects = effects, roll = roll),
    )

    private fun <T> List<T>.replaced(index: Int, value: T): List<T> =
        toMutableList().also { it[index] = value }
}
