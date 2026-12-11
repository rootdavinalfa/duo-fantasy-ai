package com.personaforge.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.personaforge.app.chronicle.ChronicleController
import com.personaforge.app.chronicle.ChronicleScreen
import com.personaforge.app.character.CharacterController
import com.personaforge.app.character.CharacterScreen
import com.personaforge.app.companions.CompanionsController
import com.personaforge.app.companions.CompanionsScreen
import com.personaforge.app.engine.EngineController
import com.personaforge.app.engine.EngineScreen
import com.personaforge.app.legacy.LegacySaveImporter
import com.personaforge.app.model.InstalledModel
import com.personaforge.app.onboarding.OnboardingController
import com.personaforge.app.onboarding.OnboardingScreen
import com.personaforge.app.platform.PlatformContext
import com.personaforge.app.platform.totalRamGb
import com.personaforge.app.setup.SetupController
import com.personaforge.app.setup.SetupScreen
import com.personaforge.app.stories.StoriesController
import com.personaforge.app.stories.StoriesScreen
import com.personaforge.app.ui.AppColors
import com.personaforge.app.ui.AppShell
import com.personaforge.app.ui.AppTheme
import com.personaforge.app.ui.Screen
import com.personaforge.app.ui.ScreenStack
import com.personaforge.app.ui.ShellCampaign
import com.personaforge.core.AppConfig
import com.personaforge.core.setup.SetupWizard
import kotlinx.coroutines.launch
import okio.Path.Companion.toPath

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
        var onboarded by remember { mutableStateOf(false) }
        if (!onboarded) {
            OnboardingScreen(onboarding) { onboarded = true }
            return@AppTheme
        }

        val engine = remember(deps) {
            EngineController(deps.engine, deps.modelManager, deps.settings, deps.scope)
        }
        val chronicle = remember(deps) {
            ChronicleController(deps.engine, deps.gameStore, deps.scope, deps.preset)
        }
        val setup = remember(deps) {
            SetupController(deps.gameStore, SetupWizard(), deps.preset)
        }
        val character = remember(deps) {
            CharacterController(deps.gameStore, deps.scope)
        }
        val stories = remember(deps) {
            StoriesController(deps.gameStore, deps.scope)
        }
        val companions = remember(deps) {
            CompanionsController(deps.gameStore, deps.flavor, deps.scope)
        }
        val engineState by engine.state.collectAsState()
        val chronicleState by chronicle.state.collectAsState()
        val characterState by character.state.collectAsState()
        val storiesState by stories.state.collectAsState()
        var models by remember { mutableStateOf<List<InstalledModel>>(emptyList()) }
        val stack = remember { ScreenStack() }
        val current = stack.current

        LaunchedEffect(current) {
            models = deps.modelManager.discover()
            when (current) {
                Screen.Character -> character.load()
                Screen.Stories -> stories.load()
                else -> Unit
            }
        }
        LaunchedEffect(deps) {
            val active = deps.gameStore.setting("active.story")
                ?.takeIf { deps.gameStore.loadStory(it) != null }
            val id = active ?: deps.gameStore.listStories().firstOrNull()?.id
            id?.let { chronicle.load(it) }
            character.load()
            stories.load()
        }

        val reloadChronicle = {
            deps.scope.launch {
                character.saveNow()
                chronicle.state.value.story?.id?.let { id -> chronicle.load(id) }
            }
        }

        val campaign = chronicleState.story?.let { story ->
            ShellCampaign(
                title = story.board.title,
                companionName = chronicleState.card?.name.orEmpty(),
                questIndex = story.questIndex,
                questCount = story.board.quests.size,
            )
        }

        AppShell(
            config = config,
            campaign = campaign,
            current = current,
            onNavigate = stack::push,
            onNewCampaign = { stack.push(Screen.Setup) },
            onBack = {
                if (current == Screen.Character) reloadChronicle()
                stack.pop()
            },
        ) { screen ->
            when (screen) {
                Screen.Chronicle -> ChronicleScreen(
                    state = chronicleState,
                    onSend = chronicle::send,
                    onStop = chronicle::stop,
                    onOpenCharacter = { stack.push(Screen.Character) },
                    onLongRest = chronicle::longRest,
                )
                Screen.Engine -> EngineScreen(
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
                    onImportLegacy = { json ->
                        val report = LegacySaveImporter.import(json, deps.gameStore)
                        deps.scope.launch {
                            stories.load()
                            character.load()
                            val active = deps.gameStore.setting("active.story")
                                ?: deps.gameStore.listStories().firstOrNull()?.id
                            active?.let { chronicle.load(it) }
                        }
                        report
                    },
                    onInspectLegacy = { json -> LegacySaveImporter.inspect(json) },
                )
                Screen.Setup -> SetupScreen(
                    controller = setup,
                    onStarted = { storyId ->
                        deps.scope.launch {
                            chronicle.load(storyId)
                            stories.load()
                            character.load()
                        }
                        stack.reset()
                    },
                    onCancel = { stack.pop() },
                )
                Screen.Stories -> StoriesScreen(
                    state = storiesState,
                    onResume = { id ->
                        stories.resume(id)
                        deps.scope.launch { chronicle.load(id) }
                        stack.reset()
                    },
                    onSwitch = { id ->
                        stories.switchTo(id)
                        deps.scope.launch { chronicle.load(id) }
                        stack.reset()
                    },
                    onRestart = { id ->
                        stories.restart(id)
                        deps.scope.launch { chronicle.load(id) }
                    },
                    onNewCampaign = { stack.push(Screen.Setup) },
                    onBack = { stack.pop() },
                )
                Screen.Companions -> CompanionsScreen(companions, onBack = { stack.pop() })
                Screen.Character -> CharacterScreen(
                    state = characterState,
                    onClass = character::setClass,
                    onField = character::setField,
                    onAbility = character::setAbility,
                    onUseItem = character::useItem,
                    onLongRest = character::longRest,
                    onBack = {
                        reloadChronicle()
                        stack.pop()
                    },
                )
            }
        }
    }
}

@Composable
private fun Placeholder(title: String, text: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppColors.ground)
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, color = AppColors.text)
        Text(text, color = AppColors.muted)
    }
}
