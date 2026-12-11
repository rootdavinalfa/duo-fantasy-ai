package com.personaforge.app

import androidx.compose.runtime.Composable
import com.personaforge.app.platform.PlatformContext
import com.personaforge.core.AppConfig

@Composable
expect fun rememberDeps(config: AppConfig, platform: PlatformContext): AppDependencies
