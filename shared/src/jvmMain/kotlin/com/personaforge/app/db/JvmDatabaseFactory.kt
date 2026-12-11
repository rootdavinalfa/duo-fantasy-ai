package com.personaforge.app.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.personaforge.db.PersonaforgeDb
import okio.Path
import java.sql.DriverManager

fun jvmDatabaseFactory(path: Path): DatabaseFactory = DatabaseFactory(path) {
    stampPhaseOneSchema(path)
    JdbcSqliteDriver(url = "jdbc:sqlite:$path", schema = PersonaforgeDb.Schema)
}

/**
 * Phase 1 called Schema.create without stamping PRAGMA user_version, so those
 * files read as version 0 and the schema driver would try to create existing tables.
 */
private fun stampPhaseOneSchema(path: Path) {
    DriverManager.getConnection("jdbc:sqlite:$path").use { connection ->
        connection.createStatement().use { statement ->
            val version = statement.executeQuery("PRAGMA user_version").use { if (it.next()) it.getLong(1) else 0L }
            if (version != 0L) return
            val hasPhaseOneTables = statement
                .executeQuery("SELECT 1 FROM sqlite_master WHERE type = 'table' AND name = 'settings'")
                .use { it.next() }
            if (hasPhaseOneTables) statement.execute("PRAGMA user_version = 1")
        }
    }
}
