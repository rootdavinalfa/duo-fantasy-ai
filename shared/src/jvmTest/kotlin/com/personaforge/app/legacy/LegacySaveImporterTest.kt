package com.personaforge.app.legacy

import com.personaforge.app.InMemoryGameStore
import com.personaforge.core.story.StoryStatus
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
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
}

private fun fixture(name: String): String =
    checkNotNull(LegacySaveImporterTest::class.java.getResourceAsStream("/$name")) {
        "missing test resource $name"
    }.use { it.readBytes().decodeToString() }
