package com.personaforge.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.personaforge.app.chat.ChatScreen
import com.personaforge.app.engine.EngineController
import com.personaforge.app.engine.EngineScreen
import com.personaforge.app.model.InstalledModel
import com.personaforge.app.onboarding.OnboardingController
import com.personaforge.app.onboarding.OnboardingScreen
import com.personaforge.app.platform.PlatformContext
import com.personaforge.app.platform.totalRamGb
import com.personaforge.app.ui.AppTheme
import com.personaforge.core.AppConfig
import com.personaforge.core.companion.Bond
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.companion.CompanionVoice
import com.personaforge.core.companion.ContentRating
import com.personaforge.core.companion.Pronouns
import okio.Path.Companion.toPath

private enum class AppScreen { ONBOARDING, CHAT, ENGINE }

@Composable
fun App(
    config: AppConfig,
    platform: PlatformContext,
    deps: AppDependencies = rememberDeps(config, platform),
) {
    AppTheme {
        val onboarding = remember(deps) {
            OnboardingController(
                totalRamGb = totalRamGb(platform),
                manager = deps.modelManager,
                dirs = deps.dirs,
                scope = deps.scope,
            )
        }
        val chat = remember(deps) { deps.chatController(phaseOneCompanion) }
        val engine = remember(deps) {
            EngineController(deps.engine, deps.modelManager, deps.settings, deps.scope)
        }
        val chatState by chat.state.collectAsState()
        val engineState by engine.state.collectAsState()
        var screen by remember { mutableStateOf(AppScreen.ONBOARDING) }
        var models by remember { mutableStateOf<List<InstalledModel>>(emptyList()) }

        LaunchedEffect(screen) {
            models = deps.modelManager.installed()
        }

        when (screen) {
            AppScreen.ONBOARDING -> OnboardingScreen(onboarding) { screen = AppScreen.CHAT }
            AppScreen.CHAT -> ChatScreen(
                state = chatState,
                onSend = chat::send,
                onStop = chat::stop,
                onOpenEngine = { screen = AppScreen.ENGINE },
                modelMissing = models.isEmpty(),
            )
            AppScreen.ENGINE -> EngineScreen(
                state = engineState,
                models = models,
                modelsDir = deps.modelManager.modelsDir.toString(),
                onSelectPreset = engine::selectPreset,
                onUpdateParams = { temperature, minP, topP, repeat, context, gpu ->
                    engine.updateParams(
                        temperature = temperature,
                        minP = minP,
                        topP = topP,
                        repeatPenalty = repeat,
                        contextLength = context,
                        gpuLayers = gpu,
                    )
                },
                onSelectModel = { engine.selectModel(it.spec) },
                onChangeModelsDir = { folder ->
                    runCatching {
                        val path = folder.toPath()
                        deps.modelManager.setModelsDir(path)
                        deps.settings.put("models.dir", path.toString())
                    }
                },
                onLoad = engine::load,
                onUnload = engine::unload,
            )
        }
    }
}

private val phaseOneCompanion = CompanionCard(
    id = "wren",
    name = "Wren Ash",
    pronouns = Pronouns.SHE_HER,
    archetype = "Rogue",
    sigil = "W",
    custom = false,
    avatarPath = null,
    scenario = "A rain-soaked alley outside the Gilded Archive.",
    location = "Gilded Archive",
    outfit = "Hooded leathers",
    mood = "Wary",
    voice = CompanionVoice(
        welcome = "You're late.",
        guarded = "Stay where I can see you.",
        open = "I'm glad you came.",
    ),
    exampleDialogue = "*She checks the lock twice.*",
    startingBond = Bond(affection = 10, trust = 20, tension = 30),
    rating = ContentRating.SFW,
)
