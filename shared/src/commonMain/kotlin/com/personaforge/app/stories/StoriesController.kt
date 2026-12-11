package com.personaforge.app.stories

import com.personaforge.app.db.GameStore
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.character.DefaultCharacter
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.seed.SeedCatalog
import com.personaforge.core.story.StoryFactory
import com.personaforge.core.story.StorySnapshot
import com.personaforge.core.story.StorySummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

data class StoriesState(
    val stories: List<StorySummary> = emptyList(),
    val snapshots: Map<String, StorySnapshot> = emptyMap(),
    val sheet: CharacterSheet = DefaultCharacter.sheet(),
    val activeStoryId: String? = null,
)

class StoriesController(
    private val store: GameStore,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(StoriesState())
    val state: StateFlow<StoriesState> = _state

    suspend fun load() = refresh()

    fun resume(id: String) = select(id)

    fun switchTo(id: String) = select(id)

    fun newCampaign() {
        _state.value = _state.value.copy(activeStoryId = null)
    }

    fun restart(id: String) {
        scope.launch {
            val snapshot = store.loadStory(id)
            if (snapshot != null) {
                val restarted = StoryFactory.restart(snapshot.state, companionFor(snapshot.state.companionId))
                store.clearSnapshots(id)
                store.saveStory(StorySnapshot(restarted, emptyList()))
                store.saveSetting("active.story", id)
                refresh()
            }
        }
    }

    private fun select(id: String) {
        _state.value = _state.value.copy(activeStoryId = id)
        scope.launch { store.saveSetting("active.story", id) }
    }

    private suspend fun companionFor(id: String): CompanionCard =
        store.listCompanions().firstOrNull { it.id == id }
            ?: SeedCatalog.companion(id)
            ?: SeedCatalog.companions.first()

    private suspend fun refresh() {
        val sheet = store.loadCharacter() ?: DefaultCharacter.sheet()
        val active = store.setting("active.story")
        val summaries = store.listStories()
        val snapshots = summaries.mapNotNull { summary ->
            store.loadStory(summary.id)?.let { summary.id to it }
        }.toMap()
        _state.value = StoriesState(summaries, snapshots, sheet, active)
    }
}
