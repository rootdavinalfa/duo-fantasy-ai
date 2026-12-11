package com.personaforge.app.platform

import java.lang.management.ManagementFactory
import java.nio.file.Paths
import okio.Path

actual fun totalRamGb(platform: PlatformContext): Int {
    val bean = ManagementFactory.getOperatingSystemMXBean()
    val bytes = (bean as? com.sun.management.OperatingSystemMXBean)?.totalMemorySize ?: 0L
    return (bytes / 1_000_000_000L).toInt()
}

actual fun freeBytes(path: Path): Long = java.nio.file.Files.getFileStore(Paths.get(path.toString())).usableSpace

actual fun nowMillis(): Long = System.currentTimeMillis()
