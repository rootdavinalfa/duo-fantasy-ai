package com.personaforge.app.db

import android.content.Context
import app.cash.sqldelight.driver.android.AndroidSqliteDriver
import com.personaforge.db.PersonaforgeDb
import okio.Path

fun androidDatabaseFactory(context: Context, path: Path): DatabaseFactory = DatabaseFactory(path) {
    AndroidSqliteDriver(PersonaforgeDb.Schema, context, path.name)
}
