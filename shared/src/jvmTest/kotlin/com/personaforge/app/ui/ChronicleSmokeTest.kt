package com.personaforge.app.ui

import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import com.personaforge.app.chronicle.ChronicleScreen
import com.personaforge.app.chronicle.ChronicleState
import com.personaforge.core.character.Ability
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.seed.SeedCatalog
import com.personaforge.core.story.ChipGenerator
import com.personaforge.core.story.StoryFactory
import com.personaforge.core.story.Storyboard
import com.personaforge.core.story.StoryboardSource
import kotlin.test.Test

class ChronicleSmokeTest {
    @Test
    fun chronicle_shows_campaign_block_and_chips() = runComposeUiTest {
        setContent { AppTheme { ChronicleScreen(state = fakeState(), onSend = {}, onStop = {}) } }
        onNodeWithText("The Gilded Archive").assertExists()
        onNodeWithText("*Search The lower vault for the Moonstone Seal*").assertExists()
    }

    private fun fakeState(): ChronicleState {
        val card = SeedCatalog.companion("lyra")!!
        val pack = SeedCatalog.pack("vault")!!
        val board = Storyboard("The Gilded Archive", "premise", "goal", "vault", pack.quests)
        val story = StoryFactory.create(
            id = "s1",
            board = board,
            companion = card,
            source = StoryboardSource.PREBUILT,
            startLocation = pack.start,
        ).copy(location = "The lower vault")
        return ChronicleState(
            story = story,
            sheet = CharacterSheet(
                name = "Rowan Vale",
                classId = "fighter",
                race = "Human",
                background = "Soldier",
                abilities = mapOf(
                    Ability.STR to 16,
                    Ability.DEX to 14,
                    Ability.CON to 14,
                    Ability.INT to 10,
                    Ability.WIS to 10,
                    Ability.CHA to 10,
                ),
                xp = 0,
                gold = 0,
                hp = 10,
                inventory = emptyList(),
            ),
            card = card,
            chips = ChipGenerator.forStory(story, card),
        )
    }
}
