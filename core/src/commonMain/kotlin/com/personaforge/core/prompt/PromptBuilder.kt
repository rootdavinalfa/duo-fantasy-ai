package com.personaforge.core.prompt

import com.personaforge.core.character.CharacterRules
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.character.ClassPresets
import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.chat.MessageRole
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.companion.Pronouns
import com.personaforge.core.inference.PromptPayload
import com.personaforge.core.story.StoryState

class PromptBuilder {
    fun chat(card: CompanionCard, sheet: CharacterSheet, state: StoryState, history: List<ChatMessage>, input: String): PromptPayload {
        val base = chat(card, history, input)
        val preset = ClassPresets.byId(sheet.classId)
        val rules = CharacterRules()
        val header = "[Scene: ${state.location} | Outfit: ${card.outfit} | Mood: ${card.mood} | " +
            "Affection: ${state.bond.affection}/100 | Trust: ${state.bond.trust}/100 | Tension: ${state.bond.tension}/100]"
        val sheetLine = "${sheet.name} · ${preset.name} · level ${rules.levelFor(sheet.xp)} · " +
            "HP ${sheet.hp}/${rules.maxHp(sheet, ClassPresets.all)} · AC ${rules.armorClass(sheet, ClassPresets.all)} · " +
            "XP ${sheet.xp} · Gold ${sheet.gold}"
        return base.copy(
            context = buildString {
                appendLine(header)
                appendLine("<sheet>")
                appendLine(sheetLine)
                appendLine("</sheet>")
                append(base.context)
            },
        )
    }

    fun chat(card: CompanionCard, history: List<ChatMessage>, input: String): PromptPayload {
        val system = "You are ${card.name}, ${card.archetype}. Stay in character. " +
            "Reply with 2–5 sentences of prose and dialogue. " +
            "Never write the player's actions or dialogue. Never output JSON, state, or rules."
        val pronouns = when (card.pronouns) {
            Pronouns.HE_HIM -> "he/him"
            Pronouns.SHE_HER -> "she/her"
            Pronouns.THEY_THEM -> "they/them"
        }
        val context = buildString {
            appendLine("<card>")
            appendLine("Name: ${card.name} ($pronouns, ${card.archetype})")
            appendLine("Scenario: ${card.scenario}")
            appendLine("Location: ${card.location}")
            appendLine("Outfit: ${card.outfit}")
            appendLine("Mood: ${card.mood}")
            appendLine("Guarded: ${card.voice.guarded}")
            appendLine("Open: ${card.voice.open}")
            appendLine("Example: ${card.exampleDialogue}")
            appendLine("</card>")
            appendLine("<history>")
            history.takeLast(12).forEach { message ->
                val prefix = when (message.role) {
                    MessageRole.YOU -> "You"
                    MessageRole.THEM -> card.name.substringBefore(' ')
                    MessageRole.SCENE -> "Scene"
                }
                appendLine("$prefix: ${message.text}")
            }
            append("</history>")
        }
        return PromptPayload(system = system, context = context, user = sanitize(input))
    }

    private fun sanitize(input: String): String =
        input.filter { it == '\n' || it == '\t' || !it.isISOControl() }.take(4000)
}
