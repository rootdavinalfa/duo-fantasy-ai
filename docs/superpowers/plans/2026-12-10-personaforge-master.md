# PersonaForge Implementation Plan (Master)

> **For agentic workers:** This master plan is not itself a task list. Read `AGENTS.md` first. Execute the four phase plans in order, one task at a time, using `superpowers:subagent-driven-development` or `superpowers:executing-plans`. Every task step is a checkbox (`- [ ]`); when a step passes, tick it in the phase plan and include that edit in the same commit.

**Goal:** Turn the PersonaForge PRD v1.3 into a shipping Kotlin Multiplatform app for Android and Desktop, with on-device inference, a deterministic story RPG, memory, dual distribution flavors, and offline entitlements.

**Architecture:** Four Gradle modules. `:core` is pure Kotlin domain (models, rules, story director, prompt builder, validation). `:shared` is the KMP library (Compose UI, controllers, SQLDelight, Llamatik adapter, downloads, billing, license). `:androidApp` and `:desktopApp` are thin entry points. AGP 9 forbids `com.android.application` in a KMP module, so the split is mandatory. The browser prototype (`app.js`, `data.js`, `index.html`, `styles.css`) is the behavioral and visual reference, not a module.

**Tech Stack:** Kotlin 2.4.21, Compose Multiplatform 1.13.0, AGP 9.5.3, Gradle 9.8.2, JDK 21 toolchain, Llamatik 2.6.0 with GPU backends (`com.llamatik:core`, `:network`, `:server`; Metal on macOS, Vulkan on Android, CUDA/Vulkan on desktop), SQLDelight 2.4.1, Ktor 3.6.1, Okio 3.18.2, kotlinx-serialization 1.13.0, kotlinx-coroutines 1.11.0, WorkManager 2.12.0, RevenueCat purchases-kmp 4.4.0, BouncyCastle 1.87, compileSdk 37 / minSdk 26.

**Spec:** `PRD.md` (v1.3). Behavioral source of truth for prototype semantics: `app.js`, `data.js`; visual tokens: `styles.css` `:root`.

**Plan files (execute in this order):**

1. `docs/superpowers/plans/2026-12-10-personaforge-phase-1-engine.md`
2. `docs/superpowers/plans/2026-12-10-personaforge-phase-2-story-foundation.md`
3. `docs/superpowers/plans/2026-12-10-personaforge-phase-3-story-llm-memory.md`
4. `docs/superpowers/plans/2026-12-10-personaforge-phase-4-flavors-billing.md`

## Task Tracking

Plan checkboxes are the audit trail, not decoration.

- Read `AGENTS.md` before starting any task.
- After a step passes, change its `- [ ]` to `- [x]` in the same phase plan and include that edit in the task's commit.
- The commit examples list only code paths; stage the phase plan file too so the ticked boxes travel with the code.
- Never tick a step without running the verification named in that step. If it cannot run, leave it unchecked and record why in the gate note.
- If implementation changes a decision, edit the plan first, then the code; keep the plan and the repository identical.
- One commit per task; do not bundle tasks or leave ticked boxes uncommitted.

---

## Global Constraints

Copied from the PRD; every task inherits these.

- **Model tiers:** Lite `< 6 GB` RAM → 3B–4B `Q4_K_M` (~2.0–2.8 GB). Standard `6–11 GB` (PRD says 6–8; the 9–11 gap resolves to Standard) → 7B–8B `Q4_K_M`/`IQ4_XS` (~4.2–5.0 GB). Pro `>= 12 GB` → 12B+ `Q4_K_M`/`Q5_K_M` (~7.5+ GB).
- **Context:** 2048–16384 tokens, selectable at 2048/4096/8192/12288/16384.
- **Sampler presets:** Balanced `temperature 0.8, minP 0.05, topP 0.95, repeatPenalty 1.1, context 8192, DC +0, damage +0, reward +0`. Creative RP `1.05, 0.02, 0.98, 1.05, 12288, +2, +2, +2`. Strict Coherence `0.55, 0.10, 0.90, 1.18, 4096, -1, -1, -1`.
- **Memory:** keep the last **12** messages verbatim (default), summarize older turns into `Story So Far`; Lorebook entries inject only when a keyword appears in the **last 3** messages.
- **Bond meters:** Affection, Trust, Tension in `0..100`; tiers Guarded `<25`, Friendly `25–49`, Flirtatious `50–74`, Devoted `>=75`.
- **Storyboard:** 1–4 quests, every quest exactly one required key item with a `find` and `use` location, ability, and DC. The final quest's successful use closes the goal and sets `completed`. No soft lock: a failed find can be retried after rest/return.
- **Player sheet:** six class presets (Fighter, Rogue, Cleric, Wizard, Ranger, Bard), six abilities, HP/AC/speed/proficiency/saves/skills/gold/pack. Sheet persists across stories and restarts.
- **Persistence:** per-story chat, companion, bond, quest statuses, key items, location, completion flag, timestamps. Versioned schema, last-good backup, import of prototype save v4, and migration of v2/v3.
- **Distribution:** `playstore` (SFW companions, safety filter on by default, report action, Play Billing) and `direct` (unrestricted companions/catalog, Ed25519 offline lifetime license). Desktop is always `direct`.
- **Pricing:** $4.99/month, $29.99/year, $49.99 lifetime. Free: 2 companions, 1 active story, 10-message window, affection-only HUD, default preset. Pro: unlimited, full HUD, card import/export, summarizer, lorebooks, sampler tuning, 16K context, LAN offload.
- **KPIs:** first token `< 1.5 s`, `>= 12 tok/s` on a mid-range Snapdragon 7/8 with a 4B `Q4_K_M` model.
- **GPU:** `gpuLayers = -1` (all layers) is the default. macOS desktop uses Llamatik's Metal-enabled artifact; Linux desktop's official JAR includes Vulkan variants. Android must build Llamatik from source with `LLAMATIK_CMAKE_ARGS="-DGGML_VULKAN=ON"` (or `-Pllamatik.cmake.args`); Windows needs `-DGGML_CUDA=ON` for GPU. A build without GPU symbols fails Gate 1. A CPU fallback is allowed only after an explicit user action and must be visible.
- **Build:** compileSdk 37 (Llamatik AAR requires `minCompileSdk=37`), minSdk 26, JDK 21 toolchain, Gradle 9.8.2. `:core` and `:shared` use `com.android.kotlin.multiplatform.library`; `:androidApp` must not be a KMP module.
- **Trust boundary:** the LLM never owns state. It writes prose and storyboard JSON only; Kotlin validates every field and owns checks, rewards, gating, and completion. Imported cards/storyboards are untrusted input and are sanitized/capped.

---

## Module Layout

```text
settings.gradle.kts          include :core, :shared, :androidApp, :desktopApp
build.gradle.kts             plugins declared apply false
gradle/libs.versions.toml    single version catalog
gradle/wrapper/              Gradle 9.8.2
core/                        KMP library, pure domain, no Compose/DB/Ktor
  src/commonMain/kotlin/com/personaforge/core/
  src/commonTest/kotlin/com/personaforge/core/
shared/                      KMP library: UI, controllers, persistence, engine, billing
  src/commonMain/kotlin/com/personaforge/app/
  src/androidMain/kotlin/com/personaforge/app/
  src/jvmMain/kotlin/com/personaforge/app/
  src/commonMain/sqldelight/com/personaforge/db/
  src/commonTest/kotlin/com/personaforge/app/
  src/jvmTest/kotlin/com/personaforge/app/
  src/jvmTest/resources/     prototype save fixture, PNG fixture
androidApp/                  com.android.application, thin
  src/main/kotlin/com/personaforge/android/MainActivity.kt
  src/main/AndroidManifest.xml
  src/playstore/             Play manifest/resources and flavor assets
  src/direct/                Direct manifest/resources and flavor assets
desktopApp/                  kotlin("jvm") + Compose Desktop, thin
  src/main/kotlin/com/personaforge/desktop/Main.kt
```

Dependency direction: `:androidApp` → `:shared` → `:core`; `:desktopApp` → `:shared` → `:core`. `:core` depends only on stdlib, coroutines, serialization, and SQLDelight is **not** in `:core`.

Package roots: `com.personaforge.core.*`, `com.personaforge.app.*`, `com.personaforge.android`, `com.personaforge.desktop`.

Application IDs: playstore `com.personaforge.app`, direct `com.personaforge.unbound`. Namespace for both Android flavors: `com.personaforge.android`. Shared namespace: `com.personaforge.shared`. Core namespace: `com.personaforge.core`.

---

## Shared Contracts

These types and names are used by more than one phase. Later tasks must not rename them without updating every caller and test.

```kotlin
// :core — com.personaforge.core

enum class Flavor { PLAYSTORE, DIRECT }
data class AppConfig(
    val flavor: Flavor,
    val extraCompanions: List<CompanionCard> = emptyList(),
)

enum class ModelTier { LITE, STANDARD, PRO }
fun recommendTier(totalRamGb: Int): ModelTier

data class ModelSpec(
    val id: String,
    val name: String,
    val tier: ModelTier,
    val fileName: String,
    val url: String,
    val sha256: String,
    val sizeBytes: Long,
    val params: String,
    val quant: String,
    val contextLimit: Int,
    val licenseName: String,
    val licenseUrl: String,
    val directOnly: Boolean = false,
)

data class GenerationParams(
    val temperature: Float = 0.8f,
    val minP: Float = 0.05f,
    val topP: Float = 0.95f,
    val topK: Int = 40,
    val repeatPenalty: Float = 1.1f,
    val contextLength: Int = 8192,
    val maxTokens: Int = 256,
    val numThreads: Int = -1,
    val gpuLayers: Int = -1,
    val batchSize: Int = 512,
    val flashAttention: Boolean = false,
)

data class PromptPayload(val system: String, val context: String, val user: String)

sealed interface EngineStatus {
    data object NotLoaded : EngineStatus
    data class Loading(val modelId: String) : EngineStatus
    data class Ready(val modelId: String) : EngineStatus
    data class Error(val message: String) : EngineStatus
}

sealed interface GenerationEvent {
    data class Delta(val text: String) : GenerationEvent
    data class Done(val tokens: Int, val elapsedMs: Long) : GenerationEvent
    data class Failed(val message: String) : GenerationEvent
}

interface InferenceEngine {
    val status: StateFlow<EngineStatus>
    suspend fun load(modelPath: String, params: GenerationParams): LoadResult
    fun generate(prompt: PromptPayload, params: GenerationParams): Flow<GenerationEvent>
    suspend fun generateJson(prompt: PromptPayload, schema: String, params: GenerationParams): String
    fun cancel()
    fun unload()
}
sealed interface LoadResult { data object Ok : LoadResult; data class Failure(val message: String) : LoadResult }
```

```kotlin
// :core — D&D and story

enum class Ability { STR, DEX, CON, INT, WIS, CHA }
data class ClassPreset(
    val id: String, val name: String, val sigil: String, val hitDie: Int,
    val primary: Ability, val armorBase: Int, val dexCap: Int,
    val saves: Set<Ability>, val skills: List<Pair<String, Ability>>,
    val abilities: Map<Ability, Int>, val kit: List<InventoryItem>, val blurb: String,
)
data class InventoryItem(val id: String, val qty: Int)
data class CharacterSheet(
    val name: String, val classId: String, val race: String, val background: String,
    val abilities: Map<Ability, Int>, val xp: Int, val gold: Int, val hp: Int,
    val inventory: List<InventoryItem>,
)

enum class Pronouns { HE_HIM, SHE_HER, THEY_THEM }
enum class ContentRating { SFW, MATURE }
data class Bond(val affection: Int, val trust: Int, val tension: Int)
enum class BondTier { GUARDED, FRIENDLY, FLIRTATIOUS, DEVOTED }
data class CompanionVoice(val welcome: String, val guarded: String, val open: String)
data class CompanionCard(
    val id: String, val name: String, val pronouns: Pronouns, val archetype: String,
    val sigil: String, val custom: Boolean, val avatarPath: String?,
    val scenario: String, val location: String, val outfit: String, val mood: String,
    val voice: CompanionVoice, val exampleDialogue: String, val startingBond: Bond,
    val rating: ContentRating, val lorebookId: String? = null,
)

data class KeyItem(val id: String, val name: String, val description: String, val location: String)
data class Reward(val xp: Int, val gold: Int)
data class Quest(
    val id: String, val title: String, val description: String,
    val findLocation: String, val keyItem: KeyItem, val useLocation: String,
    val ability: Ability, val dc: Int, val damage: Int, val reward: Reward,
    val findSuccess: String, val findFail: String, val useSuccess: String,
)
data class Storyboard(
    val title: String, val premise: String, val goal: String, val setting: String,
    val quests: List<Quest>,
)

enum class QuestStatus { PENDING, ACTIVE, COMPLETE }
enum class QuestStep { FIND, USE, DONE }
enum class StoryStatus { ACTIVE, COMPLETED }
enum class StoryboardSource { PREBUILT, CUSTOM_PACK, IMPORTED, LLM, LLM_FALLBACK }

data class StoryState(
    val id: String, val board: Storyboard, val companionId: String,
    val questIndex: Int, val questStatuses: List<QuestStatus>, val steps: List<QuestStep>,
    val acquiredKeyItems: Set<String>, val location: String, val startLocation: String,
    val bond: Bond, val status: StoryStatus, val completedAt: Long?,
    val flags: Map<String, String>, val summary: String, val summaryThroughTurn: Int,
    val source: StoryboardSource,
)

enum class MessageRole { YOU, THEM, SCENE }
enum class ReplyTone { GUARDED, OPEN }
data class MessageMeta(
    val title: String? = null, val check: String? = null, val effects: String? = null,
    val roll: Int? = null, val tone: ReplyTone? = null, val delta: Bond? = null,
)
data class ChatMessage(
    val turn: Int, val role: MessageRole, val text: String, val meta: MessageMeta = MessageMeta(),
)
data class StorySnapshot(val state: StoryState, val messages: List<ChatMessage>)
data class StorySummary(
    val id: String, val title: String, val companionName: String, val status: StoryStatus,
    val questIndex: Int, val questCount: Int, val updatedAt: Long,
)
```

```kotlin
// :core — controllers' rules

fun interface Dice { fun d20(seed: String): Int }
class SeededDice : Dice

class CharacterRules {
    fun abilityMod(score: Int): Int                 // floor((score - 10) / 2)
    fun levelFor(xp: Int): Int                      // 1 + xp / 10
    fun proficiencyFor(level: Int): Int             // 2 + (level - 1) / 4
    fun maxHp(sheet: CharacterSheet, presets: List<ClassPreset>): Int
    fun armorClass(sheet: CharacterSheet, presets: List<ClassPreset>): Int
}

sealed interface TurnResult {
    data class Progress(
        val state: StoryState, val sheet: CharacterSheet, val scene: ChatMessage,
    ) : TurnResult
    data object NoProgress : TurnResult
}
class StoryDirector(private val dice: Dice) {
    fun resolve(
        state: StoryState, sheet: CharacterSheet, preset: SamplerPreset,
        input: String, turn: Int,
    ): TurnResult
}

enum class Intent { INTIMATE, GUARD, AID, PROBE, NEUTRAL }
class CompanionDirector {
    fun tier(bond: Bond): BondTier
    fun intent(text: String): Intent
    fun delta(intent: Intent, bond: Bond): Bond
    fun tone(bond: Bond, intent: Intent, last: ReplyTone?): ReplyTone
    fun anchor(card: CompanionCard, tone: ReplyTone): String
}

data class SamplerPreset(
    val id: String, val name: String, val params: GenerationParams,
    val storyDcDelta: Int, val storyDamageDelta: Int, val storyRewardDelta: Int,
    val flavorLine: String,
)
```

```kotlin
// :shared — persistence and platform

interface GameStore {
    suspend fun loadCharacter(): CharacterSheet?
    suspend fun saveCharacter(sheet: CharacterSheet)
    suspend fun listCompanions(): List<CompanionCard>
    suspend fun saveCompanion(card: CompanionCard)
    suspend fun deleteCompanion(id: String)
    suspend fun listStories(): List<StorySummary>
    suspend fun loadStory(id: String): StorySnapshot?
    suspend fun saveStory(snapshot: StorySnapshot)
    suspend fun saveTurn(snapshot: StorySnapshot, sheet: CharacterSheet, turn: Int)
    suspend fun deleteStory(id: String)
    suspend fun saveSnapshot(storyId: String, turn: Int, state: StoryState)
    suspend fun loadSnapshot(storyId: String, turn: Int): StoryState?
    suspend fun clearSnapshots(storyId: String)
    suspend fun saveSetting(key: String, value: String)
    suspend fun setting(key: String): String?
}

interface EntitlementProvider {
    val entitlement: StateFlow<Entitlement>
    suspend fun refresh()
}
data class Entitlement(val pro: Boolean, val source: EntitlementSource)
enum class EntitlementSource { NONE, STORE, LICENSE }
enum class ProFeature { EXTRA_COMPANIONS, UNLIMITED_STORIES, FULL_HUD, CARD_IO, SUMMARIZER, LOREBOOKS, SAMPLER_TUNING, LONG_CONTEXT, LAN_OFFLOAD, REGENERATE, BRANCHING }
```

Platform entry (in `:shared`):

```kotlin
@Composable fun App(config: AppConfig, platform: PlatformContext, deps: AppDependencies = rememberDeps(config, platform))
expect class PlatformContext
```

`AppDependencies` is a plain class holding `GameStore`, `InferenceEngine`, `ModelManager`, `EntitlementProvider`, `SamplerPreset`, `Flavor`, a `CoroutineScope`, and `now: () -> Long`. Tests construct it with fakes; `rememberDeps` builds the production graph.

---

## Phase Map

| Phase | Tasks | Working software at the gate | Plan |
|---|---|---|---|
| 1 Engine | 12 | Android + Desktop app streams a downloaded GGUF on GPU, BYOM works, models/presets persist, installers build | phase-1 |
| 2 Story foundation | 14 | Full setup wizard, sheet, companions, six campaigns, deterministic checks/completion, per-story saves, prototype v4 import | phase-2 |
| 3 Story LLM + memory | 10 | LLM storyboards with validation/fallback, rolling summary, lorebooks, regenerate/rewind/branch, LAN desktop inference | phase-3 |
| 4 Flavors + billing | 10 | Playstore/direct builds with real content gating, safety/report, age gate, RevenueCat purchases, offline license, release CI, prototype UI parity | phase-4 |

Gates are cumulative. Do not start Phase 2 before Phase 1's gate passes on a real Android device and desktop.

### Gate 1

> **2026-12-11 reprioritization:** the user made Desktop the active target and moved Android checks to `docs/superpowers/notes/2026-12-11-android-backlog.md`. Desktop must still pass its half of Gate 1 before Phase 2; Android must pass before any Android release.

- `./gradlew :core:jvmTest :shared:jvmTest` green.
- `./gradlew :androidApp:assemblePlaystoreDebug` and `:desktopApp:packageDistributionForCurrentOS` green.
- `bash scripts/verify-llamatik-gpu.sh` passes: the Android AAR contains Vulkan symbols and the macOS JVM native contains Metal symbols.
- Desktop and a mid-range Android device load a real 3B/7B GGUF with `gpuLayers = -1` and stream a reply.
- Desktop logs show `ggml_metal` (macOS) or `ggml_vulkan` (Linux); Android `logcat` shows the Vulkan backend after a prompt. Record the log lines and the exact device/OS.
- TTFT/tok-s shown in Engine is recorded. If it misses the KPI, tune threads/context or record the device as unsupported; do not mark the gate passed with a CPU-only run.
- Kill the app at ~50% download, relaunch, and the download resumes from that byte, not zero.
- Corrupt the `.gguf` (flip a byte) and install refuses it with a checksum error.

### Gate 2

- Complete The Gilded Archive in 12–15 actions on both platforms with canned or LLM replies; complete flag set; free play changes nothing.
- Restart resets only the story; sheet/level/gold/pack persist.
- Import the committed prototype v4 save; stories, companions, character, and meters appear.
- Kill the app mid-turn and reopen: the story is at the last committed turn, never a half-written state.

### Gate 3

- Create a custom story with the LLM, validate the board, play it to completion; a forced invalid JSON falls back to a setting pack.
- A 40-message campaign keeps a coherent summary and only the last 12 messages verbatim.
- Phone streams from the desktop server over LAN after pairing; unplugging the desktop shows an actionable error and no duplicated text.
- Regenerate/rewind/branch produce no double rewards.

### Gate 4

- Playstore AAB contains no direct-only companion content; direct APK does.
- Play Billing sandbox purchase unlocks Pro and survives reinstall; refund relocks after refresh.
- Tampered/wrong-SKU license rejected; valid lifetime key unlocks desktop offline.
- Safety report JSON contains no message text; age gate blocks until accepted.
- The UI parity checklist is filled at desktop (1440×900) and phone (412×915) widths: every screen matches the prototype’s hierarchy, spacing and type scale.

Manual stores steps (Play Console, RevenueCat dashboard, Paddle, Apple) are listed at the end of Phase 4 and are not automatable.

---

## Cross-Phase Decisions

1. **Llamatik is used at the `:core` layer only.** `com.llamatik:core` gives `LlamaBridge`; `:network` gives `LlamatikServerClient` + mDNS; `:server` gives `installLlamatikServer`. Do not depend on `:sdk` (agent/RAG framework is unused and drags its own persistence).
2. **One generation at a time.** `LlamaBridge` is global native state. `LlamatikEngine` confines every call to `Dispatchers.Default.limitedParallelism(1)` and guards with a `Mutex`. UI cancellation calls `nativeCancelGenerate()`.
3. **No KV session reuse in chat.** The state header changes every turn, so each turn sends the full assembled prompt through `generateStreamWithContext`. Model load is reused. This trades prefill time for correctness; Gate 1 measures whether it meets the KPI before optimizing.
4. **`min_p` is not exposed by Llamatik 2.6.0.** `updateGenerateParams` has temperature/topP/topK/repeatPenalty only. `GenerationParams.minP` is persisted and exported, and the Engine slider is disabled with “Not supported by the installed engine”. Do not fake it with topP. If a later Llamatik exposes it, map it in one place and enable the slider.
5. **The story director is deterministic.** Seeded d20 (`SeededDice`, FNV-1a + xorshift like `app.js:335-349`), integer state, no LLM parsing. Prompt text is derived from state; state never comes from prose.
6. **Checks are snapshot-safe.** A `story_snapshot` row is written after every committed turn so regenerate/rewind/branch restores state and cannot double-apply XP/gold/bond.
7. **Android app flavors, not shared flavors.** AGP 9's KMP library plugin has a single variant. Content is filtered at runtime by `AppConfig.flavor`; direct-only assets are excluded from the playstore APK at packaging time (Phase 4).
8. **Desktop gamepad is out of scope.** Android controller D-pad/A/B works through key events; desktop supports keyboard (Escape/arrows/Enter) and mouse. The PRD's gamepad wording comes from the browser prototype; pretending a cross-platform gamepad layer exists would be false. Revisit only if users ask.
9. **iOS is deferred.** The PRD lists it, but the chosen first targets are Android + Desktop. `:core`/`:shared` stay iOS-ready (no JVM-only APIs in common code); an `iosApp` + `iosMain` actuals track starts after Phase 4.
10. **No telemetry.** Privacy is the product. KPIs are measured by the local benchmark screen and store consoles, not an analytics SDK.
11. **GPU is a build requirement, not a runtime toggle.** macOS desktop is Metal-enabled in the official artifact; Linux desktop's official JAR includes Vulkan variants; Android must use a Llamatik source build with `LLAMATIK_CMAKE_ARGS="-DGGML_VULKAN=ON"`; Windows needs a CUDA source build with `-DGGML_CUDA=ON`. `gpuLayers` defaults to `-1`. A CPU run is allowed only after an explicit user action, is labeled in the UI, and fails the GPU gate if it was the only path tested.

---

## Review Focus (program level)

These are the failures most likely to reach a user even if every task's tests pass. Each is pinned to a task below.

1. **Silent CPU fallback** — `gpuLayers = -1` is set, but the native binary has no GPU backend, so the app answers slowly and looks fine. Task 1.7 verifies GPU symbols; Task 1.12 checks the native logs on device.
2. **`min_p` silence** — a user sets Min-P and sees no effect. Task 1.11 disables it with a visible reason; Task 3's gate records the limitation.
3. **SDK 37 / Llamatik AAR mismatch** — a fresh clone cannot resolve Android because `platforms;android-37.0` is only on the canary channel. Task 1.1 installs it explicitly and verifies a clean build.
4. **Silent story soft-lock** — a failed check or a wrong location leaves no path forward. Task 2.6 tests failure→retry→success and downed→rest→retry.
5. **Half-written save on kill** — chat says one thing, bonds/rewards say another. Tasks 2.5 and 2.8 write state+message in one transaction and test kill points.
6. **Mid-stream flavor leak** — a direct-only companion or explicit line appears in the playstore build. Phase 4 tasks test runtime filtering and APK contents, not just the policy function.
7. **Pro gating loses data** — a refunded user loses stories or custom companions. Task 4.4 tests that gating hides access but never deletes rows.
8. **LAN endpoint open to the whole network** — any device can use the desktop GPU. Task 3.7 requires pairing approval and a bearer token.
9. **Prompt budget overflow** — long campaigns throw context errors. Task 3.2 trims history by budget, keeping the card, state, and summary.

---

## Out of Scope (explicit)

- Encrypted backup export (mentioned in the PRD architecture diagram, no numbered FR). Add only if users ask; SQLite + OS backup is the current answer.
- Custom companion editing/deletion (PRD §3.8 says not in prototype scope; production keeps create/import/export).
- Full D&D combat, spells, equipment slots, multiclassing.
- Cloud sync, accounts, telemetry, remote moderation.
- iOS, web, and game console targets.
- Automatic storyboard image generation, voice/TTS, or avatar generation.
- A hosted catalog service; direct catalog URLs are user/config supplied.

---

## Verification Commands

```bash
./gradlew :core:jvmTest
./gradlew :shared:jvmTest
./gradlew :androidApp:assemblePlaystoreDebug :androidApp:assembleDirectDebug
./gradlew :desktopApp:run
./gradlew :desktopApp:packageDistributionForCurrentOS
./gradlew :androidApp:bundlePlaystoreRelease   # Phase 4, needs signing for release
```

A clean machine needs:

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/amazon-corretto-17.jdk/Contents/Home
"$HOME/Library/Android/sdk/cmdline-tools/latest/bin/sdkmanager" --channel=3 \
  "platforms;android-37.0" "build-tools;37.0.0"
```

`local.properties` holds `sdk.dir` and is gitignored. Do not commit keystores, API keys, or the license private key.
