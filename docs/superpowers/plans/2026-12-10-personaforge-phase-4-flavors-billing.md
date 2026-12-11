# Phase 4 — Dual Flavors, Safety, Billing, and Release Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` (recommended) or `superpowers:executing-plans`. Steps use checkbox syntax.
>
> **Tracking:** Read `AGENTS.md` first. As each step passes, change its `- [ ]` to `- [x]` in this file and include that edit in the same commit. Never tick a step without running its verification.

**Goal:** Ship two compliant builds from one codebase: `playstore` (SFW content, locked safety filter, report action, age gate, RevenueCat billing) and `direct` (mature companions, external catalog, one-click uncensored models, Ed25519 lifetime license). Add release CI and store paperwork.

**Architecture:** Direct-only companion content lives only in the direct app modules' assets/resources, never in `:shared`, so it cannot leak into the Play APK. Runtime `Flavor` still gates built-in mature cards and direct-only model specs. `PurchaseGateway` has RevenueCat (Android) and license (JVM/Android direct) implementations behind `EntitlementProvider`. Safety is a sentence-buffered gate in front of chat rendering, with a text-free local report log.

**Tech Stack:** Phase 1–3 stack plus RevenueCat purchases-kmp 4.4.0, BouncyCastle 1.87, WorkManager (already), Android product flavors, R8, GitHub Actions.

**Spec:** `PRD.md` §1.2, §2, §3.5, §5, §7 Phase 4; master `docs/superpowers/plans/2026-12-10-personaforge-master.md` §Global Constraints, §Cross-Phase Decisions 7.

## Global Constraints (Phase 4)

- Playstore: PG-13 built-in companions only; safety filter locked on; report action on every AI bubble; age 13+ acknowledgment.
- Direct: 18+ gate; mature built-ins; external catalog opt-in; uncensored model downloads; lifetime license.
- Prices: $4.99/month, $29.99/year, $49.99 lifetime. Entitlement id `pro`; offering `default`.
- Reports contain a message hash/category/version/model id only — never message text, names, or IDs.
- Refund/expiry relocks Pro features but never deletes stories, companions, or the character.
- License verification is offline Ed25519; the private key never ships in the app.
- Release builds use R8; keep rules must preserve Llamatik JNI, kotlinx-serialization, RevenueCat, and BouncyCastle.

## Review Focus (Phase 4)

1. **Direct content in the Play APK** — Task 4.1 inspects the built APK, not just the policy function.
2. **Refund data loss** — Task 4.4 asserts rows survive relock.
3. **Tampered license** — Task 4.6 rejects modified payloads and wrong SKUs.
4. **Report PII** — Task 4.3 asserts no message text is stored.
5. **Age gate bypass** — Task 4.2 asserts back/gesture cannot dismiss the gate.
6. **R8 strips serialization/RevenueCat** — Task 4.8 checks keep rules, builds release, and runs the release smoke.
7. **Mid-sentence safety block** — Task 4.3 buffers complete sentences and never renders a blocked tail.

---

### Task 4.1: Flavor Content Separation

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/content/ContentPolicy.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/content/DirectContent.kt`
- Create: `androidApp/src/direct/assets/content/direct/companions.json`
- Create: `desktopApp/src/main/resources/content/direct/companions.json`
- Create: `androidApp/src/main/kotlin/com/personaforge/android/DirectAssets.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/App.kt`, `AppConfig`
- Modify: `androidApp/build.gradle.kts`, `androidApp/src/main/kotlin/.../MainActivity.kt`, `desktopApp/src/main/kotlin/.../Main.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/content/ContentPolicyTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/content/DirectContentTest.kt`

**Interfaces:**
- Consumes: `CompanionCard`, `ContentRating`, `Flavor`, `AppConfig`.
- Produces: `ContentPolicy.visible(seed, extra, flavor)`; `DirectContent.parse(json): List<CompanionCard>`; `AppConfig(flavor, extraCompanions: List<CompanionCard> = emptyList())`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun playstore_hides_mature_and_direct_extra() {
    assertEquals(6, ContentPolicy.visible(SeedCatalog.companions, directExtra(), Flavor.PLAYSTORE).size)
    assertTrue(ContentPolicy.visible(SeedCatalog.companions, directExtra(), Flavor.PLAYSTORE).all { it.rating == ContentRating.SFW })
    assertEquals(9, ContentPolicy.visible(SeedCatalog.companions, directExtra(), Flavor.DIRECT).size)
}

@Test fun direct_content_parser_caps_and_rejects_duplicates() {
    assertEquals(3, DirectContent.parse(readResource("direct/companions.json")).size)
    assertTrue(DirectContent.parse("not json").isEmpty())
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.content.ContentPolicyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

Add three direct-only cards to both asset copies (same ids/content): `vesper` (drowned courtier, they/them, key sigil), `kade` (sellsword, he/him, dagger), `mora` (hedge witch, she/her, leaf). All `ContentRating.MATURE`, with full PRD §3.8 fields and PG-13 plan copy; the mature flavor lives in the app's expanded scenes, not in explicit static text. `DirectContent.parse` uses `CompanionCardCodec`, requires `rating=MATURE`, caps at 3 cards/64 KiB, and ignores duplicate ids.

`AppConfig` gains `extraCompanions` (default empty, source-compatible). `MainActivity` reads `assets/content/direct/companions.json` only when `BuildConfig.FLAVOR == "direct"`; playstore passes empty. Desktop reads its classpath resource (always direct). Flavor names: `PersonaForge RPG` / `PersonaForge Unbound`.

- [ ] **Step 4: Verify pass + APK inspection**

Run: `./gradlew :androidApp:assemblePlaystoreDebug :androidApp:assembleDirectDebug`
Then:
```bash
unzip -l androidApp/build/outputs/apk/playstore/debug/*.apk | grep -c "content/direct"   # expect 0
unzip -l androidApp/build/outputs/apk/direct/debug/*.apk | grep -c "content/direct"      # expect >= 1
```
Run the unit tests from Step 1. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src shared/src androidApp desktopApp
git commit -m "feat: separate direct and playstore content at build time"
```

---

### Task 4.2: Age Gate, AI Disclosure, and Privacy Screens

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/policy/AgePolicy.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/age/AgeGateScreen.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/about/AboutScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/App.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/policy/AgePolicyTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/age/AgeGateTest.kt`

**Interfaces:**
- Consumes: `Flavor`, `GameStore`.
- Produces: `AgePolicy.minimumAge(flavor)` (13 playstore, 18 direct), `.copy(flavor)`; `AgeGateController.state`, `.canEnter`, `.accept(ageBand): AgeGateResult`, `.isAccepted`; `AboutScreen`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun minimum_ages_match_flavors() {
    assertEquals(13, AgePolicy.minimumAge(Flavor.PLAYSTORE))
    assertEquals(18, AgePolicy.minimumAge(Flavor.DIRECT))
}

@Test fun gate_blocks_until_accepted_and_persists() = runTest {
    val c = controller(flavor = DIRECT)
    assertFalse(c.canEnter)
    assertEquals(AgeGateResult.TooYoung, c.accept(17))
    assertFalse(c.canEnter)
    assertTrue(c.accept(18))
    assertTrue(controller(flavor = DIRECT, store = c.store).canEnter)
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.policy.AgePolicyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

Persist `age.accepted`, `age.band` (`13-17`/`18+`), `age.acceptedAt` in settings. Gate is the first screen on a fresh install; BackHandler/Escape is a no-op there; the only action is “I am 13/18 or older” (no DOB). Copy states that roleplay content is fictional and AI-generated, and that reports are stored locally. Add an AI disclosure line on the chat composer (“AI-generated; may be wrong”) and in About. About also contains “No analytics, no cloud chat” and model licenses.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.policy.AgePolicyTest"`
Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.age.AgeGateTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src shared/src
git commit -m "feat: add age gate and AI disclosure"
```

---

### Task 4.3: Safety Filter, Sentence Gate, and Report Action

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/safety/SafetyFilter.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/safety/SafetyGate.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/safety/ReportStore.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/safety/ReportButton.kt`
- Create: `shared/src/commonMain/sqldelight/com/personaforge/db/Reports.sq`
- Create: `shared/src/commonMain/sqldelight/com/personaforge/db/2.sqm`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/ChronicleController.kt`, `ChatScreen.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/safety/SafetyFilterTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/safety/SafetyGateTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/safety/ReportStoreTest.kt`

**Interfaces:**
- Consumes: `GenerationEvent`, `Flavor`, `GameStore` DB.
- Produces: `SafetyFilter(lexicon, enabled).check(text): SafetyVerdict`, `.locked`; `SafetyLexicon.playstore()/direct()`; `SafetyGate.accept(delta): List<String>`, `.finish(): Boolean`, `.blocked`; `ReportStore.add(storyId, messageText, category, appVersion, modelId): ReportEntry`; `ReportEntry`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun playstore_filter_is_locked_on_and_blocks_a_category() {
    val f = SafetyFilter(SafetyLexicon.playstore(), enabled = true)
    assertTrue(f.check("explicit blocked phrase").blocked)
    assertTrue(SafetyFilter(SafetyLexicon.playstore(), enabled = true).locked)
    assertFalse(SafetyFilter(SafetyLexicon.direct(), enabled = false).locked)
}

@Test fun sentence_gate_never_emits_a_blocked_sentence() {
    val gate = SafetyGate(filter = blockedOn("bad"))
    assertEquals(listOf("Safe. "), gate.accept("Safe. "))
    assertTrue(gate.accept("bad thing.").isEmpty())
    assertTrue(gate.blocked)
}

@Test fun report_contains_no_message_text() = runTest {
    val entry = store.add(storyId = "s1", messageText = "secret message", category = "violence")
    val raw = db.reportsQueries.selectAll().executeAsList().single()
    assertFalse(raw.toString().contains("secret message"))
    assertEquals(64, entry.messageHash.length)
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.safety.SafetyFilterTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

Lexicon is a small, explicit keyword/regex set for sexual content, graphic violence, hate, self-harm, and illegal instruction. It is a heuristic, not a classifier; label it that way in the UI. `SafetyGate` buffers deltas until `. ! ? \n`, checks each complete sentence, emits safe sentences, and on a block cancels generation and replaces the reply with “This reply was withheld by the safety filter.” The playstore flavor forces `enabled=true` and hides the toggle; direct defaults off with a toggle.

Report: SHA-256 of the message text + category + app version + model id + timestamp; never store text or story/companion names. Add a flag button on every AI bubble in playstore (and direct), write locally, and offer an explicit share sheet (“Share diagnostic report”). Migration `2.sqm` adds `report(id INTEGER PRIMARY KEY AUTOINCREMENT, message_hash TEXT, category TEXT, app_version TEXT, model_id TEXT, created_at INTEGER)`.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.safety.SafetyFilterTest"`
Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.safety.*"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src shared/src
git commit -m "feat: add safety gate and text-free reports"
```

---

### Task 4.4: Entitlement Composition and Paywall

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/billing/EntitlementRepository.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/billing/PurchaseGateway.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/billing/PaywallScreen.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/billing/EntitlementFactory.kt` (+ actuals)
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/App.kt`, `AppDependencies`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/billing/EntitlementRepositoryTest.kt`

**Interfaces:**
- Consumes: `EntitlementProvider`, `TierRules`, `ProFeature`.
- Produces: `PurchaseGateway` (`entitlement`, `refresh`, `purchase(productId)`, `restore()`); `PurchaseResult` (`Success`, `Cancelled`, `Failed(message)`); `CompositeEntitlementProvider`; `StaticEntitlementProvider`; `PaywallScreen`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun either_source_unlocks_pro() = runTest {
    val repo = CompositeEntitlementProvider(listOf(fake(pro = false), fake(pro = true)))
    assertTrue(repo.entitlement.value.pro)
}

@Test fun refund_relocks_but_keeps_data() = runTest {
    val gateway = FakeGateway(initial = pro())
    val c = controller(gateway)
    c.createCompanion("Third"); c.createStory("Second")
    gateway.expire(); c.refresh(); advanceUntilIdle()
    assertFalse(c.entitlement.value.pro)
    assertEquals(3, store.listCompanions().size)
    assertEquals(2, store.listStories().size)
    assertEquals(CompanionCreateResult.UpgradeRequired, c.createCompanion("Fourth"))
}

@Test fun free_tier_paywall_shows_prd_prices() = runComposeUiTest {
    setContent { PaywallScreen(entitlement = free(), onPurchase = {}, onRestore = {}, onLicense = {}) }
    onNodeWithText("$4.99 / month").assertExists()
    onNodeWithText("$49.99 lifetime").assertExists()
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.billing.EntitlementRepositoryTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

`CompositeEntitlementProvider` emits Pro when any child is Pro. `EntitlementFactory` is platform/flavor aware: playstore → RevenueCat (Task 4.5), direct Android/desktop → license (Task 4.6); debug builds may opt into `GrantAll` via a settings flag, but a release build without a configured store key stays free (and logs a configuration warning in debug only). Paywall: three price cards with the PRD prices, feature list, Restore Purchases, Manage Subscription link, and “Enter license key” on desktop/direct. Blocked actions route here. Never delete data on relock.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.billing.*"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat: compose entitlements and add paywall"
```

---

### Task 4.5: Google Play Billing via RevenueCat

**Files:**
- Create: `shared/src/androidMain/kotlin/com/personaforge/app/billing/RevenueCatGateway.kt`
- Create: `shared/src/androidMain/kotlin/com/personaforge/app/billing/RevenueCatMapper.kt`
- Modify: `shared/build.gradle.kts`, `androidApp/build.gradle.kts`
- Modify: `androidApp/src/main/AndroidManifest.xml` (`launchMode="singleTop"`)
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/billing/RevenueCatMapperTest.kt`
- Test: manual sandbox checklist in `docs/superpowers/notes/2026-12-10-phase-4-gate.md`

**Interfaces:**
- Consumes: `PurchaseGateway`, RevenueCat `Purchases`, `PurchasesConfiguration`, `CustomerInfo`, `Offerings`.
- Produces: `RevenueCatGateway(apiKey, entitlementId = "pro")`; `RevenueCatMapper.isPro(customerInfo)`; product ids `personaforge_pro_monthly`, `personaforge_pro_yearly`, `personaforge_pro_lifetime`.

- [ ] **Step 1: Write failing test**

```kotlin
@Test fun mapper_reads_active_pro_entitlement() {
    assertTrue(RevenueCatMapper.isPro(mapOf("pro" to true)))
    assertFalse(RevenueCatMapper.isPro(mapOf("pro" to false)))
    assertFalse(RevenueCatMapper.isPro(emptyMap()))
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.billing.RevenueCatMapperTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

Add `com.revenuecat.purchases:purchases-kmp-core:4.4.0` to `androidMain`. Configure once with `Purchases.configure(PurchasesConfiguration.Builder(apiKey).build())`; API key comes from `BuildConfig.REVENUECAT_API_KEY`, injected from `local.properties`/CI secret (never committed). `RevenueCatGateway` fetches offerings, purchases the package by id, restores, and updates a `MutableStateFlow<Entitlement>` from `customerInfo.entitlements["pro"]?.isActive == true`. Set the Activity `launchMode` to `singleTop`. If the key is blank, return free and expose a debug-only error string. Wire the offering `default` and entitlement `pro` names into the RevenueCat dashboard checklist.

- [ ] **Step 4: Verify pass + sandbox**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.billing.RevenueCatMapperTest" :androidApp:assemblePlaystoreDebug`
Manual: Play Console internal testing track with a license tester; purchase monthly/yearly/lifetime, restore on a clean install, refund in the console, relaunch, confirm relock without data loss. Record results in the gate note.

- [ ] **Step 5: Commit**

```bash
git add shared/src androidApp docs/superpowers/notes
git commit -m "feat: add Play Billing through RevenueCat"
```

---

### Task 4.6: Offline Ed25519 License

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/license/LicensePayload.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/license/LicenseKey.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/license/LicenseVerifier.kt`
- Create: `shared/src/androidMain/kotlin/com/personaforge/app/license/Ed25519.android.kt`
- Create: `shared/src/jvmMain/kotlin/com/personaforge/app/license/Ed25519.jvm.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/license/LicensePublicKey.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/license/LicenseEntitlementProvider.kt`
- Create: `tools/license-issuer/build.gradle.kts`, `tools/license-issuer/src/main/kotlin/com/personaforge/tools/IssueLicense.kt`
- Modify: `settings.gradle.kts`, `shared/build.gradle.kts`, `shared/src/commonMain/kotlin/com/personaforge/app/billing/EntitlementFactory.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/license/LicenseVerifierTest.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/license/LicenseKeyTest.kt`

**Interfaces:**
- Consumes: BouncyCastle, `PurchaseGateway`, `EntitlementProvider`.
- Produces: `LicenseKey.parse(text): ParsedKey?` (`PF1.<b64url payload>.<b64url sig>`); `LicenseVerifier.verify(text): LicensePayload?`; `LicenseEntitlementProvider.activate(text): Boolean`; the issuer tool writes a key. `LicenseKey.issue` lives only in the issuer tool/test helper, never in `:core`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun valid_key_round_trips_and_tamper_fails() {
    val pair = testKeyPair()
    val key = signKey(pair.privateKey, payload(issuedTo = "Ada", sku = "lifetime")) // test helper builds PF1
    assertEquals("Ada", verifier(pair.publicKey).verify(key)!!.issuedTo)
    val tampered = key.replace("lifetime", "monthly")
    assertNull(verifier(pair.publicKey).verify(tampered))
}

@Test fun wrong_sku_and_malformed_are_rejected() {
    val pair = testKeyPair()
    val key = signKey(pair.privateKey, payload(sku = "beta"))
    assertNull(verifier(pair.publicKey).verify(key))
    assertNull(verifier(pair.publicKey).verify("PF1.not.base64"))
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.license.LicenseVerifierTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

Payload JSON `{"v":1,"sku":"lifetime","issuedTo":"...","issuedAt":<epochMs>}` signed over the exact payload bytes. `LicenseKey.parse` validates the `PF1` prefix and base64url; `verify` decodes with BouncyCastle `Ed25519Signer`/`Ed25519PublicKeyParameters`, accepts only `v=1` and `sku=lifetime`, and returns null on any error. Add `org.bouncycastle:bcprov-jdk18on:1.87` to `shared` `androidMain` and `jvmMain` (not common). Public key is a compile-time constant in `LicensePublicKey.kt`; generate the real pair with the issuer tool, keep the private key at `$HOME/.personaforge/license-private.pem` (gitignored), and document offline issuance. Store the key in settings; `LicenseEntitlementProvider` activates once and exposes Pro with `EntitlementSource.LICENSE`.

`tools/license-issuer` is a JVM module (not shipped) included in `settings.gradle.kts` as `include(":licenseTool")` with `project(":licenseTool").projectDir = file("tools/license-issuer")`; run `./gradlew :licenseTool:run --args="--to Ada --out ada.key"`. It reads the private key path from `PERSONAFORGE_LICENSE_KEY` env. Do not add it to the Android app.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.license.LicenseVerifierTest" :licenseTool:build`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src shared/src tools settings.gradle.kts .gitignore
git commit -m "feat: add offline Ed25519 lifetime licenses"
```

---

### Task 4.7: Direct Catalog and Uncensored Model Entries

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/catalog/RemoteCatalog.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/catalog/CatalogClient.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/catalog/CatalogScreen.kt`
- Modify: `core/src/commonMain/kotlin/com/personaforge/core/model/ModelCatalog.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/model/ModelManager.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/catalog/RemoteCatalogTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/catalog/CatalogClientTest.kt`

**Interfaces:**
- Consumes: `CompanionCardCodec`, `ModelSpec`, `ModelManager`, `Ktor HttpClient`.
- Produces: `ModelCatalog.available(flavor)`; `RemoteCatalog.parseCompanions(json)`, `.parseModels(json)`; `CatalogClient.fetchCompanions(url)`, `.fetchModels(url)`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun direct_models_are_hidden_from_playstore() {
    assertEquals(3, ModelCatalog.available(Flavor.PLAYSTORE).size)
    assertTrue(ModelCatalog.available(Flavor.PLAYSTORE).none { it.directOnly })
    assertTrue(ModelCatalog.available(Flavor.DIRECT).size >= 5)
}

@Test fun remote_catalog_enforces_size_and_shape() = runTest {
    val client = CatalogClient(mock(okBody = "[" + cardJson() + "]"), maxBytes = 64 * 1024)
    assertEquals(1, client.fetchCompanions("https://example.test/c.json").getOrThrow().size)
    assertTrue(client.fetchCompanions("http://insecure.test/c.json").isFailure)
}

@Test fun invalid_model_entries_are_skipped_not_crashing() {
    val models = RemoteCatalog.parseModels("""[{"id":"x"},{"id":"ok","url":"https://x","sha256":"${"0".repeat(64)}"}]""")
    assertEquals(listOf("ok"), models.map { it.id })
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.catalog.RemoteCatalogTest"`
Expected: FAIL.

- [ ] **Step 3: Implement**

Add two direct-only specs with real metadata:
- `stheno-8b-q4` (STANDARD, directOnly): `L3-8B-Stheno-v3.2.Q4_K_M.gguf`, 4920733984 bytes, sha256 `d9ec00632442fd75b50d48566dfbc7c1656b10a30c9e57d34dd7bb499f39fbf7`, repo `RichardErkhov/Sao10K_-_L3-8B-Stheno-v3.2-gguf`, license `Llama-3-Custom`.
- `rocinante-12b-q4` (PRO, directOnly): `Rocinante-X-12B-v1b-Q4_K_M.gguf`, 7477207328 bytes, sha256 `ab75c5bc0da7c7d447a8385af86c7499a13aac30882ec7a47e4e01d9d8730ef7`, repo `TheDrummer/Rocinante-X-12B-v1-GGUF`, license `Apache-2.0`.

Only `https` URLs, 1 MiB response cap, reject cards that fail `CompanionCardCodec`, ignore malformed model rows, and require a nonblank license name/url. Catalog screen appears only in direct; it accepts a URL, shows previews, and imports cards/models explicitly (no background fetch). Model downloads reuse `ModelManager`; a download requires accepting the model license.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.catalog.RemoteCatalogTest"`
Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.catalog.CatalogClientTest"`
Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add core/src shared/src
git commit -m "feat: add direct catalog and uncensored model downloads"
```

---

### Task 4.8: R8, Release CI, and Signed Artifacts

**Files:**
- Create: `androidApp/proguard-rules.pro`
- Create: `.github/scripts/check-keep-rules.sh`
- Create: `.github/workflows/release.yml`
- Modify: `androidApp/build.gradle.kts`, `desktopApp/build.gradle.kts`, `.github/workflows/ci.yml`
- Create: `docs/release/signing.md`

**Interfaces:**
- Consumes: all prior tasks.
- Produces: signed playstore AAB, direct APK, desktop DMG/MSI/DEB; versioned GitHub Release.

- [ ] **Step 1: Write the failing keep-rules check**

`.github/scripts/check-keep-rules.sh`:

```bash
#!/usr/bin/env bash
set -euo pipefail
rules="androidApp/proguard-rules.pro"
for needle in "com.llamatik" "kotlinx.serialization" "com.revenuecat.purchases" "org.bouncycastle"; do
  grep -q "$needle" "$rules" || { echo "missing keep rule: $needle"; exit 1; }
done
echo "keep rules ok"
```

- [ ] **Step 2: Run to verify failure**

Run: `bash .github/scripts/check-keep-rules.sh`
Expected: FAIL because `androidApp/proguard-rules.pro` does not exist.

- [ ] **Step 3: Implement**

Enable `isMinifyEnabled = true`, `isShrinkResources = true` for release. Keep rules: `-keep class com.llamatik.** { *; }`, serialization keep rules (or `@Serializable` keepnames), RevenueCat/KMP, BouncyCastle, and Compose resources. Keep the JNI classes untouched. Release workflow on tags `v*`: run tests, run the keep-rules check, decode keystore from secrets (`ANDROID_KEYSTORE_BASE64`, alias/passwords), build `bundlePlaystoreRelease` and `assembleDirectRelease`, package desktop on macOS/Windows/Linux, generate SHA-256 files, and upload to a GitHub Release. Inject `REVENUECAT_API_KEY` per flavor; the CI playstore release fails if it is blank, while a local release may use a placeholder and log a warning. Keep the signing keystore out of git. Desktop signing/notarization is documented as a follow-up; unsigned installers are produced for now.

- [ ] **Step 4: Verify pass**

Run: `bash .github/scripts/check-keep-rules.sh`
Then: `./gradlew :shared:jvmTest :androidApp:assembleRelease :desktopApp:packageDistributionForCurrentOS`
Inspect both release APKs for content separation and run the release desktop smoke: onboarding → model → chat → story. Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add androidApp desktopApp .github docs/release
git commit -m "build: add R8 and release pipelines"
```

---

### Task 4.9: Store Compliance and Release Checklist

**Files:**
- Create: `docs/release/play-store-checklist.md`
- Create: `docs/release/privacy-policy.md`
- Create: `docs/release/model-attributions.md`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/about/LicensesScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/about/AboutScreen.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/about/ComplianceCopyTest.kt`

**Interfaces:**
- Consumes: `ModelCatalog`, `ReportStore`, `AgePolicy`.
- Produces: a store-ready checklist and in-app disclosure/license screens.

- [ ] **Step 1: Write the failing test**

```kotlin
@Test fun about_copy_covers_ai_and_privacy() {
    assertTrue(ComplianceCopy.aiDisclosure.contains("AI-generated"))
    assertTrue(ComplianceCopy.privacySummary.contains("No analytics"))
    assertTrue(ModelCatalog.all.all { it.licenseName.isNotBlank() && it.licenseUrl.startsWith("https://") })
}
```

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.about.ComplianceCopyTest"`
Expected: FAIL.

- [ ] **Step 3: Implement the docs and screens**

Checklist: AI-generated content policy answers (in-app report, filter, disclosure), data safety (no collection; local reports; model downloads contact Hugging Face; direct catalog fetch is user-initiated), content rating (PG-13 playstore), target audience/age gate, Play Billing products, account deletion N/A (no accounts), permissions rationale (internet, network state, notifications, multicast for LAN), and the review build flavor. Privacy policy states no chat/cloud/telemetry, local storage, encryption-in-transit only where HTTPS is used, and how to delete local data. Attributions list each model + license + URL. License screen renders `ModelCatalog` attributions plus the app's own license.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.about.ComplianceCopyTest" :androidApp:assemblePlaystoreRelease`
Expected: PASS. Complete the manual Play Console/RevenueCat/Paddle items in the checklist and record the store review build.

- [ ] **Step 5: Commit**

```bash
git add docs/release shared/src
git commit -m "docs: add store compliance and attributions"
```

---

### Task 4.10: Prototype UI Parity Pass

**Files:**
- Create: `docs/superpowers/notes/2026-12-11-ui-parity.md`
- Create: `shared/src/commonMain/composeResources/font/alegreya_400.ttf`
- Create: `shared/src/commonMain/composeResources/font/alegreya_400_italic.ttf`
- Create: `shared/src/commonMain/composeResources/font/inter_variable.ttf`
- Create: `shared/src/commonMain/composeResources/files/font-licenses.txt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/about/LicensesScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/App.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/ui/AppShell.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/ui/Theme.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/ChronicleScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/chronicle/SceneRail.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/setup/SetupScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/character/CharacterScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/stories/StoriesScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/companions/CompanionsScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/companions/CompanionDialog.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/engine/EngineScreen.kt`
- Modify: `shared/src/commonMain/kotlin/com/personaforge/app/onboarding/OnboardingScreen.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/ui/UiParitySmokeTest.kt`

**Interfaces:**
- Consumes: existing screens and controllers. `AppShell` gains `onOpenCharacter: () -> Unit` and its campaign block calls it.
- Produces: no domain API; test tags `campaign-block`, `chronicle-hud`, `companion-grid`.

- [ ] **Step 1: Write failing structural tests**

```kotlin
@Test fun campaign_block_opens_the_character_sheet() = runComposeUiTest {
    var opened = false
    setContent {
        AppShell(
            config = AppConfig(Flavor.DIRECT),
            campaign = ShellCampaign("The Gilded Archive", "Lyra Duskmere", 0, 3),
            current = Screen.Chronicle,
            onNavigate = {},
            onNewCampaign = {},
            onBack = {},
            onOpenCharacter = { opened = true },
        ) { }
    }
    onNodeWithTag("campaign-block").performClick()
    assertTrue(opened)
}

@Test fun chronicle_exposes_its_layout_tag() = runComposeUiTest {
    setContent {
        AppTheme {
            ChronicleScreen(state = fakeState(), onSend = {}, onStop = {})
        }
    }
    onNodeWithTag("chronicle-hud").assertExists()
}
```

`fakeState()` is private in `ChronicleSmokeTest`; build the same fixture locally in `UiParitySmokeTest`. `App.kt` must pass `onOpenCharacter = { stack.push(Screen.Character) }`; the existing Chronicle header shortcut keeps working.

- [ ] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.ui.UiParitySmokeTest"`
Expected: FAIL (no `onOpenCharacter`, no test tags).

- [ ] **Step 3: Implement the parity pass**

Read `styles.css` `:root` and `index.html` section order; this is the visual reference. Apply it at both breakpoints:

- Shell: 210 dp sidebar, 1230 dp max content, campaign block clickable to the Sheet, Play/Configure sections exactly as the prototype; phone header plus five-item bottom bar; no horizontal scroll at 412 dp.
- Chronicle: sigil/name, scene header, bond HUD, HP/AC, message bubbles, 2 chips, composer, waiting status, auto-scroll. Tag the header card `chronicle-hud`.
- Setup: four-step progression, story source cards, character class strip, companion choice grid, review block in prototype order and spacing.
- Sheet: class strip, six ability steppers in a two-column grid, derived stats, gold, pack, long rest.
- Stories: active summary, quest checklist with key-item descriptions, completion/free-play copy, catalog rows.
- Companions: grid (two columns desktop, one phone), dialog hierarchy, creator form grouped like the prototype. Tag the grid `companion-grid`.
- Engine and onboarding: card grouping, control order, slider labels and typography scale from `styles.css`.
- Theme: keep the existing color tokens; align spacing scale (4/8/12/16/20/24), card radius 20, pill radius, serif titles and sans body.
- Fonts: convert the repository’s OFL `assets/fonts/alegreya-400.woff2`, `alegreya-400-italic.woff2` and `inter-var.woff2` to TTF Compose resources:

```bash
python3 -m fontTools.ttLib.woff2 decompress assets/fonts/alegreya-400.woff2 -o shared/src/commonMain/composeResources/font/alegreya_400.ttf
python3 -m fontTools.ttLib.woff2 decompress assets/fonts/alegreya-400-italic.woff2 -o shared/src/commonMain/composeResources/font/alegreya_400_italic.ttf
python3 -m fontTools.ttLib.woff2 decompress assets/fonts/inter-var.woff2 -o shared/src/commonMain/composeResources/font/inter_variable.ttf
```

Wire them in `AppTheme` (`FontFamily(Font(Res.font.alegreya_400))` for titles, Inter for body); add the OFL notices to `font-licenses.txt` and render that file in `LicensesScreen`. Keep system-font fallbacks.

Write `docs/superpowers/notes/2026-12-11-ui-parity.md` with a table of every screen × `1440×900` and `412×915`: pass/fail, notes, and the screenshot filename kept outside git. Record every intentional deviation from the prototype.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.ui.UiParitySmokeTest"`
Expected: PASS.

Run: `./gradlew :core:jvmTest :shared:jvmTest`
Expected: PASS (no regressions).

Run: `./gradlew :desktopApp:run`; resize to 1440×900 and 412×915 and fill the checklist. No screen may clip, overflow horizontally, or lose its primary action at either size.

- [ ] **Step 5: Commit**

```bash
git add shared/src docs/superpowers/notes
git commit -m "feat: polish the UI to the prototype"
```

---

## Release Handoff

After Task 4.10, the four phase gates are green. Remaining work is operational: merchant-of-record landing page, Paddle/crypto checkout, Play Console review, desktop code signing, and the deferred iOS target. Re-run the master's Global Constraints and Phase 4 Review Focus before every release.
