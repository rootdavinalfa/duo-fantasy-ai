package com.personaforge.core.story

import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.seed.SeedCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ChipGeneratorTest {
    @Test
    fun chips_offer_progress_and_question() {
        val chips = ChipGenerator.forStory(stateAt("The lower vault", step = QuestStep.FIND), card())
        assertEquals(2, chips.size)
        assertTrue(chips[0].contains("Search The lower vault"))
        assertTrue(chips[1].contains("Ask"))
    }

    private fun stateAt(location: String, step: QuestStep): StoryState {
        val pack = SeedCatalog.pack("vault")!!
        val board = Storyboard("The Gilded Archive", "premise", "goal", "vault", pack.quests)
        val base = StoryFactory.create(
            id = "s1",
            board = board,
            companion = card(),
            source = StoryboardSource.PREBUILT,
            startLocation = pack.start,
        )
        return base.copy(
            location = location,
            steps = listOf(step) + base.steps.drop(1),
        )
    }

    private fun card(): CompanionCard = SeedCatalog.companion("lyra")!!
}
