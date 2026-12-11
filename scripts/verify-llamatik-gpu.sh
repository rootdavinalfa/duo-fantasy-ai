#!/usr/bin/env bash
set -euo pipefail
src="${LLAMATIK_SRC:-build/llamatik-src}"
aar=$(find "$src/core/build/outputs/aar" -name "*.aar" 2>/dev/null | head -1 || true)
[ -n "$aar" ] || { echo "missing Android AAR; run scripts/build-llamatik-gpu.sh"; exit 1; }

if unzip -l "$aar" | grep -qi vulkan; then
  :
elif unzip -p "$aar" jni/arm64-v8a/libllama_jni.so | strings | grep -qiE 'ggml_vulkan|ggml_backend_vk'; then
  :
else
  echo "Android AAR has no Vulkan backend"; exit 1
fi

jar=$(find "$HOME/.gradle/caches/modules-2/files-2.1/com.llamatik/core-jvm/2.6.0" -name "core-jvm-2.6.0.jar" 2>/dev/null | head -1 || true)
[ -n "$jar" ] || { echo "resolve the desktop dependency first: ./gradlew :shared:compileKotlinJvm"; exit 1; }
unzip -p "$jar" native/macos/libllama_jni.dylib | strings | grep -qiE 'ggml_metal' \
  || { echo "macOS JVM native has no Metal backend"; exit 1; }
unzip -p "$jar" native/linux/libllama_jni_vulkan.so | strings | grep -qiE 'ggml_backend_vk' \
  || { echo "Linux JVM native has no Vulkan backend"; exit 1; }

echo "GPU artifacts ok: Android Vulkan + macOS Metal + Linux Vulkan"
