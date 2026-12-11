# Phase 3 — Story LLM, Memory, Branching, and LAN Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` (recommended) or `superpowers:executing-plans`. Steps use checkbox syntax.
>
> **Tracking:** Read `AGENTS.md` first. As each step passes, change its `- [ ]` to `- [x]` in this file and include that edit in the same commit. Never tick a step without running its verification.

**Goal:** Replace pack-composed custom stories with validated LLM storyboards, keep long campaigns coherent with rolling summaries and lorebooks, support regenerate/rewind/branch without double rewards, and stream inference from the desktop GPU to the phone over LAN with pairing.

**Architecture:** `StoryboardService` uses Llamatik's schema-constrained JSON and a one-repair attempt, then falls back to a setting pack. `PromptBuilder.assemble` builds system → state header → card → summary → lore → last-N history within a token budget. `StorySummarizer` runs after a reply, never blocks chat. Branching restores a `story_snapshot` row and writes a new story id. LAN uses the published `com.llamatik:server` + `:network` modules, mDNS discovery, and per-device pairing.

**Tech Stack:** Phase 1–2 stack plus `com.llamatik:server`, `com.llamatik:network`, Ktor server/CIO, mDNS, JSON Schema.

**Spec:** `PRD.md` §3.3, §3.6.4–3.6.5, §3.7, §3.4, §4.2; master `docs/superpowers/plans/2026-12-10-personaforge-master.md` §Global Constraints, §Cross-Phase Decisions 3–6.

## Global Constraints (Phase 3)

- Window 12 verbatim; summarizer only for older turns; summary is persistent and capped at 1200 chars.
- Lorebook injection only for keywords in the last 3 messages; max 3 entries / 800 chars.
- 1–4 quests; final use closes the goal; invalid LLM output is rejected, never trusted.
- Regenerate/rewind/branch restore a snapshot before re-running; no double XP/gold/bond.
- LAN is paired: every endpoint except pairing/root needs a bearer token; the desktop approves each device.
- LLM prompts are built from state; responses are prose only. No JSON/state parsing from narration.

## Review Focus (Phase 3)

1. **Invalid JSON twice** — the story must still start from a pack fallback. Task 3.4.
2. **Context overflow on a 40-message campaign** — trim history, keep card/state/summary. Task 3.2.
3. **Summarizer failure** — chat continues; summary retries next turn. Task 3.1.
4. **Lore leak** — a keyword in an old message must not inject. Task 3.3.
5. **Open LAN endpoint** — unpaired `GET /v1/models` is 401, not 200. Task 3.7.
6. **Regenerate doubles rewards** — snapshot restore prevents it. Task 3.6.
7. **LAN reconnect duplicates text** — use the client's resumable stream, never append a replayed prefix twice. Task 3.8.

---

### Task 3.1: Memory Policy and Story Summarizer

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/memory/MemoryPolicy.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/memory/StorySummarizer.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/ChronicleController.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/memory/MemoryPolicyTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/memory/StorySummarizerTest.kt`

**Interfaces:**
- Consumes: `ChatMessage`, `InferenceEngine`, `CompanionCard`.
- Produces: `MemoryPolicy(window: Int = 12)` with `recent(messages)`, `older(messages)`, `shouldSummarize(messages)`; `StorySummarizer.summarize(previous, older, card): String?`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun twelve_recent_and_older_split() {
    val messages = (1..15).map { turn(it) }
    assertEquals(12, MemoryPolicy().recent(messages).size)
    assertEquals(listOf(1, 2, 3), MemoryPolicy().older(messages).map { it.turn })
    assertTrue(MemoryPolicy().shouldSummarize(messages))
    assertFalse(MemoryPolicy().shouldSummarize(messages.take(12)))
}

@Test fun summary_failure_keeps_previous_text() = runTest {
    val s = StorySummarizer(fakeEngineThatFails())
    val result = s.summarize("old summary", messages.take(3), card())
    assertNull(result)
    assertEquals("old summary", stateAfterFailure.summary)
}

@Test fun summary_replaces_older_and_advances_marker() = runTest {
    val c = controller(engine = fakeSummary("They found the seal."), history = (1..15).map { turn(it) })
    c.load("s1"); c.send("Hello"); advanceUntilIdle()
    assertEquals("They found the seal.", c.state.value.story!!.summary)
    assertEquals(3, c.state.value.story!!.summaryThroughTurn)
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.memory.MemoryPolicyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

`MemoryPolicy` keeps the last 12 by list order; `older` is everything before. `StorySummarizer` builds a summarizer prompt (`Summarize this private roleplay transcript in 3–5 third-person sentences. Preserve names, promises, items, injuries, and unresolved threads. Do not invent facts or write dialogue.`) with the previous summary and the older messages, calls `engine.generate`, accumulates `Delta`, aborts on `Failed`/cancellation, trims whitespace, and caps at 1200 chars. It must never throw.

In `ChronicleController`, after a successful reply and `saveStory`, if `policy.shouldSummarize(messages)` and entitlements allow `SUMMARIZER`, launch the summarizer on the controller scope, update `state.summary` + `summaryThroughTurn = older.last().turn`, and save again. Summarization failure is silent except a debug flag; retry on the next turn. Free tier keeps a 10-message window with no summary (see Task 3.9).

- [ ] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.memory.StorySummarizerTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src shared/src
git commit -m "feat: add rolling story summarizer"
```

---

### Task 3.2: Budgeted Prompt Assembly

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/prompt/TokenBudget.kt`
- Modify: `core/src/commonMain/kotlin/com/personaforge/core/prompt/PromptBuilder.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/prompt/PromptAssemblyTest.kt`

**Interfaces:**
- Consumes: `CompanionCard`, `CharacterSheet`, `StoryState`, `ChatMessage`, `LoreEntry`, `GenerationParams`.
- Produces: `PromptBuilder.assemble(card, sheet, state, lore, history, input, params): PromptPayload`; `TokenBudget.estimate(text): Int`, `.fits(text, tokens): Boolean`; `HeuristicTokenBudget` (`chars / 4`).

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun keeps_state_card_and_summary_when_trimming() {
    val p = PromptBuilder().assemble(card(), sheet(), state(summary = "They met at the archive."), emptyList(),
        (1..40).map { turn(it, text = "history-$it:") }, "I open the door.", params(context = 2048))
    assertTrue(p.context.contains("[Scene: The lower vault"))
    assertTrue(p.context.contains("They met at the archive."))
    assertTrue(p.context.contains("history-40:"))
    assertFalse(p.context.contains("history-1:"))
    assertTrue(p.user.contains("I open the door."))
}

@Test fun lore_is_injected_before_history() {
    val p = PromptBuilder().assemble(card(), sheet(), state(), listOf(lore("The moon opens the door.")), emptyList(), "hi", params())
    assertTrue(p.context.indexOf("The moon opens") < p.context.indexOf("<history>"))
}

@Test fun estimate_is_four_chars_per_token() {
    assertEquals(25, HeuristicTokenBudget().estimate("a".repeat(100)))
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.prompt.PromptAssemblyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

`assemble` builds in this order: `<system>` (persona + “never write the player's actions”), the exact state header, `<card>`, `<story so far>`, `<lore>`, `<history>` with the most recent 12 (or the tier window), and the user input. Budget = `params.contextLength * 3 / 4 - params.maxTokens`, estimated with `chars/4`. Trim history oldest-first; if still over, drop lore beyond 3 entries/800 chars; then truncate summary to 600 chars; never drop system/state/card. If a single user input exceeds the remaining budget, truncate it at 4000 chars and note it. Keep the Phase 2 `chat(...)` overloads delegating to `assemble` with empty lore/summary.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.prompt.PromptAssemblyTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src
git commit -m "feat(core): assemble prompts within a token budget"
```

---

### Task 3.3: Lorebooks

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/lore/LoreEntry.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/lore/LoreMatcher.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/lore/LoreStore.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/lore/LoreScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/ChronicleController.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/lore/LoreMatcherTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/lore/SqlLoreStoreTest.kt`

**Interfaces:**
- Consumes: `ChatMessage`, `GameStore` DB, `EntitlementProvider`.
- Produces: `LoreEntry(id, keys: List<String>, content: String, priority: Int, enabled: Boolean)`; `LoreMatcher.match(entries, recentMessages): List<LoreEntry>`; `LoreStore.list/save/delete`; `LoreScreen`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun only_last_three_messages_trigger() {
    val entries = listOf(lore(keys = listOf("moonstone"), content = "The moonstone opens the vault."))
    assertEquals(0, matcher.match(entries, (1..5).map { turn(it, text = if (it == 1) "moonstone" else "x") }).size)
    assertEquals(1, matcher.match(entries, (1..3).map { turn(it, text = if (it == 1) "MOONSTONE" else "x") }).size)
}

@Test fun caps_entries_and_characters_by_priority() {
    val many = (1..10).map { lore(id = "l$it", priority = it, content = "x".repeat(200)) }
    val matched = matcher.match(many, listOf(turn(1, "x")))
    assertEquals(3, matched.size)
    assertTrue(matched.sumOf { it.content.length } <= 800)
}

@Test fun lore_store_round_trips() = runTest {
    store.save(lore(id = "l1"))
    assertEquals("l1", store.list().single().id)
    store.delete("l1"); assertTrue(store.list().isEmpty())
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.lore.LoreMatcherTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

Match enabled entries whose any key appears (case-insensitive substring) in the last 3 non-empty message texts; sort by priority desc then id; take at most 3 and stop before exceeding 800 chars. `LoreStore` uses the `lorebook` table (`id`, `json`). Screen: list, add/edit form (keys comma-separated, content, priority), delete. Gate the screen and injection on `ProFeature.LOREBOOKS`; free users see the upgrade card. Wire into `ChronicleController.send` before `PromptBuilder.assemble`.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.lore.LoreMatcherTest"`
Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.lore.SqlLoreStoreTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src shared/src
git commit -m "feat: add keyword-triggered lorebooks"
```

---

### Task 3.4: Storyboard Service (Schema JSON + Repair + Fallback)

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/story/StoryboardPrompts.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/story/StoryboardService.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/story/StoryboardServiceTest.kt`

**Interfaces:**
- Consumes: `InferenceEngine`, `StoryboardSchema`, `StoryboardJson`, `StoryboardValidator`, `SeedCatalog`.
- Produces: `StoryboardRequest(title, premise, goal, setting)`; `StoryboardService.generate(request, params): StoryboardResult` (`Generated(board, repaired)` / `Fallback(board, reason)`).

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun valid_json_is_returned_without_repair() = runTest {
    val service = StoryboardService(fakeJson(VALID_BOARD_JSON))
    val r = service.generate(request(), params()) as StoryboardResult.Generated
    assertFalse(r.repaired)
    assertEquals(3, r.board.quests.size)
}

@Test fun invalid_then_valid_uses_one_repair() = runTest {
    val engine = fakeJson(INVALID_JSON, VALID_BOARD_JSON)
    val r = service.generate(request(), params()) as StoryboardResult.Generated
    assertTrue(r.repaired)
    assertEquals(2, engine.calls)
}

@Test fun two_invalid_attempts_fall_back_to_pack() = runTest {
    val r = StoryboardService(fakeJson(INVALID_JSON, INVALID_JSON)).generate(request(setting = "wood"), params())
    assertTrue(r is StoryboardResult.Fallback)
    assertEquals("The Lantern Road", (r as StoryboardResult.Fallback).board.title)
    assertEquals(3, r.board.quests.size)
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.story.StoryboardServiceTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

Prompt: role “You design a single completable fantasy questline”; the user request; two compact few-shot boards; the exact JSON Schema; “return JSON only, 1–4 quests, the final quest's use closes the goal.” Call `engine.generateJson(prompt, StoryboardSchema.json, params)` inside `withTimeout(120_000)`. Parse + validate. On failure, send one repair prompt containing the raw JSON and the validation errors, with the same schema. On second failure, build a fallback board from `SeedCatalog.pack(request.setting)` (default `vault`) with the request's title/premise/goal and the pack's three quests; validate it; log the reason. Never return an invalid board. Do not persist here; the caller saves.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.story.StoryboardServiceTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src shared/src
git commit -m "feat: generate and validate storyboards with the LLM"
```

---

### Task 3.5: LLM Story Creation in the Wizard

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/setup/SetupController.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/setup/SetupScreen.kt`
- Modify: `core/src/commonMain/kotlin/com/personaforge/core/setup/SetupWizard.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/setup/StoryGenerationTest.kt`

**Interfaces:**
- Consumes: `StoryboardService`, `SetupWizard`, `StoryFactory`, `GameStore`.
- Produces: `SetupController.start(): SetupStartResult` (`Started(storyId)` / `Generating` / `Failed(message)`); `SetupState.generation` (`Idle`/`Running`/`Fallback(reason)`).

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun custom_story_uses_generated_board_and_marks_source() = runTest {
    val c = controller(storyboard = validBoard())
    c.chooseSource(CUSTOM); c.setCustom("The Lantern Road", "A road at dusk.", "Light the last lantern.", "wood")
    c.next(); c.next(); c.next()
    val r = c.start() as SetupStartResult.Started
    val saved = store.loadStory(r.storyId)!!
    assertEquals(StoryboardSource.LLM, saved.state.source)
    assertEquals("The Lantern Road", saved.state.board.title)
}

@Test fun fallback_is_visible_and_still_starts() = runTest {
    val c = controller(storyboard = fallback("invalid JSON"))
    val r = c.start() as SetupStartResult.Started
    assertEquals(StoryboardSource.LLM_FALLBACK, store.loadStory(r.storyId)!!.state.source)
    assertEquals("Using a designed questline: invalid JSON", c.state.value.generation.note)
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.setup.StoryGenerationTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

For `SetupSource.CUSTOM` only, `start()` first emits `Generating` and calls `StoryboardService.generate`. Show a modal progress state with Cancel on the Begin step; cancellation returns to Begin without saving. On `Generated`, build the story with source `LLM` (or `LLM_FALLBACK`), save snapshot 0, and return `Started`. Prebuilt/imported paths stay synchronous. The Begin review adds one line when fallback occurred, naming the reason, so the user is not misled about AI generation.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.setup.StoryGenerationTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src shared/src
git commit -m "feat: create custom campaigns from generated storyboards"
```

---

### Task 3.6: Regenerate, Edit-and-Resend, and Branch

**Files:**
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/ChronicleController.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/BranchController.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/MessageActions.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/chronicle/RewindTest.kt`

**Interfaces:**
- Consumes: `GameStore.loadSnapshot/saveSnapshot`, `StoryFactory`, `ChronicleController`.
- Produces: `ChronicleController.regenerateLast()`, `.editAndResend(turn, text)`, `.branchFrom(turn): String` (new story id); `MessageActions.canRegenerate(messages)`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun regenerate_restores_pre_turn_state_without_double_rewards() = runTest {
    val c = controller(dice = 20)
    c.load("s1")
    c.send("Search The lower vault for the Moonstone Seal"); advanceUntilIdle()
    val xpAfterFirst = c.state.value.sheet.xp
    c.regenerateLast(); advanceUntilIdle()
    assertEquals(xpAfterFirst, c.state.value.sheet.xp)
    assertEquals(1, c.state.value.story!!.acquiredKeyItems.size)
    assertEquals(1, c.state.value.messages.count { it.role == MessageRole.THEM })
}

@Test fun edit_resend_discards_later_turns() = runTest {
    val c = controller(); c.load("s1")
    c.send("first"); advanceUntilIdle(); c.send("second"); advanceUntilIdle()
    c.editAndResend(turn = 2, text = "changed"); advanceUntilIdle()
    assertEquals(listOf("first", "changed"), c.state.value.messages.filter { it.role == MessageRole.YOU }.map { it.text })
}

@Test fun branch_copies_only_through_turn_and_keeps_original() = runTest {
    val c = controller(); c.load("s1"); c.send("first"); advanceUntilIdle()
    val id = c.branchFrom(turn = 1)
    assertEquals(2, c.state.value.messages.size) // original unchanged
    val branch = store.loadStory(id)!!
    assertEquals(2, branch.messages.size)
    assertNotEquals("s1", id)
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.chronicle.RewindTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

All messages from one exchange share `turn`. `regenerateLast` finds the last THEM message, loads the snapshot at `turn-1` (or the initial snapshot at 0), keeps messages with `turn < lastTurn`, restores state/sheet from the snapshot, then re-runs the same player input at the same turn. `editAndResend` loads snapshot `turn-1`, truncates at `turn-1`, and sends the new text as `turn`. `branchFrom` loads snapshot `turn`, copies `StoryState` with a new id and title suffix ` (branch)`, copies messages with `turn <= turn`, saves, and returns the id. A branch is the user-facing save slot: the original is untouched and the branch can be resumed independently. Gate regenerate/branch on `ProFeature.REGENERATE/BRANCHING`; free users see an upgrade card. Every path calls `saveStory` once, so rewards cannot double-apply.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.chronicle.RewindTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat: add regenerate, rewind, and branching"
```

---

### Task 3.7: Desktop LAN Server with Pairing

**Files:**
- Create: `shared/src/jvmMain/kotlin/com/personaforge/app/lan/DesktopInferenceServer.kt`
- Create: `shared/src/jvmMain/kotlin/com/personaforge/app/lan/SettingsDeviceStore.kt`
- Create: `shared/src/jvmMain/kotlin/com/personaforge/app/lan/LanServerScreen.kt`
- Modify: `shared/src/jvmMain/kotlin/com/personaforge/app/engine/EngineScreen.kt`
- Modify: `androidApp/src/main/AndroidManifest.xml`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/lan/LanServerTest.kt`

**Interfaces:**
- Consumes: `embeddedServer(CIO)`, `installLlamatikServer`, `LlamatikServerConfig`, `PairingManager`, `NodeDiscovery`, `LlamatikEngine`.
- Produces: `DesktopInferenceServer.start(port)/stop()`; `state: StateFlow<LanServerState>`; `pending: StateFlow<List<PairingRequest>>`; `approve(id)/deny(id)`; `LanServerScreen`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun unauthenticated_models_returns_401_when_pairing_enabled() = testApplication {
    val pairing = PairingManager()
    application {
        installLlamatikServer(LlamatikServerConfig(features = setOf(ServerFeature.TEXT), pairing = pairing))
    }
    assertEquals(HttpStatusCode.Unauthorized, client.get("/v1/models").status)
}

@Test fun pairing_request_then_approval_issues_a_token() = runBlocking {
    val server = fakeServer()
    val id = server.requestPairing("phone", "Pixel")
    assertTrue(server.state.value is LanServerState.Running)
    server.approve(id)
    assertNotNull(server.tokenFor("phone"))
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.lan.LanServerTest"`
Expected: FAIL (missing server class/test host dependency).

- [ ] **Step 3: Implement**

Add `ktor-server-test-host` + `ktor-server-cio` to `jvmTest`/`jvmMain`. `DesktopInferenceServer` starts `embeddedServer(CIO, port = 8080, host = "0.0.0.0") { installLlamatikServer(LlamatikServerConfig(features = setOf(ServerFeature.TEXT), allowAdminEndpoints = false, modelsDir = appDirs.models.toString(), isBusy = { engine.isGenerating.value }, pairing = pairing)) }.start(wait = false)`, then `NodeDiscovery.startAdvertising(port, "PersonaForge")`. `PairingManager` uses a `DeviceStore` backed by `SettingsStore` (JSON list). Italso refuses to start unless the local engine is `Ready` (the server uses the loaded model).

Screen: start/stop, address `host:port`, mDNS name, pending requests with Approve/Deny, approved devices list, and a warning that the LAN connection is unencrypted. Gate on `ProFeature.LAN_OFFLOAD`. Android manifest: `INTERNET`, `ACCESS_NETWORK_STATE`, `CHANGE_WIFI_MULTICAST_STATE`.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.lan.LanServerTest"`
Expected: PASS. Manual: run desktop with a loaded model, start server, approve a phone.

- [ ] **Step 5: Commit**

```bash
git add shared/src androidApp/src/main/AndroidManifest.xml
git commit -m "feat: serve local inference over LAN with pairing"
```

---

### Task 3.8: Remote Engine, Discovery, and Connection UI

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/lan/ServerClient.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/lan/RemoteInferenceEngine.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/lan/LlamatikServerAdapter.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/lan/ConnectScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/engine/EngineController.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/lan/RemoteInferenceEngineTest.kt`

**Interfaces:**
- Consumes: `LlamatikServerClient`, `NodeDiscovery`, `InferenceEngine`, `GameStore` settings.
- Produces: `ServerClient` interface (`isReachable`, `stream`, `streamJson`, `requestPairing`, `pollPairing`, `modelsStatus`, `cancel`); `RemoteInferenceEngine`; `ConnectScreen`; `EngineController.connect(host, port, token?)`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun remote_stream_maps_to_generation_events() = runTest {
    val engine = RemoteInferenceEngine(fakeClient(chunks = listOf("Hel", "lo")))
    assertTrue(engine.load("remote", params()) is LoadResult.Ok)
    val events = engine.generate(prompt(), params()).toList()
    assertEquals(2, events.count { it is GenerationEvent.Delta })
    assertTrue(events.last() is GenerationEvent.Done)
}

@Test fun unreachable_server_fails_load_without_fallback() = runTest {
    val engine = RemoteInferenceEngine(fakeClient(reachable = false))
    assertTrue(engine.load("remote", params()) is LoadResult.Failure)
    assertTrue(engine.status.value is EngineStatus.Error)
}

@Test fun reconnect_does_not_duplicate_replayed_text() = runTest {
    val engine = RemoteInferenceEngine(fakeClient(chunks = listOf("a", "b"), replayPrefix = "a"))
    assertEquals("ab", collectText(engine.generate(prompt(), params())))
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.lan.RemoteInferenceEngineTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

`ServerClient` isolates `LlamatikServerClient` so tests can fake it. `LlamatikServerAdapter` wraps a client with an access token; after pairing approval, persist `lan.token.<host>.<port>` in settings and recreate the client. `RemoteInferenceEngine.load` calls `getModelsStatus()`, requires a text model, and sets `Ready("remote:<host>")`; `generate` calls `streamGenerateWithContext`, maps chunks to `Delta`, and emits `Done(0, elapsed)`; `generateJson` collects `streamGenerateJson`. `cancel` cancels the active collection (the lib resumes/dedupes internally). Do not silently fall back to local mid-stream; return `Failed("Desktop disconnected")` and let the UI offer retry-local.

Connect screen: mDNS discovered nodes list, manual host/port, pair flow (`requestPairing` → show “Approve on desktop” → `pollPairing`), saved servers, status dot checked every 10 seconds, and Disconnect. `EngineController` switches the active engine between local and remote and persists the choice.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.lan.RemoteInferenceEngineTest"`
Expected: PASS. Manual: phone streams from desktop after pairing; kill the desktop and see an actionable error.

- [ ] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat: connect the app to a desktop inference server"
```

---

### Task 3.9: Pro Gating Interface and Feature Wiring

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/billing/TierRules.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/billing/EntitlementProviders.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/billing/UpgradeCard.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/App.kt`, `ChronicleController`, `EngineController`, `CompanionsController`, `StoriesController`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/billing/TierRulesTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/billing/GatingTest.kt`

**Interfaces:**
- Consumes: `Entitlement`, `ProFeature`.
- Produces: `TierRules` (`companionLimit`, `storyLimit`, `historyWindow`, `maxContext`, `allows`); `NoEntitlementProvider`; `GrantAllEntitlementProvider`; `GateResult` (`Allowed` / `UpgradeRequired`); `UpgradeCard(feature)`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun free_limits_match_the_pricing_table() {
    val free = Entitlement(false, EntitlementSource.NONE)
    assertEquals(2, TierRules.companionLimit(free))
    assertEquals(1, TierRules.storyLimit(free))
    assertEquals(10, TierRules.historyWindow(free))
    assertEquals(4096, TierRules.maxContext(free))
    assertFalse(TierRules.allows(ProFeature.SUMMARIZER, free))
    assertFalse(TierRules.allows(ProFeature.LAN_OFFLOAD, free))
}

@Test fun pro_is_unlimited() {
    val pro = Entitlement(true, EntitlementSource.LICENSE)
    assertEquals(Int.MAX_VALUE, TierRules.companionLimit(pro))
    assertEquals(16384, TierRules.maxContext(pro))
    assertTrue(TierRules.allows(ProFeature.CARD_IO, pro))
}

@Test fun free_third_companion_is_blocked_but_existing_are_not_deleted() = runTest {
    val c = controller(entitlement = free, companions = 2)
    assertEquals(CompanionCreateResult.UpgradeRequired, c.create(name = "Third"))
    assertEquals(2, store.listCompanions().size)
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.billing.TierRulesTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

`TierRules` is the single source of free/pro limits from PRD §5.1. `GrantAllEntitlementProvider` is wired during Phase 3 development; `NoEntitlementProvider` is the default used by tests. Apply gates at the call site: companion create (2), story create/switch (1 active), history window/summarizer, lorebook screen/injection, sampler custom edits, context above 4096, LAN, card import/export, regenerate/branch, full HUD (free shows affection only). A blocked action returns its typed `UpgradeRequired` result (`CompanionCreateResult.UpgradeRequired`, `GateResult.UpgradeRequired`, or the local equivalent) and shows `UpgradeCard`; it must not delete or mutate existing data. Phase 4 swaps the provider for store/license implementations.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.billing.TierRulesTest"`
Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.billing.GatingTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src shared/src
git commit -m "feat: gate pro features behind entitlements"
```

---

### Task 3.10: Long-Campaign Hardening and Gate 3

**Files:**
- Create: `shared/src/jvmTest/kotlin/com/personaforge/app/chronicle/LongCampaignTest.kt`
- Create: `docs/superpowers/notes/2026-12-10-phase-3-gate.md`
- Modify: any defect found (tests-first)

**Interfaces:**
- Consumes: all Phase 3 components.
- Produces: a repeatable 40-turn campaign test and a signed-off Gate 3 note.

- [ ] **Step 1: Write the long-campaign test**

```kotlin
@Test fun forty_turns_stay_within_budget_and_summarize() = runTest {
    val c = controller(engine = fakeLoop(), contextLength = 2048)
    c.load("s1")
    repeat(40) { c.send("turn $it") ; advanceUntilIdle() }
    val s = c.state.value
    assertEquals(40, s.messages.count { it.role == MessageRole.YOU })
    assertTrue(s.story!!.summary.isNotBlank())
    assertTrue(s.messages.count { it.role == MessageRole.THEM } >= 40)
    assertNull(s.error)
}
```

- [ ] **Step 2: Run and fix failures**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.chronicle.LongCampaignTest"`
Expected: PASS after any trimming/summary fixes. Fix root causes, not the test.

- [ ] **Step 3: Run the manual Gate 3 checklist**

Create a custom story with the LLM on desktop; play it to completion; force the fake invalid JSON path; do a 40-message session; pair a phone and stream from desktop; pull the desktop network mid-reply and confirm the error/retry path; regenerate and branch a turn and confirm rewards unchanged. Record device, model, TTFT, tok/s, and any deviations in the gate note.

- [ ] **Step 4: Run the full suite**

Run: `./gradlew :core:jvmTest :shared:jvmTest :androidApp:assembleDirectDebug :desktopApp:packageDistributionForCurrentOS`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add shared/src docs/superpowers/notes
git commit -m "test: harden long campaigns and record gate 3"
```

---

## Phase 3 Handoff

After Gate 3, continue with `2026-12-10-personaforge-phase-4-flavors-billing.md`. `EntitlementProvider`, `TierRules`, and the `LLM_FALLBACK` source are frozen for Phase 4.
