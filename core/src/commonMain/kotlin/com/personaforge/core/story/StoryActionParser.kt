package com.personaforge.core.story

enum class StoryAction { TRAVEL, SEARCH, USE, OTHER }

/** Prototype `app.js:581-587`. */
fun parseStoryAction(text: String): StoryAction {
    val lower = text.lowercase()
    return when {
        Regex("""\b(use|give|offer|place|insert|open|deliver|return with)\b""").containsMatchIn(lower) -> StoryAction.USE
        Regex("""\b(search|look for|look around|find|take|grab|steal|claim|retrieve|dig)\b""").containsMatchIn(lower) ->
            StoryAction.SEARCH
        Regex("""\b(travel|go to|head to|walk to|ride to|enter|return to|make for|arrive at)\b""").containsMatchIn(lower) ->
            StoryAction.TRAVEL
        else -> StoryAction.OTHER
    }
}

/** Prototype `app.js:573-579`. */
fun targetLocationIn(text: String, state: StoryState): String? {
    val quest = state.board.quests.getOrNull(state.questIndex) ?: return null
    val locations = listOf(quest.findLocation, quest.useLocation, state.startLocation) +
        state.board.quests.map { it.keyItem.location }
    val lower = text.lowercase()
    return locations.firstOrNull { it.isNotBlank() && lower.contains(it.lowercase()) }
}
