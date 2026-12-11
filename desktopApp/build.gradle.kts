import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.compose.desktop)
}

compose.desktop {
    application {
        mainClass = "com.personaforge.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Dmg, TargetFormat.Msi, TargetFormat.Deb)
            packageName = "PersonaForge"
            packageVersion = "1.0.0"
            description = "Private on-device AI roleplay"
            vendor = "PersonaForge"
            macOS {
                bundleID = "com.personaforge.desktop"
            }
            linux {
                packageName = "personaforge"
            }
            windows {
                menuGroup = "PersonaForge"
            }
        }
    }
}
