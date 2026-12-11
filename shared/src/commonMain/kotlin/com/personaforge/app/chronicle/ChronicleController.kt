package com.personaforge.app.chronicle

import com.personaforge.app.chat.EngineStats
import com.personaforge.app.db.GameStore
import com.personaforge.core.character.CharacterRules
import com.personaforge.core.character.CharacterSheet
import com.personaforge.core.character.ClassPresets
import com.personaforge.core.chat.ChatMessage
import com.personaforge.core.chat.MessageMeta
import com.personaforge.core.chat.MessageRole
import com.personaforge.core.companion.Bond
import com.personaforge.core.companion.CompanionDirector
import com.personaforge.core.inference.EngineStatus
import com.personaforge.core.inference.GenerationEvent
import com.personaforge.core.inference.GenerationParams
import com.personaforge.core.inference.InferenceEngine
import com.personaforge.core.inference.SamplerPresets
import com.personaforge.core.inference.SamplerPreset
import com.personaforge.core.prompt.PromptBuilder
import com.personaforge.core.seed.SeedCatalog
import com.personaforge.core.story.ChipGenerator
import com.personaforge.core.story.SeededDice
import com.personaforge.core.story.StoryDirector
import com.personaforge.core.story.StorySnapshot
import com.personaforge.core.story.StoryState
import com.personaforge.core.story.StoryStatus
import com.personaforge.core.story.TurnResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.TimeSource

class ChronicleController(
    private val engine: InferenceEngine,
    private val store: GameStore,
    private val scope: CoroutineScope,
    private val preset: SamplerPreset = SamplerPresets.balanced,
    private val storyDirector: StoryDirector = StoryDirector(SeededDice()),
    private val companionDirector: CompanionDirector = CompanionDirector(),
    private val promptBuilder: PromptBuilder = PromptBuilder(),
    private val params: GenerationParams = GenerationParams(),
    private val canned: CannedReplySource = CannedReplySource(),
) {
    private val _state = MutableStateFlow(ChronicleState())
    val state: StateFlow<ChronicleState> = _state

    private val rules = CharacterRules()
    private val mutex = Mutex()
    private var job: Job? = null

    suspend fun load(storyId: String) {
        val snapshot = store.loadStory(storyId) ?: return
        val card = store.listCompanions().firstOrNull { it.id == snapshot.state.companionId }
            ?: SeedCatalog.companion(snapshot.state.companionId)
            ?: SeedCatalog.companions.first()
        val sheet = store.loadCharacter() ?: defaultSheet()
        _state.value = ChronicleState(
            story = snapshot.state,
            sheet = sheet,
            card = card,
            messages = snapshot.messages,
            chips = ChipGenerator.forStory(snapshot.state, card),
        )
    }

    fun send(text: String) {
        val input = text.trim()
        val current = _state.value
        val startStory = current.story
        val startSheet = current.sheet
        val card = current.card
        if (input.isEmpty() || current.streaming || startStory == null || startSheet == null || card == null) return
        if (startSheet.hp <= 0) return

        val turn = current.messages.count { it.role == MessageRole.YOU } + 1
        val history = current.messages
        var messages = history + ChatMessage(turn = turn, role = MessageRole.YOU, text = input)
        _state.update { it.copy(messages = messages, streaming = true, streamingText = "", error = null) }

        job = scope.launch {
            mutex.withLock {
                var story = startStory
                var sheet = startSheet
                var progressed = false
                var appliedDelta: Bond? = null
                val wasCompleted = story.status == StoryStatus.COMPLETED

                val resolved = storyDirector.resolve(story, sheet, preset, input, turn)
                if (resolved is TurnResult.Progress) {
                    story = resolved.state
                    sheet = resolved.sheet
                    progressed = true
                    messages = messages + resolved.scene
                    _state.update { it.copy(story = story, sheet = sheet, messages = messages) }
                }

                val intent = companionDirector.intent(input)
                val lastTone = messages.lastOrNull { it.role == MessageRole.THEM }?.meta?.tone
                val tone = companionDirector.tone(story.bond, intent, lastTone)
                val delta = companionDirector.delta(intent, story.bond)
                val completedThisTurn = !wasCompleted && story.status == StoryStatus.COMPLETED
                if (!wasCompleted && !completedThisTurn) {
                    story = story.copy(bond = story.bond.applying(delta))
                    appliedDelta = delta
                }

                var stats: EngineStats? = null
                var replyText: String? = null
                if (engine.status.value !is EngineStatus.Ready) {
                    replyText = canned.reply(card, tone)
                } else {
                    val mark = TimeSource.Monotonic.markNow()
                    var firstTokenMs: Long? = null
                    val buffer = StringBuilder()
                    try {
                        engine.generate(
                            promptBuilder.chat(card, sheet, story, history, input),
                            params,
                        ).collect { event ->
                            when (event) {
                                is GenerationEvent.Delta -> {
                                    if (firstTokenMs == null) {
                                        firstTokenMs = mark.elapsedNow().inWholeMilliseconds
                                    }
                                    buffer.append(event.text)
                                    _state.update { it.copy(streamingText = buffer.toString()) }
                                }
                                is GenerationEvent.Done -> stats = EngineStats(
                                    firstTokenMs = firstTokenMs ?: 0,
                                    tokens = event.tokens,
                                    elapsedMs = event.elapsedMs,
                                )
                                is GenerationEvent.Failed -> _state.update {
                                    it.copy(error = event.message)
                                }
                            }
                        }
                        replyText = buffer.toString().ifBlank { null }
                    } catch (cancelled: CancellationException) {
                        val partial = buffer.toString()
                        if (partial.isNotBlank()) {
                            messages = messages + ChatMessage(
                                turn = turn,
                                role = MessageRole.THEM,
                                text = partial,
                                meta = MessageMeta(tone = tone, delta = appliedDelta),
                            )
                        }
                        _state.update {
                            it.copy(messages = messages, streaming = false, streamingText = "")
                        }
                        throw cancelled
                    } catch (error: Exception) {
                        _state.update {
                            it.copy(error = error.message ?: "Generation failed")
                        }
                    }
                }

                if (replyText != null) {
                    messages = messages + ChatMessage(
                        turn = turn,
                        role = MessageRole.THEM,
                        text = replyText,
                        meta = MessageMeta(tone = tone, delta = appliedDelta),
                    )
                }
                _state.update {
                    it.copy(
                        story = story,
                        sheet = sheet,
                        messages = messages,
                        chips = ChipGenerator.forStory(story, card),
                        streaming = false,
                        streamingText = "",
                        stats = stats,
                    )
                }
                store.saveStory(StorySnapshot(story, messages))
                store.saveSnapshot(story.id, turn, story)
                if (progressed) store.saveCharacter(sheet)
            }
        }
    }

    fun stop() {
        job?.cancel()
        engine.cancel()
    }

    fun useItem(id: String) {
        val current = _state.value
        val sheet = current.sheet ?: return
        val updated = rules.useConsumable(sheet, id, rules.maxHp(sheet, ClassPresets.all))
        if (updated == sheet) return
        _state.update { it.copy(sheet = updated) }
        scope.launch { store.saveCharacter(updated) }
    }

    fun longRest() {
        val current = _state.value
        val sheet = current.sheet ?: return
        val updated = sheet.copy(hp = rules.maxHp(sheet, ClassPresets.all))
        _state.update { it.copy(sheet = updated) }
        scope.launch { store.saveCharacter(updated) }
    }

    private fun defaultSheet(): CharacterSheet {
        val preset = ClassPresets.byId("fighter")
        val base = CharacterSheet(
            name = "Rowan Vale",
            classId = preset.id,
            race = "Human",
            background = "Soldier",
            abilities = preset.abilities,
            xp = 0,
            gold = 0,
            hp = 0,
            inventory = preset.kit,
        )
        return base.copy(hp = rules.maxHp(base, ClassPresets.all))
    }

    private fun Bond.applying(delta: Bond): Bond = Bond(
        affection = (affection + delta.affection).coerceIn(0, 100),
        trust = (trust + delta.trust).coerceIn(0, 100),
        tension = (tension + delta.tension).coerceIn(0, 100),
    )
}
