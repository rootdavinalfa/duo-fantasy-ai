package com.personaforge.app.platform

import kotlin.test.Test
import kotlin.test.assertEquals

class AppDirsTest {
    @Test
    fun dirs_follow_platform_conventions() {
        assertEquals(
            "/Users/a/Library/Application Support/PersonaForge",
            defaultAppDirs("/Users/a", "mac").root.toString(),
        )
        assertEquals(
            "/home/a/.local/share/personaforge",
            defaultAppDirs("/home/a", "linux").root.toString(),
        )
        assertEquals(
            "C:\\Users\\a\\AppData\\Roaming\\PersonaForge",
            defaultAppDirs("C:\\Users\\a", "windows").root.toString(),
        )
    }
}
