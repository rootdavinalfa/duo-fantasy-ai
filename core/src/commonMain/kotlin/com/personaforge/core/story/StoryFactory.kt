package com.personaforge.core.story

import com.personaforge.core.companion.CompanionCard

object StoryFactory {
    fun create(
        id: String,
        board: Storyboard,
        companion: CompanionCard,
        source: StoryboardSource,
        startLocation: String,
    ): StoryState {
        require(board.quests.isNotEmpty()) { "Storyboard needs at least one quest" }
        return StoryState(
            id = id,
            board = board,
            companionId = companion.id,
            questIndex = 0,
            questStatuses = List(board.quests.size) { index ->
                if (index == 0) QuestStatus.ACTIVE else QuestStatus.PENDING
            },
            steps = List(board.quests.size) { QuestStep.FIND },
            acquiredKeyItems = emptySet(),
            location = startLocation,
            startLocation = startLocation,
            bond = companion.startingBond,
            status = StoryStatus.ACTIVE,
            completedAt = null,
            flags = emptyMap(),
            summary = "",
            summaryThroughTurn = 0,
            source = source,
        )
    }

    fun restart(state: StoryState, companion: CompanionCard): StoryState =
        create(state.id, state.board, companion, state.source, state.startLocation)
}
