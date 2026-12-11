pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "personaforge"

include(":core")
include(":shared")
include(":androidApp")
include(":desktopApp")

val llamatikSource = providers.gradleProperty("personaforge.llamatikSource").orNull
if (llamatikSource != null) {
    includeBuild(llamatikSource) {
        dependencySubstitution {
            substitute(module("com.llamatik:core")).using(project(":core"))
        }
    }
}
