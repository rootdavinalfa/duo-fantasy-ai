package com.personaforge.core.prompt

import com.personaforge.core.companion.Bond
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.companion.CompanionVoice
import com.personaforge.core.companion.ContentRating
import com.personaforge.core.companion.Pronouns
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PromptBuilderTest {
    @Test
    fun prompt_keeps_character_and_forbids_player_narration() {
        val p = PromptBuilder().chat(testCard, emptyList(), "*I sit down.*")
        assertTrue(p.system.contains("Stay in character"))
        assertTrue(p.system.contains("Never write the player's actions"))
        assertTrue(p.context.contains("Wren Ash"))
        assertEquals("*I sit down.*", p.user)
    }

    private val testCard = CompanionCard(
        id = "wren",
        name = "Wren Ash",
        pronouns = Pronouns.SHE_HER,
        archetype = "Rogue",
        sigil = "W",
        custom = false,
        avatarPath = null,
        scenario = "A rain-soaked alley outside the Gilded Archive.",
        location = "Gilded Archive",
        outfit = "Hooded leathers",
        mood = "Wary",
        voice = CompanionVoice(
            welcome = "You're late.",
            guarded = "Stay where I can see you.",
            open = "I'm glad you came.",
        ),
        exampleDialogue = "*She checks the lock twice.*",
        startingBond = Bond(affection = 10, trust = 20, tension = 30),
        rating = ContentRating.SFW,
    )
}
