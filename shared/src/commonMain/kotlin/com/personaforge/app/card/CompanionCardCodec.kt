package com.personaforge.app.card

import com.personaforge.core.companion.Bond
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.companion.CompanionVoice
import com.personaforge.core.companion.ContentRating
import com.personaforge.core.companion.Pronouns
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * The PRD §3.8 flat card schema, with SillyTavern V2 import.
 * Input is untrusted: every field is capped, trimmed, and defaulted.
 */
object CompanionCardCodec {
    private const val MAX_INPUT_BYTES = 1024 * 1024
    private val json = Json { ignoreUnknownKeys = true }

    fun decode(text: String, idFactory: () -> String): Result<CompanionCard> {
        if (text.encodeToByteArray().size > MAX_INPUT_BYTES) {
            return failure("Companion card is larger than 1 MiB.")
        }
        val root = try {
            json.parseToJsonElement(text)
        } catch (error: SerializationException) {
            return failure("Companion card is not valid JSON.")
        }
        val document = root as? JsonObject ?: return failure("Companion card must be a JSON object.")
        val source = if (document.text("spec") == "chara_card_v2") {
            document["data"] as? JsonObject ?: return failure("SillyTavern card has no data object.")
        } else {
            document
        }

        val name = source.text("name").take(40)
        if (name.isBlank()) return failure("Companion needs at least a name.")
        val voiceSource = source["voice"] as? JsonObject
        val voice = CompanionVoice(
            welcome = (voiceSource?.text("welcome") ?: source.text("welcome")).ifBlank { source.text("first_mes") }
                .take(400).ifBlank { "*$name falls in beside you.* \"Then we go together.\"" },
            guarded = (voiceSource?.text("guarded") ?: source.text("guarded"))
                .take(400).ifBlank { "*$name weighs your words.* \"A fine plan. Until it isn't.\"" },
            open = (voiceSource?.text("open") ?: source.text("open"))
                .take(400).ifBlank { "*$name almost smiles.* \"You make the impossible sound possible.\"" },
        )
        val id = source.text("id").takeIf { it.matches(Regex("^custom-[a-z0-9-]{3,}$")) } ?: idFactory()

        return Result.success(
            CompanionCard(
                id = id,
                name = name,
                pronouns = source.pronouns(),
                archetype = source.text("archetype").take(40).ifBlank { "Wanderer" },
                sigil = source.text("sigil").take(20).ifBlank { "wand" },
                custom = true,
                avatarPath = null,
                scenario = (source.text("scenario").ifBlank { source.text("description") })
                    .take(300).ifBlank { "$name keeps their own counsel." },
                location = source.text("location").take(60).ifBlank { "At your side" },
                outfit = source.text("outfit").take(40).ifBlank { "Road clothes" },
                mood = source.text("mood").take(30).ifBlank { "Watchful" },
                voice = voice,
                exampleDialogue = source.text("mes_example"),
                startingBond = Bond(
                    affection = source.meter("affection", 40),
                    trust = source.meter("trust", 35),
                    tension = source.meter("tension", 20),
                ),
                rating = ContentRating.SFW,
                lorebookId = null,
            ),
        )
    }

    fun encode(card: CompanionCard): String = buildJsonObject {
        put("id", card.id)
        put("name", card.name)
        put("pronouns", card.pronouns.wireName())
        put("archetype", card.archetype)
        put("sigil", card.sigil)
        put("scenario", card.scenario)
        put("location", card.location)
        put("outfit", card.outfit)
        put("mood", card.mood)
        put("voice", buildJsonObject {
            put("welcome", card.voice.welcome)
            put("guarded", card.voice.guarded)
            put("open", card.voice.open)
        })
        put("affection", card.startingBond.affection)
        put("trust", card.startingBond.trust)
        put("tension", card.startingBond.tension)
        put("mes_example", card.exampleDialogue)
    }.toString()

    private fun failure(message: String): Result<CompanionCard> =
        Result.failure(IllegalArgumentException(message))

    private fun JsonObject.text(key: String): String =
        (this[key] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()

    private fun JsonObject.meter(key: String, fallback: Int): Int =
        this[key].let { (it as? JsonPrimitive)?.contentOrNull?.toIntOrNull() ?: fallback }.coerceIn(0, 100)

    private fun JsonObject.pronouns(): Pronouns = when (text("pronouns")) {
        "he/him" -> Pronouns.HE_HIM
        "she/her" -> Pronouns.SHE_HER
        else -> Pronouns.THEY_THEM
    }

    private fun Pronouns.wireName(): String = when (this) {
        Pronouns.HE_HIM -> "he/him"
        Pronouns.SHE_HER -> "she/her"
        Pronouns.THEY_THEM -> "they/them"
    }
}

object PngCardCodec {
    private const val MAX_INPUT_BYTES = 16 * 1024 * 1024

    @OptIn(ExperimentalEncodingApi::class)
    fun read(bytes: ByteArray): Result<CompanionCard> {
        if (bytes.size > MAX_INPUT_BYTES) {
            return Result.failure(IllegalArgumentException("PNG is larger than 16 MiB."))
        }
        val text = runCatching { PngTextChunk.read(bytes, "chara") }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("PNG has no chara metadata."))
        val decoded = try {
            Base64.Default.decode(text.trim())
        } catch (error: IllegalArgumentException) {
            return Result.failure(IllegalArgumentException("chara metadata is not valid base64.", error))
        }
        val cardJson = decoded.decodeToString()
        return CompanionCardCodec.decode(cardJson) {
            "custom-png-${cardJson.hashCode().toUInt().toString(16)}"
        }
    }

    @OptIn(ExperimentalEncodingApi::class)
    fun write(png: ByteArray, card: CompanionCard): ByteArray {
        val payload = Base64.Default.encode(CompanionCardCodec.encode(card).encodeToByteArray())
        return PngTextChunk.insert(png, "chara", payload)
    }
}
