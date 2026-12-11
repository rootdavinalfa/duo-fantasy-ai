# Llamatik GPU build — 2026-12-11

Source: `https://github.com/ferranpons/Llamatik.git` at tag `v2.6.0` (the plan's `2.6.0` tag does not exist; tags are `v`-prefixed).

## Environment

- macOS Apple Silicon, Android NDK 29.0.14206865, CMake 3.22.1 from the Android SDK.
- Host packages used by the Vulkan build:
  - `spirv-headers` (Homebrew) for `SPIRV-HeadersConfig.cmake`.
  - Khronos `Vulkan-Headers` checkout at `build/vulkan-headers` for `vulkan/vulkan.hpp` (NDK 29 omits the C++ header; NDK 26's copy does not compile with Clang 21).
  - NDK `shader-tools/darwin-x86_64/glslc`.

## Build command

```bash
bash scripts/build-llamatik-gpu.sh
```

The script pins submodules, passes `-DGGML_VULKAN=ON`, `SPIRV-Headers_DIR`, `Vulkan_INCLUDE_DIR`, `Vulkan_GLSLC_EXECUTABLE`, and `-DANDROID_PLATFORM=android-28`. API 28 is required because `vkGetPhysicalDeviceFeatures2` is a Vulkan 1.1 symbol missing from the API 26 stub; the app's `minSdk` remains 26.

Artifact: `build/llamatik-src/core/build/outputs/aar/core-release.aar`. The AAR ships `jni/<abi>/libggml-vulkan.so`; `strings` finds `ggml_backend_vk_reg`. `scripts/verify-llamatik-gpu.sh` passes for Android Vulkan, macOS Metal, and Linux Vulkan.

## Desktop artifacts

Official `com.llamatik:core-jvm:2.6.0` jar:

- `native/macos/libllama_jni.dylib` contains `ggml_metal` symbols.
- `native/linux/libllama_jni_vulkan.so` contains `ggml_backend_vk` symbols.

## Status

Android AAR build and on-device `logcat` proof are recorded in the phase gate note. Until then, this note is build-configuration evidence, not Gate 1 evidence.
