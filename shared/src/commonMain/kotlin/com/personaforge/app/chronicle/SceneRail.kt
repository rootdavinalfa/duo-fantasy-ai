package com.personaforge.app.chronicle

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personaforge.app.ui.AppColors
import com.personaforge.app.ui.cardRadius
import com.personaforge.core.character.CharacterRules
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.character.ClassPresets
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.story.StoryState

@Composable
fun SceneRail(
    story: StoryState?,
    card: CompanionCard?,
    sheet: CharacterSheet?,
    onOpenCharacter: () -> Unit = {},
) {
    val rules = CharacterRules()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(AppColors.surface, RoundedCornerShape(cardRadius))
            .border(1.dp, AppColors.rule, RoundedCornerShape(cardRadius))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                card?.let { "${it.sigil}  ${it.name}" } ?: "No companion",
                color = AppColors.muted,
                style = MaterialTheme.typography.labelLarge,
            )
            if (sheet != null) {
                TextButton(onClick = onOpenCharacter) { Text("Sheet", color = AppColors.accent) }
            }
        }
        Text(
            story?.board?.title ?: "No active campaign",
            style = MaterialTheme.typography.titleLarge,
            color = AppColors.text,
        )
        if (story != null) {
            Text(
                "${story.location} · quest ${story.questIndex.coerceAtLeast(0) + 1} of ${story.board.quests.size}",
                color = AppColors.faint,
            )
            Text(
                "Affection ${story.bond.affection}/100 · Trust ${story.bond.trust}/100 · Tension ${story.bond.tension}/100",
                color = AppColors.muted,
                style = MaterialTheme.typography.labelMedium,
            )
        }
        if (sheet != null) {
            Text(
                "HP ${sheet.hp}/${rules.maxHp(sheet, ClassPresets.all)} · AC ${rules.armorClass(sheet, ClassPresets.all)} · " +
                    "level ${rules.levelFor(sheet.xp)} · ${sheet.gold} gold",
                color = AppColors.muted,
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}
