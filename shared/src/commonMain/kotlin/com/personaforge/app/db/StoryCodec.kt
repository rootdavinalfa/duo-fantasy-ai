package com.personaforge.app.db

import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.chat.MessageMeta
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.story.StoryState
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object StoryCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(state: StoryState): String = json.encodeToString(state)
    fun decode(text: String): StoryState = json.decodeFromString(text)

    fun encodeCompanion(card: CompanionCard): String = json.encodeToString(card)
    fun decodeCompanion(text: String): CompanionCard = json.decodeFromString(text)

    fun encodeSheet(sheet: CharacterSheet): String = json.encodeToString(sheet)
    fun decodeSheet(text: String): CharacterSheet = json.decodeFromString(text)

    fun encodeMeta(meta: MessageMeta): String = json.encodeToString(meta)
    fun decodeMeta(text: String): MessageMeta = json.decodeFromString(text)
}
