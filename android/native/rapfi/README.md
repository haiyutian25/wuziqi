# Rapfi Android 共享库构建

`:data` 里的 `jniLibs/arm64-v8a/librapfi.so` 是**预编译产物**，Gradle 不参与编译，
只会随 APK 打包。改引擎 C++ 之后必须用本目录的配方重新构建并替换该文件。

## 固定版本

- 上游：<https://github.com/dotb1ue/rapfi>
- 提交：`1387d11312190ec66665d361ff07a7c70221b78a`（引擎版本 0.44.1，2026-10-23）
- 版权：Copyright (C) 2022 Rapfi developers，作者信息见上游 `AUTHORS` 文件
- 许可：GNU GPLv3，许可证全文见 <https://www.gnu.org/licenses/gpl-3.0.html>；分发 APK 时需同时提供对应源码与许可证。

感谢 Rapfi 开发者与 Gomocup 社区维护这套开源五子棋引擎。

## 依赖

- Android NDK `26.1.10909125`（clang 17）
- CMake ≥ 3.22、Ninja
- 目标 ABI 仅 `arm64-v8a`，编译要求 `armv8.2-a+dotprod`；更老的 64 位设备会因指令集不兼容而崩溃

## 构建步骤

```bash
git clone https://github.com/dotb1ue/rapfi.git
git -C rapfi checkout 1387d11312190ec66665d361ff07a7c70221b78a

export RAPFI_DIR=$PWD/rapfi
export ANDROID_NDK_HOME=/path/to/android-sdk/ndk/26.1.10909125

android/native/rapfi/build.sh
```

脚本会：

1. 如果 `Rapfi/command/gomocup.cpp` 里还没有 `rapfi_protocol_once`，先应用
   [`gomocup-protocol-entry.patch`](gomocup-protocol-entry.patch)；
2. 用 NDK 工具链以 `Release`（`-O3 -DNDEBUG`）和 `MULTI_THREADING` / `USE_NEON` /
   `USE_NEON_DOTPROD` 编译 `librapfi.so`；
3. strip 后覆盖 `android/data/src/main/jniLibs/arm64-v8a/librapfi.so`。

之后正常 `./gradlew :app:assembleDebug` 即可把新库打进 APK。

## 文件说明

- `jni.cpp`：把 Rapfi 的 `std::cin` / `std::cout` 换成内存流，导出
  `Java_com_jasmine_data_engine_RapfiNative_*` 五个入口；`BOARD` 命令后等待搜索结束再返回，
  让 Kotlin 侧一次调用就能拿到最终落子。
- `gomocup-protocol-entry.patch`：在 `gomocup.cpp` 末尾导出 `rapfi_protocol_once()`，
  复用 Rapfi 自己的 Gomocup 协议循环，避免复制命令解析逻辑。
- `CMakeLists.txt`：只链接引擎核心需要的源文件；与上游官方 CMake 的差异是不构建可执行文件、
  不引入 zip/数据库打包模块。搜索、NNUE、开局与多线程代码均完整编入。

## 权重与配置

`data/src/main/assets/engine/` 下的 `config.toml`、`model210901.bin`、
`mix9svqfreestyle_bsmix.bin.lz4` 与 `.so` 分开管理，替换模型时只需更新 assets 并递增
`RapfiEngine.ASSETS_VERSION`，不必重编引擎。
