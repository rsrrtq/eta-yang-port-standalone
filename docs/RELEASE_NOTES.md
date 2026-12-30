# Eta × 阳家 3.3 精选移植 — 第 06 层「功能自检」

对应源码锁 1,162 个文件、清单 SHA-256 `4910ADBC238E01278E6F0C0527D2F27C230FF86418EDAC4ABE59B3847D457A47`。

## 本版内容

- 新增「设置 → 关于 → 功能自检」页面（COUI / MIUIX 双风格），20 项检查：权限与环境 7 项、数据与存储 4 项、已内置功能 9 项；支持重新检测、权限项跳转系统设置、Root 项跳转「系统增强」。
- 接入 `AppRoute.FeatureSelfCheck`、路由标题、设置入口与简体中文 / 繁体中文 / 英文三语文案。
- 未改动 Room schema（26）与构建身份（`io.github.mangi.eta`，minSdk 27，targetSdk 37，versionCode `2026111302`）。

## 验证

- 定向主机测试 13/13 通过；集成契约测试 4/4 通过。
- `:app:assembleDebug` 成功：APK 35,492,990 字节，SHA-256 `1B89A3DE79821E869FB8E384D3E54D993BA6B7EDD78290E4AE34B9EC81C1898B`。
- API 27 真机（Meizu Note 8）覆盖安装并保留数据：自检页 20 项、2 项待处理（无障碍服务、后台运行），数据库 v26 / 13 会话 / 1,135 消息、2 份崩溃记录、`MEMORY.md` 5.6 KB；刷新、跳转与返回正常；logcat 无 Eta FATAL。

## 附件

- `Eta-v3.4.4-debug-selfcheck-20261230.apk` — Debug 构建（未签名发布），minSdk 27，arm64-v8a。SHA-256 同上。

完整变更、移植边界与证据见 [README](../README.md)、[移植记录](../docs/YANG_PORT_ETA_3.4.4.md) 与 [验收证据](../evidence/selfcheck-20261230/)。
