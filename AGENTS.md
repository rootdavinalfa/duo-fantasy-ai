# AGENTS.md — PersonaForge

This file is the operating guide for coding agents in this repository. Read it before editing code or plan files.

## What this repository is

- **Product:** PersonaForge, a private offline AI roleplay RPG for Android and Desktop, built with Kotlin Multiplatform, Compose Multiplatform, and Llamatik (llama.cpp).
- **Spec:** `PRD.md` v1.3 is the product source of truth.
- **Prototype:** `index.html`, `styles.css`, `app.js`, `data.js` are a working browser prototype. They are the behavioral and visual reference, not production code. Do not rewrite or delete them unless explicitly asked.
- **Plans:** `docs/superpowers/plans/2026-12-10-personaforge-master.md` plus four phase plans. The master holds the architecture, frozen contracts, global constraints, and gates. Execute phases in order.

## Read order before coding

1. `AGENTS.md` (this file)
2. `PRD.md`
3. `docs/superpowers/plans/2026-12-10-personaforge-master.md`
4. The current phase plan

If a plan conflicts with the PRD, stop and resolve it in the plan before writing code.

## Current state

- The browser prototype is complete for its defined scope.
- The KMP application has not been scaffolded yet. Phase 1 starts at Task 1.1.
- The plans are written on 2026-12-10. The date changing does not invalidate them; re-verify pinned versions when a task says so.

## Plan execution rules

- Work one task at a time, in order. Each task is a self-contained TDD cycle.
- Every step is a checkbox (`- [ ]`). **After a step passes, change its checkbox to `- [x]` in the same plan file and include that edit in the same commit.** This is how task and subtask progress stays truthful.
- The per-task commit examples list only code paths as shorthand. Stage the phase plan file too, so the ticked boxes and the code land together.
- Never check a step without running the verification command in that step (or the manual check it names). If a command cannot run, leave the box unchecked and write why in the phase gate note.
- If the code reveals a wrong decision, edit the plan first (task, interface, or constraint), then change the code. Keep the plan and reality identical.
- One commit per task, with the plan-file checkbox updates included. Do not bundle multiple tasks into one commit.
- Do not start the next phase until the previous phase gate passes. Record gate results in `docs/superpowers/notes/`.
- A task is not done because code compiles; it is done when its named test or gate check passes.

## Environment and build commands

Gradle runs on JDK 17; the desktop target uses a JDK 21 toolchain, provisioned by the foojay resolver.

```bash
export JAVA_HOME=/Library/Java/JavaVirtualMachines/amazon-corretto-17.jdk/Contents/Home

# Android SDK 37 is required by Llamatik 2.6.0's AAR and is only on the canary channel.
"$HOME/Library/Android/sdk/cmdline-tools/latest/bin/sdkmanager" --channel=3 \
  "platforms;android-37.0" "build-tools;37.0.0"

./gradlew :core:jvmTest
./gradlew :shared:jvmTest

# GPU artifacts: Android Vulkan (and Linux/Windows desktop GPU when applicable)
bash scripts/build-llamatik-gpu.sh
LLAMATIK_CMAKE_ARGS="-DGGML_VULKAN=ON" ./gradlew \
  :androidApp:assemblePlaystoreDebug :androidApp:assembleDirectDebug \
  -Ppersonaforge.llamatikSource=build/llamatik-src
./gradlew :desktopApp:run
./gradlew :desktopApp:packageDistributionForCurrentOS
```

`local.properties` holds `sdk.dir` and is gitignored. macOS desktop uses the official Llamatik artifact with Metal enabled. Linux desktop uses the official JAR's Vulkan variants. Android uses the source-built Vulkan AAR through the composite property above. Windows needs a source CUDA build for GPU; otherwise it runs CPU explicitly. The browser prototype still runs with:

```bash
python3 -m http.server 8000   # http://localhost:8000
```

## Module layout and dependency rules

```text
:core        pure Kotlin domain: models, rules, directors, prompt, validation
:shared      KMP library: Compose UI, SQLDelight, Llamatik adapter, downloads, billing, license
:androidApp  com.android.application only; thin MainActivity + flavors
:desktopApp  kotlin("jvm") + Compose Desktop; thin main
scripts/                     GPU Llamatik build/verify scripts
tools/license-issuer  JVM-only, never shipped
```

- Direction: `:androidApp` and `:desktopApp` → `:shared` → `:core`.
- AGP 9 forbids `com.android.application` in a KMP module. Do not merge the app and shared modules.
- `:core` and `:shared` use `com.android.kotlin.multiplatform.library`; configure Android inside `kotlin { android { ... } }`, not a top-level `android {}`.
- `:core` must not depend on Compose, SQLDelight, Ktor, Llamatik, or Android APIs.
- Add dependencies only through `gradle/libs.versions.toml`. Do not introduce a library the plan does not name without updating the plan first.

## Code conventions

- Kotlin, 4-space indent, explicit types on public APIs. Follow the surrounding file.
- Package roots: `com.personaforge.core.*`, `com.personaforge.app.*`, `com.personaforge.android`, `com.personaforge.desktop`.
- Frozen contract names (do not rename without updating every plan, caller, and test): `InferenceEngine`, `GenerationParams`, `ModelSpec`, `PromptPayload`, `GameStore`, `StoryState`, `Storyboard`, `ChatMessage`, `TurnResult`, `EntitlementProvider`, `TierRules`, `ProFeature`.
- The LLM writes prose and storyboard JSON only. Kotlin owns checks, rewards, meters, gating, completion, and persistence. Never parse game state out of narration.
- All `LlamaBridge` calls run on one confined dispatcher (`Dispatchers.Default.limitedParallelism(1)`) behind a mutex. One generation at a time.
- All state-changing story writes go through one `GameStore.saveTurn` transaction, including the sheet. A crash must leave the previous turn intact, never a half-turn.
- Imported cards, storyboards, catalogs, and saves are untrusted input. Enforce size caps and schema validation at the boundary.
- Use `@Serializable` models and versioned SQLDelight migrations. Never rewrite an applied migration; add a new one.
- Comments explain why, not what. Do not add a comment that restates the code.

## Product constraints that must not drift

- Playstore flavor: SFW built-in companions, locked safety filter, report action, 13+ gate, RevenueCat billing.
- Direct flavor: 18+ gate, mature companions, external catalog, offline Ed25519 lifetime license.
- Direct-only companion content must live only in direct app assets/resources, never in `:shared`, so it cannot leak into the Play APK.
- Reports store a hash/category/version/model id only. Never message text, names, or user identifiers.
- No analytics, telemetry, cloud chat, or account system.
- GPU offload is the default (`gpuLayers = -1`). A CPU-only run is an explicit, visible user choice, never the default and never a silent fallback.
- Refund/expiry relocks Pro features but never deletes stories, companions, or the character.
- Never commit keystores, RevenueCat keys, model checksums' private sources, or the license private key. The license private key stays at `$HOME/.personaforge/license-private.pem`; CI secrets stay in GitHub Secrets.

## Known limitations and risks

- **`min_p`:** Llamatik 2.6.0 does not expose it. Keep the value persisted, disable the slider, and state the reason. Do not emulate it with top-p.
- **GPU:** required. macOS desktop Metal is enabled in the official 2.6.0 artifact; Linux desktop's official JAR ships Vulkan variants; Android must use the source-built Vulkan AAR (`scripts/build-llamatik-gpu.sh` plus the composite property); Windows needs `-DGGML_CUDA=ON` source build for GPU. `gpuLayers` defaults to `-1`; verify `ggml_metal`/`ggml_vulkan` in the native logs. Do not ship or gate on a silent CPU fallback.
- **compileSdk 37:** required by the Llamatik AAR and only available on the SDK canary channel. A fresh clone must install it before the Android build.
- **Desktop gamepad and iOS** are out of scope for these plans. Android controller keys and desktop keyboard are supported.
- **Model licenses:** every catalog entry must carry a license name and HTTPS URL. Do not add a model without both.
- **SQLDelight:** 2.4.1 was verified against Kotlin 2.4.21 in a minimal build. Re-verify after any Kotlin or SQLDelight upgrade.
- **Safety filter:** local keyword/regex heuristic, not a classifier. Do not describe it as comprehensive moderation.

## When a phase is complete

1. Run the phase gate checklist in the master plan.
2. Write the result, device/model, TTFT/tok-s, and any deviations to `docs/superpowers/notes/YYYY-MM-DD-phase-N-gate.md`.
3. Update the master phase table only if a phase's scope or status changed; do not silently spread new work into later phases.
4. Leave the plan checkboxes as the audit trail. Do not delete completed tasks.
5. Merge the finished phase branch into `main` with a merge commit (`git merge --no-ff`), then run the phase tests on the merged tree.
6. Remove the finished phase worktree and its branch, and create a fresh worktree for the next phase. Never carry one phase's worktree into the next phase.
