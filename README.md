# Eta × 阳家修改版 3.3 —— 精选功能移植（Eta 3.4.4）

> 将《阳家修改版 3.3.0》中的精选功能按 **官方 Eta 3.4.4** 的架构重新移植；本轮最新成果是第 06 层「功能自检」页。

本仓库提供可构建的完整源码树（官方 Eta 3.4.4 + 已移植部分）、移植记录、差异补丁与 API 27 真机验收证据。

| 项目 | 值 |
| --- | --- |
| 基线 | 官方 Eta 3.4.4（`io.github.mangi.eta`，minSdk 27，targetSdk/compileSdk 37，Room schema 26） |
| 许可 | GPL-3.0（继承自 Eta，见 [LICENSE](LICENSE)） |
| 本次完成 | Yang 第 06 层「功能自检」：实现 → 主机测试 → Debug 构建 → API 27 真机验收 → 记录归档（2026-12-30） |
| 源码锁 | 1,162 个受控文件，清单 SHA-256 `4910ADBC238E01278E6F0C0527D2F27C230FF86418EDAC4ABE59B3847D457A47` |

## 最新成果：功能自检（第 06 层）

入口：**设置 → 关于 → 功能自检**。页面采用 COUI / MIUIX 双风格实现，可手动「重新检测」，权限类条目点击可跳转系统设置（Root 条目跳转「系统增强」）。

整页共 **20 项检查**，分为 3 组：

- **① 权限与环境（7 项）**：悬浮窗权限、通知权限、通知使用权、无障碍服务、后台运行、使用情况访问、Root 权限。
- **② 数据与存储（4 项）**：数据库（结构版本与预期 26 对齐，并显示会话/消息数）、崩溃留证、记忆自动精简（`MEMORY.md` 热区与冷区大小）、共享文件夹。
- **③ 已内置功能（9 项，本包确认存在）**：工具串行锁、界面重连文本去重、上下文压缩、记忆冷热分区、草稿落盘、崩溃留证、文本库按需读取、损坏记录容错、多会话并发。

实现要点：

- 自检模型/规则为纯逻辑，可做主机单测：[FeatureSelfCheckUiState.kt](source/app/src/main/kotlin/io/github/mangi/eta/ui/model/FeatureSelfCheckUiState.kt)
- 采集器按 Eta 3.4.4 现有接口收集权限、数据库、崩溃记录、记忆与共享目录状态：[FeatureSelfCheckCollector.kt](source/app/src/main/kotlin/io/github/mangi/eta/ui/screens/selfcheck/FeatureSelfCheckCollector.kt)
- 双风格页面：[FeatureSelfCheckScreen.kt](source/app/src/main/kotlin/io/github/mangi/eta/ui/screens/selfcheck/FeatureSelfCheckScreen.kt)
- 接入 `AppRoute.FeatureSelfCheck`、路由标题、设置页入口与简体中文 / 繁体中文 / 英文三语字符串。

兼容边界：未移植旧「悬浮胶囊最近会话列表」；原版自检页中自动备份、用量统计、虚拟屏等阳家专属条目在 3.4.4 没有对应实现，因此未列入。Room schema 仍为 26，`applicationId` / `minSdk` / `targetSdk` / `versionCode` 均未改动。

## 移植内容总览

以下为针对 Eta 3.4.4 已完成的「子集移植」（完整理由见 [YANG_PORT_ETA_3.4.4.md](docs/YANG_PORT_ETA_3.4.4.md)）：

| 层 | Eta 3.4.4 上的实现 |
| --- | --- |
| 04、08 | 崩溃记录子集：`CrashRecorder` 捕获未处理异常，隐私安全落盘，最多 10 份、保留 7 天。 |
| 05 | 运行时重连回放（不重复显示已渲染的增量文本）与修改型工具全局串行（`AgentToolGate`）。 |
| **06** | **功能自检子集**（本仓库最新成果，见上）。 |
| 09、27–29 | 记忆自动精简开关，以及 `MEMORY.md` 冷热分区（超过 48 KB 时旧段落移入私有 `MEMORY-ARCHIVE.md`，检索仍可命中）。 |
| 17、19 | 文本库只读元数据解析；损坏会话记录降级为可诊断空视图且不覆盖原数据。 |
| 22–23 | 会话草稿落盘：按会话保存输入草稿，切换会话、重启与备份恢复后可还原。 |
| 26 | 中断工具恢复容忍损坏的 `toolCallsJson`，合法项仍标记为 `TOOL_INTERRUPTED`。 |
| 30 | 折叠态运行时胶囊长按打开 Eta，展开态提供「Open Eta」动作。 |

其余阳家层（虚拟屏、自动化、自动备份、诊断包、vivo 蓝心接管等）未整体导入；原因与后续条件逐层记录在移植文档的「兼容性处置」表中。

## 验证结果（2026-12-30）

| 项目 | 结果 |
| --- | --- |
| 定向主机测试 | **13/13 通过**：`FeatureSelfCheckUiStateTest` 7、`AppRouteSerializationTest` 2、`LocaleResourcesTest` 2、`UiStyleThemeAndScreensTest` 2 |
| 集成契约测试 | **4/4 通过** |
| Debug 构建 | `:app:assembleDebug` 成功；APK 35,492,990 字节，SHA-256 `1B89A3DE79821E869FB8E384D3E54D993BA6B7EDD78290E4AE34B9EC81C1898B` |
| APK 信息 | `io.github.mangi.eta`，minSdk 27 / targetSdk 37，`3.4.4-debug`（versionCode `2026111302`），dex 含 `FeatureSelfCheckScreenKt` |
| 源码锁 | 1,162 个文件校验通过，清单 SHA-256 `4910ADBC238E01278E6F0C0527D2F27C230FF86418EDAC4ABE59B3847D457A47` |
| API 27 真机验收 | Meizu Note 8（Android 8.1）覆盖安装并保留数据；页面显示 20 项、2 项待处理（无障碍服务、后台运行）；数据库 v26 / 13 会话 / 1,135 消息、2 份崩溃记录、`MEMORY.md` 5.6 KB；刷新、跳转系统无障碍设置、返回设置页均正常；logcat 无 Eta FATAL |

说明：完整 Debug 单测本轮未重跑；2026-12-22 的 2 GiB 全量基线仍为 2,175 项（2,093 通过、26 失败、56 跳过），汇总见 [baseline-full-suite-20261222/summary.md](docs/baseline-full-suite-20261222/summary.md)。

验收证据见 [evidence/selfcheck-20261230/](evidence/selfcheck-20261230/)（设备序列号已脱敏为 `<redacted-device-serial>`）。

## 仓库结构

```text
README.md / README_EN.md     项目介绍（中文 / 英文）
CREDITS.md                   来源、引用与致谢
LICENSE                      GPL-3.0（继承自 Eta）
source/                      完整源码树（官方 Eta 3.4.4 + 已移植改动，1,162 个文件）
docs/                        移植记录、验收状态、剩余问题、集成清单、源码锁
docs/patches/                官方 3.4.4 → 本仓库源码的差异补丁与应用说明
docs/baseline-full-suite-20261222/  2026-12-22 全量单测基线汇总
evidence/selfcheck-20261230/ 功能自检的测试日志、构建日志、设备 JSON、UI XML、logcat
evidence/verification/       源码锁 / 集成校验脚本
```

## 构建

需要 JDK 25 与 Android SDK（compileSdk 37，NDK `30.0.16248370`）。在 `source/` 目录下：

```bash
./gradlew :app:assembleDebug
# 定向回归（Windows 主机需要 robolectric-local.init.gradle，见 evidence/verification/）
./gradlew -I ../evidence/verification/robolectric-local.init.gradle :app:testDebugUnitTest \
  --tests '*FeatureSelfCheckUiStateTest' --tests '*AppRouteSerializationTest' \
  --tests '*LocaleResourcesTest' --tests '*UiStyleThemeAndScreensTest'
```

也可以把 [eta-3.4.4-yang-port.patch](docs/patches/eta-3.4.4-yang-port.patch) 应用到官方 3.4.4 源码，详见 [docs/patches/README.md](docs/patches/README.md)。

## 引用与来源

- **官方 Eta** — <https://github.com/Mangi-11/Eta>，作者 蛮吉（Mangi-11），版本 3.4.4，GPL-3.0。本仓库 `source/` 为其衍生作品，保留原 `LICENSE` 与上游 README。
- **阳家修改版 3.3.0 补丁包** — 31 层增量补丁与功能提交，由「阳家」制作；该补丁包基于 Eta PR #142 功能集（原始功能基于 3.2.0 提交 `d840f06` 开发，适配到 3.3.0 提交 `9de3a3f`），参考 <https://github.com/Mangi-11/Eta/pull/142>。本仓库不直接重放这些旧补丁，而是按 3.4.4 架构重写选定行为。
- **会话来源** — DeepSeek Harness 会话 `session-79f8e294-60d5-4e9f-adc2-b6c73ab8daf8`（续接 `session-2d66e2c9-8058-4b98-bfe0-1dfd3628a6c2`），记录了第 06 层的实现、测试、构建与验收过程。
- 上游 README 致谢的参考项目：Pi Coding Agent、OmniBot、libxposed API、COUI-Kit、Miuix（详见 `source/README.md`）。

更详细的引用、许可与致谢见 [CREDITS.md](CREDITS.md)。

## 许可

本项目以 GPL-3.0 许可分发（见 [LICENSE](LICENSE)），与上游 Eta 保持一致。修改与再分发请遵守 GPL-3.0。

## 已知限制

- 这是**子集移植**，不是三源合并；未移植层级的处置情况见 [YANG_PORT_ETA_3.4.4.md](docs/YANG_PORT_ETA_3.4.4.md) 与 [remaining-issues-20261219.md](docs/remaining-issues-20261219.md)。
- 完整 Debug 单测在 Windows 主机上并非全绿（26 项失败多为宿主环境限制与一项既有断言），本仓库未改变该基线。
- 设备验收基于单台 API 27 真机（Meizu Note 8）；其他 ROM / 高版本 Android 的权限项与行为可能不同。
