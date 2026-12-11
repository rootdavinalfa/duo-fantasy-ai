package com.personaforge.app

import com.personaforge.app.db.GameStore
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.story.StorySnapshot
import com.personaforge.core.story.StoryState
import com.personaforge.core.story.StorySummary

/** Test store holding every write in memory, with counters for save assertions. */
class InMemoryGameStore(
    var character: CharacterSheet? = null,
    initialCompanions: List<CompanionCard> = emptyList(),
    initialStories: List<StorySnapshot> = emptyList(),
) : GameStore {
    val companions: MutableMap<String, CompanionCard> = initialCompanions.associateBy { it.id }.toMutableMap()
    val stories: MutableMap<String, StorySnapshot> = initialStories.associateBy { it.state.id }.toMutableMap()
    private val settings: MutableMap<String, String> = mutableMapOf()
    private val snapshots: MutableMap<Pair<String, Int>, StoryState> = mutableMapOf()

    var saves = 0
    var savedCharacters = 0
    var saveTurns = 0

    override suspend fun loadCharacter(): CharacterSheet? = character

    override suspend fun saveCharacter(sheet: CharacterSheet) {
        character = sheet
        savedCharacters += 1
    }

    override suspend fun listCompanions(): List<CompanionCard> = companions.values.toList()

    override suspend fun saveCompanion(card: CompanionCard) {
        companions[card.id] = card
    }

    override suspend fun deleteCompanion(id: String) {
        companions.remove(id)
    }

    override suspend fun listStories(): List<StorySummary> = stories.values.map { snapshot ->
        StorySummary(
            id = snapshot.state.id,
            title = snapshot.state.board.title,
            companionName = companions[snapshot.state.companionId]?.name ?: snapshot.state.companionId,
            status = snapshot.state.status,
            questIndex = snapshot.state.questIndex,
            questCount = snapshot.state.board.quests.size,
            updatedAt = 0L,
        )
    }

    override suspend fun loadStory(id: String): StorySnapshot? = stories[id]

    override suspend fun saveStory(snapshot: StorySnapshot) {
        stories[snapshot.state.id] = snapshot
        saves += 1
    }

    override suspend fun saveTurn(snapshot: StorySnapshot, sheet: CharacterSheet, turn: Int) {
        stories[snapshot.state.id] = snapshot
        character = sheet
        snapshots[snapshot.state.id to turn] = snapshot.state
        saveTurns += 1
    }

    override suspend fun deleteStory(id: String) {
        stories.remove(id)
    }

    override suspend fun saveSnapshot(storyId: String, turn: Int, state: StoryState) {
        snapshots[storyId to turn] = state
    }

    override suspend fun loadSnapshot(storyId: String, turn: Int): StoryState? = snapshots[storyId to turn]

    override suspend fun clearSnapshots(storyId: String) {
        snapshots.keys.removeAll { it.first == storyId }
    }

    override suspend fun saveSetting(key: String, value: String) {
        settings[key] = value
    }

    override suspend fun setting(key: String): String? = settings[key]
}
