package com.personaforge.app.db

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import okio.Path

fun jvmDatabaseFactory(path: Path): DatabaseFactory = DatabaseFactory(path) {
    JdbcSqliteDriver("jdbc:sqlite:$path")
}
