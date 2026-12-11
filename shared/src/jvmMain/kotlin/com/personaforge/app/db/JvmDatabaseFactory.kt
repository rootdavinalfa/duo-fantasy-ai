package com.personaforge.app.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.personaforge.db.PersonaforgeDb
import okio.Path

fun jvmDatabaseFactory(path: Path): DatabaseFactory = DatabaseFactory(path) {
    JdbcSqliteDriver(url = "jdbc:sqlite:$path", schema = PersonaforgeDb.Schema)
}
