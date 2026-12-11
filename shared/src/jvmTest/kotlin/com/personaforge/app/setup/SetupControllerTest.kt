package com.personaforge.app.setup

import com.personaforge.app.db.GameStore
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.setup.SetupWizard
import com.personaforge.core.story.StorySnapshot
import com.personaforge.core.story.StoryState
import com.personaforge.core.story.StorySummary
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class SetupControllerTest {
    @Test
    fun start_saves_sheet_companion_and_active_story() = runTest {
        val store = FakeGameStore()
        val wizard = SetupWizard()
        val controller = SetupController(store, wizard, idFactory = { "s1" })
        wizard.chooseTemplate("gilded-archive")
        wizard.next()
        wizard.next()
        wizard.next()

        assertEquals(SetupStartResult.Started("s1"), controller.start())
        assertNotNull(store.character)
        assertEquals("s1", store.story?.state?.id)
        assertEquals("lyra", store.story?.state?.companionId)
        assertEquals("s1", store.setting("active.story"))
        assertNotNull(store.companions["lyra"])
    }
}

private class FakeGameStore : GameStore {
    var character: CharacterSheet? = null
    var story: StorySnapshot? = null
    val companions: MutableMap<String, CompanionCard> = mutableMapOf()
    private val settings: MutableMap<String, String> = mutableMapOf()

    override suspend fun loadCharacter(): CharacterSheet? = character
    override suspend fun saveCharacter(sheet: CharacterSheet) {
        character = sheet
    }

    override suspend fun listCompanions(): List<CompanionCard> = companions.values.toList()
    override suspend fun saveCompanion(card: CompanionCard) {
        companions[card.id] = card
    }

    override suspend fun deleteCompanion(id: String) {
        companions.remove(id)
    }

    override suspend fun listStories(): List<StorySummary> = emptyList()
    override suspend fun loadStory(id: String): StorySnapshot? = story
    override suspend fun saveStory(snapshot: StorySnapshot) {
        story = snapshot
    }

    override suspend fun deleteStory(id: String) = Unit
    override suspend fun saveSnapshot(storyId: String, turn: Int, state: StoryState) = Unit
    override suspend fun loadSnapshot(storyId: String, turn: Int): StoryState? = null
    override suspend fun clearSnapshots(storyId: String) = Unit
    override suspend fun saveSetting(key: String, value: String) {
        settings[key] = value
    }

    override suspend fun setting(key: String): String? = settings[key]
}
