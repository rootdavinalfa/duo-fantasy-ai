package com.personaforge.app.setup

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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personaforge.app.platform.rememberDocumentPicker
import com.personaforge.app.ui.AppColors
import com.personaforge.core.character.Ability
import com.personaforge.core.character.CharacterRules
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.character.ClassPreset
import com.personaforge.core.character.ClassPresets
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.setup.SetupSource
import com.personaforge.core.setup.SetupState
import com.personaforge.core.setup.SetupStep
import com.personaforge.core.setup.SetupWizard
import com.personaforge.core.seed.SeedCatalog
import kotlinx.coroutines.launch
import okio.FileSystem
import okio.Path.Companion.toPath

@Composable
fun SetupScreen(
    controller: SetupController,
    onStarted: (String) -> Unit,
    onCancel: () -> Unit = {},
) {
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    val picker = rememberDocumentPicker()
    var actionError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { controller.prefill() }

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
            Text("New campaign", style = MaterialTheme.typography.titleLarge, color = AppColors.text)
            TextButton(onClick = onCancel) { Text("Cancel", color = AppColors.muted) }
        }
        Text(
            "Step ${state.step.ordinal + 1} of 4",
            color = AppColors.faint,
            style = MaterialTheme.typography.labelMedium,
        )

        when (state.step) {
            SetupStep.STORY -> StoryStep(
                controller = controller,
                state = state,
                onImport = {
                    scope.launch {
                        val file = picker.pick() ?: return@launch
                        val text = file.sourcePath
                            ?.let { runCatching { FileSystem.SYSTEM.read(it.toPath()) { readUtf8() } }.getOrNull() }
                            ?: file.bytes.decodeToString()
                        controller.importJson(text)
                    }
                },
            )
            SetupStep.CHARACTER -> CharacterStep(state.character, controller::setCharacter)
            SetupStep.COMPANION -> CompanionStep(controller.companions, state.companionId, controller::chooseCompanion)
            SetupStep.BEGIN -> BeginStep(controller, state)
        }

        val error = actionError ?: state.error
        if (error != null) Text(error, color = AppColors.negative)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.step != SetupStep.STORY) {
                OutlinedButton(onClick = controller::back) { Text("Back") }
            }
            if (state.step != SetupStep.BEGIN) {
                Button(onClick = { actionError = null; controller.next() }) { Text("Next") }
            } else {
                Button(
                    onClick = {
                        actionError = null
                        scope.launch {
                            when (val result = controller.start()) {
                                is SetupStartResult.Started -> onStarted(result.storyId)
                                is SetupStartResult.Failed -> actionError = result.message
                                SetupStartResult.Generating -> Unit
                            }
                        }
                    },
                ) { Text("Start campaign") }
            }
        }
    }
}

@Composable
private fun StoryStep(controller: SetupController, state: SetupState, onImport: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Prebuilt stories", color = AppColors.faint, style = MaterialTheme.typography.labelMedium)
        controller.wizard.templates.forEach { template ->
            val selected = state.source == SetupSource.PREBUILT && state.templateId == template.id
            OutlinedButton(
                onClick = { controller.chooseTemplate(template.id) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (selected) "${template.title} ✓" else template.title)
            }
        }

        Text("Or write your own", color = AppColors.faint, style = MaterialTheme.typography.labelMedium)
        val updateCustom = { title: String, premise: String, goal: String, setting: String ->
            controller.setCustom(title, premise, goal, setting)
        }
        OutlinedTextField(
            value = state.customTitle,
            onValueChange = { updateCustom(it, state.customPremise, state.customGoal, state.customSetting) },
            label = { Text("Title") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.customPremise,
            onValueChange = { updateCustom(state.customTitle, it, state.customGoal, state.customSetting) },
            label = { Text("Premise") },
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.customGoal,
            onValueChange = { updateCustom(state.customTitle, state.customPremise, it, state.customSetting) },
            label = { Text("Goal") },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            SeedCatalog.packs.forEach { pack ->
                val selected = state.source == SetupSource.CUSTOM && state.customSetting == pack.id
                TextButton(
                    onClick = { updateCustom(state.customTitle, state.customPremise, state.customGoal, pack.id) },
                ) { Text(if (selected) "${pack.name} ✓" else pack.name) }
            }
        }

        OutlinedButton(onClick = onImport) { Text("Import storyboard JSON") }
    }
}

@Composable
private fun CharacterStep(sheet: CharacterSheet, onSet: (CharacterSheet) -> Unit) {
    val rules = CharacterRules()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Character", color = AppColors.faint, style = MaterialTheme.typography.labelMedium)
        OutlinedTextField(
            value = sheet.name,
            onValueChange = { onSet(sheet.copy(name = it)) },
            label = { Text("Name") },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ClassPresets.all.forEach { preset ->
                TextButton(onClick = { onSet(sheetFor(preset)) }) {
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
                    TextButton(
                        onClick = {
                            onSet(sheet.copy(abilities = sheet.abilities + (ability to (score - 1).coerceAtLeast(3))))
                        },
                    ) { Text("−") }
                    Text(score.toString(), color = AppColors.text)
                    TextButton(
                        onClick = {
                            onSet(sheet.copy(abilities = sheet.abilities + (ability to (score + 1).coerceAtMost(18))))
                        },
                    ) { Text("+") }
                }
            }
        }
        Text(
            "HP ${sheet.hp}/${rules.maxHp(sheet, ClassPresets.all)} · AC ${rules.armorClass(sheet, ClassPresets.all)} · " +
                "proficiency ${rules.proficiencyFor(rules.levelFor(sheet.xp))}",
            color = AppColors.muted,
        )
    }
}

@Composable
private fun CompanionStep(companions: List<CompanionCard>, selected: String?, onChoose: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Companion", color = AppColors.faint, style = MaterialTheme.typography.labelMedium)
        companions.forEach { card ->
            OutlinedButton(
                onClick = { onChoose(card.id) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (selected == card.id) "${card.name} · ${card.archetype} ✓" else "${card.name} · ${card.archetype}")
            }
        }
    }
}

@Composable
private fun BeginStep(controller: SetupController, state: SetupState) {
    val title = when (state.source) {
        SetupSource.PREBUILT -> controller.wizard.templates.firstOrNull { it.id == state.templateId }?.title
        SetupSource.CUSTOM -> state.customTitle
        SetupSource.IMPORTED -> state.importedBoard?.title
    } ?: "Untitled story"
    val companion = controller.wizard.companions.firstOrNull { it.id == state.companionId }
    val className = ClassPresets.byId(state.character.classId).name
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Review", color = AppColors.faint, style = MaterialTheme.typography.labelMedium)
        Text(title, style = MaterialTheme.typography.titleMedium, color = AppColors.text)
        Text("${state.character.name} · $className", color = AppColors.muted)
        Text("Companion: ${companion?.name ?: "—"}", color = AppColors.muted)
        Text("Tone: ${controller.toneLine}", color = AppColors.faint)
        Text("Progress is saved per story.", color = AppColors.faint)
    }
}

private fun sheetFor(preset: ClassPreset): CharacterSheet {
    val base = CharacterSheet(
        name = "Rowan Vale",
        classId = preset.id,
        race = "Human",
        background = "Soldier",
        abilities = preset.abilities,
        xp = 0,
        gold = 0,
        hp = 0,
        inventory = preset.kit,
    )
    return base.copy(hp = CharacterRules().maxHp(base, ClassPresets.all))
}
