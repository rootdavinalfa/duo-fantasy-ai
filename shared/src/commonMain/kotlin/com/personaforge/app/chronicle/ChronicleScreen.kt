package com.personaforge.app.chronicle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
fun ChronicleScreen(
    state: ChronicleState,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onOpenCharacter: () -> Unit = {},
    onLongRest: () -> Unit = {},
) {
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val downed = state.sheet?.hp?.let { it <= 0 } == true

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) listState.animateScrollToItem(state.messages.lastIndex)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.ground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SceneRail(state.story, state.card, state.sheet, onOpenCharacter)

        if (state.story == null) {
            Text(
                "No active campaign yet. New campaign opens the setup wizard.",
                color = AppColors.muted,
            )
            return@Column
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(state.messages) { message -> ChronicleMessage(message) }
            if (state.streaming) {
                item {
                    Text(
                        text = "Waiting for ${state.card?.name ?: "the companion"}… " + state.streamingText,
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
            Text(state.error, color = AppColors.negative)
        }

        if (downed) {
            Text("Downed — take a long rest to continue.", color = AppColors.negative)
            Button(onClick = onLongRest) { Text("Long rest") }
        } else {
            if (state.chips.isNotEmpty()) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.chips.forEach { chip ->
                        SuggestionChip(onClick = { onSend(chip) }, label = { Text(chip) })
                    }
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("*What do you do?*") },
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
        }

        if (state.stats != null) {
            Text(
                "First token ${state.stats.firstTokenMs}ms · ${state.stats.tokens} tokens",
                color = AppColors.faint,
            )
        }
    }
}

@Composable
private fun ChronicleMessage(message: ChatMessage) {
    val background = when (message.role) {
        MessageRole.YOU -> AppColors.raised
        MessageRole.SCENE -> AppColors.surface
        MessageRole.THEM -> AppColors.active
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.role == MessageRole.YOU) Alignment.End else Alignment.Start,
    ) {
        val title = message.meta.title
        if (title != null) {
            Text(title, color = AppColors.faint, style = MaterialTheme.typography.labelMedium)
        }
        Text(
            text = message.text,
            color = AppColors.text,
            modifier = Modifier
                .background(background, RoundedCornerShape(cardRadius))
                .border(1.dp, AppColors.rule, RoundedCornerShape(cardRadius))
                .padding(12.dp),
        )
        val effects = message.meta.effects
        if (effects != null) {
            Text(effects, color = AppColors.faint, style = MaterialTheme.typography.labelSmall)
        }
    }
}
