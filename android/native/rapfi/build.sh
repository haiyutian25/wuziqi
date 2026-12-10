#!/usr/bin/env bash
# 构建 Rapfi 的 Android 共享库，产物直接写入 :data 的 jniLibs。
#
# 需要：
#   RAPFI_DIR            Rapfi 源码仓库根目录（内部有 Rapfi/ 子目录）
#   ANDROID_NDK_HOME     NDK 根目录（本项目验证过 26.1.10909125）
#   cmake / ninja        可执行文件，或通过 CMAKE / NINJA 环境变量指定
set -euo pipefail

ROOT=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
ANDROID_ROOT=$(cd "$ROOT/../.." && pwd)
OUT_DIR=${OUT_DIR:-$ANDROID_ROOT/data/src/main/jniLibs/arm64-v8a}
BUILD_DIR=${BUILD_DIR:-$ROOT/build}
ABI=${ABI:-arm64-v8a}
API=${API:-26}

: "${RAPFI_DIR:?请设置 RAPFI_DIR 指向 Rapfi 仓库根目录}"
: "${ANDROID_NDK_HOME:?请设置 ANDROID_NDK_HOME 指向 NDK 根目录}"

CMAKE=${CMAKE:-cmake}
NINJA=${NINJA:-ninja}

case "${OSTYPE:-}" in
    msys* | cygwin*) HOST_TAG=windows-x86_64 ;;
    darwin*) HOST_TAG=darwin-x86_64 ;;
    *) HOST_TAG=linux-x86_64 ;;
esac
STRIP="$ANDROID_NDK_HOME/toolchains/llvm/prebuilt/$HOST_TAG/bin/llvm-strip"

if ! grep -q "rapfi_protocol_once" "$RAPFI_DIR/Rapfi/command/gomocup.cpp"; then
    echo "applying gomocup-protocol-entry.patch"
    git -C "$RAPFI_DIR" apply "$ROOT/gomocup-protocol-entry.patch"
fi

"$CMAKE" -S "$ROOT" -B "$BUILD_DIR" -G Ninja \
    -DCMAKE_MAKE_PROGRAM="$NINJA" \
    -DCMAKE_TOOLCHAIN_FILE="$ANDROID_NDK_HOME/build/cmake/android.toolchain.cmake" \
    -DANDROID_ABI="$ABI" \
    -DANDROID_PLATFORM="android-$API" \
    -DCMAKE_BUILD_TYPE=Release \
    -DRAPFI_DIR="$RAPFI_DIR"

"$CMAKE" --build "$BUILD_DIR" -j "${JOBS:-2}"

mkdir -p "$OUT_DIR"
cp "$BUILD_DIR/librapfi.so" "$OUT_DIR/librapfi.so"
"$STRIP" --strip-all "$OUT_DIR/librapfi.so"
echo "已生成 $OUT_DIR/librapfi.so"
