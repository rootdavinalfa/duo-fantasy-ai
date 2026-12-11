# Phase 1 benchmark — 2026-12-11

Status: **incomplete; Gate 1 not passed.** Local unit/build checks are green; real-device GPU and KPI checks are pending.

## Host

- macOS (Apple Silicon), Gradle 9.8.2 on JDK 17, desktop toolchain JDK 21.
- Compose Multiplatform 1.13.0 requires compileSdk 37.1+; project compiles against Android 37.2.

## Builds

- `./gradlew :core:jvmTest :shared:jvmTest` — green (8+ tests, see per-task logs).
- `:androidApp:assemblePlaystoreDebug` and `:androidApp:assembleDirectDebug` — green.
- `:desktopApp:packageDmg` — green: `desktopApp/build/compose/binaries/main/dmg/PersonaForge-1.0.0.dmg`.
  - macOS `jpackage` rejects a 0.x major version, so the installer is 1.0.0 while `versionName` stays 0.1.0.
- Llamatik GPU source build:
  - `v2.6.0` checkout with `llama.cpp`/`whisper.cpp`/`stable-diffusion.cpp` submodules.
  - Vulkan configure needs `SPIRV-Headers`, `Vulkan-Headers` (for `vulkan.hpp`), NDK `glslc`, and NDK API 28+ (Vulkan 1.1 symbols). The build script passes all four.
  - Android AAR result: pending/see `scripts/verify-llamatik-gpu.sh` output.

## Gate 1 GPU evidence

Not recorded yet. No Android device or emulator was attached, so `logcat` backend lines, TTFT, tok/s, and the download-kill resume test on hardware remain open. Desktop Metal log line also not captured. A CPU-only run is not accepted as a pass.

## Deviations

- Compose 1.13.0 forced compileSdk 37.2 instead of the plan's 37.
- Llamatik's Android Vulkan build links against Android API 28 stubs; app `minSdk` stays 26, so Vulkan 1.1 hardware is the supported GPU path.
