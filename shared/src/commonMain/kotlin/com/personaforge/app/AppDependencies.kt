package com.personaforge.app

import com.personaforge.app.billing.EntitlementProvider
import com.personaforge.app.chat.ChatController
import com.personaforge.app.db.GameStore
import com.personaforge.app.db.SettingsStore
import com.personaforge.app.engine.LlamatikEngine
import com.personaforge.app.model.ModelManager
import com.personaforge.app.platform.AppDirs
import com.personaforge.core.Flavor
import com.personaforge.core.inference.InferenceEngine
import com.personaforge.core.inference.SamplerPreset
import kotlinx.coroutines.CoroutineScope

class AppDependencies(
    val engine: InferenceEngine,
    val modelManager: ModelManager,
    val entitlements: EntitlementProvider,
    val preset: SamplerPreset,
    val flavor: Flavor,
    val scope: CoroutineScope,
    val now: () -> Long,
    val dirs: AppDirs,
    val settings: SettingsStore,
    val gameStore: GameStore,
) {
    fun chatController(card: com.personaforge.core.companion.CompanionCard): ChatController =
        ChatController(engine, card, scope)
}
