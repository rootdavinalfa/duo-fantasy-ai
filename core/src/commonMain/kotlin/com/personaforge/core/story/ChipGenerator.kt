package com.personaforge.core.story

import com.personaforge.core.companion.CompanionCard

/** Prototype `app.js:557-571`: the two suggested player actions. */
object ChipGenerator {
    private val freeChips = listOf("*Ask what comes next*", "*Look around*", "*Take a breath*")

    fun forStory(state: StoryState, card: CompanionCard): List<String> {
        if (state.status == StoryStatus.COMPLETED) return freeChips
        val quest = state.board.quests.getOrNull(state.questIndex) ?: return emptyList()
        val step = state.steps.getOrNull(state.questIndex) ?: QuestStep.FIND
        val action = if (step == QuestStep.USE) {
            if (state.location == quest.useLocation) {
                "*Use ${withArticle(quest.keyItem.name)} at ${quest.useLocation}*"
            } else {
                "*Travel to ${quest.useLocation}*"
            }
        } else {
            if (state.location == quest.findLocation) {
                "*Search ${quest.findLocation} for ${withArticle(quest.keyItem.name)}*"
            } else {
                "*Travel to ${quest.findLocation}*"
            }
        }
        val shortName = card.name.trim().split(Regex("""\s+""")).firstOrNull().orEmpty()
        return listOf(action, "*Ask $shortName about ${quest.title}*")
    }

    private fun withArticle(name: String): String =
        if (name.startsWith("the ", ignoreCase = true)) name else "the $name"
}
