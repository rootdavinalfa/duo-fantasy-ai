package com.personaforge.app.db

import app.cash.sqldelight.db.SqlDriver
import com.personaforge.db.PersonaforgeDb
import okio.FileSystem
import okio.Path
import okio.buffer

class DatabaseFactory(
    private val path: Path,
    private val fileSystem: FileSystem = FileSystem.SYSTEM,
    private val createDriver: () -> SqlDriver,
) : AutoCloseable {
    private var driver: SqlDriver? = null
    private var openedOk = false

    private val backup: Path = path.parent!! / "${path.name}.bak"

    fun open(): PersonaforgeDb {
        seedBackupIfNeeded()
        return try {
            openOnce()
        } catch (first: Exception) {
            driver?.close()
            driver = null
            if (!fileSystem.exists(backup)) throw first
            copy(backup, path)
            openOnce()
        }
    }

    override fun close() {
        driver?.close()
        driver = null
        if (openedOk && fileSystem.exists(path)) {
            copy(path, backup)
        }
    }

    private fun openOnce(): PersonaforgeDb {
        val fresh = !fileSystem.exists(path)
        val newDriver = createDriver()
        driver = newDriver
        if (fresh) PersonaforgeDb.Schema.create(newDriver)
        val database = PersonaforgeDb(newDriver)
        database.settingsQueries.selectValue("__probe__").executeAsOneOrNull()
        openedOk = true
        return database
    }

    private fun seedBackupIfNeeded() {
        if (fileSystem.exists(path) && !fileSystem.exists(backup)) {
            copy(path, backup)
        }
    }

    private fun copy(from: Path, to: Path) {
        fileSystem.source(from).buffer().use { source ->
            fileSystem.sink(to).buffer().use { sink -> source.readAll(sink) }
        }
    }
}
