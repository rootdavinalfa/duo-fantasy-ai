package com.personaforge.app.chronicle

import com.personaforge.app.chat.EngineStats
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.story.StoryState

data class ChronicleState(
    val story: StoryState? = null,
    val sheet: CharacterSheet? = null,
    val card: CompanionCard? = null,
    val messages: List<ChatMessage> = emptyList(),
    val chips: List<String> = emptyList(),
    val streaming: Boolean = false,
    val streamingText: String = "",
    val error: String? = null,
    val stats: EngineStats? = null,
)
