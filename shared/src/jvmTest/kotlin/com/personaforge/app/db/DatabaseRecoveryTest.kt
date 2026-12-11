package com.personaforge.app.db

import okio.Path
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class DatabaseRecoveryTest {
    @Test
    fun corrupt_primary_recovers_from_backup() {
        val dbFile = tempFile()
        factory(dbFile).use { it.open().settingsQueries.upsert("k", "v") }

        java.io.File(dbFile.toString()).writeBytes(byteArrayOf(0, 0, 0, 0))

        val value = factory(dbFile).use {
            it.open().settingsQueries.selectValue("k").executeAsOne()
        }
        assertEquals("v", value)
    }

    private fun tempFile(): Path =
        Files.createTempDirectory("personaforge-db").resolve("personaforge.db").toOkioPath()

    private fun factory(path: Path): DatabaseFactory = jvmDatabaseFactory(path)
}
