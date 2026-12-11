package com.personaforge.core.story

import com.personaforge.core.character.Ability
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.companion.Bond
import kotlinx.serialization.Serializable

@Serializable
data class KeyItem(
    val id: String,
    val name: String,
    val description: String,
    val location: String,
)

@Serializable
data class Reward(val xp: Int, val gold: Int)

@Serializable
data class Quest(
    val id: String,
    val title: String,
    val description: String,
    val findLocation: String,
    val keyItem: KeyItem,
    val useLocation: String,
    val ability: Ability,
    val dc: Int,
    val damage: Int,
    val reward: Reward,
    val findSuccess: String,
    val findFail: String,
    val useSuccess: String,
)

@Serializable
data class Storyboard(
    val title: String,
    val premise: String,
    val goal: String,
    val setting: String,
    val quests: List<Quest>,
)

@Serializable
enum class QuestStatus { PENDING, ACTIVE, COMPLETE }

@Serializable
enum class QuestStep { FIND, USE, DONE }

@Serializable
enum class StoryStatus { ACTIVE, COMPLETED }

@Serializable
enum class StoryboardSource { PREBUILT, CUSTOM_PACK, IMPORTED, LLM, LLM_FALLBACK }

@Serializable
data class StoryState(
    val id: String,
    val board: Storyboard,
    val companionId: String,
    val questIndex: Int,
    val questStatuses: List<QuestStatus>,
    val steps: List<QuestStep>,
    val acquiredKeyItems: Set<String>,
    val location: String,
    val startLocation: String,
    val bond: Bond,
    val status: StoryStatus,
    val completedAt: Long?,
    val flags: Map<String, String>,
    val summary: String,
    val summaryThroughTurn: Int,
    val source: StoryboardSource,
)

@Serializable
data class StorySnapshot(val state: StoryState, val messages: List<ChatMessage>)

data class StorySummary(
    val id: String,
    val title: String,
    val companionName: String,
    val status: StoryStatus,
    val questIndex: Int,
    val questCount: Int,
    val updatedAt: Long,
)

sealed interface TurnResult {
    data class Progress(
        val state: StoryState,
        val sheet: CharacterSheet,
        val scene: ChatMessage,
    ) : TurnResult

    data object NoProgress : TurnResult
}
