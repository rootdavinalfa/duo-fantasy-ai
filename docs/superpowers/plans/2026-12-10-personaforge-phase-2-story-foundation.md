# Phase 2 — Player, Companion, and Story Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` (recommended) or `superpowers:executing-plans`. Steps use checkbox syntax.
>
> **Tracking:** Read `AGENTS.md` first. As each step passes, change its `- [ ]` to `- [x]` in this file and include that edit in the same commit. Never tick a step without running its verification.

**Goal:** Turn the Phase 1 chat shell into the full PRD game loop: persistent D&D sheet, six campaigns, companion roster/creator/import, setup wizard, deterministic quest/key-item state machine, campaign-scoped navigation, per-story saves, restart/switch/resume, and prototype v4 import.

**Architecture:** All rules live in `:core` and are unit-tested without UI or database. `:shared` adds SQLDelight v2, JSON/PNG codecs, controllers, and Compose screens. `GameStore.saveStory` is the single atomic write path for a turn. The browser prototype (`app.js`/`data.js`) is the behavioral reference; this plan ports its math and state machine, not its DOM code.

**Tech Stack:** Phase 1 stack plus SQLDelight 2.4.1, kotlinx-serialization, Compose Multiplatform UI, Kotlin `Base64`/CRC32 for PNG cards.

**Spec:** `PRD.md` §3.2–3.4, §3.6–3.8, §4.1–4.2; master `docs/superpowers/plans/2026-12-10-personaforge-master.md` §Global Constraints, §Shared Contracts.

## Global Constraints (Phase 2)

- Six class presets, six abilities, derived HP/AC/speed/proficiency/saves/skills; sheet persists globally.
- Six prebuilt campaigns, each with a designed companion and three quests; each quest has exactly one key item with find/use locations.
- Meters `0..100`; tiers at 25/50/75; intent deltas are `-1/0/+1` and clamp.
- The story advances only through travel → search (ability check) → use; conversation delays progress.
- Restart resets the story only; the sheet, level, gold, and pack persist.
- Saves: per-story chat/bond/quests/key items/location/completion; versioned schema; last-good backup; v2/v3/v4 import.
- Imported companion/story JSON is untrusted: enforce the caps in §3.8 and the 1–4 quest cap.

## Review Focus (Phase 2)

1. **Restart wipes the character** — Task 2.12 asserts HP/XP/gold/inventory survive a story restart.
2. **Uncompletable imported board** — 5 quests, blank goal, or missing use location must be rejected with a specific error before save. Task 2.4.
3. **Half-written turn** — killing the app mid-turn must leave the previous turn intact, not a scene without a reply. Tasks 2.5 and 2.8.
4. **Story switch cross-talk** — sending in story A must not mutate story B's bond/chat. Task 2.12.
5. **Soft lock** — a failed check or downed player must have retry/rest/return paths. Task 2.6 test.
6. **Bond drift** — meters clamp at 0/100 and tiers are exact at 25/50/75. Task 2.7.

---

### Task 2.1: Character Rules and Class Presets

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/character/ClassPresets.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/character/CharacterRules.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/character/Items.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/character/CharacterRulesTest.kt`

**Interfaces:**
- Consumes: `Ability`, `ClassPreset`, `CharacterSheet`, `InventoryItem` from master.
- Produces: `ClassPresets.all`, `byId(id)`; `CharacterRules` with `abilityMod`, `levelFor`, `proficiencyFor`, `maxHp`, `armorClass`, `speed`, `useConsumable`, `longRest`, `isDowned`; `Items.heal(id)`, `Items.isConsumable(id)`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun derived_stats_match_the_prototype() {
    val fighter = ClassPresets.byId("fighter")
    assertEquals(2, rules.abilityMod(14))
    assertEquals(-1, rules.abilityMod(8))
    assertEquals(2, rules.levelFor(10))
    assertEquals(3, rules.proficiencyFor(5))
    assertEquals(12, rules.maxHp(sheet(fighter, hp = 12), ClassPresets.all))
    assertEquals(16, rules.armorClass(sheet(fighter), ClassPresets.all))
    assertEquals(14, rules.armorClass(sheet(ClassPresets.byId("rogue")), ClassPresets.all))
    assertEquals(30, rules.speed(sheet(fighter)))
}

@Test fun consumable_heals_once_and_is_removed_at_zero() {
    val healed = rules.useConsumable(sheet(hp = 2, item = InventoryItem("potion", 1)), "potion", maxHp = 12)
    assertEquals(9, healed.hp)
    assertTrue(healed.inventory.none { it.id == "potion" })
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.character.CharacterRulesTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Port `data.js:424-485` (six presets, kits, sigils, saves, skills) and `app.js:254-279` (formulas). `maxHp = max(1, hitDie + CON mod + 5*(level-1))`; `AC = armorBase + min(DEX mod, dexCap)`; `level = 1 + xp/10`; `prof = 2 + (level-1)/4`; `speed = 30` for every class (the prototype did not model speed; the PRD requires a value). Consumables: potion 7, rations 3, poultice 5, holy water 4, blessed water 6. Long rest sets HP to max (free, as the prototype does). `isDowned = hp <= 0`. HP never exceeds max in any mutation.

- [x] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.character.CharacterRulesTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add core/src
git commit -m "feat(core): add D&D character rules and class presets"
```

---

### Task 2.2: Seed Catalog and Story Factory

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/seed/SeedCatalog.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/story/StoryFactory.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/seed/SeedCatalogTest.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/story/StoryFactoryTest.kt`

**Interfaces:**
- Consumes: `CompanionCard`, `Storyboard`, `Quest`, `KeyItem`, `StoryState`, `StoryboardSource`.
- Produces: `SeedCatalog.companions`, `.templates`, `.packs`, `.companion(id)`, `.template(id)`, `.pack(id)`; `StoryTemplate(id, setting, companionId, title, premise, goal)`; `SettingPack(name, start, items: List<KeyItem>, quests: List<Quest>)`; `StoryFactory.create(id, board, companion, source, startLocation)`, `.restart(state, companion)`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun seed_has_six_of_everything_and_valid_links() {
    assertEquals(6, SeedCatalog.companions.size)
    assertEquals(6, SeedCatalog.templates.size)
    assertEquals(6, SeedCatalog.packs.size)
    SeedCatalog.templates.forEach { t ->
        assertNotNull(SeedCatalog.companion(t.companionId))
        val pack = assertNotNull(SeedCatalog.pack(t.setting))
        assertEquals(3, pack.quests.size)
        assertTrue(pack.quests.all { it.keyItem.name.isNotBlank() })
    }
}

@Test fun factory_opens_at_first_find_location_with_active_quest() {
    val s = StoryFactory.create("s1", board(), companion(), StoryboardSource.PREBUILT, "The gate")
    assertEquals("The gate", s.location)
    assertEquals(QuestStatus.ACTIVE, s.questStatuses.first())
    assertEquals(QuestStep.FIND, s.steps.first())
    assertEquals(StoryStatus.ACTIVE, s.status)
    assertEquals(companion().startingBond, s.bond)
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.seed.SeedCatalogTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Port the six companions, six templates, and six setting packs from `data.js` (`COMPANIONS` 45-395, `CLASS_PRESETS` 424, `SETTING_PACKS` 521, `STORY_TEMPLATES` 734). Map affection/trust/tension to `startingBond`; map the three voice lines; mark all `ContentRating.SFW`. Use each companion's `welcome` as the opening line; do **not** port the prototype's prewritten `turns` arrays (PRD §3.8 defines three voice lines, not an opening script).

Each setting pack exposes `start` and three quests. Build `KeyItem(id, name, description, findLocation)` from the pack items. `StoryFactory.create` sets `startLocation`, `questStatuses = [ACTIVE] + PENDING...`, `steps = [FIND] + FIND...`, `summary = ""`, `summaryThroughTurn = 0`, `completedAt = null`, `flags = emptyMap()`. `restart` returns a fresh state with the same id/board/companion/source/start, resetting location, bond to the companion's starting bond, quests, key items, flags, summary, and completion.

- [x] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.seed.*" --tests "com.personaforge.core.story.StoryFactoryTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add core/src
git commit -m "feat(core): add six campaigns and story factory"
```

---

### Task 2.3: Companion Card Codec (JSON and PNG)

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/card/CompanionCardCodec.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/card/PngTextChunk.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/card/CompanionCardCodecTest.kt`
- Test: `shared/src/jvmTest/resources/card-1x1.png`

**Interfaces:**
- Consumes: `CompanionCard`, `CompanionVoice`, `Bond`, `ContentRating`, `Pronouns`.
- Produces: `CompanionCardCodec.decode(json, idFactory): Result<CompanionCard>`, `.encode(card): String`; `PngCardCodec.read(bytes): Result<CompanionCard>`, `.write(png, card): ByteArray`; `DefaultCompanionCard` fallbacks.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun reads_flat_prd_card_and_fills_defaults() {
    val card = CompanionCardCodec.decode("""{"name":"Wren Ash","pronouns":"they/them","archetype":"Lantern keeper"}""") { "custom-1" }.getOrThrow()
    assertEquals("custom-1", card.id)
    assertEquals(Pronouns.THEY_THEM, card.pronouns)
    assertEquals("At your side", card.location)
    assertEquals(Bond(40, 35, 20), card.startingBond)
    assertTrue(card.voice.guarded.isNotBlank())
}

@Test fun png_round_trip_preserves_the_card() {
    val png = readResource("card-1x1.png")
    val out = PngCardCodec.write(png, card())
    assertEquals(card(), PngCardCodec.read(out).getOrThrow())
    assertTrue(PngCardCodec.read(png).isFailure) // no chara chunk
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.card.CompanionCardCodecTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Flat schema per PRD §3.8 plus SillyTavern V2 import: if `spec == "chara_card_v2"` read `data.name/description/personality/scenario/first_mes/mes_example` and synthesize voice defaults. Sanitize with the prototype caps (`name` 40 required, scenario 300, voice 400, archetype 40, location 60, outfit 40, mood 30); clamp bond 0..100; reject oversized input > 1 MiB. Assign `idFactory()` only when no valid `custom-` id exists.

PNG: parse signature + chunks (`length` big-endian, type, data, CRC32). Read `tEXt` with keyword `chara`, decode base64 JSON (UTF-8, optional NUL separator). Write: insert a `tEXt` chunk after `IHDR`, recompute CRC32 with a small common Kotlin table; preserve all other chunks byte-for-byte. Export uses the flat JSON encoding.

- [x] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.card.CompanionCardCodecTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat: import and export companion cards as JSON and PNG"
```

---

### Task 2.4: Storyboard Contract, Validation, and JSON Schema

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/story/StoryboardJson.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/story/StoryboardValidator.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/story/StoryboardSchema.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/story/StoryboardValidatorTest.kt`

**Interfaces:**
- Consumes: `Storyboard`, `Quest`, `KeyItem`, `Ability`, `Reward`.
- Produces: `StoryboardJson.decode(json): Result<Storyboard>`, `.encode(board): String`; `StoryboardValidator.validate(board): List<ValidationError>`; `ValidationError(code, message)`; `StoryboardSchema.json: String`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun rejects_five_quests_and_blank_goal() {
    assertEquals(ValidationError.Code.TOO_MANY_QUESTS, StoryboardValidator.validate(board(quests = 5)).first().code)
    assertEquals(ValidationError.Code.BLANK_GOAL, StoryboardValidator.validate(board(goal = " ")).first().code)
}

@Test fun rejects_missing_use_location_and_bad_ability_json() {
    assertTrue(StoryboardValidator.validate(board(useLocation = "")).any { it.code == ValidationError.Code.BLANK_USE_LOCATION })
    assertTrue(StoryboardJson.decode(VALID_JSON.replace("\"WIS\"", "\"LUCK\"")).isFailure)
}

@Test fun decodes_the_prd_contract_exactly() {
    val b = StoryboardJson.decode(VALID_JSON).getOrThrow()
    assertEquals("The Lantern Road", b.title)
    assertEquals("Lantern Key", b.quests.single().keyItem.name)
    assertEquals("The hollow oak", b.quests.single().keyItem.location)
    assertEquals(12, b.quests.single().dc)
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.story.StoryboardValidatorTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Decode the PRD §3.7 fields; `keyItem` is a string, `keyItemDescription` fills the item; the item location is `findLocation`; `id` is a slug of the title/index when absent. Reject non-object input, >4 quests, blank title/premise/goal, missing find/use location, blank key item, duplicate quest ids, duplicate key-item names, invalid ability, DC outside `6..24`, damage `<0`, reward xp `<1`/gold `<0`. `StoryboardSchema.json` is the JSON Schema for Phase 3's `generateJson`: object with required title/premise/goal/setting/quests, quests `minItems:1, maxItems:4`, required quest fields, ability enum, dc 6..24.

- [x] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.story.StoryboardValidatorTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add core/src
git commit -m "feat(core): validate imported storyboards"
```

---

### Task 2.5: SQLDelight v2 and GameStore

**Files:**
- Create: `shared/src/commonMain/sqldelight/com/personaforge/db/Game.sq`
- Create: `shared/src/commonMain/sqldelight/com/personaforge/db/1.sqm`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/db/StoryCodec.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/db/SqlGameStore.kt`
- Modify: `shared/src/jvmMain/kotlin/com/personaforge/app/db/JvmDatabaseFactory.kt`, `shared/src/androidMain/.../AndroidDatabaseFactory.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/db/SqlGameStoreTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/db/MigrationV1ToV2Test.kt`

**Interfaces:**
- Consumes: `GameStore` from master, `StoryState`, `StorySnapshot`, `StorySummary`, `CharacterSheet`, `CompanionCard`.
- Produces: `SqlGameStore : GameStore`; `StoryCodec.encode/decode`; schema version 2.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun story_round_trip_preserves_state_and_messages() = runBlocking {
    val store = SqlGameStore(db())
    store.saveStory(StorySnapshot(state(quests = 3, status = COMPLETED), messages = (0..9).map { turn(it) }))
    val loaded = store.loadStory("s1")!!
    assertEquals(3, loaded.state.board.quests.size)
    assertEquals(StoryStatus.COMPLETED, loaded.state.status)
    assertEquals(10, loaded.messages.size)
    assertEquals("scene 3", loaded.messages[3].text)
}

@Test fun migration_v1_preserves_settings_and_models() {
    // create a v1 file with the Phase 1 schema, then migrate to 2
    assertEquals("v", migrated.settingsQueries.selectValue("k").executeAsOne())
    assertEquals(1, migrated.installedModelQueries.selectAll().executeAsList().size)
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.db.SqlGameStoreTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Tables (in `Game.sq` and `1.sqm` for upgrades): `character_sheet(id TEXT PK, json TEXT, updated_at INTEGER)`, `companion(id TEXT PK, json TEXT, custom INTEGER, rating TEXT, updated_at INTEGER)`, `story(id TEXT PK, json TEXT, status TEXT, created_at INTEGER, updated_at INTEGER)`, `message(id INTEGER PK AUTOINCREMENT, story_id TEXT, turn_index INTEGER, role TEXT, text TEXT, meta_json TEXT, created_at INTEGER)`, `lorebook(id TEXT PK, json TEXT)`. `story.json` excludes messages; `message` rows are ordered by `turn_index, id`.

`saveStory` runs one transaction: upsert story, delete all messages for the story, insert all messages. A kill before commit leaves the previous snapshot intact. `listStories` decodes JSON, resolves the companion name, and returns summaries sorted by `updated_at DESC`. `loadStory` reads story + messages. `saveSnapshot/loadSnapshot` are added in Phase 3? The schema needs `story_snapshot`; add it now in v2 so Phase 3 does not migrate again: `story_snapshot(story_id, turn_index, state_json, PRIMARY KEY(story_id, turn_index))`. Implement the methods now.

Use `Json { ignoreUnknownKeys = true; encodeDefaults = true }`. Add `@Serializable` to all core models/enums (Modify the Phase 1/2 core files). Migration test executes the v1 SQL manually, inserts rows, sets `PRAGMA user_version=1`, calls `Schema.migrate`.

- [x] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.db.*"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add core/src shared/src
git commit -m "feat: persist characters, companions, stories, and messages"
```

---

### Task 2.6: Deterministic Story Director

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/story/StoryDirector.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/story/Dice.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/story/StoryActionParser.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/story/StoryDirectorTest.kt`

**Interfaces:**
- Consumes: `StoryState`, `CharacterSheet`, `SamplerPreset`, `CharacterRules`, `Dice`.
- Produces: `SeededDice : Dice`; `StoryAction` (TRAVEL/SEARCH/USE/OTHER); `parseStoryAction(text)`; `targetLocationIn(text, state)`; `StoryDirector.resolve(state, sheet, preset, input, turn): TurnResult`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun travel_changes_location_without_advancing() {
    val r = resolve("Travel to The lower vault", dice = 10) as TurnResult.Progress
    assertEquals("The lower vault", r.state.location)
    assertEquals(QuestStep.FIND, r.state.steps.first())
    assertFalse("Moonstone Seal" in r.state.acquiredKeyItems)
}

@Test fun success_grants_item_xp_and_gold_then_use_completes() {
    val found = resolve("Search The lower vault for the Moonstone Seal", dice = 20) as TurnResult.Progress
    assertTrue("moonstone_seal" in found.state.acquiredKeyItems)
    assertEquals(QuestStep.USE, found.state.steps.first())
    assertEquals(2, found.sheet.xp)

    val used = resolveAt("The astral door", "Use the Moonstone Seal at The astral door", dice = 10) as TurnResult.Progress
    assertEquals(QuestStatus.COMPLETE, used.state.questStatuses.first())
    assertEquals(1, used.state.questIndex)
}

@Test fun failure_damages_and_allows_retry() {
    val fail = resolve("Search The lower vault for the Moonstone Seal", dice = 1) as TurnResult.Progress
    assertTrue(fail.sheet.hp < 10)
    assertEquals(QuestStep.FIND, fail.state.steps.first())
    val retry = resolve("Search The lower vault for the Moonstone Seal", dice = 20)
    assertTrue(retry is TurnResult.Progress)
}

@Test fun free_play_after_completion_changes_nothing() {
    assertEquals(TurnResult.NoProgress, StoryDirector(SeededDice()).resolve(completed(), sheet(), preset(), "Use anything", 10))
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.story.StoryDirectorTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Port `app.js:335-349` (FNV-1a + xorshift d20), `553-600` (action parser, target location, chips helper), and `593-700` (resolution). Natural 20 succeeds, natural 1 fails; otherwise `roll + abilityMod + prof >= dc + preset.storyDcDelta`. Proficiency applies only when `quest.ability == classPreset.primary`. Success: acquire item, step USE, trust +1, XP/gold with preset deltas, level-up heals +5 capped. Failure: `damage = max(0, quest.damage + preset.storyDamageDelta - armor)`, HP floor 0, tension +2, step stays FIND. Use: only with item, at `useLocation`; complete the quest, award rewards, advance index and activate the next quest; final quest sets `StoryStatus.COMPLETED`, `completedAt`, all quests complete, and a `flags["completed"]="true"`. Return `null`/`NoProgress` for OTHER, wrong locations, or completed stories. The story is never soft-locked: failure leaves the item searchable, and HP 0 is recoverable via long rest.

- [x] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.story.StoryDirectorTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add core/src
git commit -m "feat(core): add deterministic story director"
```

---

### Task 2.7: Companion Director and Action Chips

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/companion/CompanionDirector.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/story/ChipGenerator.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/companion/CompanionDirectorTest.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/story/ChipGeneratorTest.kt`

**Interfaces:**
- Consumes: `Bond`, `BondTier`, `Intent`, `ReplyTone`, `CompanionCard`, `StoryState`.
- Produces: `CompanionDirector.tier`, `.intent`, `.delta`, `.tone`, `.anchor`; `ChipGenerator.forStory(state, card): List<String>`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun intent_rules_match_the_prototype() {
    assertEquals(Intent.INTIMATE, director.intent("*Take his hand*"))
    assertEquals(Intent.GUARD, director.intent("*Draw your weapon*"))
    assertEquals(Intent.PROBE, director.intent("Tell me what you know."))
    assertEquals(Intent.AID, director.intent("*Help him up*"))
    assertEquals(Intent.NEUTRAL, director.intent("*Wait*"))
}

@Test fun tone_utility_prefers_guard_when_tense_and_open_when_bonded() {
    assertEquals(ReplyTone.GUARDED, director.tone(Bond(20, 20, 60), Intent.GUARD, null))
    assertEquals(ReplyTone.OPEN, director.tone(Bond(80, 60, 20), Intent.INTIMATE, null))
    assertEquals(ReplyTone.GUARDED, director.tone(Bond(50, 40, 50), Intent.NEUTRAL, ReplyTone.OPEN)) // anti-repeat flips this tie
}

@Test fun chips_offer_progress_and_question() {
    val chips = ChipGenerator.forStory(stateAt("The lower vault", step = FIND), card())
    assertEquals(2, chips.size)
    assertTrue(chips[0].contains("Search The lower vault"))
    assertTrue(chips[1].contains("Ask"))
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.companion.CompanionDirectorTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Port `app.js:194-245` exactly: regex order intimate → guard → aid → probe → neutral; tier from affection; scoring with `tier*1.2`, `affection/60`, `tension/60`, trust gates, intent bonuses, and `-1.6` for repeating the last tone; guard wins ties. `delta` per `intentDelta` with `tier >= 2` for intimate. `anchor` returns `voice.guarded` or `voice.open`.

`ChipGenerator` ports `storyChips`: if completed, 3 free-play chips; else the current quest produces `*Travel to <find/use>*` or `*Search <find> for <item>*` / `*Use <item> at <use>*`, plus `*Ask <shortName> about <quest title>*`. Use the card's `name` first token for short name. Return 2 chips (PRD allows 2–3).

- [x] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.companion.*" --tests "com.personaforge.core.story.ChipGeneratorTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add core/src
git commit -m "feat(core): add companion director and action chips"
```

---

### Task 2.8: Chronicle Controller and Atomic Turn Pipeline

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/ChronicleController.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/ChronicleState.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/CannedReplySource.kt`
- Modify: `core/src/commonMain/kotlin/com/personaforge/core/prompt/PromptBuilder.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/chronicle/ChronicleControllerTest.kt`

**Interfaces:**
- Consumes: `GameStore`, `StoryDirector`, `CompanionDirector`, `PromptBuilder`, `InferenceEngine`, `ChipGenerator`.
- Produces: `ChronicleController.load(storyId)`, `.send(text)`, `.stop()`, `.useItem(id)`, `.longRest()`, `state: StateFlow<ChronicleState>`; `PromptBuilder.chat(card, sheet, state, history, input)` overload.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun progress_turn_appends_scene_then_reply_and_saves_once() = runTest {
    val c = controller(dice = 20)
    c.load("s1")
    c.send("*Travel to The lower vault*")
    advanceUntilIdle()
    val s = c.state.value
    assertEquals(listOf(MessageRole.YOU, MessageRole.SCENE, MessageRole.THEM), s.messages.map { it.role })
    assertEquals("The lower vault", s.story!!.location)
    assertEquals(1, store.saves) // one atomic save
}

@Test fun not_ready_engine_uses_canned_anchor() = runTest {
    val c = controller(engineReady = false)
    c.load("s1"); c.send("Hello"); advanceUntilIdle()
    assertEquals(card().voice.guarded, c.state.value.messages.last().text)
}

@Test fun intent_delta_is_applied_once_and_clamped() = runTest {
    val c = controller(bond = Bond(99, 40, 10))
    c.load("s1"); c.send("*Take his hand*"); advanceUntilIdle()
    assertEquals(Bond(100, 40, 10), c.state.value.story!!.bond)
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.chronicle.ChronicleControllerTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

`send` is serialized by a `Mutex`; ignore blank, streaming, downed, or missing-story sends. Steps: append the player message; run `StoryDirector.resolve`; if progress, append the scene and adopt the updated state/sheet; compute intent/tone; apply `CompanionDirector.delta` to the bond only when the story was not already completed and did not complete in this turn; stream the reply; append one companion message with `tone` and `delta` metadata; `GameStore.saveTurn` once at the end with the full message list, a snapshot for the turn, and the sheet. A kill before that save leaves the previous turn intact. On `Failed`, keep the player/scene and set `error`; on cancellation, keep partial text if non-empty. Canned source is used when `engine.status.value !is Ready`, and in tests. `useItem`/`longRest` update the character and save.

Extend `PromptBuilder` with the overload that injects the state header exactly as in the master (`[Scene: … | Outfit: … | Mood: … | Affection: …/100 | Trust: …/100 | Tension: …/100]`) plus `<card>` and `<history>`.

- [x] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.chronicle.ChronicleControllerTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add core/src shared/src
git commit -m "feat(shared): add atomic chronicle turn pipeline"
```

---

### Task 2.9: App Shell, Campaign Navigation, and Chronicle UI

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/ui/AppShell.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/ui/Screen.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/ui/ScreenStack.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/ChronicleScreen.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/SceneRail.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/App.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/ui/ScreenStackTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/ui/ChronicleSmokeTest.kt`

**Interfaces:**
- Consumes: `ChronicleController`, `GameStore`, `AppConfig`.
- Produces: `Screen` sealed type (`Chronicle`, `Setup`, `Stories`, `Character`, `Companions`, `Engine`); `ScreenStack.push/pop/reset`; `AppShell(config, appState, content)`; `ChronicleScreen`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun back_from_pushed_screen_returns_to_chronicle_hub() {
    val stack = ScreenStack()
    stack.push(Screen.Stories)
    assertEquals(Screen.Chronicle, stack.pop())
    assertEquals(Screen.Chronicle, stack.pop()) // hub stays
}

@Test fun chronicle_shows_campaign_block_and_chips() = runComposeUiTest {
    setContent { ChronicleScreen(state = fakeState(), onSend = {}, onStop = {}) }
    onNodeWithText("The Gilded Archive").assertExists()
    onNodeWithText("*Search The lower vault for the Moonstone Seal*").assertExists()
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.ui.ScreenStackTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Desktop shell: 210 dp sidebar (campaign block, New campaign, Play: Chronicle/Story/Companions, Configure: Engine) + 1230 dp max content canvas; phone: Chronicle header + 5-item bottom bar (Chronicle, Story, Companions, New, Engine) + scene rail collapsed into the header. Chronicle: companion sigil/name, scene header, bond HUD, HP/AC, messages, 2 chips above the composer, input + Send. Scroll to the latest exchange; show the “Waiting for …” status while streaming and Stop. `ScreenStack` root is Chronicle; `pop` at root is a no-op. Android controller D-pad/A/B key events drive focus, activate, and pop; desktop uses Escape to pop, arrows to move focus, and Enter to activate. The companion dialog closes before the screen pops. Do not claim desktop gamepad support (master decision 8).

- [x] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.ui.*" :desktopApp:run`
Expected: PASS; desktop shows the campaign shell.

- [x] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat: add campaign-scoped shell and chronicle"
```

---

### Task 2.10: Setup Wizard

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/setup/SetupWizard.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/setup/SetupScreen.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/setup/SetupController.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/setup/SetupWizardTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/setup/SetupControllerTest.kt`

**Interfaces:**
- Consumes: `SeedCatalog`, `StoryboardJson`, `StoryboardValidator`, `StoryFactory`, `ClassPresets`, `CharacterSheet`.
- Produces: `SetupSource { PREBUILT, CUSTOM, IMPORTED }`; `SetupState`; `SetupWizard.next/back/chooseTemplate/setCustom/importJson/setCharacter/chooseCompanion/start`; `SetupResult` (`Ready(state, companion)` / `Invalid(errors)`); `SetupController.start(): SetupStartResult` (`Started(storyId)` / `Generating` / `Failed(message)`).

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun prebuilt_path_fixes_companion_and_starts() {
    val w = wizard()
    w.chooseTemplate("gilded-archive"); w.next()
    assertEquals(SetupStep.CHARACTER, w.state.step)
    w.setCharacter(sheetFor(ClassPresets.byId("wizard")))
    w.next()
    assertEquals("lyra", w.state.companionId)
    w.next(); assertEquals(SetupStep.BEGIN, w.state.step)
    val story = w.start() as SetupResult.Ready
    assertEquals("The Gilded Archive", story.state.board.title)
}

@Test fun imported_five_quest_board_cannot_advance() {
    val w = wizard()
    w.importJson(fiveQuestJson())
    assertEquals(SetupSource.IMPORTED, w.state.source)
    assertFalse(w.next())
    assertTrue(w.state.error!!.contains("at most 4"))
}

@Test fun custom_story_requires_title_premise_goal() {
    val w = wizard()
    w.setCustom(title = "", premise = "p", goal = "g", setting = "wood")
    assertFalse(w.next())
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.setup.SetupWizardTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Four ordered steps Story → Character → Companion → Begin. Story offers six prebuilt cards, a custom form (title/premise/goal/setting pack), and JSON import. Prebuilt fixes the designed companion; custom/imported allows a built-in/custom companion. Character prefills the persistent sheet (or default Rowan Vale, Fighter) and validates abilities `3..18`. Begin shows story, character, companion, sampler tone line, and “progress is saved per story”. `start()` builds the board (pack for custom/prebuilt; imported board for imports), the companion chosen, and `StoryFactory.create` with `startLocation = pack.start` for prebuilt/custom or first find for imported. `SetupController.start` saves the sheet/companion/story via `GameStore`, sets it active, and returns the new story id.

- [x] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.setup.SetupWizardTest"`
Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.setup.SetupControllerTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add core/src shared/src
git commit -m "feat: add four-step campaign setup wizard"
```

---

### Task 2.11: Character Sheet Screen

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/character/CharacterController.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/character/CharacterScreen.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/character/CharacterControllerTest.kt`

**Interfaces:**
- Consumes: `GameStore`, `CharacterRules`, `ClassPresets`, `Items`.
- Produces: `CharacterController.state`, `.setClass(id)`, `.setField(...)`, `.setAbility(...)`, `.useItem(id)`, `.longRest()`, `.save()`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun choosing_a_class_applies_its_abilities_and_derived_stats() = runTest {
    val c = controller()
    c.setClass("wizard")
    assertEquals(16, c.state.value.sheet.abilities[Ability.INT])
    assertEquals(7, c.state.value.sheet.hp) // 6 + CON mod 1 + 0
    assertEquals(11, c.state.value.armorClass) // 10 + min(1, 5)
}

@Test fun long_rest_restores_hp_and_persists() = runTest {
    val c = controller(hp = 1)
    c.longRest(); advanceUntilIdle()
    assertEquals(c.state.value.maxHp, c.state.value.sheet.hp)
    assertEquals(1, store.savedCharacters)
}

@Test fun ability_scores_clamp_to_3_18() = runTest {
    val c = controller()
    c.setAbility(Ability.STR, 99)
    assertEquals(18, c.state.value.sheet.abilities[Ability.STR])
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.character.CharacterControllerTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Screen: class preset strip, editable name/race/background, six ability steppers, derived HP/AC/speed/proficiency/saves/skills, gold, pack with consumable buttons, long rest, and a Downed banner. Changing class applies the preset abilities and full HP, then allows per-ability edits. Use `CharacterRules` for every displayed value. Save on each committed edit (debounced 300 ms in the controller). Reachable from the campaign block, Chronicle header, and wizard; not a top-level nav item.

- [x] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.character.CharacterControllerTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat: add persistent character sheet"
```

---

### Task 2.12: Story Manager, Restart, and Story Switching

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/stories/StoriesController.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/stories/StoriesScreen.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/stories/StoriesControllerTest.kt`

**Interfaces:**
- Consumes: `GameStore`, `StoryFactory`, `SeedCatalog`.
- Produces: `StoriesController.state`, `.resume(id)`, `.restart(id)`, `.switchTo(id)`, `.newCampaign()`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun restart_resets_story_but_preserves_character() = runTest {
    val c = controller(completedStory = true, sheet = sheet(hp = 4, xp = 23, gold = 40))
    c.restart("s1"); advanceUntilIdle()
    val s = c.state.value
    assertEquals(StoryStatus.ACTIVE, s.stories.first().status)
    assertEquals(QuestStep.FIND, s.snapshots["s1"]!!.state.steps.first())
    assertEquals(0, s.snapshots["s1"]!!.state.questIndex)
    assertEquals(4, s.sheet.hp)
    assertEquals(23, s.sheet.xp)
    assertEquals(40, s.sheet.gold)
}

@Test fun sending_in_story_a_does_not_touch_story_b() = runTest {
    val c = controller(twoStories = true)
    c.switchTo("s2")
    chronicle(c).send("Hello"); advanceUntilIdle()
    assertEquals(originalBondB, c.state.value.snapshots["s1"]!!.state.bond)
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.stories.StoriesControllerTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Story screen: active story summary, quest list with key-item descriptions/locations, key-item checklist, completion/free-play status, catalog of prebuilt/custom/imported stories, and buttons Resume, Switch, Restart. Restart opens a confirmation that names the story and states exactly what resets (quests, key items, choices/flags, chat, location, bond) and what persists (character, level, gold, pack). On confirm: `StoryFactory.restart`, `GameStore.clearSnapshots(id)`, save story (which replaces messages), keep the character row. The catalog no longer contains the inline builder/import form; those live in the wizard. “New campaign” pushes Setup.

- [x] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.stories.StoriesControllerTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat: add story manager with restart and switching"
```

---

### Task 2.13: Companions Roster, Creator, and Import/Export

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/companions/CompanionsController.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/companions/CompanionsScreen.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/companions/CompanionDialog.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/companions/CompanionsControllerTest.kt`

**Interfaces:**
- Consumes: `GameStore`, `SeedCatalog`, `CompanionCardCodec`, `PngCardCodec`, `Flavor`.
- Produces: `CompanionsController.state`, `.select(id)`, `.create(fields): CompanionCreateResult`, `.importJson(text)`, `.importPng(bytes)`, `.exportJson(id)`, `.exportPng(id, sourcePng)`; `CompanionCreateResult` (`Created(card)` / `Invalid(reason: CompanionError)` / `UpgradeRequired`); `CompanionError.NAME_REQUIRED`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun create_requires_name_and_defaults_scene_fields() = runTest {
    val c = controller()
    assertEquals(CompanionCreateResult.Invalid(CompanionError.NAME_REQUIRED), c.create(name = "  "))
    val ok = c.create(name = "Wren Ash", pronouns = Pronouns.THEY_THEM, scenario = "") as CompanionCreateResult.Created
    assertEquals("At your side", ok.card.location)
    assertEquals(Bond(40, 35, 20), ok.card.startingBond)
}

@Test fun json_and_png_import_appear_in_roster() = runTest {
    val c = controller()
    c.importJson(VALID_CARD_JSON); c.importPng(readResource("card-with-chara.png"))
    assertEquals(2, c.state.value.companions.count { it.custom })
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.companions.CompanionsControllerTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Grid of six designed + custom companions; show the active story's companion and bond; a dialog opens on select with sigil, archetype, voice lines, and a “Use in campaign” action only where the wizard allows it. Creator form: name, pronouns, archetype, sigil, optional avatar (local picker, copied into app storage and referenced by `avatarPath`), scenario, location, outfit, mood, welcome/guarded/open lines, example dialogue, starting bond. Import JSON/PNG via `DocumentPicker`; export JSON (share/save) and PNG (requires a source PNG; use a bundled 1×1 placeholder if none). No edit/delete custom companions in this phase. All imports go through the codec caps.

- [x] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.companions.CompanionsControllerTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat: add companion roster, creator, and card import"
```

---

### Task 2.14: Prototype Save v4 Import

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/legacy/LegacySaveImporter.kt`
- Create: `shared/src/jvmTest/resources/prototype-save-v4.json`
- Create: `shared/src/jvmTest/resources/prototype-save-v2.json`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/engine/EngineScreen.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/legacy/LegacySaveImporterTest.kt`

**Interfaces:**
- Consumes: `GameStore`, `CompanionCardCodec`, `SeedCatalog`, `StoryState`.
- Produces: `LegacySaveImporter.import(json, store): ImportReport(character, companions, stories, warnings)`.

- [x] **Step 1: Write the fixture and failing test**

Commit a hand-authored v4 save with `version: 4`, a Wizard `Rowan Vale` (`xp: 23`, `gold: 40`, inventory potion×2), one custom companion (`Wren Ash`), two stories: The Gilded Archive completed with 3/3 key items and 6 messages, and The Hollowwood Crossing active at quest 1 with 4 messages; `activeStoryId` = gilded-archive.

```kotlin
@Test fun imports_stories_companion_and_character() = runBlocking {
    val report = LegacySaveImporter.import(fixture(), store)
    assertEquals("wizard", report.character!!.classId)
    assertEquals(23, report.character!!.xp)
    assertEquals(1, report.companions.size)
    assertEquals(2, report.stories.size)
    val archive = store.loadStory("gilded-archive")!!
    assertEquals(StoryStatus.COMPLETED, archive.state.status)
    assertEquals(3, archive.state.acquiredKeyItems.size)
    assertEquals(6, archive.messages.size)
}

@Test fun imports_v2_chat_history_into_templates() = runBlocking {
    val report = LegacySaveImporter.import(v2Fixture(), store)
    assertEquals(2, report.stories.size)
    assertEquals("lyra", report.stories.first { it.id == "gilded-archive" }.companionId)
    assertTrue(store.loadStory("gilded-archive")!!.messages.isNotEmpty())
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.legacy.LegacySaveImporterTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Read the `persist()` shape (`app.js:926-948`): version, presetId/values ignored, character, companions, stories, activeStoryId. Reject versions >4. Map the character with `ensureCharacter` clamps; map custom companions through `CompanionCardCodec`; for each story resolve the companion (seed or custom), map quests + key items by `keyItemId`, statuses/steps, meters, location, flags, completedAt, and chat roles (`you`→YOU, `them`→THEM, `scene`→SCENE; assign sequential turns where missing). For v2 saves with no `stories` array, port `migrateLegacy` (`app.js:888-924`): create prebuilt stories for companions that have `chats[companionId]` or the active `personaId`, restore `meters[companionId]` and `lastReply`, and use the template's designed companion. Run all writes in one `GameStore` transaction. Warnings (not failures) for unknown companion ids: attach the first seed companion and report it. Add “Import prototype save” to Engine/Settings with `DocumentPicker`, showing a summary before writing.

- [x] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.legacy.LegacySaveImporterTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat: import prototype v4 saves"
```

---

## Phase 2 Handoff

After Gate 2, continue with `2026-12-10-personaforge-phase-3-story-llm-memory.md`. The `GameStore`, `StoryState`, `ChatMessage`, and `TurnResult` names are frozen for Phase 3.
