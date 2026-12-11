package com.personaforge.app.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class MigrationV1ToV2Test {
    @Test
    fun migration_v1_preserves_settings_and_models() {
        val path = Files.createTempDirectory("personaforge-migration")
            .resolve("legacy.db")
            .toOkioPath()
        val driver = JdbcSqliteDriver("jdbc:sqlite:$path")
        try {
            driver.execute(null, "CREATE TABLE settings (key TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)", 0)
            driver.execute(
                null,
                "CREATE TABLE installed_model (id TEXT NOT NULL PRIMARY KEY, path TEXT NOT NULL, installed_at INTEGER NOT NULL)",
                0,
            )
            driver.execute(null, "INSERT INTO settings(key, value) VALUES ('k', 'v')", 0)
            driver.execute(
                null,
                "INSERT INTO installed_model(id, path, installed_at) VALUES ('qwen', '/models/qwen.gguf', 1)",
                0,
            )
            driver.execute(null, "PRAGMA user_version = 1", 0)
        } finally {
            driver.close()
        }

        val migrated = jvmDatabaseFactory(path).open()
        assertEquals("v", migrated.settingsQueries.selectValue("k").executeAsOne())
        assertEquals(1, migrated.modelsQueries.selectAll().executeAsList().size)
        assertEquals(emptyList(), migrated.gameQueries.selectStories().executeAsList())
    }

    @Test
    fun unversioned_phase_one_file_still_migrates() {
        val path = Files.createTempDirectory("personaforge-legacy")
            .resolve("phase-one.db")
            .toOkioPath()
        val driver = JdbcSqliteDriver("jdbc:sqlite:$path")
        try {
            driver.execute(null, "CREATE TABLE settings (key TEXT NOT NULL PRIMARY KEY, value TEXT NOT NULL)", 0)
            driver.execute(
                null,
                "CREATE TABLE installed_model (id TEXT NOT NULL PRIMARY KEY, path TEXT NOT NULL, installed_at INTEGER NOT NULL)",
                0,
            )
            driver.execute(null, "INSERT INTO settings(key, value) VALUES ('k', 'v')", 0)
        } finally {
            driver.close()
        }

        val migrated = jvmDatabaseFactory(path).open()
        assertEquals("v", migrated.settingsQueries.selectValue("k").executeAsOne())
        assertEquals(emptyList(), migrated.gameQueries.selectStories().executeAsList())
    }
}
