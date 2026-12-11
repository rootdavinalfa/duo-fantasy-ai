package com.personaforge.core.story

import com.personaforge.core.character.Ability
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

/**
 * Reads and writes the PRD §3.7 flat storyboard contract.
 * Fields missing from that contract get the prototype's import defaults;
 * playability is decided by [StoryboardValidator], not silently repaired here.
 */
object StoryboardJson {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun decode(text: String): Result<Storyboard> {
        val root = try {
            json.parseToJsonElement(text)
        } catch (error: SerializationException) {
            return failure("Storyboard is not valid JSON.")
        }
        val document = root as? JsonObject ?: return failure("Storyboard must be a JSON object.")
        val questNodes = document["quests"] as? JsonArray
            ?: return failure("Storyboard needs a quests array.")

        val quests = mutableListOf<Quest>()
        questNodes.forEachIndexed { index, node ->
            val source = node as? JsonObject
                ?: return failure("Quest ${index + 1} must be a JSON object.")
            val ability = Ability.entries.firstOrNull {
                it.name.equals(source.text("ability"), ignoreCase = true)
            } ?: return failure("Quest ${index + 1} has an invalid ability.")
            val title = source.text("title").ifBlank { "Quest ${index + 1}" }
            val findLocation = source.text("findLocation")
            val useLocation = source.text("useLocation")
            val keyName = source.text("keyItem").ifBlank { source.text("keyItemName") }
            val reward = source["reward"] as? JsonObject
            quests += Quest(
                id = source.text("id").ifBlank { "${slug(title).ifBlank { "quest" }}-${index + 1}" },
                title = title,
                description = source.text("description")
                    .ifBlank { "Find the $keyName at ${findLocation.ifBlank { "the first place" }}." },
                findLocation = findLocation,
                keyItem = KeyItem(
                    id = slug(keyName).ifBlank { "key-${index + 1}" },
                    name = keyName,
                    description = source.text("keyItemDescription"),
                    location = findLocation,
                ),
                useLocation = useLocation,
                ability = ability,
                dc = source.number("dc") ?: 13,
                damage = source.number("damage") ?: 4,
                reward = Reward(
                    xp = reward?.number("xp") ?: source.number("xp") ?: 2,
                    gold = reward?.number("gold") ?: source.number("gold") ?: 5,
                ),
                findSuccess = source.text("findSuccess").ifBlank { "You find the $keyName." },
                findFail = source.text("findFail").ifBlank { "The $keyName stays out of reach." },
                useSuccess = source.text("useSuccess")
                    .ifBlank { "You use the $keyName at ${useLocation.ifBlank { "the final place" }}." },
            )
        }

        return Result.success(
            Storyboard(
                title = document.text("title"),
                premise = document.text("premise"),
                goal = document.text("goal"),
                setting = document.text("setting"),
                quests = quests,
            ),
        )
    }

    fun encode(board: Storyboard): String = buildJsonObject {
        put("title", board.title)
        put("premise", board.premise)
        put("goal", board.goal)
        put("setting", board.setting)
        put("quests", buildJsonArray {
            board.quests.forEach { quest ->
                add(buildJsonObject {
                    put("id", quest.id)
                    put("title", quest.title)
                    put("description", quest.description)
                    put("findLocation", quest.findLocation)
                    put("keyItem", quest.keyItem.name)
                    put("keyItemDescription", quest.keyItem.description)
                    put("useLocation", quest.useLocation)
                    put("ability", quest.ability.name)
                    put("dc", quest.dc)
                    put("damage", quest.damage)
                    put("reward", buildJsonObject {
                        put("xp", quest.reward.xp)
                        put("gold", quest.reward.gold)
                    })
                    put("findSuccess", quest.findSuccess)
                    put("findFail", quest.findFail)
                    put("useSuccess", quest.useSuccess)
                })
            }
        })
    }.toString()

    private fun failure(message: String): Result<Storyboard> =
        Result.failure(IllegalArgumentException(message))

    private fun JsonObject.text(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.number(key: String): Int? {
        val raw = (this[key] as? JsonPrimitive)?.contentOrNull ?: return null
        return raw.toIntOrNull() ?: raw.toDoubleOrNull()?.toInt()
    }

    private fun slug(value: String): String =
        value.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
}
