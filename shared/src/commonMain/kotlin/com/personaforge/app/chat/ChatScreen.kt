package com.personaforge.app.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personaforge.app.ui.AppColors
import com.personaforge.app.ui.cardRadius
import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.chat.MessageRole

@Composable
fun ChatScreen(
    state: ChatState,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onOpenEngine: () -> Unit = {},
    modelMissing: Boolean = false,
) {
    var input by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.ground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Story", style = MaterialTheme.typography.titleMedium, color = AppColors.text)
            TextButton(onClick = onOpenEngine) { Text("Engine", color = AppColors.accent) }
        }

        if (modelMissing) {
            Text("No model loaded. Open Engine to download or import one.", color = AppColors.negative)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.messages) { message -> MessageBubble(message) }
            if (state.streaming) {
                item {
                    Text(
                        text = state.streamingText.ifEmpty { "…" },
                        color = AppColors.muted,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(AppColors.raised, RoundedCornerShape(cardRadius))
                            .padding(12.dp),
                    )
                }
            }
        }

        if (state.error != null) {
            Text(state.error!!, color = AppColors.negative)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("*Say something*") },
                singleLine = false,
            )
            if (state.streaming) {
                Button(onClick = onStop) { Text("Stop") }
            } else {
                Button(
                    onClick = {
                        val text = input.trim()
                        if (text.isNotEmpty()) {
                            onSend(text)
                            input = ""
                        }
                    },
                ) { Text("Send") }
            }
        }

        if (state.stats != null) {
            Text(
                "First token ${state.stats!!.firstTokenMs}ms · ${state.stats!!.tokens} tokens",
                color = AppColors.faint,
            )
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    val alignment = if (message.role == MessageRole.YOU) Alignment.End else Alignment.Start
    val background = if (message.role == MessageRole.SCENE) AppColors.surface else AppColors.raised
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment,
    ) {
        Text(
            text = message.text,
            color = AppColors.text,
            modifier = Modifier
                .background(background, RoundedCornerShape(cardRadius))
                .border(1.dp, AppColors.rule, RoundedCornerShape(cardRadius))
                .padding(12.dp),
        )
    }
}
