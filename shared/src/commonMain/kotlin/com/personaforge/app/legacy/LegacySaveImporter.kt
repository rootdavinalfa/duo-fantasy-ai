package com.personaforge.app.legacy

import com.personaforge.app.card.CompanionCardCodec
import com.personaforge.app.db.GameStore
import com.personaforge.core.character.Ability
import com.personaforge.core.character.CharacterRules
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.character.ClassPresets
import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.chat.MessageMeta
import com.personaforge.core.chat.MessageRole
import com.personaforge.core.companion.Bond
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.seed.SeedCatalog
import com.personaforge.core.story.KeyItem
import com.personaforge.core.story.Quest
import com.personaforge.core.story.QuestStatus
import com.personaforge.core.story.QuestStep
import com.personaforge.core.story.Reward
import com.personaforge.core.story.StoryFactory
import com.personaforge.core.story.StorySnapshot
import com.personaforge.core.story.StoryState
import com.personaforge.core.story.StoryStatus
import com.personaforge.core.story.Storyboard
import com.personaforge.core.story.StoryboardSource
import com.personaforge.core.story.StoryboardValidator
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

data class ImportReport(
    val character: CharacterSheet?,
    val companions: List<CompanionCard>,
    val stories: List<StoryState>,
    val warnings: List<String>,
)

/** Imports the browser prototype's v4 save, and its v2 chat-only predecessor. */
object LegacySaveImporter {
    private const val MAX_VERSION = 4
    private val json = Json { ignoreUnknownKeys = true }

    fun inspect(text: String): ImportReport = parseSave(text).toReport()

    suspend fun import(text: String, store: GameStore): ImportReport {
        val parsed = parseSave(text)
        if (parsed.character != null) {
            store.saveCharacter(parsed.character)
            parsed.companions.forEach { store.saveCompanion(it) }
            parsed.stories.forEach { store.saveStory(it) }
            parsed.activeStoryId?.let { store.saveSetting("active.story", it) }
        }
        return parsed.toReport()
    }

    private data class ParsedSave(
        val character: CharacterSheet?,
        val companions: List<CompanionCard>,
        val stories: List<StorySnapshot>,
        val activeStoryId: String?,
        val warnings: List<String>,
    ) {
        fun toReport() = ImportReport(character, companions, stories.map { it.state }, warnings)
    }

    private fun parseSave(text: String): ParsedSave {
        val data = try {
            json.parseToJsonElement(text) as? JsonObject
        } catch (error: SerializationException) {
            null
        } ?: return emptyReport("That file is not a JSON object.")

        val version = data.int("version") ?: 1
        if (version > MAX_VERSION) {
            return emptyReport("Save version $version is newer than this app supports.")
        }

        val warnings = mutableListOf<String>()
        val character = parseCharacter(data["character"] as? JsonObject, warnings)
        val companions = if (version >= 3) parseCompanions(data["companions"], warnings) else emptyList()
        val stories = if (version >= 3) {
            parseStories(data, companions, warnings)
        } else {
            parseLegacyChats(data, warnings)
        }
        val active = data.text("activeStoryId").ifBlank {
            SeedCatalog.templates.firstOrNull { it.companionId == data.text("personaId") }?.id
                ?: stories.firstOrNull()?.state?.id.orEmpty()
        }.takeIf { id -> stories.any { it.state.id == id } }
        return ParsedSave(character, companions, stories, active, warnings)
    }

    private fun emptyReport(message: String) = ParsedSave(null, emptyList(), emptyList(), null, listOf(message))

    private fun parseCharacter(raw: JsonObject?, warnings: MutableList<String>): CharacterSheet {
        val preset = ClassPresets.byId(raw?.text("classId") ?: "fighter")
        if (raw != null && raw.text("classId").isNotBlank() && raw.text("classId") != preset.id) {
            warnings += "Unknown class '${raw.text("classId")}'; used ${preset.id}."
        }
        val abilities = preset.abilities.mapValues { (ability, fallback) ->
            raw?.ability(ability)?.coerceIn(3, 18) ?: fallback
        }
        val inventory = (raw?.get("inventory") as? JsonArray)
            ?.mapNotNull { node ->
                val item = node as? JsonObject ?: return@mapNotNull null
                val id = item.text("id")
                if (id.isBlank()) return@mapNotNull null
                com.personaforge.core.character.InventoryItem(id, (item.int("qty") ?: 1).coerceIn(1, 99))
            }
            .orEmpty()
            .ifEmpty { preset.kit }
        val base = CharacterSheet(
            name = raw?.text("name")?.take(40)?.ifBlank { "Rowan Vale" } ?: "Rowan Vale",
            classId = preset.id,
            race = raw?.text("race")?.take(40)?.ifBlank { "Human" } ?: "Human",
            background = raw?.text("background")?.take(40)?.ifBlank { "Soldier" } ?: "Soldier",
            abilities = abilities,
            xp = (raw?.int("xp") ?: 0).coerceAtLeast(0),
            gold = (raw?.int("gold") ?: 0).coerceAtLeast(0),
            hp = 0,
            inventory = inventory,
        )
        val maxHp = CharacterRules().maxHp(base, ClassPresets.all)
        return base.copy(hp = (raw?.int("hp") ?: maxHp).coerceIn(0, maxHp))
    }

    private fun parseCompanions(raw: JsonElement?, warnings: MutableList<String>): List<CompanionCard> {
        val nodes = raw as? JsonArray ?: return emptyList()
        return nodes.mapNotNull { node ->
            val source = node as? JsonObject ?: return@mapNotNull null
            val id = source.text("id")
            val factoryId = if (id.matches(Regex("^custom-[a-z0-9-]{3,}$"))) {
                id
            } else {
                "custom-legacy-${source.text("name").hashCode().toUInt().toString(16)}"
            }
            CompanionCardCodec.decode(source.toString()) { factoryId }.getOrElse {
                warnings += "Skipped a companion card that could not be read."
                null
            }
        }
    }

    private fun parseStories(data: JsonObject, imported: List<CompanionCard>, warnings: MutableList<String>): List<StorySnapshot> {
        val nodes = data["stories"] as? JsonArray ?: return emptyList()
        return nodes.mapNotNull { node ->
            val raw = node as? JsonObject ?: return@mapNotNull null
            parseStory(raw, imported, warnings)
        }
    }

    private fun parseStory(raw: JsonObject, imported: List<CompanionCard>, warnings: MutableList<String>): StorySnapshot? {
        val companion = resolveCompanion(raw.text("companionId"), imported, warnings)
        val keyItems = (raw["keyItems"] as? JsonArray)
            ?.mapNotNull { it as? JsonObject }
            ?.associateBy { it.text("id") }
            .orEmpty()
        val questNodes = (raw["quests"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val parsed = questNodes.mapIndexedNotNull { index, node -> parseQuest(node, keyItems, index) }
        if (parsed.isEmpty()) {
            warnings += "Skipped '${raw.text("title")}' because it has no playable quests."
            return null
        }
        val start = raw.text("startLocation").ifBlank { parsed.first().quest.findLocation }
        val board = Storyboard(
            title = raw.text("title").ifBlank { "Imported story" },
            premise = raw.text("premise"),
            goal = raw.text("goal"),
            setting = raw.text("setting").ifBlank { "vault" },
            quests = parsed.map { it.quest },
        )
        val errors = StoryboardValidator.validate(board)
        if (errors.isNotEmpty()) {
            warnings += "Skipped '${board.title}': ${errors.first().message}"
            return null
        }
        val acquired = keyItems.values.filter { it.bool("acquired") }.map { it.text("id") }.toSet()
        val meters = raw["meters"] as? JsonObject
        val state = StoryState(
            id = raw.text("id").ifBlank { "story-imported-${board.title.hashCode()}" },
            board = board,
            companionId = companion.id,
            questIndex = (raw.int("questIndex") ?: 0).coerceIn(0, board.quests.size),
            questStatuses = parsed.map { it.status },
            steps = parsed.map { it.step },
            acquiredKeyItems = acquired,
            location = raw.text("location").ifBlank { start },
            startLocation = start,
            bond = meters?.let {
                Bond(
                    affection = (it.int("affection") ?: 0).coerceIn(0, 100),
                    trust = (it.int("trust") ?: 0).coerceIn(0, 100),
                    tension = (it.int("tension") ?: 0).coerceIn(0, 100),
                )
            } ?: companion.startingBond,
            status = if (raw.text("status") == "completed") StoryStatus.COMPLETED else StoryStatus.ACTIVE,
            completedAt = raw.long("completedAt"),
            flags = (raw["flags"] as? JsonObject)?.mapValues { it.value.toString().trim('"') }.orEmpty(),
            summary = "",
            summaryThroughTurn = 0,
            source = StoryboardSource.IMPORTED,
        )
        return StorySnapshot(state, parseChat(raw["chat"]))
    }

    private data class ParsedQuest(val quest: Quest, val status: QuestStatus, val step: QuestStep)

    private fun parseQuest(node: JsonObject, keyItems: Map<String, JsonObject>, index: Int): ParsedQuest? {
        val title = node.text("title")
        if (title.isBlank() || node.text("findLocation").isBlank()) return null
        val keyNode = keyItems[node.text("keyItemId")]
        val keyName = keyNode?.text("name")?.ifBlank { null } ?: node.text("keyItemId")
        val findLocation = node.text("findLocation")
        val status = when (node.text("status")) {
            "active" -> QuestStatus.ACTIVE
            "complete" -> QuestStatus.COMPLETE
            else -> QuestStatus.PENDING
        }
        val step = when (node.text("step")) {
            "use" -> QuestStep.USE
            "done" -> QuestStep.DONE
            else -> QuestStep.FIND
        }
        return ParsedQuest(
            quest = Quest(
                id = node.text("id").ifBlank { "quest-$index" },
                title = title,
                description = node.text("description"),
                findLocation = findLocation,
                keyItem = KeyItem(
                    id = node.text("keyItemId"),
                    name = keyName,
                    description = keyNode?.text("description").orEmpty(),
                    location = keyNode?.text("location")?.ifBlank { findLocation } ?: findLocation,
                ),
                useLocation = node.text("useLocation").ifBlank { "The goal" },
                ability = Ability.entries.firstOrNull { it.name == node.text("ability") } ?: Ability.WIS,
                dc = (node.int("dc") ?: 13).coerceIn(6, 24),
                damage = (node.int("damage") ?: 4).coerceAtLeast(0),
                reward = Reward(
                    xp = ((node["reward"] as? JsonObject)?.int("xp") ?: 2).coerceAtLeast(1),
                    gold = ((node["reward"] as? JsonObject)?.int("gold") ?: 5).coerceAtLeast(0),
                ),
                findSuccess = node.text("findSuccess"),
                findFail = node.text("findFail"),
                useSuccess = node.text("useSuccess"),
            ),
            status = status,
            step = step,
        )
    }

    private fun parseLegacyChats(data: JsonObject, warnings: MutableList<String>): List<StorySnapshot> {
        val chats = data["chats"] as? JsonObject ?: return emptyList()
        val meters = data["meters"] as? JsonObject
        val activeCompanionId = data.text("personaId")
        val activeTemplate = SeedCatalog.templates.firstOrNull { it.companionId == activeCompanionId }
            ?: SeedCatalog.templates.first()
        val saved = mutableListOf<StorySnapshot>()

        SeedCatalog.templates.forEach { template ->
            val chat = parseChat(chats[template.companionId])
            if (chat.isEmpty() && template.id != activeTemplate.id) return@forEach
            val pack = SeedCatalog.pack(template.setting) ?: return@forEach
            val companion = resolveCompanion(template.companionId, emptyList(), warnings)
            val created = StoryFactory.create(
                id = template.id,
                board = Storyboard(template.title, template.premise, template.goal, template.setting, pack.quests),
                companion = companion,
                source = StoryboardSource.PREBUILT,
                startLocation = pack.quests.first().findLocation,
            )
            val bond = (meters?.get(template.companionId) as? JsonObject)?.let {
                Bond(
                    affection = (it.int("affection") ?: 0).coerceIn(0, 100),
                    trust = (it.int("trust") ?: 0).coerceIn(0, 100),
                    tension = (it.int("tension") ?: 0).coerceIn(0, 100),
                )
            } ?: companion.startingBond
            val state = created.copy(bond = bond)
            val errors = StoryboardValidator.validate(state.board)
            if (errors.isNotEmpty()) {
                warnings += "Skipped '${template.title}': ${errors.first().message}"
                return@forEach
            }
            saved += StorySnapshot(state, chat)
        }
        return saved
    }

    private fun resolveCompanion(id: String, imported: List<CompanionCard>, warnings: MutableList<String>): CompanionCard =
        imported.firstOrNull { it.id == id }
            ?: SeedCatalog.companion(id)
            ?: run {
                warnings += "Unknown companion '$id'; attached ${SeedCatalog.companions.first().name}."
                SeedCatalog.companions.first()
            }

    private fun parseChat(raw: JsonElement?): List<ChatMessage> {
        val nodes = raw as? JsonArray ?: return emptyList()
        return nodes.mapIndexedNotNull { index, node ->
            val turn = node as? JsonObject ?: return@mapIndexedNotNull null
            val text = turn.text("text")
            if (text.isBlank()) return@mapIndexedNotNull null
            val role = when (turn.text("who")) {
                "you" -> MessageRole.YOU
                "them" -> MessageRole.THEM
                "scene" -> MessageRole.SCENE
                else -> return@mapIndexedNotNull null
            }
            ChatMessage(
                turn = index,
                role = role,
                text = text,
                meta = if (role == MessageRole.SCENE) {
                    MessageMeta(
                        title = turn.text("title").ifBlank { "Scene" },
                        check = turn.text("check"),
                        effects = turn.text("effects"),
                    )
                } else {
                    MessageMeta()
                },
            )
        }
    }

    private fun JsonObject.text(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.int(key: String): Int? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.toIntOrNull()

    private fun JsonObject.long(key: String): Long? =
        (this[key] as? JsonPrimitive)?.contentOrNull?.toLongOrNull()

    private fun JsonObject.bool(key: String): Boolean =
        (this[key] as? JsonPrimitive)?.contentOrNull == "true"

    private fun JsonObject.ability(ability: Ability): Int? =
        ((this["abilities"] as? JsonObject)?.get(ability.name) as? JsonPrimitive)?.contentOrNull?.toIntOrNull()
}
