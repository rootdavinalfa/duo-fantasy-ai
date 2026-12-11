package com.personaforge.app.card

import com.personaforge.core.companion.Bond
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.companion.CompanionVoice
import com.personaforge.core.companion.ContentRating
import com.personaforge.core.companion.Pronouns
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CompanionCardCodecTest {
    @Test
    fun reads_flat_prd_card_and_fills_defaults() {
        val card = CompanionCardCodec.decode(
            """{"name":"Wren Ash","pronouns":"they/them","archetype":"Lantern keeper"}""",
        ) { "custom-1" }.getOrThrow()
        assertEquals("custom-1", card.id)
        assertEquals(Pronouns.THEY_THEM, card.pronouns)
        assertEquals("At your side", card.location)
        assertEquals(Bond(40, 35, 20), card.startingBond)
        assertTrue(card.voice.guarded.isNotBlank())
    }

    @Test
    fun rejects_blank_name_and_oversized_input() {
        assertTrue(CompanionCardCodec.decode("""{"name":"  "}""") { "custom-2" }.isFailure)
        val huge = "{\"name\":\"Wren\",\"scenario\":\"" + "x".repeat(1024 * 1024) + "\"}"
        assertTrue(CompanionCardCodec.decode(huge) { "custom-3" }.isFailure)
    }

    @Test
    fun png_round_trip_preserves_the_card() {
        val png = readResource("card-1x1.png")
        val out = PngCardCodec.write(png, card())
        assertEquals(card(), PngCardCodec.read(out).getOrThrow())
        assertTrue(PngCardCodec.read(png).isFailure) // no chara chunk
    }

    private fun card() = CompanionCard(
        id = "custom-wren-ash",
        name = "Wren Ash",
        pronouns = Pronouns.THEY_THEM,
        archetype = "Lantern keeper",
        sigil = "sun",
        custom = true,
        avatarPath = null,
        scenario = "They keep the last lit lantern on the road and have stopped expecting company.",
        location = "The lantern road",
        outfit = "Road clothes",
        mood = "Quiet",
        voice = CompanionVoice(
            welcome = "The lantern lifts. \"You are late, but the road kept a place for you.\"",
            guarded = "\"The dark is patient. Do not spend your trust on it.\"",
            open = "\"I am glad the road chose you.\"",
        ),
        exampleDialogue = "",
        startingBond = Bond(40, 35, 20),
        rating = ContentRating.SFW,
        lorebookId = null,
    )
}

private fun readResource(name: String): ByteArray =
    checkNotNull(CompanionCardCodecTest::class.java.getResourceAsStream("/$name")) {
        "missing test resource $name"
    }.use { it.readBytes() }
