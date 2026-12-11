package com.personaforge.app.ui

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.personaforge.app.chat.ChatScreen
import com.personaforge.app.chat.ChatState
import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.chat.MessageRole
import kotlin.test.Test

class ChatScreenTest {
    @Test
    fun chat_screen_renders_exchange() = runComposeUiTest {
        setContent {
            AppTheme {
                ChatScreen(
                    state = ChatState(
                        messages = listOf(
                            ChatMessage(turn = 1, role = MessageRole.YOU, text = "Hi"),
                            ChatMessage(turn = 1, role = MessageRole.THEM, text = "Hello"),
                        ),
                    ),
                    onSend = {},
                    onStop = {},
                )
            }
        }
        onNodeWithText("Hello").assertExists()
    }
}
