package com.personaforge.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.personaforge.app.App
import com.personaforge.app.platform.PlatformContext
import com.personaforge.core.AppConfig
import com.personaforge.core.Flavor

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "PersonaForge") {
        App(AppConfig(Flavor.DIRECT), PlatformContext())
    }
}
