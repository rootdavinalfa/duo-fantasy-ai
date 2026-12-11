package com.personaforge.app.legacy

import com.personaforge.app.InMemoryGameStore
import com.personaforge.app.db.SqlGameStore
import com.personaforge.app.db.jvmDatabaseFactory
import com.personaforge.core.chat.MessageRole
import com.personaforge.core.story.StoryStatus
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LegacySaveImporterTest {
    @Test
    fun imports_stories_companion_and_character() = runBlocking {
        val store = InMemoryGameStore()
        val report = LegacySaveImporter.import(fixture("prototype-save-v4.json"), store)
        val character = assertNotNull(report.character)
        assertEquals("wizard", character.classId)
        assertEquals(23, character.xp)
        assertEquals(1, report.companions.size)
        assertEquals(2, report.stories.size)

        val archive = store.loadStory("gilded-archive")!!
        assertEquals(StoryStatus.COMPLETED, archive.state.status)
        assertEquals(3, archive.state.acquiredKeyItems.size)
        assertEquals(6, archive.messages.size)
    }

    @Test
    fun imports_v2_chat_history_into_templates() = runBlocking {
        val store = InMemoryGameStore()
        val report = LegacySaveImporter.import(fixture("prototype-save-v2.json"), store)
        assertEquals(2, report.stories.size)
        assertEquals("lyra", report.stories.first { it.id == "gilded-archive" }.companionId)
        assertTrue(store.loadStory("gilded-archive")!!.messages.isNotEmpty())
    }

    @Test
    fun imported_chat_keeps_prototype_order_in_the_sql_store() = runBlocking {
        val path = Files.createTempDirectory("personaforge-legacy-order")
            .resolve("save.db")
            .toOkioPath()
        val store = SqlGameStore(jvmDatabaseFactory(path).open())
        LegacySaveImporter.import(fixture("prototype-save-v4.json"), store)

        val archive = store.loadStory("gilded-archive")!!
        assertEquals(
            listOf(
                MessageRole.SCENE,
                MessageRole.THEM,
                MessageRole.YOU,
                MessageRole.SCENE,
                MessageRole.THEM,
                MessageRole.YOU,
            ),
            archive.messages.map { it.role },
        )
        assertEquals(archive.messages.indices.toList(), archive.messages.map { it.turn })
    }

    @Test
    fun invalid_legacy_board_is_skipped_with_a_warning_and_nothing_is_written_by_inspect() = runBlocking {
        val store = InMemoryGameStore()
        val report = LegacySaveImporter.import(fiveQuestSave(), store)
        assertTrue(report.warnings.any { it.contains("at most 4") })
        assertEquals(1, report.stories.size)
        assertNull(store.loadStory("gilded-archive"))

        val inspected = LegacySaveImporter.inspect(fixture("prototype-save-v4.json"))
        assertEquals(2, inspected.stories.size)
        assertEquals(1, store.stories.size)
    }
}

private fun fixture(name: String): String =
    checkNotNull(LegacySaveImporterTest::class.java.getResourceAsStream("/$name")) {
        "missing test resource $name"
    }.use { it.readBytes().decodeToString() }

private fun fiveQuestSave(): String {
    val root = Json.parseToJsonElement(fixture("prototype-save-v4.json")).jsonObject
    val stories = root["stories"]!!.jsonArray
    val first = stories[0].jsonObject
    val quest = first["quests"]!!.jsonArray[0].jsonObject
    val five = JsonArray(
        (0 until 5).map { index ->
            JsonObject(quest.toMutableMap().apply { put("id", JsonPrimitive("quest-$index")) })
        },
    )
    val broken = JsonObject(first.toMutableMap().apply { put("quests", five) })
    val updated = JsonArray(listOf<JsonObject>(broken) + stories.drop(1).map { it.jsonObject })
    return JsonObject(root.toMutableMap().apply { put("stories", updated) }).toString()
}
