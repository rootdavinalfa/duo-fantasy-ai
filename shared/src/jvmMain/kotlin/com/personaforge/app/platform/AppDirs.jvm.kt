package com.personaforge.app.platform

fun jvmAppDirs(): AppDirs {
    val home = System.getProperty("user.home")
    val osName = System.getProperty("os.name").lowercase()
    val os = when {
        osName.contains("mac") -> "mac"
        osName.contains("win") -> "windows"
        else -> "linux"
    }
    return defaultAppDirs(home, os)
}
