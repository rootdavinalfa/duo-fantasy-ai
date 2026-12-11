package com.personaforge.app.companions

import com.personaforge.app.InMemoryGameStore
import com.personaforge.app.card.CompanionCardCodec
import com.personaforge.app.card.PngCardCodec
import com.personaforge.core.Flavor
import com.personaforge.core.companion.Bond
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.companion.CompanionVoice
import com.personaforge.core.companion.ContentRating
import com.personaforge.core.companion.Pronouns
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class CompanionsControllerTest {
    @Test
    fun create_requires_name_and_defaults_scene_fields() = runTest {
        val controller = controller()
        assertEquals(CompanionCreateResult.Invalid(CompanionError.NAME_REQUIRED), controller.create(name = "  "))
        val created = controller.create(
            name = "Wren Ash",
            pronouns = Pronouns.THEY_THEM,
            scenario = "",
        ) as CompanionCreateResult.Created
        assertEquals("At your side", created.card.location)
        assertEquals(Bond(40, 35, 20), created.card.startingBond)
    }

    @Test
    fun json_and_png_import_appear_in_roster() = runTest {
        val controller = controller()
        controller.importJson(VALID_CARD_JSON)
        controller.importPng(pngCard())
        assertEquals(2, controller.state.value.companions.count { it.custom })
    }

    @Test
    fun export_round_trips_json_and_png() = runTest {
        val controller = controller()
        val created = controller.create(name = "Wren Ash") as CompanionCreateResult.Created
        val json = assertNotNull(controller.exportJson(created.card.id))
        assertEquals(created.card, CompanionCardCodec.decode(json) { "custom-unused" }.getOrThrow())

        val png = assertNotNull(controller.exportPng(created.card.id, readResource("card-1x1.png")))
        assertEquals(created.card, PngCardCodec.read(png).getOrThrow())
    }

    private fun TestScope.controller(flavor: Flavor = Flavor.DIRECT): CompanionsController {
        store = InMemoryGameStore()
        var next = 0
        return CompanionsController(store, flavor, this) { "custom-card-${next++}" }
    }

    private fun pngCard(): ByteArray {
        val card = CompanionCard(
            id = "custom-png-source",
            name = "PNG Wren",
            pronouns = Pronouns.THEY_THEM,
            archetype = "Lantern keeper",
            sigil = "sun",
            custom = true,
            avatarPath = null,
            scenario = "A lantern on the road.",
            location = "The lantern road",
            outfit = "Road clothes",
            mood = "Quiet",
            voice = CompanionVoice("Welcome.", "Guarded.", "Open."),
            exampleDialogue = "",
            startingBond = Bond(40, 35, 20),
            rating = ContentRating.SFW,
            lorebookId = null,
        )
        return PngCardCodec.write(readResource("card-1x1.png"), card)
    }

    private lateinit var store: InMemoryGameStore
}

private val VALID_CARD_JSON = """
{
  "name": "Wren Ash",
  "pronouns": "they/them",
  "archetype": "Lantern keeper",
  "sigil": "sun",
  "scenario": "They keep the last lit lantern on the road.",
  "location": "The lantern road",
  "outfit": "Road clothes",
  "mood": "Quiet",
  "voice": {
    "welcome": "The lantern lifts.",
    "guarded": "The dark is patient.",
    "open": "I am glad the road chose you."
  },
  "affection": 40,
  "trust": 35,
  "tension": 20
}
""".trimIndent()

private fun readResource(name: String): ByteArray =
    checkNotNull(CompanionsControllerTest::class.java.getResourceAsStream("/$name")) {
        "missing test resource $name"
    }.use { it.readBytes() }
