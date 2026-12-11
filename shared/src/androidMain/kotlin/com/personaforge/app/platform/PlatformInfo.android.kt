package com.personaforge.app.platform

import android.app.ActivityManager
import android.os.StatFs
import okio.Path

actual fun totalRamGb(platform: PlatformContext): Int {
    val manager = platform.context.getSystemService(ActivityManager::class.java)
    val info = ActivityManager.MemoryInfo()
    manager.getMemoryInfo(info)
    return (info.totalMem / 1_000_000_000L).toInt()
}

actual fun freeBytes(path: Path): Long = StatFs(path.toString()).availableBytes

actual fun nowMillis(): Long = System.currentTimeMillis()
