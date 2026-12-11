package com.personaforge.app.ui

import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.onNodeWithText
import com.personaforge.app.App
import com.personaforge.app.AppDependencies
import com.personaforge.app.billing.FreeEntitlements
import com.personaforge.app.db.SettingsStore
import com.personaforge.app.db.SqlGameStore
import com.personaforge.app.db.jvmDatabaseFactory
import com.personaforge.app.platform.PlatformContext
import com.personaforge.app.testAppDirs
import com.personaforge.app.testModelManager
import com.personaforge.core.AppConfig
import com.personaforge.core.Flavor
import com.personaforge.core.inference.SamplerPresets
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import okio.FileSystem
import kotlin.test.Test

class AppSmokeTest {
    @Test
    fun onboarding_shows_tier() = runComposeUiTest {
        setContent { App(AppConfig(Flavor.DIRECT), PlatformContext(), fakeDeps()) }
        onNodeWithText("Choose your engine").assertExists()
    }

    private fun fakeDeps(): AppDependencies {
        val dirs = testAppDirs()
        FileSystem.SYSTEM.createDirectories(dirs.db)
        val db = jvmDatabaseFactory(dirs.db / "test.db").open()
        return AppDependencies(
            engine = com.personaforge.app.engine.LlamatikEngine(),
            modelManager = testModelManager(dirs),
            entitlements = FreeEntitlements(),
            preset = SamplerPresets.balanced,
            flavor = Flavor.DIRECT,
            scope = CoroutineScope(Dispatchers.Unconfined),
            now = { 0L },
            dirs = dirs,
            settings = SettingsStore(db),
            gameStore = SqlGameStore(db),
        )
    }
}
