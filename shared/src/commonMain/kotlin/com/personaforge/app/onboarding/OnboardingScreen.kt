package com.personaforge.app.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.personaforge.app.model.DownloadState
import com.personaforge.app.platform.rememberDocumentPicker
import com.personaforge.app.ui.AppColors
import com.personaforge.app.ui.cardRadius
import com.personaforge.core.model.ModelSpec
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(controller: OnboardingController, onProceed: () -> Unit = {}) {
    val state by controller.state.collectAsState()
    val picker = rememberDocumentPicker()
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.ground)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Choose your engine",
            color = AppColors.text,
            fontFamily = FontFamily.Serif,
            style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
        )
        Text(
            text = "Recommended for this device: ${state.tier.name.lowercase().replaceFirstChar { it.uppercase() }}",
            color = AppColors.faint,
        )

        when (state.step) {
            OnboardingStep.CHAT -> {
                Text("No model loaded. You can download one later in Engine.", color = AppColors.muted)
                Button(onClick = onProceed) { Text("Continue") }
            }
            OnboardingStep.READY -> {
                Text("Engine ready", color = AppColors.accent)
                val path = state.importedPath ?: state.selected?.fileName
                if (path != null) Text(path.toString(), color = AppColors.muted)
                Button(onClick = onProceed) { Text("Continue") }
            }
            OnboardingStep.DOWNLOADING -> {
                val progress = state.progress
                Text("Downloading ${state.selected?.name.orEmpty()}", color = AppColors.text)
                if (progress is DownloadState.Running && progress.total > 0) {
                    LinearProgressIndicator(
                        progress = { progress.downloaded.toFloat() / progress.total.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                        color = AppColors.accent,
                    )
                }
            }
            OnboardingStep.CHOOSE -> {
                state.models.forEach { spec ->
                    ModelCard(
                        spec = spec,
                        selected = state.selected?.id == spec.id,
                        onSelect = { controller.select(spec) },
                        onDownload = { controller.download(spec) },
                    )
                }
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            val file = picker.pick()
                            if (file != null) controller.importModel(file.name, file.bytes, file.sourcePath)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("Use my own .gguf") }
                TextButton(onClick = controller::skip) {
                    Text("Skip for now", color = AppColors.faint)
                }
            }
        }

        if (state.error != null) {
            Text(state.error!!, color = AppColors.negative)
        }
    }
}

@Composable
private fun ModelCard(
    spec: ModelSpec,
    selected: Boolean,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected) AppColors.active else AppColors.raised, RoundedCornerShape(cardRadius))
            .border(1.dp, if (selected) AppColors.accent else AppColors.rule, RoundedCornerShape(cardRadius))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(spec.name, color = AppColors.text)
            Text("${spec.params} · ${spec.quant}", color = AppColors.faint)
        }
        Text(
            "${spec.sizeBytes / 1_000_000_000L} GB · ${spec.licenseName}",
            color = AppColors.muted,
        )
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onSelect) { Text(if (selected) "Selected" else "Select") }
            Button(
                onClick = onDownload,
                colors = ButtonDefaults.buttonColors(containerColor = AppColors.accent),
            ) { Text("Download") }
        }
    }
}
