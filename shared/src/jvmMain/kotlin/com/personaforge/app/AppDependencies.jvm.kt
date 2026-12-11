package com.personaforge.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import com.personaforge.app.billing.FreeEntitlements
import com.personaforge.app.db.SettingsStore
import com.personaforge.app.db.SqlGameStore
import com.personaforge.app.db.SqlModelStore
import com.personaforge.app.db.jvmDatabaseFactory
import com.personaforge.app.engine.LlamatikEngine
import com.personaforge.app.model.ModelManager
import com.personaforge.app.model.ResumableDownloader
import com.personaforge.app.platform.AppDirs
import com.personaforge.app.platform.PlatformContext
import com.personaforge.app.platform.freeBytes
import com.personaforge.app.platform.jvmAppDirs
import com.personaforge.app.platform.nowMillis
import com.personaforge.core.AppConfig
import com.personaforge.core.inference.SamplerPresets
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import okio.FileSystem
import okio.Path.Companion.toPath

@Composable
actual fun rememberDeps(config: AppConfig, platform: PlatformContext): AppDependencies {
    val scope = rememberCoroutineScope()
    return remember(config.flavor) { buildJvmDeps(config, scope, jvmAppDirs()) }
}

private fun buildJvmDeps(
    config: AppConfig,
    scope: kotlinx.coroutines.CoroutineScope,
    dirs: AppDirs,
): AppDependencies {
    FileSystem.SYSTEM.createDirectories(dirs.root)
    FileSystem.SYSTEM.createDirectories(dirs.models)
    FileSystem.SYSTEM.createDirectories(dirs.db)
    FileSystem.SYSTEM.createDirectories(dirs.backups)
    val db = jvmDatabaseFactory(dirs.db / "personaforge.db").open()
    val settings = SettingsStore(db)
    val modelsDir = (settings.get("models.dir") ?: System.getenv("PERSONAFORGE_MODELS_DIR"))
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
        ?.toPath()
        ?: dirs.models
    FileSystem.SYSTEM.createDirectories(modelsDir)
    val resolvedDirs = dirs.copy(models = modelsDir)
    val http = HttpClient(CIO)
    return AppDependencies(
        engine = LlamatikEngine(),
        modelManager = ModelManager(
            downloader = ResumableDownloader(http),
            store = SqlModelStore(db),
            dirs = resolvedDirs,
            freeBytes = { freeBytes(dirs.root) },
            now = { nowMillis() },
        ),
        entitlements = FreeEntitlements(),
        preset = SamplerPresets.balanced,
        flavor = config.flavor,
        scope = scope,
        now = { nowMillis() },
        dirs = resolvedDirs,
        settings = settings,
        gameStore = SqlGameStore(db),
    )
}
