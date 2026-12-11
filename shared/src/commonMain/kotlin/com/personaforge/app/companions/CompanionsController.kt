package com.personaforge.app.companions

import com.personaforge.app.card.CompanionCardCodec
import com.personaforge.app.card.PngCardCodec
import com.personaforge.app.db.GameStore
import com.personaforge.app.platform.nowMillis
import com.personaforge.core.Flavor
import com.personaforge.core.companion.Bond
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.companion.Pronouns
import com.personaforge.core.seed.SeedCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

enum class CompanionError { NAME_REQUIRED, INVALID_CARD }

sealed interface CompanionCreateResult {
    data class Created(val card: CompanionCard) : CompanionCreateResult
    data class Invalid(val reason: CompanionError) : CompanionCreateResult
    data object UpgradeRequired : CompanionCreateResult
}

data class CompanionsState(
    val companions: List<CompanionCard> = SeedCatalog.companions,
    val selectedId: String? = null,
    val error: String? = null,
)

class CompanionsController(
    private val store: GameStore,
    private val flavor: Flavor,
    private val scope: CoroutineScope,
    private val idFactory: () -> String = { "custom-${nowMillis()}" },
) {
    private val roster = SeedCatalog.companions.toMutableList()
    private val _state = MutableStateFlow(CompanionsState(roster.toList()))
    val state: StateFlow<CompanionsState> = _state

    suspend fun load() {
        roster.removeAll { it.custom }
        roster.addAll(store.listCompanions().filter { it.custom })
        publish()
    }

    fun select(id: String?) {
        publish(selectedId = id)
    }

    fun create(
        name: String,
        pronouns: Pronouns = Pronouns.THEY_THEM,
        archetype: String = "",
        sigil: String = "",
        scenario: String = "",
        location: String = "",
        outfit: String = "",
        mood: String = "",
        welcome: String = "",
        guarded: String = "",
        open: String = "",
        exampleDialogue: String = "",
        startingBond: Bond = Bond(40, 35, 20),
    ): CompanionCreateResult {
        val json = buildJsonObject {
            put("name", name)
            put("pronouns", pronouns.wireName())
            put("archetype", archetype)
            put("sigil", sigil)
            put("scenario", scenario)
            put("location", location)
            put("outfit", outfit)
            put("mood", mood)
            put("voice", buildJsonObject {
                put("welcome", welcome)
                put("guarded", guarded)
                put("open", open)
            })
            put("affection", startingBond.affection)
            put("trust", startingBond.trust)
            put("tension", startingBond.tension)
            put("mes_example", exampleDialogue)
        }.toString()
        val card = CompanionCardCodec.decode(json, idFactory).getOrElse {
            return CompanionCreateResult.Invalid(CompanionError.NAME_REQUIRED)
        }
        return add(card)
    }

    fun importJson(text: String): CompanionCreateResult {
        if (flavor == Flavor.PLAYSTORE) return CompanionCreateResult.UpgradeRequired
        val card = CompanionCardCodec.decode(text, idFactory).getOrElse {
            return CompanionCreateResult.Invalid(CompanionError.INVALID_CARD)
        }
        return add(card)
    }

    fun importPng(bytes: ByteArray): CompanionCreateResult {
        if (flavor == Flavor.PLAYSTORE) return CompanionCreateResult.UpgradeRequired
        val card = PngCardCodec.read(bytes).getOrElse {
            return CompanionCreateResult.Invalid(CompanionError.INVALID_CARD)
        }
        return add(card)
    }

    fun exportJson(id: String): String? {
        if (flavor == Flavor.PLAYSTORE) return null
        return roster.firstOrNull { it.id == id }?.let(CompanionCardCodec::encode)
    }

    fun exportPng(id: String, sourcePng: ByteArray): ByteArray? {
        if (flavor == Flavor.PLAYSTORE) return null
        val card = roster.firstOrNull { it.id == id } ?: return null
        return PngCardCodec.write(sourcePng, card)
    }

    private fun add(card: CompanionCard): CompanionCreateResult {
        roster.removeAll { it.id == card.id }
        roster.add(card)
        publish()
        scope.launch { store.saveCompanion(card) }
        return CompanionCreateResult.Created(card)
    }

    private fun publish(selectedId: String? = _state.value.selectedId, error: String? = null) {
        _state.value = CompanionsState(roster.toList(), selectedId, error)
    }

    private fun Pronouns.wireName(): String = when (this) {
        Pronouns.HE_HIM -> "he/him"
        Pronouns.SHE_HER -> "she/her"
        Pronouns.THEY_THEM -> "they/them"
    }
}
