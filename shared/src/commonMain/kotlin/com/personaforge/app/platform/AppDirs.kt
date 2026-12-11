package com.personaforge.app.platform

import okio.Path
import okio.Path.Companion.toPath

data class AppDirs(
    val root: Path,
    val models: Path,
    val db: Path,
    val backups: Path,
)

fun appDirsAt(root: Path): AppDirs = AppDirs(
    root = root,
    models = root / "models",
    db = root / "db",
    backups = root / "backups",
)

fun defaultAppDirs(home: String, os: String): AppDirs {
    val root = when (os) {
        "mac" -> "$home/Library/Application Support/PersonaForge"
        "windows" -> "$home\\AppData\\Roaming\\PersonaForge"
        else -> "$home/.local/share/personaforge"
    }
    return appDirsAt(root.toPath())
}
