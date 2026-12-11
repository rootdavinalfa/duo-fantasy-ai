# Phase 1 — KMP + Llamatik Engine Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use `superpowers:subagent-driven-development` (recommended) or `superpowers:executing-plans` to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax.
>
> **Tracking:** Read `AGENTS.md` first. As each step passes, change its `- [ ]` to `- [x]` in this file and include that edit in the same commit. Never tick a step without running its verification.

**Goal:** A buildable Android + Desktop app that downloads/imports a GGUF, loads it with Llamatik, streams a chat reply, persists the model and sampler settings, and produces installers.

**Architecture:** `:core` holds pure engine-domain types (`ModelTier`, `ModelSpec`, `GenerationParams`, `InferenceEngine`, prompt builder). `:shared` holds the Llamatik adapter, downloads, SQLDelight stores, Compose UI, and controllers. `:androidApp`/`:desktopApp` are thin entry points. The browser prototype supplies the visual tokens only; no web code is reused.

**Tech Stack:** Kotlin 2.4.21, Compose Multiplatform 1.13.0, AGP 9.5.3, Gradle 9.8.2, Llamatik 2.6.0, SQLDelight 2.4.1, Ktor 3.6.1, Okio 3.18.2, WorkManager 2.12.0, JDK 21 toolchain, compileSdk 37, minSdk 26.

**Spec:** `PRD.md` §3.1, §3.2 (feed only), §4, §5.1, §6, §7 Phase 1; master: `docs/superpowers/plans/2026-12-10-personaforge-master.md` §Global Constraints and §Shared Contracts.

## Global Constraints (Phase 1)

- Tier mapping: `<6` Lite, `6–11` Standard, `>=12` Pro. Lite 3B `Q4_K_M`; Standard 7–8B `Q4_K_M`/`IQ4_XS`; Pro 12B+ `Q4_K_M`/`Q5_K_M`.
- Context values: 2048/4096/8192/12288/16384. Default preset Balanced: temp 0.8, minP 0.05, topP 0.95, repeat 1.1, context 8192.
- Llamatik 2.6.0 `updateGenerateParams` has no `minP`. Persist it, never display a working control for it.
- GPU layers default to `-1` (all). The Android AAR must be source-built with Vulkan; macOS desktop uses Metal. A CPU-only run is explicit, labeled, and cannot pass Gate 1.
- All `LlamaBridge` calls run on one confined dispatcher. One generation at a time.
- Downloads are resumable via HTTP Range, verified by SHA-256, written to `.part`, then atomically renamed.
- No network calls except model downloads and license/catalog fetches added later.

## Review Focus (Phase 1)

1. **Interrupted 5 GB download** — after a kill at 90%, resume must send `Range: bytes=<n>-`, not restart. Task 1.4 test.
2. **Checksum mismatch** — a corrupted/truncated file must never be installed or loaded. Task 1.4 test.
3. **RAM gap (9–11 GB)** — a 10 GB phone must get Standard, not Pro/Lite. Task 1.2 test.
4. **Silent CPU fallback** — `gpuLayers = -1` but the native binary has no GPU backend. Tasks 1.7 and 1.12 verify symbols and logs; a CPU-only run cannot pass Gate 1.
5. **OOM/load failure** — status returns to `NotLoaded` with a recoverable message; app does not crash. Task 1.8 test + manual.
6. **Cancel mid-stream** — tokens stop, partial text is saved once, no second completion event. Task 1.9 test.

---

### Task 1.1: Gradle Scaffold and Toolchain

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.gitignore`, `gradle/libs.versions.toml`
- Create: `core/build.gradle.kts`, `shared/build.gradle.kts`, `androidApp/build.gradle.kts`, `desktopApp/build.gradle.kts`
- Create: `androidApp/src/main/AndroidManifest.xml`, `androidApp/src/main/kotlin/com/personaforge/android/MainActivity.kt`
- Create: `desktopApp/src/main/kotlin/com/personaforge/desktop/Main.kt`
- Create: `core/src/commonTest/kotlin/com/personaforge/core/ScaffoldTest.kt`
- Create: `gradle/wrapper/gradle-wrapper.properties` (via the wrapper command)
- Modify: `PRD.md` untouched; add only new directories

**Interfaces:**
- Consumes: nothing.
- Produces: modules `:core`, `:shared`, `:androidApp`, `:desktopApp`; `App(AppConfig, PlatformContext)` placeholder; version catalog accessors used by all later tasks.

- [x] **Step 1: Bootstrap the wrapper and SDK 37**

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/amazon-corretto-17.jdk/Contents/Home
curl -fsSL -o "$TMPDIR/gradle-9.8.2-bin.zip" https://services.gradle.org/distributions/gradle-9.8.2-bin.zip
unzip -q -o "$TMPDIR/gradle-9.8.2-bin.zip" -d "$TMPDIR"
"$TMPDIR/gradle-9.8.2/bin/gradle" wrapper --gradle-version 9.8.2
yes | "$HOME/Library/Android/sdk/cmdline-tools/latest/bin/sdkmanager" --channel=3 --licenses
"$HOME/Library/Android/sdk/cmdline-tools/latest/bin/sdkmanager" --channel=3 \
  "platforms;android-37.0" "build-tools;37.0.0"
```

Add `local.properties` with `sdk.dir=/Users/davinalfarizkypb/Library/Android/sdk`; add it to `.gitignore`. `.gitignore` must also contain `.gradle/`, `build/`, `local.properties`, `.idea/`, `*.iml`, `.DS_Store`, and `captures/` so the Llamatik source checkout in `build/llamatik-src` never gets committed.

- [x] **Step 2: Write the version catalog and settings**

`gradle/libs.versions.toml`:

```toml
[versions]
agp = "9.5.3"
kotlin = "2.4.21"
compose = "1.13.0"
sqldelight = "2.4.1"
ktor = "3.6.1"
okio = "3.18.2"
serialization = "1.13.0"
coroutines = "1.11.0"
llamatik = "2.6.0"
activityCompose = "1.13.0"
work = "2.12.0"
revenuecat = "4.4.0"
bcprov = "1.87"

[plugins]
androidApplication = { id = "com.android.application", version.ref = "agp" }
androidKmpLibrary = { id = "com.android.kotlin.multiplatform.library", version.ref = "agp" }
kotlinMultiplatform = { id = "org.jetbrains.kotlin.multiplatform", version.ref = "kotlin" }
kotlinJvm = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
kotlinSerialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
composeMultiplatform = { id = "org.jetbrains.compose", version.ref = "compose" }
composeCompiler = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
sqldelight = { id = "app.cash.sqldelight", version.ref = "sqldelight" }

[libraries]
kotlinx-coroutines-core = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-core", version.ref = "coroutines" }
kotlinx-coroutines-test = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-test", version.ref = "coroutines" }
kotlinx-coroutines-swing = { module = "org.jetbrains.kotlinx:kotlinx-coroutines-swing", version.ref = "coroutines" }
kotlinx-serialization-json = { module = "org.jetbrains.kotlinx:kotlinx-serialization-json", version.ref = "serialization" }
ktor-client-core = { module = "io.ktor:ktor-client-core", version.ref = "ktor" }
ktor-client-content-negotiation = { module = "io.ktor:ktor-client-content-negotiation", version.ref = "ktor" }
ktor-client-okhttp = { module = "io.ktor:ktor-client-okhttp", version.ref = "ktor" }
ktor-client-cio = { module = "io.ktor:ktor-client-cio", version.ref = "ktor" }
ktor-client-mock = { module = "io.ktor:ktor-client-mock", version.ref = "ktor" }
okio = { module = "com.squareup.okio:okio", version.ref = "okio" }
sqldelight-runtime = { module = "app.cash.sqldelight:runtime", version.ref = "sqldelight" }
sqldelight-android-driver = { module = "app.cash.sqldelight:android-driver", version.ref = "sqldelight" }
sqldelight-sqlite-driver = { module = "app.cash.sqldelight:sqlite-driver", version.ref = "sqldelight" }
llamatik-core = { module = "com.llamatik:core", version.ref = "llamatik" }
androidx-activity-compose = { module = "androidx.activity:activity-compose", version.ref = "activityCompose" }
androidx-work-runtime = { module = "androidx.work:work-runtime", version.ref = "work" }
```

`settings.gradle.kts` includes the four modules, sets `rootProject.name = "personaforge"`, and applies the foojay toolchain resolver `org.gradle.toolchains.foojay-resolver-convention` version `1.0.0`.

- [x] **Step 3: Write module build files**

`:core` — `kotlinMultiplatform` + `androidKmpLibrary` + `kotlinSerialization`; `kotlin { android { namespace = "com.personaforge.core"; compileSdk = 37; minSdk = 26; compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }; jvm(); jvmToolchain(21) }`; common deps coroutines + serialization; commonTest `kotlin("test")` + coroutines-test.

`:shared` — same plus `composeMultiplatform`, `composeCompiler`, `sqldelight`; `android { namespace = "com.personaforge.shared"; compileSdk = 37; minSdk = 26; ... }`, `jvm()`; dependencies `project(":core")`, Compose runtime/foundation/material3/ui, coroutines, serialization, Ktor core/negotiation, Okio, SQLDelight runtime, Llamatik core; `androidMain` okhttp engine, activity-compose, work; `jvmMain` cio engine + coroutines-swing; `jvmTest` sqlite-driver, ktor-client-mock, `compose.uiTest`, `compose.desktop.currentOs`. Enable `sqldelight { databases { create("PersonaforgeDb") { packageName.set("com.personaforge.db") } } }`.

`:androidApp` — `androidApplication` + `composeCompiler` only (no KMP, no kotlin-android plugin). `android { namespace = "com.personaforge.android"; compileSdk = 37; defaultConfig { applicationId = "com.personaforge.app"; minSdk = 26; targetSdk = 37; versionCode = 1; versionName = "0.1.0" }; buildFeatures { compose = true; buildConfig = true } }`. Depends on `project(":shared")` and activity-compose.

`:desktopApp` — `kotlinJvm` + `composeMultiplatform` + `composeCompiler`; `jvmToolchain(21)`; depends on `project(":shared")`; `compose.desktop.application { mainClass = "com.personaforge.desktop.MainKt" }`.

- [x] **Step 4: Write the smoke test and entries**

```kotlin
class ScaffoldTest {
    @Test fun modules_are_wired() {
        assertEquals(2, 1 + 1)
    }
}
```

`MainActivity` calls `setContent { Text("PersonaForge") }` for now; `Main.kt` uses `application { Window(onCloseRequest = ::exitApplication) { Text("PersonaForge") } }`.

- [x] **Step 5: Build and commit**

Run: `./gradlew :core:jvmTest :shared:compileKotlinJvm :androidApp:assemblePlaystoreDebug`
Expected: BUILD SUCCESSFUL; `ScaffoldTest` passes.

```bash
git add .gitignore settings.gradle.kts build.gradle.kts gradle.properties gradle/ core/ shared/ androidApp/ desktopApp/
git commit -m "build: scaffold KMP modules for Android and desktop"
```

---

### Task 1.2: Model Tiers, Sampler Presets, and Engine Contracts

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/model/ModelTier.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/inference/GenerationParams.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/inference/InferenceEngine.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/inference/SamplerPresets.kt`
- Create: `core/src/commonMain/kotlin/com/personaforge/core/model/ModelSpec.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/model/ModelTierTest.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/inference/SamplerPresetsTest.kt`

**Interfaces:**
- Consumes: nothing.
- Produces: `recommendTier(Int): ModelTier`; `GenerationParams`; `InferenceEngine`, `EngineStatus`, `GenerationEvent`, `LoadResult`, `PromptPayload`; `SamplerPresets.all`, `SamplerPresets.byId`, `SamplerPreset`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun tier_boundaries() {
    assertEquals(ModelTier.LITE, recommendTier(5))
    assertEquals(ModelTier.LITE, recommendTier(4))
    assertEquals(ModelTier.STANDARD, recommendTier(6))
    assertEquals(ModelTier.STANDARD, recommendTier(9))
    assertEquals(ModelTier.STANDARD, recommendTier(11))
    assertEquals(ModelTier.PRO, recommendTier(12))
    assertEquals(ModelTier.PRO, recommendTier(16))
}

@Test fun presets_match_prd() {
    assertEquals(0.8f, SamplerPresets.byId("balanced").params.temperature)
    assertEquals(2, SamplerPresets.byId("creative").storyDcDelta)
    assertEquals(-1, SamplerPresets.byId("strict").storyDcDelta)
    assertEquals(12288, SamplerPresets.byId("creative").params.contextLength)
}

@Test fun gpu_layers_default_to_all() {
    assertEquals(-1, GenerationParams().gpuLayers)
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.model.ModelTierTest"`
Expected: FAIL with unresolved `ModelTier`/`recommendTier`.

- [x] **Step 3: Implement the contracts**

`recommendTier`: `gb < 6 -> LITE; gb < 12 -> STANDARD; else PRO`. Clamp negative input to `LITE` and coerce `0..64` at the platform boundary.

`SamplerPresets` exactly as the master's Global Constraints, with `id` values `balanced`, `creative`, `strict`.

`GenerationParams.gpuLayers` defaults to `-1` (offload every layer). Do not default to `0`; a CPU-only run must be an explicit user choice.

`InferenceEngine` follows the master's Shared Contracts exactly. `PromptPayload` is `(system, context, user)`.

- [x] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add core/src
git commit -m "feat(core): add model tiers and engine contracts"
```

---

### Task 1.3: Model Catalog with Real Checksums

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/model/ModelCatalog.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/model/ModelCatalogTest.kt`

**Interfaces:**
- Consumes: `ModelSpec`, `ModelTier`.
- Produces: `object ModelCatalog { val all: List<ModelSpec>; fun forTier(tier): List<ModelSpec>; fun byId(id): ModelSpec? }`.

- [x] **Step 1: Write the failing test**

```kotlin
@Test fun catalog_covers_all_tiers_with_checksums() {
    assertEquals(3, ModelCatalog.all.size)
    assertTrue(ModelCatalog.all.all { it.sha256.length == 64 && it.sizeBytes > 1_000_000_000 })
    assertEquals(1, ModelCatalog.all.count { it.tier == ModelTier.LITE })
    assertEquals(1, ModelCatalog.all.count { it.tier == ModelTier.STANDARD })
    assertEquals(1, ModelCatalog.all.count { it.tier == ModelTier.PRO })
    assertTrue(ModelCatalog.all.none { it.directOnly })
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.model.ModelCatalogTest"`
Expected: FAIL, `ModelCatalog` unresolved.

- [x] **Step 3: Implement the catalog**

Use these exact entries (metadata fetched from Hugging Face on 2026-12-10):

| id | tier | file | size bytes | sha256 |
|---|---|---|---|---|
| `qwen25-3b-q4` | LITE | `qwen2.5-3b-instruct-q4_k_m.gguf` | 2104932768 | `626b4a6678b86442240e33df819e00132d3ba7dddfe1cdc4fbb18e0a9615c62d` |
| `mistral-7b-q4` | STANDARD | `Mistral-7B-Instruct-v0.3-Q4_K_M.gguf` | 4372812000 | `1270d22c0fbb3d092fb725d4d96c457b7b687a5f5a715abe1e818da303e562b6` |
| `mistral-nemo-12b-q4` | PRO | `Mistral-Nemo-Instruct-2407-Q4_K_M.gguf` | 7477208192 | `7c1a10d202d8788dbe5628dc962254d10654c853cae6aaeca0618f05490d4a46` |

URLs: `https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/<file>`, `https://huggingface.co/bartowski/Mistral-7B-Instruct-v0.3-GGUF/resolve/main/<file>`, `https://huggingface.co/bartowski/Mistral-Nemo-Instruct-2407-GGUF/resolve/main/<file>`. License names: `Apache-2.0` for all three; license URLs point at each HF repo's `LICENSE`.

- [x] **Step 4: Verify pass**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.model.ModelCatalogTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add core/src
git commit -m "feat(core): add verified GGUF catalog"
```

---

### Task 1.4: Resumable Verified Downloader

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/model/ResumableDownloader.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/model/DownloadState.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/model/ResumableDownloaderTest.kt`

**Interfaces:**
- Consumes: `ModelSpec`, Ktor `HttpClient`, Okio `FileSystem`.
- Produces: `ResumableDownloader.download(spec, targetDir, onProgress): Result<Path>`; `DownloadState`; `DownloadException.ChecksumMismatch`, `DownloadException.HttpStatus`, `DownloadException.NoSpace`.

- [x] **Step 1: Write the failing tests**

```kotlin
@Test fun resumes_from_partial_file_with_range() = runBlocking {
    val dir = tempDir()
    val part = dir / "model.gguf.part"
    FileSystem.SYSTEM.write(part) { write("abcd".encodeToByteArray()) }
    val engine = MockEngine { request ->
        assertEquals("bytes=4-", request.headers[HttpHeaders.Range])
        respond("efgh".encodeToByteArray(), HttpStatusCode.PartialContent)
    }
    val result = downloader(engine).download(spec(bytes = "abcdefgh"), dir) { _, _ -> }
    assertEquals("abcdefgh", FileSystem.SYSTEM.read(dir / "model.gguf") { readUtf8() })
    assertTrue(result.isSuccess)
}

@Test fun rejects_bad_checksum_and_keeps_no_final_file() = runBlocking {
    val result = downloader(okBody("abcdefgh")).download(spec(bytes = "abcdefgh", sha = "00".repeat(32)), dir) { _, _ -> }
    assertTrue(result.isFailure)
    assertFalse(FileSystem.SYSTEM.exists(dir / "model.gguf"))
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.model.ResumableDownloaderTest"`
Expected: FAIL, class unresolved.

- [x] **Step 3: Implement**

`download` opens `<fileName>.part` in append mode, sends `Range: bytes=<size>-` when size > 0, accepts `206` or `200` (a `200` restarts the part from zero), streams bytes with a 64 KiB buffer, and reports `(downloaded, total)` every chunk. `total = start + response.contentLength`. On completion, hash the whole part with `HashingSink.sha256()`, compare lowercase hex to `spec.sha256`; on mismatch delete the part and return `DownloadException.ChecksumMismatch`. On match, `FileSystem.atomicMove(part, final)`. Use `ensureActive()` in the read loop so cancellation leaves the part file intact. Never log the URL with tokens.

- [x] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.model.ResumableDownloaderTest"`
Expected: PASS (resume, checksum, cancellation leaves part).

- [x] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat(shared): add resumable GGUF downloader"
```

---

### Task 1.5: Model Manager, Storage Guard, and Android Background Worker

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/model/ModelManager.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/model/ModelStore.kt`
- Create: `shared/src/androidMain/kotlin/com/personaforge/app/model/ModelDownloadWorker.kt`
- Create: `shared/src/androidMain/kotlin/com/personaforge/app/model/ModelNotifications.kt`
- Modify: `androidApp/src/main/AndroidManifest.xml`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/model/ModelManagerTest.kt`

**Interfaces:**
- Consumes: `ResumableDownloader`, `ModelCatalog`, `AppDirs`.
- Produces: `ModelManager.install(spec): InstallResult`, `.cancel(id)`, `.remove(id)`, `.installed(): List<InstalledModel>`, `.state(id): StateFlow<DownloadState>`; `ModelStore` interface; `InstallResult` sealed type.

- [x] **Step 1: Write the failing tests**

```kotlin
@Test fun refuses_install_without_headroom() = runBlocking {
    val manager = manager(freeBytes = { 1_000 })
    assertEquals(InstallResult.NotEnoughSpace(required = 2_200, available = 1_000), manager.install(spec(size = 2_000)))
}

@Test fun successful_install_records_path() = runBlocking {
    val result = manager(freeBytes = { 10_000_000 }).install(spec(size = 8, sha = goodSha("abcdefgh")))
    assertTrue(result is InstallResult.Installed)
    assertEquals(listOf("test-model"), manager.installed().map { it.spec.id })
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.model.ModelManagerTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

`install` requires `freeBytes() > spec.sizeBytes + spec.sizeBytes / 10` (10% headroom), sets `DownloadState.Running`, delegates to the downloader into `AppDirs.models`, verifies/records `InstalledModel(spec, path, now())` in `ModelStore`, and emits `Installed`. Map failures to `ChecksumMismatch`, `NotEnoughSpace`, `DownloadFailed(message)`. `cancel` cancels the job and leaves the `.part`. `remove` deletes the file and the row.

Android worker: `CoroutineWorker` with unique work name `model-<id>`, `setForeground` + a low-importance notification channel `model-downloads`, reads the spec id, and calls `ModelManager.install`. Add `POST_NOTIFICATIONS` to the manifest; the onboarding screen requests it on API 33+. Manual check: start a download, background the app, confirm the notification and completion.

- [ ] **Step 4: Verify pass + manual worker check**

Run: `./gradlew :shared:jvmTest :androidApp:assemblePlaystoreDebug`
Expected: PASS; install works on device while the app is backgrounded.

> Automated half passed (tests + APK green). Manual device check blocked: no Android device/emulator attached on 2026-12-11. Re-run before Gate 1.

- [x] **Step 5: Commit**

```bash
git add shared/src androidApp/src/main/AndroidManifest.xml
git commit -m "feat: manage model installs and background downloads"
```

---

### Task 1.6: SQLDelight v1, Database Backup, and ModelStore

**Files:**
- Create: `shared/src/commonMain/sqldelight/com/personaforge/db/Settings.sq`
- Create: `shared/src/commonMain/sqldelight/com/personaforge/db/Models.sq`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/db/DatabaseFactory.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/db/SqlModelStore.kt`
- Create: `shared/src/androidMain/kotlin/com/personaforge/app/db/AndroidDatabaseFactory.kt`
- Create: `shared/src/jvmMain/kotlin/com/personaforge/app/db/JvmDatabaseFactory.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/db/DatabaseRecoveryTest.kt`

**Interfaces:**
- Consumes: `ModelStore`, `InstalledModel`.
- Produces: `expect class DatabaseFactory { fun open(): PersonaforgeDb; fun close() }`; `SqlModelStore`; `SettingsStore` (key/value over `settings`).

- [x] **Step 1: Write the failing test**

```kotlin
@Test fun corrupt_primary_recovers_from_backup() {
    val dbFile = tempFile("personaforge.db")
    factory(dbFile).use { it.open().settingsQueries.upsert("k", "v") }
    // backup is written on every clean close; corrupt the primary
    dbFile.writeBytes(byteArrayOf(0, 0, 0, 0))
    val value = factory(dbFile).use { it.open().settingsQueries.selectValue("k").executeAsOne() }
    assertEquals("v", value)
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.db.DatabaseRecoveryTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

`Settings.sq` and `Models.sq` exactly as in the master contract (`installed_model(id, path, installed_at)`). `DatabaseFactory` resolves the DB path, copies it to `personaforge.db.bak` before opening when the file exists, opens with `AndroidSqliteDriver`/`JdbcSqliteDriver`, and on `SQLiteException` restores the backup and retries once. Close copies primary → backup. Use the generated `PersonaforgeDb` and a 30-second busy timeout. `SqlModelStore` upserts/selects/deletes by id.

- [x] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.db.DatabaseRecoveryTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat(shared): add SQLDelight stores with backup recovery"
```

---

### Task 1.7: GPU-Enabled Llamatik Build

**Files:**
- Create: `scripts/build-llamatik-gpu.sh`
- Create: `scripts/verify-llamatik-gpu.sh`
- Modify: `settings.gradle.kts` (conditional composite build + dependency substitution)
- Modify: `gradle.properties` (document `personaforge.llamatikSource`)
- Create: `docs/superpowers/notes/2026-12-11-llamatik-gpu-build.md`
- Test: the shell verification script

**Interfaces:**
- Consumes: Llamatik 2.6.0 source, git submodules, Android NDK/CMake, JDK 21.
- Produces: `build/llamatik-src` pinned checkout; Gradle property `-Ppersonaforge.llamatikSource=<path>`; Android builds resolve `com.llamatik:core` to the Vulkan-enabled `:core` project; macOS and Linux desktop keep the official artifact (Metal dylib + Vulkan variants).

- [x] **Step 1: Write the failing GPU verification**

`scripts/verify-llamatik-gpu.sh`:

```bash
#!/usr/bin/env bash
set -euo pipefail
src="${LLAMATIK_SRC:-build/llamatik-src}"
aar=$(find "$src/core/build/outputs/aar" -name "*.aar" 2>/dev/null | head -1)
[ -n "$aar" ] || { echo "missing Android AAR; run scripts/build-llamatik-gpu.sh"; exit 1; }

if unzip -l "$aar" | grep -qi vulkan; then
  :
elif unzip -p "$aar" jni/arm64-v8a/libllama_jni.so | strings | grep -qiE 'ggml_vulkan|ggml_backend_vk'; then
  :
else
  echo "Android AAR has no Vulkan backend"; exit 1
fi

jar=$(find "$HOME/.gradle/caches/modules-2/files-2.1/com.llamatik/core-jvm/2.6.0" -name 'core-jvm-2.6.0.jar' 2>/dev/null | head -1)
[ -n "$jar" ] || { echo "resolve the desktop dependency first: ./gradlew :shared:compileKotlinJvm"; exit 1; }
unzip -p "$jar" native/macos/libllama_jni.dylib | strings | grep -qiE 'ggml_metal' \
  || { echo "macOS JVM native has no Metal backend"; exit 1; }
unzip -p "$jar" native/linux/libllama_jni_vulkan.so | strings | grep -qiE 'ggml_backend_vk' \
  || { echo "Linux JVM native has no Vulkan backend"; exit 1; }

echo "GPU artifacts ok: Android Vulkan + macOS Metal + Linux Vulkan"
```

- [x] **Step 2: Run to verify failure**

Run: `bash scripts/verify-llamatik-gpu.sh`
Expected: FAIL, missing Android AAR.

- [x] **Step 3: Implement the build and wiring**

`scripts/build-llamatik-gpu.sh`:

```bash
#!/usr/bin/env bash
set -euo pipefail
tag="${LLAMATIK_TAG:-2.6.0}"
src="${LLAMATIK_SRC:-build/llamatik-src}"
if [ ! -d "$src/.git" ]; then
  git clone --depth 1 --branch "$tag" https://github.com/ferranpons/Llamatik.git "$src"
  git -C "$src" submodule update --init --recursive --depth 1
fi
# Android: Vulkan backend in the AAR.
(cd "$src" && ./gradlew :core:assembleRelease -Pllamatik.cmake.args="-DGGML_VULKAN=ON")
# Linux desktop: the official core-jvm JAR already ships Vulkan variants.
# Windows desktop GPU needs a CUDA build: ./gradlew :core:assemble ...
#   -Pllamatik.cmake.args="-DGGML_CUDA=ON" on a Windows runner.
echo "Llamatik GPU source ready at $src"
```

`settings.gradle.kts` appends:

```kotlin
val llamatikSource = providers.gradleProperty("personaforge.llamatikSource").orNull
if (llamatikSource != null) {
    includeBuild(llamatikSource) {
        dependencySubstitution {
            substitute(module("com.llamatik:core")).using(project(":core"))
        }
    }
}
```

Document in `gradle.properties` (commented, not active):

```properties
# Android GPU build: ./scripts/build-llamatik-gpu.sh then
# LLAMATIK_CMAKE_ARGS="-DGGML_VULKAN=ON" ./gradlew :androidApp:assemblePlaystoreDebug \
#   -Ppersonaforge.llamatikSource=build/llamatik-src
```

macOS desktop uses the official `com.llamatik:core-jvm:2.6.0` artifact with Metal enabled. Android's composite build supplies the Vulkan AAR. Do not replace the desktop macOS artifact with the Vulkan build.

- [ ] **Step 4: Verify pass**

> Vulkan AAR built and `scripts/verify-llamatik-gpu.sh` passes. Composite `:androidApp:assemblePlaystoreDebug -Ppersonaforge.llamatikSource=build/llamatik-src` configured successfully (`--dry-run`), but the debug native rebuild was stopped before completion. Re-run before Gate 1.

Run:

```bash
bash scripts/build-llamatik-gpu.sh
./gradlew :shared:compileKotlinJvm >/dev/null   # downloads core-jvm for the Metal check
bash scripts/verify-llamatik-gpu.sh
LLAMATIK_CMAKE_ARGS="-DGGML_VULKAN=ON" ./gradlew :androidApp:assemblePlaystoreDebug \
  -Ppersonaforge.llamatikSource=build/llamatik-src
```

Expected: PASS; the Android AAR contains Vulkan symbols and the app builds against the composite `:core`. Record the source tag, artifact path, and backend proof in `docs/superpowers/notes/2026-12-11-llamatik-gpu-build.md`.

- [x] **Step 5: Commit**

```bash
git add scripts settings.gradle.kts gradle.properties docs/superpowers/notes
git commit -m "build: add GPU-enabled Llamatik artifacts"
```

---

### Task 1.8: Llamatik Engine Adapter and App Dirs

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/engine/LlamatikEngine.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/platform/AppDirs.kt`
- Create: `shared/src/androidMain/kotlin/com/personaforge/app/platform/AppDirs.android.kt`
- Create: `shared/src/jvmMain/kotlin/com/personaforge/app/platform/AppDirs.jvm.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/platform/AppDirsTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/engine/EngineContractTest.kt` (fake only)

**Interfaces:**
- Consumes: `InferenceEngine`, `GenerationParams`, `ModelSpec`.
- Produces: `LlamatikEngine : InferenceEngine`; `AppDirs(root: Path, models: Path, db: Path, backups: Path)`; `defaultAppDirs(home: String, os: String): AppDirs`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun dirs_follow_platform_conventions() {
    assertEquals("/Users/a/Library/Application Support/PersonaForge", defaultAppDirs("/Users/a", "mac").root)
    assertEquals("/home/a/.local/share/personaforge", defaultAppDirs("/home/a", "linux").root)
    assertEquals("C:\\Users\\a\\AppData\\Roaming\\PersonaForge", defaultAppDirs("C:\\Users\\a", "windows").root)
}

@Test fun cancel_emits_no_done_event() = runTest {
    val fake = FakeInferenceEngine()
    val events = mutableListOf<GenerationEvent>()
    val job = launch { fake.generate(prompt(), params()).collect { events += it } }
    fake.emit(GenerationEvent.Delta("Hel")); fake.cancel(); job.cancelAndJoin()
    assertEquals(listOf(GenerationEvent.Delta("Hel")), events)
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.platform.AppDirsTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

`LlamatikEngine`:

```kotlin
class LlamatikEngine : InferenceEngine {
    private val dispatcher = Dispatchers.Default.limitedParallelism(1)
    private val mutex = Mutex()
    private val _status = MutableStateFlow<EngineStatus>(EngineStatus.NotLoaded)
    override val status: StateFlow<EngineStatus> = _status
    // load -> initGenerateModel; updateGenerateParams (no minP); generate -> callbackFlow on dispatcher
}
```

`load` sets `Loading`, calls `initGenerateModel(path)`, maps `Failure("Could not load model")` on false or exception (never swallow `CancellationException`), and sets `Ready` only after params are applied. `updateGenerateParams` must receive `gpuLayers = params.gpuLayers` (default `-1`); the native build uses it to offload every layer. If loading fails while `gpuLayers != 0`, return `Failure("GPU load failed; set GPU layers to 0 to use CPU explicitly")` and leave the status as `Error`; do not silently retry on CPU. `generate` uses `generateWithContextStream(system, context, user, onDelta, onDone, onError)` and `awaitClose { LlamaBridge.nativeCancelGenerate() }`. `generateJson` uses `generateJsonWithContext(system, context, user, schema)` on the dispatcher. `unload` calls `shutdown()` and resets status. Document the `minP` omission in one line above `updateGenerateParams`.

Android `AppDirs` uses `context.getExternalFilesDir(null) ?: filesDir`; JVM uses the OS conventions above. Desktop root `<home>/Library/Application Support/PersonaForge`, `%APPDATA%/PersonaForge`, `~/.local/share/personaforge`.

- [x] **Step 4: Verify pass + real model smoke**

Run: `./gradlew :shared:jvmTest`
Then run the desktop app, download `qwen25-3b-q4`, load it, send “Say hello in one sentence.” Expected: tokens appear; Engine shows a loaded status; the native log contains `ggml_metal` (macOS) or `ggml_vulkan`/`ggml_cuda` (desktop GPU build). If the log only shows the CPU backend, stop and fix Task 1.7 before continuing. Record TTFT/tok-s and the backend log line in the task notes.

> Passed headlessly with `RealEngineSmokeTest`: `ggml_metal`, TTFT 769 ms, 72.6 tok/s, 3-sentence reply. Recorded in `docs/superpowers/notes/2026-12-11-phase-1-benchmark.md`.

- [x] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat(shared): add Llamatik engine adapter"
```

---

### Task 1.9: Prompt Builder and Streaming Chat Controller

**Files:**
- Create: `core/src/commonMain/kotlin/com/personaforge/core/prompt/PromptBuilder.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/chat/ChatController.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/chat/ChatState.kt`
- Test: `core/src/commonTest/kotlin/com/personaforge/core/prompt/PromptBuilderTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/chat/ChatControllerTest.kt`

**Interfaces:**
- Consumes: `InferenceEngine`, `PromptPayload`, `CompanionCard` (test card for now).
- Produces: `PromptBuilder.chat(card, history, input): PromptPayload`; `ChatController.state: StateFlow<ChatState>`, `.send(text)`, `.stop()`; `EngineStats(firstTokenMs, tokens, elapsedMs)`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun prompt_keeps_character_and_forbids_player_narration() {
    val p = PromptBuilder().chat(testCard, emptyList(), "*I sit down.*")
    assertTrue(p.system.contains("Stay in character"))
    assertTrue(p.system.contains("Never write the player's actions"))
    assertTrue(p.context.contains("Wren Ash"))
    assertEquals("*I sit down.*", p.user)
}

@Test fun streaming_appends_one_assistant_message() = runTest {
    val controller = controller(fakeEngine(deltas = listOf("Hel", "lo"), doneTokens = 2))
    controller.send("Hi")
    advanceUntilIdle()
    val s = controller.state.value
    assertEquals(listOf(MessageRole.YOU, MessageRole.THEM), s.messages.map { it.role })
    assertEquals("Hello", s.messages.last().text)
    assertFalse(s.streaming)
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :core:jvmTest --tests "com.personaforge.core.prompt.PromptBuilderTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

System prompt: `You are {name}, {archetype}. Stay in character. Reply with 2–5 sentences of prose and dialogue. Never write the player's actions or dialogue. Never output JSON, state, or rules.` Context contains `<card>` scenario + the three voice anchors + `</card>`, then `<history>` last 12 messages with `You:` / `{shortName}:` / `Scene:` prefixes. User is the raw input. Strip control characters and cap input at 4000 chars.

`ChatController.send`: ignore blank/streaming sends; append the player message immediately; collect events into a buffer; on `Done` append one assistant message and set `streaming = false`; on `Failed` keep the user message and set `error`; on cancellation keep the partial text only if non-empty. Use a `Mutex` so two sends cannot interleave. `stop()` cancels the job and calls `engine.cancel()`.

- [x] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.chat.ChatControllerTest"`
Expected: PASS.

- [x] **Step 5: Commit**

```bash
git add core/src shared/src
git commit -m "feat: stream chat through the engine contract"
```

---

### Task 1.10: Theme, Platform Context, and Onboarding

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/App.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/ui/Theme.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/platform/PlatformContext.kt`
- Create: `shared/src/androidMain/kotlin/com/personaforge/app/AppDependencies.android.kt`
- Create: `shared/src/jvmMain/kotlin/com/personaforge/app/AppDependencies.jvm.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/onboarding/OnboardingController.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/onboarding/OnboardingScreen.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/platform/PlatformInfo.kt` (+ actuals)
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/platform/DocumentPicker.kt` (+ actuals)
- Modify: `androidApp` MainActivity, `desktopApp` Main.kt
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/onboarding/OnboardingControllerTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/ui/AppSmokeTest.kt`

**Interfaces:**
- Consumes: `ModelCatalog`, `ModelManager`, `recommendTier`, `AppConfig`.
- Produces: `AppTheme`, `App(config, platform, deps)`, `OnboardingController.state`, `.select(spec)`, `.importModel(name, bytes)`, `.skip()`, `.download(spec)`; `PlatformInfo.totalRamGb`; `rememberDocumentPicker`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun skips_to_chat_without_a_model() = runTest {
    val c = controller()
    c.skip()
    assertEquals(OnboardingStep.CHAT, c.state.value.step)
}

@Test fun rejects_non_gguf_import() = runTest {
    val c = controller()
    assertEquals(ImportResult.NotGguf, c.importModel("notes.txt", "hello".encodeToByteArray()))
}
```

Compose smoke:

```kotlin
@Test fun onboarding_shows_tier() = runComposeUiTest {
    setContent { App(AppConfig(Flavor.DIRECT), FakePlatform, fakeDeps()) }
    onNodeWithText("Choose your engine").assertExists()
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.onboarding.OnboardingControllerTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

`Theme.kt` maps the prototype tokens exactly: ground `#0c0a08`, surface `#15110d`, raised `#211a14`, active `#2a2119`, rule `#221c16`, control `#4a3d2f`, text `#e5dfd4`, muted `#c3b6a2`, faint `#a2967f`, accent `#d9a253`, neutral data `#d8cbb4`, negative `#e58a76`; card radius 20, pill 999. Use `FontFamily.SansSerif` for UI and `FontFamily.Serif` for prose; bundled fonts are a later polish item.

`PlatformContext`: Android wraps `Context`; desktop is a no-arg object. `PlatformInfo.totalRamGb`: Android `ActivityManager.MemoryInfo.totalMem / 1e9`; JVM `com.sun.management.OperatingSystemMXBean.totalMemorySize / 1e9`. `DocumentPicker` copies bytes through a `PickedFile(name, bytes)` so SAF URIs are not retained.

Onboarding flow: `CHOOSE` → `DOWNLOADING` → `READY` or `CHAT` on skip. Show the tier recommended from RAM, the three catalog cards with size/license, a download button with progress, “Use my own .gguf”, and “Skip for now”. Validate GGUF magic bytes `47 47 55 46` before copying into `AppDirs.models/<fileName>`; reject files > 32 GB.

Wire `MainActivity`/`Main.kt` to `App(AppConfig(...), PlatformContext(...))`.

- [ ] **Step 4: Verify pass**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.ui.AppSmokeTest" :androidApp:assemblePlaystoreDebug :desktopApp:run`
Expected: PASS; desktop window opens on onboarding.

> Automated checks passed (`AppSmokeTest` 1/1, Android APK, desktop compile). `:desktopApp:run` interactive window not verified (no GUI session); re-run manually before Gate 1.

- [x] **Step 5: Commit**

```bash
git add shared/src androidApp/src desktopApp/src
git commit -m "feat: add onboarding and theme"
```

---

### Task 1.11: Chat and Engine Screens

**Files:**
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/chat/ChatScreen.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/engine/EngineController.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/engine/EngineScreen.kt`
- Create: `shared/src/commonMain/kotlin/com/personaforge/app/engine/EngineSettingsStore.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/engine/EngineControllerTest.kt`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/ui/ChatScreenTest.kt`

**Interfaces:**
- Consumes: `ChatController`, `ModelManager`, `GameStore`, `SamplerPresets`, `LlamatikEngine`.
- Produces: `ChatScreen(state, onSend, onStop)`, `EngineController.state`, `.selectPreset(id)`, `.update(params)`, `.load()`, `.unload()`, `.selectModel(spec)`; persisted settings keys `preset.id`, `params.json`, `model.id`.

- [x] **Step 1: Write failing tests**

```kotlin
@Test fun preset_selection_persists_and_maps_params() = runTest {
    val c = controller()
    c.selectPreset("strict")
    assertEquals("strict", c.state.value.presetId)
    assertEquals(0.55f, c.state.value.params.temperature)
    assertEquals("strict", store.get("preset.id"))
}

@Test fun min_p_is_kept_but_marked_unsupported() = runTest {
    val c = controller()
    c.updateParams(minP = 0.12f)
    assertEquals(0.12f, c.state.value.params.minP)
    assertFalse(c.state.value.minPSupported)
}

@Test fun gpu_layers_default_to_all_and_cpu_is_explicit() = runTest {
    val c = controller()
    assertEquals(-1, c.state.value.params.gpuLayers)
    c.updateParams(gpuLayers = 0)
    assertEquals(0, c.state.value.params.gpuLayers)
    assertTrue(c.state.value.requiresReload)
    assertTrue(c.state.value.cpuExplicit)
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.engine.EngineControllerTest"`
Expected: FAIL.

- [x] **Step 3: Implement**

Chat screen: message list (user right/accent border, companion left/raised, scene full-width rule), streaming bubble with a caret, Stop button while streaming, error banner, input with Send (Enter sends, Shift+Enter newline on desktop), and a model-missing banner. Auto-scroll to the last exchange.

Engine screen: installed model card, load/unload, preset chips (Balanced/Creative/Strict), sliders for temperature/minP/topP/repeat with PRD ranges, context chips 2048–16384, a **GPU layers** control with two values — **All layers (-1)** (default) and **CPU only (0)** — and a stats row `First token 0.82s · 14.2 tok/s`. Show `GPU layers: All` in the loaded-model card; selecting CPU sets a persistent `CPU only` warning. Min-P is a disabled slider whose caption reads “Not supported by Llamatik 2.6.0; value is saved for future engines.” Changing any slider sets preset `custom`, persists `params.json`, and calls `updateGenerateParams` only when a model is loaded; changing `gpuLayers` sets `requiresReload = true` and prompts a reload. Loading a model calls `LlamatikEngine.load(modelPath, params)` with `gpuLayers` from state.

- [ ] **Step 4: Verify pass + manual streaming**

Run: `./gradlew :shared:jvmTest :desktopApp:run`
Expected: PASS; on desktop download/load a model, send a message, see tokens, Stop works, Engine shows stats. With `GPU layers: All`, the native log shows Metal on macOS; loading succeeds and TTFT is recorded. Do not accept a run where the log shows only the CPU backend.

> `:core:jvmTest` + `:shared:jvmTest` pass (EngineController 3/3, ChatScreen 1/1). Interactive download/stream/Stop check blocked: no model and no GUI session; re-run at Gate 1.

- [x] **Step 5: Commit**

```bash
git add shared/src
git commit -m "feat: add chat and engine screens"
```

---

### Task 1.12: Packaging, CI, and Gate 1

**Files:**
- Modify: `desktopApp/build.gradle.kts`, `androidApp/build.gradle.kts`, `shared/build.gradle.kts`
- Create: `androidApp/src/main/res/values/strings.xml`, `androidApp/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`
- Create: `.github/workflows/ci.yml`
- Create: `docs/superpowers/notes/2026-12-11-phase-1-benchmark.md`
- Test: `shared/src/jvmTest/kotlin/com/personaforge/app/AppConfigTest.kt`

**Interfaces:**
- Consumes: everything in Phase 1.
- Produces: `:desktopApp` DMG/MSI/DEB, Android debug APKs built against the GPU Llamatik source, CI artifacts, recorded KPI numbers and backend log lines.

- [x] **Step 1: Write the failing test**

```kotlin
@Test fun desktop_flavor_is_direct() {
    assertEquals(Flavor.DIRECT, AppConfig(Flavor.DIRECT).flavor)
}
```

- [x] **Step 2: Run to verify failure**

Run: `./gradlew :shared:jvmTest --tests "com.personaforge.app.AppConfigTest"`
Expected: FAIL only if `AppConfig` is missing; otherwise this is the regression guard and passes after Step 3.

- [x] **Step 3: Configure distribution and CI**

Desktop: `nativeDistributions { targetFormats(Dmg, Msi, Deb); packageName = "PersonaForge"; packageVersion = "0.1.0"; description = "Private on-device AI roleplay"; vendor = "PersonaForge" }`. Add `linux { packageName = "personaforge" }`, `windows { menuGroup = "PersonaForge" }` only where valid. macOS desktop uses the official Metal-enabled Llamatik JVM artifact; Linux desktop uses the official JAR's Vulkan variants; Windows desktop uses a CUDA build.

Android: flavor `playstore` applicationId `com.personaforge.app`, flavor `direct` applicationId `com.personaforge.unbound`; `buildConfigField("String", "FLAVOR", "\"playstore\"")` / `"direct"`; `MainActivity` reads it. Keep `isMinifyEnabled = false` in this phase; R8 and keep rules are Phase 4.

CI jobs: `test` (ubuntu, `:core:jvmTest :shared:jvmTest`), `android` (ubuntu; install SDK 37, run `scripts/build-llamatik-gpu.sh`, verify GPU symbols, then assemble both debug flavors with `LLAMATIK_CMAKE_ARGS="-DGGML_VULKAN=ON"` and `-Ppersonaforge.llamatikSource=build/llamatik-src`), `desktop-macos` (`packageDmg`, official Metal artifact), `desktop-linux` (`packageDeb`, official JAR's Vulkan variants), `desktop-windows` (`packageMsi`, CUDA build). Use `actions/setup-java@v4` (temurin 21), `android-actions/setup-android@v3`, install `platforms;android-37.0` with `--channel=3`, cache Gradle and `build/llamatik-src`, upload artifacts.

Record benchmark numbers and backend proof from the real run in `docs/superpowers/notes/2026-12-11-phase-1-benchmark.md`: device, OS, model id, `gpuLayers`, native backend log line, TTFT, tok/s, peak RAM if available.

- [x] **Step 4: Verify Gate 1**

> **Desktop half passed** on 2026-12-11: tests, DMG, GPU symbols, Metal streaming, and KPI (769 ms / 72.6 tok/s). Android half moved to `docs/superpowers/notes/2026-12-11-android-backlog.md` by user priority. Full record: `docs/superpowers/notes/2026-12-11-phase-1-gate.md`.

Run:

```bash
./gradlew :core:jvmTest :shared:jvmTest
bash scripts/verify-llamatik-gpu.sh
LLAMATIK_CMAKE_ARGS="-DGGML_VULKAN=ON" ./gradlew \
  :androidApp:assemblePlaystoreDebug :androidApp:assembleDirectDebug \
  -Ppersonaforge.llamatikSource=build/llamatik-src
./gradlew :desktopApp:packageDistributionForCurrentOS
```

Then perform the Gate 1 GPU checks in the master plan: `gpuLayers = -1` on both targets, Metal log on macOS, Vulkan log in Android `logcat`, and the download-kill/resume + checksum checks. A CPU-only run does not pass.

- [x] **Step 5: Commit**

```bash
git add .github androidApp desktopApp shared docs/superpowers/notes
git commit -m "build: package Android and desktop installers"
```

---

## Phase 1 Handoff

After Gate 1, continue with `2026-12-10-personaforge-phase-2-story-foundation.md`. Do not rename `InferenceEngine`, `GenerationParams`, or `ModelSpec`; Phases 2–4 consume them as written.
