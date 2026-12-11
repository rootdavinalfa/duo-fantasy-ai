package com.personaforge.app.character

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personaforge.app.ui.AppColors
import com.personaforge.core.character.Ability
import com.personaforge.core.character.CharacterRules
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.character.ClassPreset
import com.personaforge.core.character.ClassPresets
import com.personaforge.core.character.Items

@Composable
fun CharacterScreen(
    state: CharacterState,
    onClass: (String) -> Unit,
    onField: (String?, String?, String?) -> Unit,
    onAbility: (Ability, Int) -> Unit,
    onUseItem: (String) -> Unit,
    onLongRest: () -> Unit,
    onBack: () -> Unit = {},
) {
    val sheet = state.sheet
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.ground)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Character sheet", style = MaterialTheme.typography.titleLarge, color = AppColors.text)
            TextButton(onClick = onBack) { Text("Close", color = AppColors.muted) }
        }

        if (sheet.hp <= 0) {
            Text("Downed — take a long rest before acting.", color = AppColors.negative)
        }

        OutlinedTextField(
            value = sheet.name,
            onValueChange = { onField(it, null, null) },
            label = { Text("Name") },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = sheet.race,
                onValueChange = { onField(null, it, null) },
                label = { Text("Race") },
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = sheet.background,
                onValueChange = { onField(null, null, it) },
                label = { Text("Background") },
                modifier = Modifier.weight(1f),
            )
        }

        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ClassPresets.all.forEach { preset ->
                TextButton(onClick = { onClass(preset.id) }) {
                    Text(if (sheet.classId == preset.id) "${preset.name} ✓" else preset.name)
                }
            }
        }

        Ability.entries.forEach { ability ->
            val score = sheet.abilities[ability] ?: 10
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(ability.name, color = AppColors.text)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { onAbility(ability, score - 1) }) { Text("−") }
                    Text(score.toString(), color = AppColors.text)
                    TextButton(onClick = { onAbility(ability, score + 1) }) { Text("+") }
                }
            }
        }

        DerivedStats(state)

        Text("${sheet.gold} gold", color = AppColors.accent)

        Text("Pack", color = AppColors.faint, style = MaterialTheme.typography.labelMedium)
        sheet.inventory.forEach { item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${item.id} × ${item.qty}", color = AppColors.text)
                if (Items.isConsumable(item.id)) {
                    OutlinedButton(onClick = { onUseItem(item.id) }) { Text("Use") }
                }
            }
        }

        if (sheet.inventory.isEmpty()) {
            Text("Pack is empty.", color = AppColors.muted)
        }

        Button(onClick = onLongRest) { Text("Long rest") }
    }
}

@Composable
private fun DerivedStats(state: CharacterState) {
    val preset: ClassPreset = state.classPreset
    val rules = CharacterRules()
    Text(
        "HP ${state.sheet.hp}/${state.maxHp} · AC ${state.armorClass} · speed ${state.speed} ft · " +
            "proficiency +${state.proficiency}",
        color = AppColors.muted,
    )
    Text(
        "Level ${rules.levelFor(state.sheet.xp)} · ${state.sheet.xp} XP",
        color = AppColors.faint,
        style = MaterialTheme.typography.labelMedium,
    )
    Text(
        "Saves: ${preset.saves.joinToString(", ") { it.name }}",
        color = AppColors.faint,
        style = MaterialTheme.typography.labelMedium,
    )
    Text(
        "Skills: ${preset.skills.joinToString(", ") { "${it.first} (${it.second.name})" }}",
        color = AppColors.faint,
        style = MaterialTheme.typography.labelMedium,
    )
}
