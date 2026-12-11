package com.personaforge.app.platform

import okio.Path

data class AppDirs(
    val root: Path,
    val models: Path,
    val db: Path,
    val backups: Path,
)
