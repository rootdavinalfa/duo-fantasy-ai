#!/usr/bin/env bash
set -euo pipefail
tag="${LLAMATIK_TAG:-v2.6.0}"
src="${LLAMATIK_SRC:-build/llamatik-src}"
if [ ! -d "$src/.git" ]; then
  git clone --depth 1 --branch "$tag" https://github.com/ferranpons/Llamatik.git "$src"
  git -C "$src" submodule update --init --recursive --depth 1
fi
# Android: Vulkan backend in the AAR.
spirv_dir="$(brew --prefix spirv-headers 2>/dev/null || true)/share/cmake/SPIRV-Headers"
if [ ! -d "$spirv_dir" ]; then
  spirv_dir=$(find /usr/share/cmake /usr/lib/cmake -maxdepth 3 -type d -name SPIRV-Headers 2>/dev/null | head -1 || true)
fi
if [ ! -d build/vulkan-headers/include ]; then
  git clone --depth 1 https://github.com/KhronosGroup/Vulkan-Headers.git build/vulkan-headers
fi
cmake_args="-DGGML_VULKAN=ON -DANDROID_PLATFORM=android-28"
if [ -d "$spirv_dir" ]; then
  cmake_args="$cmake_args -DSPIRV-Headers_DIR=$spirv_dir"
fi
glslc=$(find "${ANDROID_HOME:-$HOME/Library/Android/sdk}/ndk" -name glslc 2>/dev/null | head -1 || true)
if [ -n "$glslc" ]; then
  cmake_args="$cmake_args -DVulkan_GLSLC_EXECUTABLE=$glslc"
fi
vulkan_inc=$(find "${ANDROID_HOME:-$HOME/Library/Android/sdk}/ndk" -path '*sources/third_party/vulkan/src/include' -type d 2>/dev/null | head -1 || true)
if [ -d build/vulkan-headers/include ]; then
  vulkan_inc="$(pwd)/build/vulkan-headers/include"
fi
if [ -n "$vulkan_inc" ]; then
  cmake_args="$cmake_args -DVulkan_INCLUDE_DIR=$vulkan_inc"
fi
(cd "$src" && ./gradlew :core:assembleRelease -Pllamatik.cmake.args="$cmake_args")
# Linux desktop: the official core-jvm JAR already ships Vulkan variants.
# Windows desktop GPU needs a CUDA build: ./gradlew :core:assemble ...
#   -Pllamatik.cmake.args="-DGGML_CUDA=ON" on a Windows runner.
echo "Llamatik GPU source ready at $src"
