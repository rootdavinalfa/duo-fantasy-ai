package com.personaforge.core.chat

import kotlinx.serialization.Serializable

@Serializable
enum class MessageRole { YOU, THEM, SCENE }

@Serializable
enum class ReplyTone { GUARDED, OPEN }

@Serializable
data class MessageMeta(
    val title: String? = null,
    val check: String? = null,
    val effects: String? = null,
    val roll: Int? = null,
    val tone: ReplyTone? = null,
    val delta: com.personaforge.core.companion.Bond? = null,
)

@Serializable
data class ChatMessage(
    val turn: Int,
    val role: MessageRole,
    val text: String,
    val meta: MessageMeta = MessageMeta(),
)
