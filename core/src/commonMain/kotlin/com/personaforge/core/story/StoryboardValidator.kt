package com.personaforge.core.story

data class ValidationError(val code: Code, val message: String) {
    enum class Code {
        BLANK_TITLE,
        BLANK_PREMISE,
        BLANK_GOAL,
        NO_QUESTS,
        TOO_MANY_QUESTS,
        BLANK_FIND_LOCATION,
        BLANK_USE_LOCATION,
        BLANK_KEY_ITEM,
        DUPLICATE_QUEST_ID,
        DUPLICATE_KEY_ITEM,
        DC_OUT_OF_RANGE,
        NEGATIVE_DAMAGE,
        INVALID_REWARD,
    }
}

object StoryboardValidator {
    private const val MIN_DC = 6
    private const val MAX_DC = 24
    private const val MAX_QUESTS = 4

    fun validate(board: Storyboard): List<ValidationError> = buildList {
        if (board.title.isBlank()) add(ValidationError(ValidationError.Code.BLANK_TITLE, "Storyboard needs a title."))
        if (board.premise.isBlank()) add(ValidationError(ValidationError.Code.BLANK_PREMISE, "Storyboard needs a premise."))
        if (board.goal.isBlank()) add(ValidationError(ValidationError.Code.BLANK_GOAL, "Storyboard needs a goal."))
        if (board.quests.isEmpty()) add(ValidationError(ValidationError.Code.NO_QUESTS, "Storyboard needs at least one quest."))
        if (board.quests.size > MAX_QUESTS) {
            add(ValidationError(ValidationError.Code.TOO_MANY_QUESTS, "A storyboard can contain at most 4 quests."))
        }

        val questIds = mutableSetOf<String>()
        val keyItemNames = mutableSetOf<String>()
        board.quests.forEachIndexed { index, quest ->
            val label = "Quest ${index + 1}"
            if (quest.findLocation.isBlank()) {
                add(ValidationError(ValidationError.Code.BLANK_FIND_LOCATION, "$label has no find location."))
            }
            if (quest.useLocation.isBlank()) {
                add(ValidationError(ValidationError.Code.BLANK_USE_LOCATION, "$label has no use location."))
            }
            if (quest.keyItem.name.isBlank()) {
                add(ValidationError(ValidationError.Code.BLANK_KEY_ITEM, "$label has no key item."))
            }
            if (quest.dc !in MIN_DC..MAX_DC) {
                add(ValidationError(ValidationError.Code.DC_OUT_OF_RANGE, "$label needs a DC between $MIN_DC and $MAX_DC."))
            }
            if (quest.damage < 0) {
                add(ValidationError(ValidationError.Code.NEGATIVE_DAMAGE, "$label has negative damage."))
            }
            if (quest.reward.xp < 1 || quest.reward.gold < 0) {
                add(ValidationError(ValidationError.Code.INVALID_REWARD, "$label needs at least 1 XP and 0 gold."))
            }
            if (!questIds.add(quest.id)) {
                add(ValidationError(ValidationError.Code.DUPLICATE_QUEST_ID, "$label repeats quest id '${quest.id}'."))
            }
            val keyName = quest.keyItem.name.trim().lowercase()
            if (keyName.isNotBlank() && !keyItemNames.add(keyName)) {
                add(ValidationError(ValidationError.Code.DUPLICATE_KEY_ITEM, "$label repeats key item '${quest.keyItem.name}'."))
            }
        }
    }
}
