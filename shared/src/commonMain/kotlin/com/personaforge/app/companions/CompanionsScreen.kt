package com.personaforge.app.companions

import androidx.compose.foundation.background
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.personaforge.app.platform.PickedFile
import com.personaforge.app.platform.rememberDocumentPicker
import com.personaforge.app.ui.AppColors
import com.personaforge.core.companion.Bond
import com.personaforge.core.companion.Pronouns
import kotlinx.coroutines.launch
import okio.FileSystem
import okio.Path.Companion.toPath

@Composable
fun CompanionsScreen(controller: CompanionsController, onBack: () -> Unit = {}) {
    val state by controller.state.collectAsState()
    val scope = rememberCoroutineScope()
    val picker = rememberDocumentPicker()
    val clipboard = LocalClipboardManager.current
    var error by remember { mutableStateOf<String?>(null) }

    var name by remember { mutableStateOf("") }
    var pronouns by remember { mutableStateOf(Pronouns.THEY_THEM) }
    var archetype by remember { mutableStateOf("") }
    var sigil by remember { mutableStateOf("") }
    var scenario by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var outfit by remember { mutableStateOf("") }
    var mood by remember { mutableStateOf("") }
    var welcome by remember { mutableStateOf("") }
    var guarded by remember { mutableStateOf("") }
    var open by remember { mutableStateOf("") }
    var exampleDialogue by remember { mutableStateOf("") }
    var affection by remember { mutableStateOf("40") }
    var trust by remember { mutableStateOf("35") }
    var tension by remember { mutableStateOf("20") }

    LaunchedEffect(Unit) { controller.load() }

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
            Text("Companions", style = MaterialTheme.typography.titleLarge, color = AppColors.text)
            TextButton(onClick = onBack) { Text("Close", color = AppColors.muted) }
        }

        Text("Roster", color = AppColors.faint, style = MaterialTheme.typography.labelMedium)
        state.companions.forEach { card ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(onClick = { controller.select(card.id) }) {
                    Text("${card.name} · ${card.archetype}${if (card.custom) " · custom" else ""}")
                }
                if (card.custom) {
                    TextButton(
                        onClick = {
                            val json = controller.exportJson(card.id)
                            if (json != null) clipboard.setText(AnnotatedString(json))
                        },
                    ) { Text("Export JSON") }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val file = picker.pick() ?: return@launch
                        controller.importJson(file.text()).let { error = it.message() }
                    }
                },
            ) { Text("Import JSON") }
            OutlinedButton(
                onClick = {
                    scope.launch {
                        val file = picker.pick() ?: return@launch
                        controller.importPng(file.bytes()).let { error = it.message() }
                    }
                },
            ) { Text("Import PNG") }
        }

        val errorText = error ?: state.error
        if (errorText != null) Text(errorText, color = AppColors.negative)

        Text("Create a companion", color = AppColors.faint, style = MaterialTheme.typography.labelMedium)
        OutlinedTextField(name, { name = it }, label = { Text("Name") }, modifier = Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Pronouns.entries.forEach { option ->
                TextButton(onClick = { pronouns = option }) {
                    Text(if (pronouns == option) "${option.wireName()} ✓" else option.wireName())
                }
            }
        }
        OutlinedTextField(archetype, { archetype = it }, label = { Text("Archetype") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(sigil, { sigil = it }, label = { Text("Sigil") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(scenario, { scenario = it }, label = { Text("Scenario") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(location, { location = it }, label = { Text("Location") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(outfit, { outfit = it }, label = { Text("Outfit") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(mood, { mood = it }, label = { Text("Mood") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(welcome, { welcome = it }, label = { Text("Welcome line") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(guarded, { guarded = it }, label = { Text("Guarded line") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(open, { open = it }, label = { Text("Open line") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            value = exampleDialogue,
            onValueChange = { exampleDialogue = it },
            label = { Text("Example dialogue") },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(affection, { affection = it }, label = { Text("Affection") }, modifier = Modifier.weight(1f))
            OutlinedTextField(trust, { trust = it }, label = { Text("Trust") }, modifier = Modifier.weight(1f))
            OutlinedTextField(tension, { tension = it }, label = { Text("Tension") }, modifier = Modifier.weight(1f))
        }
        Button(
            onClick = {
                val result = controller.create(
                    name = name,
                    pronouns = pronouns,
                    archetype = archetype,
                    sigil = sigil,
                    scenario = scenario,
                    location = location,
                    outfit = outfit,
                    mood = mood,
                    welcome = welcome,
                    guarded = guarded,
                    open = open,
                    exampleDialogue = exampleDialogue,
                    startingBond = Bond(
                        affection = affection.toIntOrNull() ?: 40,
                        trust = trust.toIntOrNull() ?: 35,
                        tension = tension.toIntOrNull() ?: 20,
                    ),
                )
                error = result.message()
                if (result is CompanionCreateResult.Created) {
                    name = ""
                    archetype = ""
                    sigil = ""
                    scenario = ""
                    location = ""
                    outfit = ""
                    mood = ""
                    welcome = ""
                    guarded = ""
                    open = ""
                    exampleDialogue = ""
                }
            },
        ) { Text("Create companion") }
    }

    val selected = state.companions.firstOrNull { it.id == state.selectedId }
    if (selected != null) {
        CompanionDialog(card = selected, onClose = { controller.select(null) })
    }
}

private fun CompanionCreateResult.message(): String? = when (this) {
    is CompanionCreateResult.Created -> null
    CompanionCreateResult.UpgradeRequired -> "Card import/export is a Pro feature."
    is CompanionCreateResult.Invalid -> when (reason) {
        CompanionError.NAME_REQUIRED -> "A companion needs a name."
        CompanionError.INVALID_CARD -> "That card could not be read."
    }
}

private suspend fun PickedFile.text(): String {
    val direct = bytes.takeIf { it.isNotEmpty() }?.decodeToString()
    if (direct != null) return direct
    val path = sourcePath ?: return ""
    return runCatching { FileSystem.SYSTEM.read(path.toPath()) { readUtf8() } }.getOrDefault("")
}

private suspend fun PickedFile.bytes(): ByteArray {
    if (bytes.isNotEmpty()) return bytes
    val path = sourcePath ?: return ByteArray(0)
    return runCatching { FileSystem.SYSTEM.read(path.toPath()) { readByteArray() } }.getOrDefault(ByteArray(0))
}

private fun Pronouns.wireName(): String = when (this) {
    Pronouns.HE_HIM -> "he/him"
    Pronouns.SHE_HER -> "she/her"
    Pronouns.THEY_THEM -> "they/them"
}
