package com.personaforge.app.companions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.personaforge.app.ui.AppColors
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.companion.Pronouns

@Composable
fun CompanionDialog(
    card: CompanionCard,
    onClose: () -> Unit,
    onUse: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("${card.sigil}  ${card.name}", color = AppColors.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("${card.archetype} · ${card.pronouns.wireName()}", color = AppColors.muted)
                Text(card.scenario, color = AppColors.text)
                Text("Location: ${card.location} · ${card.outfit} · ${card.mood}", color = AppColors.faint)
                Text("Guarded: ${card.voice.guarded}", color = AppColors.muted)
                Text("Open: ${card.voice.open}", color = AppColors.muted)
                Text(
                    "Bond ${card.startingBond.affection}/${card.startingBond.trust}/${card.startingBond.tension}",
                    color = AppColors.faint,
                )
            }
        },
        confirmButton = {
            if (onUse != null) {
                TextButton(onClick = onUse) { Text("Use in campaign", color = AppColors.accent) }
            } else {
                TextButton(onClick = onClose) { Text("Close") }
            }
        },
        dismissButton = if (onUse != null) {
            { TextButton(onClick = onClose) { Text("Close") } }
        } else {
            null
        },
    )
}

private fun Pronouns.wireName(): String = when (this) {
    Pronouns.HE_HIM -> "he/him"
    Pronouns.SHE_HER -> "she/her"
    Pronouns.THEY_THEM -> "they/them"
}
