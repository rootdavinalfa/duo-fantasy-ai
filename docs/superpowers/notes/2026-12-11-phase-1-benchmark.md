# Phase 1 benchmark — 2026-12-11

Status: **Desktop gate passed locally.** Android checks are deferred to `2026-12-11-android-backlog.md` by user decision.

## Desktop run (headless engine smoke)

- Host: macOS Apple Silicon.
- Model: `qwen2.5-3b-instruct-q4_k_m.gguf`, 2,104,932,768 bytes, SHA-256 matched catalog.
- `gpuLayers = -1`, context 2048, maxTokens 64.
- Backend proof: 93 `ggml_metal` log lines (Metal kernels compiled and used, including `kernel_mul_mv_q4_K_f32`).
- Prompt: “Write three short sentences about a rainy city.”
- **TTFT 769 ms; 56 tokens in 771 ms; 72.6 tok/s** — meets `< 1.5 s` and `>= 12 tok/s`.
- Reply: “The raindrops cling to the wet cobblestones, creating a rhythmic patter on the pavement. Umbrellas flash like tiny pinwheels as pedestrians hurry to their destinations. The city's usual bustle is muted, replaced by the soft murmur of rain-soaked sidewalks.”
- A shorter “Say hello” run also streamed correctly (TTFT 315 ms, 2 tokens).

Command:

```bash
PERSONAFORGE_GGUF="$PWD/build/models/qwen2.5-3b-instruct-q4_k_m.gguf" \
  ./gradlew :shared:jvmTest --tests "com.personaforge.app.engine.RealEngineSmokeTest" --info
```

## Builds

- `:core:jvmTest :shared:jvmTest` — green (23 tests).
- `:androidApp:assemblePlaystoreDebug` / `assembleDirectDebug` — green (Android hardware checks deferred).
- `:desktopApp:packageDmg` — green: `desktopApp/build/compose/binaries/main/dmg/PersonaForge-1.0.0.dmg`.
- Llamatik Vulkan AAR built and verified; details in `2026-12-11-llamatik-gpu-build.md`.

## Deviations

- Compose 1.13.0 requires compileSdk 37.2.
- macOS `jpackage` rejects 0.x, so the installer is 1.0.0 while `versionName` remains 0.1.0.
- Llamatik Android Vulkan links API 28 stubs; `minSdk` stays 26.
