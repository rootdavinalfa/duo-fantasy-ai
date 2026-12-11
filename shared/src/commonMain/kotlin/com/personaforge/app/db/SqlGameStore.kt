package com.personaforge.app.db

import com.personaforge.app.platform.nowMillis
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.chat.MessageRole
import com.personaforge.core.companion.CompanionCard
import com.personaforge.core.story.StorySnapshot
import com.personaforge.core.story.StoryState
import com.personaforge.core.story.StorySummary
import com.personaforge.db.PersonaforgeDb

class SqlGameStore(
    private val db: PersonaforgeDb,
    private val now: () -> Long = ::nowMillis,
) : GameStore {
    override suspend fun loadCharacter(): CharacterSheet? =
        db.gameQueries.selectCharacter().executeAsOneOrNull()?.let(StoryCodec::decodeSheet)

    override suspend fun saveCharacter(sheet: CharacterSheet) {
        db.gameQueries.saveCharacter(StoryCodec.encodeSheet(sheet), now())
    }

    override suspend fun listCompanions(): List<CompanionCard> =
        db.gameQueries.listCompanions().executeAsList().map(StoryCodec::decodeCompanion)

    override suspend fun saveCompanion(card: CompanionCard) {
        db.gameQueries.saveCompanion(
            card.id,
            StoryCodec.encodeCompanion(card),
            if (card.custom) 1L else 0L,
            card.rating.name,
            now(),
        )
    }

    override suspend fun deleteCompanion(id: String) {
        db.gameQueries.deleteCompanion(id)
    }

    override suspend fun listStories(): List<StorySummary> =
        db.gameQueries.selectStories().executeAsList().mapNotNull { row ->
            val state = runCatching { StoryCodec.decode(row.json) }.getOrNull() ?: return@mapNotNull null
            val companionName = db.gameQueries.selectCompanion(state.companionId).executeAsOneOrNull()
                ?.let { runCatching { StoryCodec.decodeCompanion(it).name }.getOrNull() }
                ?: state.companionId
            StorySummary(
                id = state.id,
                title = state.board.title,
                companionName = companionName,
                status = state.status,
                questIndex = state.questIndex,
                questCount = state.board.quests.size,
                updatedAt = row.updated_at,
            )
        }

    override suspend fun loadStory(id: String): StorySnapshot? {
        val stateJson = db.gameQueries.selectStory(id).executeAsOneOrNull() ?: return null
        val messages = db.gameQueries.selectMessages(id).executeAsList().map { message ->
            ChatMessage(
                turn = message.turn_index.toInt(),
                role = MessageRole.valueOf(message.role),
                text = message.text,
                meta = StoryCodec.decodeMeta(message.meta_json),
            )
        }
        return StorySnapshot(StoryCodec.decode(stateJson), messages)
    }

    override suspend fun saveStory(snapshot: StorySnapshot) {
        val timestamp = now()
        val state = StoryCodec.encode(snapshot.state)
        val status = snapshot.state.status.name
        db.transaction {
            db.gameQueries.insertStory(snapshot.state.id, state, status, timestamp, timestamp)
            db.gameQueries.updateStory(state, status, timestamp, snapshot.state.id)
            db.gameQueries.deleteMessages(snapshot.state.id)
            snapshot.messages.forEach { message ->
                db.gameQueries.insertMessage(
                    snapshot.state.id,
                    message.turn.toLong(),
                    message.role.name,
                    message.text,
                    StoryCodec.encodeMeta(message.meta),
                    timestamp,
                )
            }
        }
    }

    override suspend fun saveTurn(snapshot: StorySnapshot, sheet: CharacterSheet, turn: Int) {
        val timestamp = now()
        val state = StoryCodec.encode(snapshot.state)
        val status = snapshot.state.status.name
        db.transaction {
            db.gameQueries.insertStory(snapshot.state.id, state, status, timestamp, timestamp)
            db.gameQueries.updateStory(state, status, timestamp, snapshot.state.id)
            db.gameQueries.deleteMessages(snapshot.state.id)
            snapshot.messages.forEach { message ->
                db.gameQueries.insertMessage(
                    snapshot.state.id,
                    message.turn.toLong(),
                    message.role.name,
                    message.text,
                    StoryCodec.encodeMeta(message.meta),
                    timestamp,
                )
            }
            db.gameQueries.saveSnapshot(snapshot.state.id, turn.toLong(), state)
            db.gameQueries.saveCharacter(StoryCodec.encodeSheet(sheet), timestamp)
        }
    }

    override suspend fun deleteStory(id: String) {
        db.transaction {
            db.gameQueries.deleteMessages(id)
            db.gameQueries.deleteSnapshots(id)
            db.gameQueries.deleteStory(id)
        }
    }

    override suspend fun saveSnapshot(storyId: String, turn: Int, state: StoryState) {
        db.gameQueries.saveSnapshot(storyId, turn.toLong(), StoryCodec.encode(state))
    }

    override suspend fun loadSnapshot(storyId: String, turn: Int): StoryState? =
        db.gameQueries.selectSnapshot(storyId, turn.toLong()).executeAsOneOrNull()
            ?.let(StoryCodec::decode)

    override suspend fun clearSnapshots(storyId: String) {
        db.gameQueries.deleteSnapshots(storyId)
    }

    override suspend fun saveSetting(key: String, value: String) {
        db.settingsQueries.upsert(key, value)
    }

    override suspend fun setting(key: String): String? =
        db.settingsQueries.selectValue(key).executeAsOneOrNull()
}
