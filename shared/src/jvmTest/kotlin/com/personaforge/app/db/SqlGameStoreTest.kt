package com.personaforge.app.db

import com.personaforge.core.character.Ability
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.chat.MessageRole
import com.personaforge.core.seed.SeedCatalog
import com.personaforge.core.story.StoryFactory
import com.personaforge.core.story.StorySnapshot
import com.personaforge.core.story.StoryState
import com.personaforge.core.story.StoryStatus
import com.personaforge.core.story.Storyboard
import com.personaforge.core.story.StoryboardSource
import com.personaforge.db.PersonaforgeDb
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toOkioPath
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class SqlGameStoreTest {
    @Test
    fun story_round_trip_preserves_state_and_messages() = runBlocking {
        val store = store()
        store.saveStory(StorySnapshot(state(status = StoryStatus.COMPLETED), messages = (0..9).map { turn(it) }))
        val loaded = store.loadStory("s1")!!
        assertEquals(3, loaded.state.board.quests.size)
        assertEquals(StoryStatus.COMPLETED, loaded.state.status)
        assertEquals(10, loaded.messages.size)
        assertEquals("scene 3", loaded.messages[3].text)
    }

    @Test
    fun summary_resolves_its_companion_name() = runBlocking {
        val store = store()
        store.saveCompanion(SeedCatalog.companion("lyra")!!)
        store.saveStory(StorySnapshot(state(), emptyList()))
        val summary = store.listStories().single()
        assertEquals("Lyra Duskmere", summary.companionName)
        assertEquals("The Gilded Archive", summary.title)
        assertEquals(3, summary.questCount)
    }

    @Test
    fun snapshots_round_trip_and_clear() = runBlocking {
        val store = store()
        val snapshot = state()
        store.saveSnapshot("s1", 4, snapshot)
        assertEquals(snapshot, store.loadSnapshot("s1", 4))
        store.clearSnapshots("s1")
        assertEquals(null, store.loadSnapshot("s1", 4))
    }

    @Test
    fun save_turn_commits_story_messages_snapshot_and_sheet_together() = runBlocking {
        val store = store()
        val snapshot = StorySnapshot(state(), listOf(turn(1), turn(2)))
        val sheet = sheet().copy(xp = 15, gold = 25)
        store.saveTurn(snapshot, sheet, 1)

        assertEquals(2, store.loadStory("s1")!!.messages.size)
        assertEquals(sheet, store.loadCharacter())
        assertEquals(snapshot.state, store.loadSnapshot("s1", 1))
    }

    @Test
    fun character_and_companion_round_trip() = runBlocking {
        val store = store()
        store.saveCharacter(sheet())
        assertEquals(sheet(), store.loadCharacter())

        val card = SeedCatalog.companion("lyra")!!
        store.saveCompanion(card)
        assertEquals(listOf(card), store.listCompanions())
        store.deleteCompanion(card.id)
        assertEquals(emptyList(), store.listCompanions())
    }

    private fun store(): SqlGameStore {
        val directory = Files.createTempDirectory("personaforge-store")
        val db = jvmDatabaseFactory(directory.resolve("personaforge.db").toOkioPath()).open()
        return SqlGameStore(db, now = { 1_000L })
    }

    private fun state(status: StoryStatus = StoryStatus.ACTIVE): StoryState {
        val pack = SeedCatalog.pack("vault")!!
        val board = Storyboard("The Gilded Archive", "premise", "goal", "vault", pack.quests)
        return StoryFactory.create(
            id = "s1",
            board = board,
            companion = SeedCatalog.companion("lyra")!!,
            source = StoryboardSource.PREBUILT,
            startLocation = pack.start,
        ).copy(status = status)
    }

    private fun turn(index: Int) = ChatMessage(
        turn = index,
        role = if (index % 2 == 0) MessageRole.YOU else MessageRole.THEM,
        text = "scene $index",
    )

    private fun sheet() = CharacterSheet(
        name = "Rowan Vale",
        classId = "fighter",
        race = "Human",
        background = "Soldier",
        abilities = Ability.entries.associateWith { 10 },
        xp = 0,
        gold = 10,
        hp = 12,
        inventory = emptyList(),
    )
}
