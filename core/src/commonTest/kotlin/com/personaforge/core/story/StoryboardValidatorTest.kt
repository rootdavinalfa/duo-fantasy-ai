package com.personaforge.core.story

import com.personaforge.core.character.Ability
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StoryboardValidatorTest {
    @Test
    fun rejects_five_quests_and_blank_goal() {
        assertEquals(
            ValidationError.Code.TOO_MANY_QUESTS,
            StoryboardValidator.validate(board(quests = 5)).first().code,
        )
        assertEquals(
            ValidationError.Code.BLANK_GOAL,
            StoryboardValidator.validate(board(goal = " ")).first().code,
        )
    }

    @Test
    fun rejects_missing_use_location_and_bad_ability_json() {
        assertTrue(
            StoryboardValidator.validate(board(useLocation = ""))
                .any { it.code == ValidationError.Code.BLANK_USE_LOCATION },
        )
        assertTrue(StoryboardJson.decode(VALID_JSON.replace("\"WIS\"", "\"LUCK\"")).isFailure)
        assertTrue(StoryboardJson.decode("[]").isFailure)
    }

    @Test
    fun decodes_the_prd_contract_exactly() {
        val storyboard = StoryboardJson.decode(VALID_JSON).getOrThrow()
        assertEquals("The Lantern Road", storyboard.title)
        assertEquals("Lantern Key", storyboard.quests.single().keyItem.name)
        assertEquals("The hollow oak", storyboard.quests.single().keyItem.location)
        assertEquals(12, storyboard.quests.single().dc)
    }

    @Test
    fun rejects_duplicate_quests_and_unplayable_numbers() {
        val base = board()
        val duplicate = base.copy(quests = base.quests + base.quests.first())
        val duplicateCodes = StoryboardValidator.validate(duplicate).map { it.code }
        assertTrue(ValidationError.Code.DUPLICATE_QUEST_ID in duplicateCodes)
        assertTrue(ValidationError.Code.DUPLICATE_KEY_ITEM in duplicateCodes)

        val badNumbers = base.copy(
            quests = listOf(base.quests.first().copy(dc = 30, damage = -1, reward = Reward(0, -1))),
        )
        val badCodes = StoryboardValidator.validate(badNumbers).map { it.code }
        assertTrue(ValidationError.Code.DC_OUT_OF_RANGE in badCodes)
        assertTrue(ValidationError.Code.NEGATIVE_DAMAGE in badCodes)
        assertTrue(ValidationError.Code.INVALID_REWARD in badCodes)
    }

    @Test
    fun schema_and_encoding_describe_the_same_contract() {
        val schema = Json.parseToJsonElement(StoryboardSchema.json).jsonObject
        val quests = schema["properties"]!!.jsonObject["quests"]!!.jsonObject
        assertEquals(4, quests["maxItems"]!!.jsonPrimitive.int)
        assertEquals(1, quests["minItems"]!!.jsonPrimitive.int)

        val decoded = StoryboardJson.decode(VALID_JSON).getOrThrow()
        assertEquals(decoded, StoryboardJson.decode(StoryboardJson.encode(decoded)).getOrThrow())
    }

    private fun board(
        goal: String = "Light the last lantern before dawn.",
        useLocation: String = "The first lantern",
        quests: Int = 1,
    ): Storyboard = Storyboard(
        title = "The Lantern Road",
        premise = "A road that only exists between dusk and dawn.",
        goal = goal,
        setting = "wood",
        quests = (0 until quests).map { index ->
            Quest(
                id = "q-$index",
                title = "Quest $index",
                description = "Find the key.",
                findLocation = "The hollow oak",
                keyItem = KeyItem("key-$index", "Lantern Key", "A brass key.", "The hollow oak"),
                useLocation = useLocation,
                ability = Ability.WIS,
                dc = 12,
                damage = 2,
                reward = Reward(2, 5),
                findSuccess = "You find the Lantern Key.",
                findFail = "The hollow oak keeps its secret.",
                useSuccess = "The first lantern catches.",
            )
        },
    )
}

private val VALID_JSON = """
{
  "title": "The Lantern Road",
  "premise": "A road that only exists between dusk and dawn.",
  "goal": "Light the last lantern before dawn.",
  "setting": "wood",
  "quests": [
    {
      "title": "The First Lantern",
      "description": "Find the Lantern Key in the hollow oak. Use it at the first lantern.",
      "findLocation": "The hollow oak",
      "keyItem": "Lantern Key",
      "keyItemDescription": "A brass key with a wick for a tooth.",
      "useLocation": "The first lantern",
      "ability": "WIS",
      "dc": 12,
      "findSuccess": "You find the Lantern Key.",
      "findFail": "The hollow oak keeps its secret.",
      "useSuccess": "The first lantern catches."
    }
  ]
}
""".trimIndent()
