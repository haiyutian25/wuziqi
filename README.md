# 茉莉五子棋（Jasmine Gomoku）

Android 原生五子棋应用，包名 `com.lhzkml.wuziqi`。

棋盘采用木色底、坐标、星位、黑白子手数与最后一手高亮，五连时显示胜利连线。

## 目录结构

```
android/                 Android 工程（Gradle 多模块，AGP + Kotlin + Compose）
├── app/                 组合根：Application、Activity、导航、AppViewModel
├── domain/              纯 Kotlin：模型、Repository 接口、UseCase
├── data/                Repository 实现、Room、DataStore、OkHttp、更新下载
├── feature/home/        棋盘页（落子/悔棋/重开/判胜）与设置页
├── core/*               common / network / database / datastore / designsystem / ui / logger / workmanager / testing
├── build-logic/         约定插件与架构校验
├── native/rapfi/        Rapfi 引擎的 JNI 桥接与 NDK 构建配方
├── architecture/        公开 API 与依赖快照
└── docs-test/           公开契约示例的编译校验
```

模块职责与架构约束见 [`android/README.md`](android/README.md) 与 `android/docs/`。

## 构建 / 测试

需要 JDK 21 与 Android SDK 37；Gradle 版本由 Wrapper 固定。

```bash
cd android
./gradlew :app:assembleDebug     # 打调试包
./gradlew prCheck                # 编译 + 单测 + lint + 架构校验
./gradlew nightlyCheck
```

## 版本与发布

版本号只在 `android/gradle/libs.versions.toml` 的 `appVersionName` / `appVersionCode` 维护。
推 `v*.*.*` 标签或手动触发 `.github/workflows/release.yml` 会构建并发布 APK。

发布签名由仓库 Secrets 提供：`RELEASE_KEYSTORE_BASE64`、`RELEASE_KEYSTORE_PASSWORD`、
`RELEASE_KEY_ALIAS`、`RELEASE_KEY_PASSWORD`；缺少任意一项时工作流会直接失败。

## 当前边界

- 棋盘固定 15 路，自由规则；落子、悔棋、重开、五连判胜与胜利连线已实现。
- 启动先进入主界面：选择对手（简单/普通/困难/大师四档 AI，或本地双人）与执黑/执白，
  再点「开始对局」进入棋盘。黑棋先行，执白时由引擎先落子；对局中可退回主界面重选。
- 人机对战由 Rapfi 原生引擎驱动：思考中棋盘禁点、人机模式悔棋一次退两手；
  引擎报错只提示，不会自动切换对局模式。
- 目前只打包 `arm64-v8a` 的 `librapfi.so`，32 位或 x86 设备无法安装；禁手/交换等赛制规则仍未实现。
- 设置页保留主题、语言、检查更新与关于。

## 第三方组件、版权与致谢

### Rapfi

本应用的人机对战由开源的 [Rapfi](https://github.com/dotb1ue/rapfi) 引擎驱动，谨向 Rapfi 开发者与
Gomocup 社区致谢。

- 来源：<https://github.com/dotb1ue/rapfi>
- 版本：0.44.1（上游提交 `1387d11312190ec66665d361ff07a7c70221b78a`）
- 版权：Copyright (C) 2022 Rapfi developers，作者信息见上游 `AUTHORS` 文件
- 许可：GNU General Public License v3.0，许可证全文见
  <https://www.gnu.org/licenses/gpl-3.0.html>
- 修改说明：本应用未改动 Rapfi 的搜索与评估算法，仅在 `command/gomocup.cpp` 末尾导出
  `rapfi_protocol_once()` 供 JNI 调用，并添加内存流桥接；补丁与桥接源码见
  [`android/native/rapfi/`](android/native/rapfi/README.md)。
- 源码获取：上游仓库对应提交加上上述补丁，即本应用所分发引擎的完整对应源码；分发 APK 时须
  一并提供源码与 GPLv3 许可证。

接入决策见 [`android/docs/adr/0012-rapfi-engine.md`](android/docs/adr/0012-rapfi-engine.md)。

