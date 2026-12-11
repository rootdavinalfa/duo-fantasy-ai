package com.personaforge.app.chat

import com.personaforge.core.chat.ChatMessage

data class EngineStats(
    val firstTokenMs: Long,
    val tokens: Int,
    val elapsedMs: Long,
)

data class ChatState(
    val messages: List<ChatMessage> = emptyList(),
    val streaming: Boolean = false,
    val streamingText: String = "",
    val error: String? = null,
    val stats: EngineStats? = null,
)
