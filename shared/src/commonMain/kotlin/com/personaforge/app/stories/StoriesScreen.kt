package com.personaforge.app.stories

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import com.personaforge.core.story.StoryStatus

@Composable
fun StoriesScreen(
    state: StoriesState,
    onResume: (String) -> Unit,
    onSwitch: (String) -> Unit,
    onRestart: (String) -> Unit,
    onNewCampaign: () -> Unit,
    onBack: () -> Unit = {},
) {
    var confirming by remember { mutableStateOf<String?>(null) }
    val activeId = state.activeStoryId ?: state.stories.firstOrNull()?.id
    val active = activeId?.let { state.snapshots[it] }
    val activeSummary = state.stories.firstOrNull { it.id == activeId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.ground)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Stories", style = MaterialTheme.typography.titleLarge, color = AppColors.text)
            TextButton(onClick = onBack) { Text("Close", color = AppColors.muted) }
        }

        if (active != null && activeSummary != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AppColors.surface, RoundedCornerShape(cardRadius))
                    .border(1.dp, AppColors.rule, RoundedCornerShape(cardRadius))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(activeSummary.title, style = MaterialTheme.typography.titleMedium, color = AppColors.text)
                Text(activeSummary.companionName, color = AppColors.muted)
                Text(
                    if (active.state.status == StoryStatus.COMPLETED) {
                        "Complete — free play. The world is yours to wander."
                    } else {
                        "Quest ${active.state.questIndex + 1} of ${active.state.board.quests.size} · ${active.state.location}"
                    },
                    color = AppColors.faint,
                )
                active.state.board.quests.forEachIndexed { index, quest ->
                    val acquired = quest.keyItem.id in active.state.acquiredKeyItems
                    Text(
                        "${if (acquired) "✓" else "○"} ${index + 1}. ${quest.title} — ${quest.keyItem.name}",
                        color = if (index == active.state.questIndex) AppColors.accent else AppColors.muted,
                    )
                    Text(
                        "Find at ${quest.findLocation}; use at ${quest.useLocation}",
                        color = AppColors.faint,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
        } else {
            Text("No stories yet.", color = AppColors.muted)
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onNewCampaign) { Text("New campaign") }
            if (activeId != null) {
                Button(onClick = { onResume(activeId) }) { Text("Resume") }
                TextButton(onClick = { confirming = activeId }) { Text("Restart", color = AppColors.negative) }
            }
        }

        Text("All stories", color = AppColors.faint, style = MaterialTheme.typography.labelMedium)
        state.stories.forEach { summary ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(summary.title, color = AppColors.text)
                    Text(
                        "${summary.companionName} · ${summary.questIndex + 1}/${summary.questCount} · ${summary.status.name.lowercase()}",
                        color = AppColors.faint,
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
                Row {
                    TextButton(onClick = { onResume(summary.id) }) { Text("Resume") }
                    TextButton(onClick = { onSwitch(summary.id) }) { Text("Switch") }
                    TextButton(onClick = { confirming = summary.id }) {
                        Text("Restart", color = AppColors.negative)
                    }
                }
            }
        }
    }

    val restartTitle = confirming?.let { id -> state.stories.firstOrNull { it.id == id }?.title }
    if (confirming != null) {
        AlertDialog(
            onDismissRequest = { confirming = null },
            title = { Text("Restart ${restartTitle ?: "campaign"}?") },
            text = {
                Text(
                    "This resets that story's quests, key items, choices and flags, chat, location and companion bond. " +
                        "Your character, level, gold and pack persist.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val id = confirming
                        confirming = null
                        if (id != null) onRestart(id)
                    },
                ) { Text("Restart", color = AppColors.negative) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = null }) { Text("Cancel") }
            },
        )
    }
}
