package com.personaforge.app.platform

import okio.Path

expect fun totalRamGb(platform: PlatformContext): Int

expect fun freeBytes(path: Path): Long

expect fun nowMillis(): Long
