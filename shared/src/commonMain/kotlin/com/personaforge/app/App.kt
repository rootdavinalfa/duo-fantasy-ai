package com.personaforge.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.personaforge.app.onboarding.OnboardingController
import com.personaforge.app.onboarding.OnboardingScreen
import com.personaforge.app.platform.PlatformContext
import com.personaforge.app.platform.totalRamGb
import com.personaforge.app.ui.AppTheme
import com.personaforge.core.AppConfig

@Composable
fun App(
    config: AppConfig,
    platform: PlatformContext,
    deps: AppDependencies = rememberDeps(config, platform),
) {
    AppTheme {
        val controller = remember(deps) {
            OnboardingController(
                totalRamGb = totalRamGb(platform),
                manager = deps.modelManager,
                dirs = deps.dirs,
                scope = deps.scope,
            )
        }
        OnboardingScreen(controller)
    }
}
