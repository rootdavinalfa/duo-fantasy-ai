package com.personaforge.core.story

import com.personaforge.core.character.Ability
import com.personaforge.core.companion.Bond
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.companion.CompanionVoice
import com.personaforge.core.companion.ContentRating
import com.personaforge.core.companion.Pronouns
import kotlin.test.Test
import kotlin.test.assertEquals

class StoryFactoryTest {
    @Test
    fun factory_opens_at_first_find_location_with_active_quest() {
        val s = StoryFactory.create("s1", board(), companion(), StoryboardSource.PREBUILT, "The gate")
        assertEquals("The gate", s.location)
        assertEquals(QuestStatus.ACTIVE, s.questStatuses.first())
        assertEquals(QuestStep.FIND, s.steps.first())
        assertEquals(StoryStatus.ACTIVE, s.status)
        assertEquals(companion().startingBond, s.bond)
    }

    private fun item() = KeyItem("seal", "Moonstone Seal", "A pale disc.", "The vault")

    private fun board() = Storyboard(
        title = "The Gilded Archive",
        premise = "A sealed vault.",
        goal = "Escape with the ledger.",
        setting = "vault",
        quests = listOf(
            Quest(
                id = "q1",
                title = "The Sealed Door",
                description = "Find the seal.",
                findLocation = "The vault",
                keyItem = item(),
                useLocation = "The door",
                ability = Ability.INT,
                dc = 13,
                damage = 4,
                reward = Reward(2, 6),
                findSuccess = "Found.",
                findFail = "Missed.",
                useSuccess = "Opened.",
            ),
        ),
    )

    private fun companion() = CompanionCard(
        id = "lyra",
        name = "Lyra Duskmere",
        pronouns = Pronouns.SHE_HER,
        archetype = "Arcane thief",
        sigil = "key",
        custom = false,
        avatarPath = null,
        scenario = "A sealed vault.",
        location = "The Gilded Archive",
        outfit = "Midnight leathers",
        mood = "Teasing",
        voice = CompanionVoice("You're late.", "Careful.", "After you."),
        exampleDialogue = "*She flips the ledger open.*",
        startingBond = Bond(affection = 62, trust = 38, tension = 44),
        rating = ContentRating.SFW,
    )
}
