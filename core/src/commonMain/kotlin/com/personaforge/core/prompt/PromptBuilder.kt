package com.personaforge.core.prompt

import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.chat.MessageRole
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.companion.Pronouns
import com.personaforge.core.inference.PromptPayload

class PromptBuilder {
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
