package com.personaforge.app.db

import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.story.StorySnapshot
import com.personaforge.core.story.StoryState
import com.personaforge.core.story.StorySummary

/** Frozen persistence contract from the master plan. */
interface GameStore {
    suspend fun loadCharacter(): CharacterSheet?
    suspend fun saveCharacter(sheet: CharacterSheet)
    suspend fun listCompanions(): List<CompanionCard>
    suspend fun saveCompanion(card: CompanionCard)
    suspend fun deleteCompanion(id: String)
    suspend fun listStories(): List<StorySummary>
    suspend fun loadStory(id: String): StorySnapshot?
    suspend fun saveStory(snapshot: StorySnapshot)
    suspend fun saveTurn(snapshot: StorySnapshot, sheet: CharacterSheet, turn: Int)
    suspend fun deleteStory(id: String)
    suspend fun saveSnapshot(storyId: String, turn: Int, state: StoryState)
    suspend fun loadSnapshot(storyId: String, turn: Int): StoryState?
    suspend fun clearSnapshots(storyId: String)
    suspend fun saveSetting(key: String, value: String)
    suspend fun setting(key: String): String?
}
