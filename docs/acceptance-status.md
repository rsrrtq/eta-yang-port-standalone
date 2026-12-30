# Meizu Note 8 / Android 8.1 acceptance

**Waveform acceptance update (2026-12-15): on-screen Debug fixture passed; full acceptance remains partial.** After the owner unlocked the phone, the API 27 `WaveAcceptanceActivity` ran the production `EtaVoicePanel` on the Meizu Note 8. Screenshot pixel analysis found more than 12,000 cyan/blue pixels in the wave band; quiet animation frames differed by 120,015 pixels in that band, and quiet-to-loud mode changed 133,169 pixels. Local `SpeechRecorder` reported `microphone-ready` and nonzero levels (about 0.006–0.082 in captured logs). The system Assistant session also opened and is shown, but displays the missing Qwen API key prompt, so actual Assistant microphone activation and deliberately driven live-level-to-screen correlation remain unverified. This establishes the production panel's visible animated wave and the Debug fixture's microphone capture separately; it does not establish cloud ASR. Detailed captures and metrics are in `wave-verification-20261215/`.

**2026-12-15 correction: waveform acceptance is NOT COMPLETE.** The prior completion statement was premature. The zero-inset layout regression has been corrected, and a Debug-only quiet/loud/local-microphone fixture now renders the production voice panel without cloud ASR. Follow-up device screenshots were black because the device is securely locked. Unlocking the phone is required to finish real rendering verification. The hashes/archives and passed rendering claims below describe earlier attempts and must not be read as final waveform acceptance.

Status: Flyme's per-app “允许后台运行” policy and the updated APK passed a device reboot: ETA and its accessibility, notification, and voice interaction services all started automatically. The voice-session teardown crash was fixed and did not recur in device recreation. Full runnable host regression passed. Speech recognition still requires a Qwen API key.

## Device acceptance

- Debian 13 root/chroot environment, common tools, DNS, HTTPS, APT downloads, Git, file writes, rg, jq, SQLite and fd passed.
- Final APK model-driven Debian and Android Root commands returned `ETA_FINAL_APK_TERMINAL_PASS` and `ETA_ANDROID_ROOT_FINAL_PASS`, both exit 0. Root UID was 0.
- Interactive Debian PTY accepted commands, interrupted `sleep 20` with Ctrl-C, and executed `ETA_PTY_AFTER_CTRL_C_PASS` afterward.
- Forced 1 ms curl timeout reproduced exit 28. The same shell subsequently executed `ETA_CURL_28_SHELL_STILL_USABLE`.
- HTTPS probe returned HTTP 200 and 140420 bytes. APT downloaded 16.3 MB successfully. Curl exit 28 preserves the command's timeout result; it does not imply a broken terminal.
- Assistant activation, accessibility, notification listener, battery whitelist and original input method were checked before connection was lost.
- After USB reconnected, Android remained 8.1.0 and the installed 3.4.4-debug APK was running. The secure `voice_recognition_service` value had drifted to `EtaVoiceInteractionService`; it was corrected to the declared `EtaRecognitionService` and read back successfully.
- A force-stop/relaunch caused Flyme to switch assistant and voice interaction defaults to Google and clear the accessibility component. The saved ETA settings were restored. A root process kill/relaunch (without package force-stop) retained all six settings and rebound accessibility, notification listener and voice interaction.
- After device reboot, assistant, voice interaction, recognition service, accessibility component, notification listener and Meizu input-method settings were still present, and ETA remained battery-whitelisted. However, accessibility master enable was `0`; no ETA process or bound services were running immediately after boot. Launching Settings with the saved accessibility service enabled and restoring `accessibility_enabled=1` caused the ETA accessibility service to bind. Reasserting the existing listener grant with `cmd notification allow_listener` caused notification history to bind. Pressing Android's Assistant key opened Eta's voice session and displayed `请先配置千问识别 API Key`. The session works; recognition remains blocked by the missing key.
- Flyme “后台管理” showed ETA using “智能后台（推荐）”, which can freeze/close apps and restrict startup. Selecting “允许后台运行” for ETA, while leaving all other apps and system components unchanged, fixed the boot lifecycle: on the second reboot the ETA process started automatically, accessibility master enable remained `1`, and accessibility, notification listener and voice interaction services were live without ADB setting changes or listener reauthorization. Automatic-start evidence: `services-after-flyme-policy-reboot-auto.json`; the selected policy is recorded in `flyme-eta-background-allowed.xml`.
- Dropbox showed an ETA voice-session teardown crash: `IllegalArgumentException: Receiver not registered` at `EtaVoiceInteractionSession.onDestroy`. The receiver cleanup now tracks registration and tolerates framework teardown races. Regression note: `eta-voice-session-crash.txt`. The updated APK was installed with `adb install -r` (retaining app data), assistant session was recreated, and the crash buffer remained clear; evidence: `voice-session-recreation-fixed.json` and `services-after-voice-fix.json`.
- After installing the updated APK, the device was rebooted again. ETA started automatically (PID 3310 at first observation); `accessibility_enabled` stayed `1`, and `AgentAccessibilityService`, the live `AgentNotificationHistoryService`, and the bound `EtaVoiceInteractionService` all recovered automatically. The original Meizu input method and ETA battery whitelist remained intact. Final reboot snapshot: `services-after-updated-apk-reboot.json`.
- Flyme displayed a system error dialog during the prior reboot. The crash buffer identified `com.android.browser` starting its clipboard monitor from a boot receiver and hitting Android 8 background-service limits; it was not an ETA crash. The raw crash buffer is recorded in `flyme-policy-reboot-crash.txt`.
- ETA was returned to the foreground after these checks. Final post-reboot snapshot: `services-after-device-reboot-final.json`; pre-boot state: `services-before-reboot.json`; reboot-stage snapshots: `services-after-device-reboot.json`, `services-after-device-reboot-and-launch.json`, and `services-after-device-reboot-restored.json`. Process restart evidence: `process-restart.json`; force-stop side effect and restoration evidence: `app-restart-settings.json`, `services-after-restore.json`.
- A request in the existing `查看手机网络` conversation failed after three retries with `MODEL_CONNECTION_FAILED`. Afterward, a new GPT-6.1 Sol conversation answered `2` in 1m23s (36 tok/s), then answered `3` in 10.1s (9.1 tok/s). Back in the older conversation, the next request executed its phone-network tool and returned a result in 17.1s (16 tok/s). The model and tool path therefore worked after reboot, including in the conversation that saw the transient failure. A direct HEAD request to `api.openai.com` timed out from both Android and Windows, but that root-path probe does not explain the app result. Evidence: `post-reboot-model-result.xml` (failed attempt), `post-reboot-truly-new-chat-final.xml`, `post-reboot-follow-up-progress.xml`, and `post-reboot-old-chat-retry-progress.xml`; probe details: `model-network-probes.txt`.

Evidence includes `final-model-terminal.xml`, `final-root-terminal.xml`, `pty-after-cancel.xml`, `curl28-reproduction-fixed.xml`, `curl28-shell-recovery.xml`, and `assistant-final.xml`.

## Local regression results

- Initial full run: 2077 tests, 46 failed, 2 skipped. Original log: `full-unit-tests.log`. Failure index: `full-test-failures.csv`.
- First repaired full run: 2077 tests, 2030 passed, 0 failed, 47 skipped. APK build also passed. Log: `full-unit-tests-final.log`. Archived XML and exact skip reasons: `full-suite-20261214-verified/summary.json` and `summary.md`.
- Final reviewed pre-fix Windows run: 2077 tests, 2035 passed, 0 failed/errors, 42 skipped. Results: `full-unit-tests-voice-lifecycle.log`; archived XML and skip summary: `full-suite-20261214-voice-lifecycle/summary.json` and `summary.md`.
- Re-ran the suite on Debian 13 WSL2 from an isolated ext4 source copy after fixing a cancellation-path logger injection defect. Result: 2077 tests, 2076 passed, 0 failures/errors, 1 skipped. All 41 previously skipped Linux/POSIX tests passed; the Android child-shader compiler test remains skipped because Robolectric has no native child-shader support. Exact ID comparison found no missing tests and no regression. Evidence: `device-final-20261214/linux-summary.json`, `linux-full-suite.log`, and `linux-junit/`.
- Fix: `ShellProcessSupervisor` now receives the controller's `AgentLogger`; its startup and ownership failure diagnostics use that injected logger instead of calling Android `Log.w` directly. The Linux cancellation test now waits for a marker written by the actual shell command and retrieves its worker outcome through `FutureTask`, avoiding the prior Robolectric logging exception and thread-state timing guess.
- Rebuilt Windows Debug APK successfully and installed it over the existing app data. Final API 27 fallback APK: `../官方Eta-3.4.4/app/build/outputs/apk/debug/Eta-v3.4.4-debug.apk`, SHA-256 `bdab56d1537e422a53d2396bf6da7e9666ab2395afde55ceaf173e1525d69f91`. Build log and device run evidence are in `device-final-20261214/`.
- Current device run: fresh GPT-6.1 Sol request returned a response; the terminal tool ran `printf ETA_DEVICE_TERMINAL_OK` and returned `ETA_DEVICE_TERMINAL_OK`. Android 8.1.0 app process and MainActivity were live after reinstall. The active voice, notification listener and accessibility services remain bound. The crash buffer contains only the previously observed `com.android.browser` boot-receiver failure; no ETA crash appeared.
- API 27 waveform fallback follow-up: `EtaAssistantWave` now avoids `RuntimeShader` below API 33 and draws a Canvas fallback with animated phase/amplitude/core/halo values; the fallback is lifted within the overlay to account for Android 8.1 navigation-bar insets. `EtaWaveFallbackTest` passed, `:app:assembleDebug` passed, and final APK SHA-256 is `bdab56d1537e422a53d2396bf6da7e9666ab2395afde55ceaf173e1525d69f91`. After `adb install -r`, Android Assistant opened `EtaAssistantOverlay` and the expected services stayed bound. Timed screenshots record the panel opening but do not independently prove the wave pixels. The microphone did not enter listening state because the panel reports `请先配置千问识别 API Key`; live level-driven rendering remains unverified until a valid key is configured. Evidence: `device-final-20261214/api27-fallback-frame-*.png`, `device-final-20261214/api27-after-talk-attempt.xml`, `services-final-wave-fallback-20261214.json`, `device-final-20261214/api27-final-crash.txt`.

Robolectric used `robolectric-local.init.gradle` and the local SDK JAR cache at `E:/Android/RobolectricSdk`; Git's `usr/bin` and `cmd` directories were prepended to PATH.

The test changes model Android's replace-existing rename semantics for AtomicFile, use platform-correct file URIs and path assertions, and identify Linux process or Unix filesystem prerequisites. Existing memory conflict, backup rollback, image quality, APT recovery and terminal payload assertions remain in place. Skipped cases are unverified, not passed. Linux process tests require a Linux test host; Git sh alone cannot supply Linux /proc ownership or native Unix paths.

- Initial full run: 2077 tests, 46 failed, 2 skipped. Original log: `full-unit-tests.log`. Failure index: `full-test-failures.csv`.
- First repaired full run: 2077 tests, 2030 passed, 0 failed, 47 skipped. APK build also passed. Log: `full-unit-tests-final.log`. Archived XML and exact skip reasons: `full-suite-20261214-verified/summary.json` and `summary.md`.
- Final reviewed pre-fix full run: 2077 tests, 2035 passed, 0 failed, 42 skipped. Executed log: `full-unit-tests-reviewed.log`; archived reports and exact skip reasons: `full-suite-20261214-final-reviewed/summary.json` and `summary.md`.
- Voice receiver lifecycle fix build and fresh full unit-suite execution passed. Results: 2077 tests, 2035 passed, 0 failed/errors, 42 skipped. Log: `full-unit-tests-voice-lifecycle.log`; archived XML and skip summary: `full-suite-20261214-voice-lifecycle/summary.json` and `summary.md`.

Robolectric used `robolectric-local.init.gradle` and the local SDK JAR cache at `E:/Android/RobolectricSdk`; Git's `usr/bin` and `cmd` directories were prepended to PATH.

The test changes model Android's replace-existing rename semantics for AtomicFile, use platform-correct file URIs and path assertions, and identify Linux process or Unix filesystem prerequisites. Existing memory conflict, backup rollback, image quality, APT recovery and terminal payload assertions remain in place. Skipped cases are unverified, not passed. Linux process tests require a Linux test host; Git sh alone cannot supply Linux /proc ownership or native Unix paths.

## APK

- Path: `../官方Eta-3.4.4/app/build/outputs/apk/debug/Eta-v3.4.4-debug.apk`
- SHA-256 of the final API 27 fallback APK: `bdab56d1537e422a53d2396bf6da7e9666ab2395afde55ceaf173e1525d69f91`
- versionName: `3.4.4-debug`; versionCode: `2026111302`; minSdk: 27; ARM64.
- Includes the voice-session receiver teardown fix and the API 27 Canvas waveform fallback. Android 13/API 33+ retains the RuntimeShader path.

## Remaining acceptance and external restrictions

- The phone passed a second device reboot after setting ETA's Flyme background policy to “允许后台运行”, then a third reboot after installing the receiver-fix APK. The updated build again started automatically with accessibility, notification listener and voice interaction bound. The final repaired APK was subsequently installed over existing data and launched successfully.
- A fresh GPT-6.1 Sol request returned a response on the final installed build. The terminal tool executed `printf ETA_DEVICE_TERMINAL_OK` and surfaced the raw output `ETA_DEVICE_TERMINAL_OK` in the UI.
- One older conversation request failed after retries; later GPT-6.1 Sol requests and the next tool call succeeded. Treat the single failure as intermittent; no API keys or account settings were changed during diagnosis.
- A forced package stop is unsuitable for lifecycle testing on this Flyme build: it can reset the default assistant/voice interaction and clear accessibility. Use process restart when checking app recovery, and restore saved values if package force-stop is unavoidable.
- Speech recognition requires a Qwen API key configured in the app. It has not passed acceptance.
- Debian ping is installed but ICMP sockets return Permission denied. HTTPS connectivity passed; no SELinux or unknown system component was disabled to bypass this restriction.
- The Windows baseline had 42 skipped tests. Debian WSL2 reran them from an isolated ext4 copy: 41 Linux/POSIX tests passed; only the Android child-shader compiler case remains skipped because the Robolectric host lacks native child-shader support. Exact results and reasons are in `device-final-20261214/linux-summary.json` and `skipped-42-linux-run-plan.md`.
- The supplied MT MCP endpoint is reachable and exposes 89 tools on the Meizu Note 8, but none launch shell commands or processes; it cannot execute Gradle/JUnit. That limitation does not affect the completed WSL run.
- The final Debug APK install and launch succeeded on Android 8.1. A force-stop side effect reset Assistant and accessibility to Google/off; the previously captured ETA components and enabled state were restored. Final read-only snapshot `services-restored-final-20261214.json` confirms EtaVoiceInteractionService, EtaRecognitionService, AgentAccessibilityService, notification listener and battery whitelist; MainActivity and the ETA process are live. The original Meizu assistant component has not been identified or disabled; ETA notification access, user data and the original input method were preserved.
- No ROM was downloaded or flashed. No mainland A firmware was used.

After USB reconnection, a read-only settings snapshot can be collected with:

```powershell
python acceptance/check_services.py --serial <redacted-device-serial> --output acceptance/services-reconnected.json
```

- The phone passed a second device reboot after setting ETA's Flyme background policy to “允许后台运行”, then a third reboot after installing the receiver-fix APK. The updated build again started automatically with accessibility, notification listener and voice interaction bound. Assistant session recreation produced no repeat receiver crash.
- One older conversation request failed after retries; two new GPT-6.1 Sol requests and the next tool call in that same older conversation succeeded. Treat the single failure as intermittent; the direct HEAD timeout against the provider's root path is inconclusive. No API keys or account settings were changed during diagnosis.
- A forced package stop is unsuitable for lifecycle testing on this Flyme build: it resets the default assistant/voice interaction and clears accessibility. Use process restart when checking app recovery, and restore the saved values if package force-stop is unavoidable.
- Speech recognition requires a Qwen API key configured in the app. It has not passed acceptance.
- Debian ping is installed but ICMP sockets return Permission denied. HTTPS connectivity passed; no SELinux or unknown system component was disabled to bypass this restriction.
- The final full-suite run has 42 skipped tests. Linux process and Unix filesystem cases remain unverified because this environment has no usable WSL/Linux test runtime; the Android shader compiler case is also unsupported by the host test runtime. Exact reasons are archived in `full-suite-20261214-voice-lifecycle/summary.md`.
- The supplied MT MCP endpoint is reachable and exposes 89 tools on the Meizu Note 8, but none launch shell commands or processes; its file policy denies `/` and permits only the Android shared-storage Home. It cannot execute Gradle/JUnit. WSL and Virtual Machine Platform are enabled, but Debian installation reported `HCS_E_HYPERV_NOT_INSTALLED`; the Windows Hyper-V hypervisor component has now been enabled and DISM reports restart required (3010). A second restart is needed before installing Debian WSL. The 42 cases remain unrerun; 41 appear runnable in WSL, and the native Android shader case remains separate. Details: `skipped-42-linux-run-plan.md`.
- Debian HTTPS was rerun after the final reboot: HTTP 200, 140420 bytes, curl exit 0. `ping` still returns `socket: Permission denied` because Android denies ICMP sockets; HTTPS and the terminal remain functional.
- The final Debug APK install and launch succeeded on Android 8.1. A force-stop side effect reset Assistant and accessibility to Google/off; the previously captured ETA components and enabled state were restored. Final read-only snapshot `services-restored-final-20261214.json` confirms EtaVoiceInteractionService, EtaRecognitionService, AgentAccessibilityService, notification listener and battery whitelist; MainActivity and the ETA process are live. The original Meizu assistant component has not been identified or disabled; ETA notification access, user data and the original input method were preserved.
- No ROM was downloaded or flashed. No mainland A firmware was used.

After USB reconnection, a read-only settings snapshot can be collected with:

```powershell
python acceptance/check_services.py --serial <redacted-device-serial> --output acceptance/services-reconnected.json
```

The snapshot helper does not change settings or launch uiautomator. The correct recognizer component is `io.github.mangi.eta/io.github.mangi.eta.agent.voice.EtaRecognitionService`; it is distinct from `EtaVoiceInteractionService`. Final installed-build service bindings are captured in `services-after-updated-apk-reboot.json`.

## 源码树恢复补充（2026-12-19）

12 月 15 日审计时 acceptance 内确实没有 Gradle 工程；现已在 `acceptance/eta-source-tree/` 建立独立的官方 Eta 3.4.4 基线快照，历史验收证据和 APK 未移动或覆盖。源码锁位于 `acceptance/SOURCE_LOCK.json`，锁定 1,147 个项目输入文件，当前清单摘要为 `1116F3F43C7B999A08F23394DC2B5AC4D88D2C05472503B82F1F5BFBDB37F388`；可用 `acceptance/verify-source-lock.ps1` 校验。

源码树初建时（P-008 修复前）执行 `:app:assembleDebug` 成功，生成 APK SHA-256 `B227178CB30FE6672F6A7BFA7C55AD1B2AF9FA3AFB93A8306471009969BE437B`；`apkanalyzer` 确认 applicationId `io.github.mangi.eta`、minSdk 27、targetSdk 37、versionName `3.4.4-debug`、versionCode `2026111302`。该预修复 APK 与现有归档 APK 整包哈希不同，但经逐条目校验，481 个 ZIP 条目负载内容哈希相同；不属于整包字节级复现。旧报告中记录的 `bdab56d...` 哈希与当前归档 APK 文件不符，历史记录保留待核对。修复后的 APK 哈希和构建结果见下方 P-008 补充。

源码树初建阶段仅提供可构建的官方基线，不代表已完成 Nexo 与阳家补丁的三源合并；当时没有修改应用源码或修复既有问题。P-001 的“acceptance 中无可构建工程”现已解决到基线构建层面，但最终三源合并、其它已知运行时问题及完整回归仍待处理。

### P-008 修复补充（2026-12-19）

`LinuxPackageProfiles.kt` 的 profile readiness 检查现在捕获 `IOException`（包括 `FileNotFoundException`）和 `SecurityException`，不可读的完成标记按“未就绪”处理，不再让权限异常从页面读取路径抛出。新增回归测试覆盖两类异常；`AlpineEnvironmentInstallerTest` 11 项全部通过。修复版 `:app:assembleDebug` 构建成功，APK SHA-256 为 `1D122A52F606E699F7FB97FA7C418AC50741CDC74E70962052374C5899A50DBB`。

修复版 APK 尚未安装到手机，本轮没有在设备上重新进入 Linux 页面；因此源码修复与主机测试已通过，设备动态复验仍待执行。此前关于“未修复源码”的文字描述是源码树恢复时的状态记录，不代表本补充后的现状。

### P-008 设备复验补充（2026-12-19）

修复版 APK 已通过 `mcp-mt mt_apk_install` 覆盖安装到 Meizu Note 8（Android 8.1/API 27），安装前后均未清除应用数据、未卸载应用。安装后启动 `io.github.mangi.eta/.ui.MainActivity`，通过“设置 > Linux 工具环境”进入页面，页面成功显示 Debian 13、`Root 模式 · chroot` 和“基础工具已就绪，可按需安装扩展工具”。Eta 主进程仍存活，`dumpsys activity top` 显示 `MainActivity` 活跃。

本轮清空后的 logcat 未出现 `LinuxPackageProfilesKt`、`Permission denied`、Eta 进程 `FATAL EXCEPTION` 或 P-008 调用链；发现的 `/system/framework/ifaa_jar.jar` `FileNotFoundException` 属于 Flyme 系统组件日志，与 Eta 无关。设备证据保存在 `p008-device-acceptance-20261219.json`、`p008-device-logcat-20261219.txt`、`p008-device-activity-20261219.txt` 和 `eta-p008-linux.xml`。

P-008 已完成源码、主机回归、构建和 API 27 设备页面复验。设备复验确认页面不再因已观察到的权限异常崩溃；本轮没有人为修改 rootfs 权限来制造新的 unreadable-marker 场景，因此不宣称对所有 rootfs/SELinux 权限组合做了动态覆盖。

### API 27 前台服务兼容修复（2026-12-19）

`AssistantSpeechForeground` 和 `ReadAloudPlaybackService` 现在通过共享 `startForegroundCompat` 启动前台服务：API 27/28 使用两参数 `startForeground(id, notification)`，API 29 及以上使用三参数类型重载。新增 `ForegroundServiceCompatTest`，Robolectric API 27 和 API 29 两项均通过；修复版 `:app:assembleDebug` 构建成功，APK SHA-256 为 `5D27E19B15C54361A30A9B224D427D484B984D79E1B807DE75CEEFA3C53652DF`。

该修复版 APK 尚未再次安装到手机。麦克风录音、朗读播放和助手浮窗的前台服务动态路径需要在安装此版本后复测；此前已安装版本的 P-008 Linux 页面验收结果不受影响。

### API 27 安装与服务冒烟补充（2026-12-19）

包含前台服务兼容修复的 APK 已通过 `mcp-mt mt_apk_install` 覆盖安装到同一台 Meizu Note 8，应用数据未清除、应用未卸载。安装后 `MainActivity` 启动成功，包版本仍为 `3.4.4-debug` / versionCode `2026111302`。

尝试从 ADB shell 直接启动 `ReadAloudPlaybackService` 时，系统按 Manifest 的 `android:exported="false"` 正确拒绝 shell 调用，因此这一步没有进入应用内部服务代码；本轮没有观察到 `NoSuchMethodError` 或 Eta 进程崩溃。主机 Robolectric 已覆盖 API 27 两参数调用和 API 29 三参数调用，但真实麦克风、朗读和助手浮窗服务仍需从应用内部用户流程触发后才能完成设备级验证。设备日志保存在 `api27-fgs-device-logcat-20261219.txt`，包状态保存在 `api27-fgs-package-20261219.txt`。

### P-001 至 P-010 当前处置矩阵（2026-12-19）

完整矩阵见 `remaining-issues-20261219.md`。当前结论如下：P-001 已在官方基线构建层解决；P-004、P-005 已通过 API 分支测试和构建修复；P-008 已通过源码、主机回归和 API 27 Linux 页面复验；P-009 仍是 COUI/Miuix 低版本路径的覆盖风险，暂未复现新的崩溃。P-002、P-003、P-006、P-007、P-010 仍属于 Yang/Nexo 三源合并问题，当前没有最终合并树、补丁优先级或冲突处理规则，不能在官方基线中直接判定已修复。

本轮重新进入 Linux 工具环境页面，页面显示 Debian 13、`Root 模式 · chroot` 和“基础工具已就绪，可按需安装扩展工具”；Eta 进程保持存活，运行日志未出现 Eta 的 `FATAL EXCEPTION`、`LinuxPackageProfilesKt`、`Permission denied` 或 `NoSuchMethodError`。证据为 `remaining-issues-linux-20261219.xml`、`remaining-issues-logcat-20261219.txt` 和 `remaining-issues-activity-20261219.txt`。

### P-009 与三源合并门禁补充（2026-12-19）

P-009 已增加代码保护：4 处 RuntimeShader/Miuix blur 能力探测统一先判断 API 33，API 27/28/29/30/31/32 不会调用 blur 库实现；`PlatformVisualCapabilitiesTest` 验证低于 API 33 时返回不可用。新增 `acceptance/verify-integration.py`，检查官方 Eta 的 applicationId/minSdk/targetSdk/compileSdk、Manifest overrideLibrary、Nexo authority 隔离，并为 Yang 01–31 层生成 SHA-256 和重复路径清单。它不把基于 Eta 3.3 的快照伪装成可直接应用到 Eta 3.4.4 的合并结果。

最新 Debug APK 已覆盖安装到 API 27 设备。Debug-only 应用内验收 Activity 调用了生产的助手录音、助手播放和朗读前台提升路径，结果为 `recording=passed`、`playback=passed`、`readAloud=passed`、`sdk=27`、`passed=true`，并完成服务清理；该入口不采集音频、不访问网络。

当前 APK SHA-256 为 `EDFF77B7FB363779753690BD269D8E75A0591BBF4C1F2EFB01DD11437483C1C7`，大小 `35,275,905` 字节。Nexo 独立构建仍受其 embedded Go 下载和 AIDL 编译环境错误阻塞；静态检查确认 Nexo 与 Eta 的 applicationId、provider authority 和数据目录可共存。Yang 补丁首层在 3.4.4 上无法直接应用，已保留为需要逐功能语义移植的开放项。

### Yang 功能移植进度（2026-12-19）

在官方 Eta 3.4.4 上完成第 19、26、30 层行为适配，并移植第 17 层非破坏性文本分块引用头解析。第 19 层损坏会话历史以可诊断的只读坏数据标记保留原始 JSON，避免空历史回写覆盖；第 26 层恢复损坏的 tool call JSON 时保留仍可识别的调用，并对未完成有效调用补 `TOOL_INTERRUPTED`；第 30 层胶囊长按和面板按钮返回 Eta 主界面；第 17 层只增加读取 chunk header 的 UTF-16 长度/块数检查，没有自动截断或删除正文。Room schema 仍为 26，minSdk 仍为 27，applicationId/versionCode 不变。

本轮 API27 设备覆盖安装并通过应用内前台服务探针，录音/播放/朗读提升均通过且清理完成。最终构建 SHA-256：`7F00F7B47D4B81D4F1BB12C28F1776E8B2E1B6ADF9938B77107522C28B033D90`。定向回归 33 项（20+7+3+2+1）均通过；完整单测未重跑。移植说明与其它层的兼容审查见 `YANG_PORT_ETA_3.4.4.md`。

### Yang 第 04 层崩溃留证补充（2026-12-19）

当前 Eta 缺少崩溃现场保存。本轮增加 `CrashRecorder` 并在 `EtaApp.onCreate` 安装：异常类型、最多 96 个栈帧/因果链及设备版本信息写入 app 私有 `files/crash`，最多保留 10 份，之后继续交给系统原处理器。为避免把用户数据写进记录，故意不保存 `Throwable.message` 与 logcat。API 27 Robolectric 测试 2/2 通过，覆盖异常消息不落盘与保留上限。

包含该功能的 APK SHA-256 为 `76A65C9D5B98B0DC247D52B1189419A73AB069078BE3FC21ABDB72B1274D9612`，已覆盖安装到 Meizu Note 8/API 27；MainActivity 启动成功，既有前台服务探针仍全部通过。当前完整源码锁为 1,153 个文件，摘要 `4A3FD97169FA593D6CB9657D4A466F6B1F71E33DACAF1A1D958E75CD8A88965E`。本次仅移植第04层崩溃留证子集，不包含定时自动备份或旧诊断包结构。

### Yang 第 05 层重连回放子集（2026-12-19）

`AgentRuntimeSession.attach()` 在界面重连时不再回放 `AssistantBlockDelta` 文本增量，只补齐轮次、工具、结果等结构事件，避免已保留的界面消息再次追加同一段文本。最新 attach 订阅者接管实时事件，旧 attach 订阅者被替换；原 run 订阅者仍保留终态结果回执。该适配沿用 Eta 3.4.4 自身的会话、订阅和回放模型，没有引入旧 3.3 的并发会话或胶囊会话列表实现。

`AgentRuntimeSessionTest` 12 项通过，其中 `replacementSubscriberReceivesSafeReplayThenLiveEventsAndResult` 覆盖“结构事件回放、文本增量不回放、旧订阅者不再收实时事件、新订阅者收结果”。`:app:assembleDebug` 成功，当前 APK SHA-256 为 `D6D5B2C6ADD317B7BDD781428EC060666987E7B958CC0EB75AC634DB8908C404`，大小 35,275,905 字节；`apkanalyzer` 仍为 `io.github.mangi.eta`、minSdk 27、targetSdk 37、versionCode `2026111302`。Room schema 仍为 26。源码锁校验通过：1,153 个文件，摘要 `121D6F2598F6C515287D632C832E0233C3D56CC0F8FF2AC77A7705C21FB1B034`。

本次构建尚未重新安装到 API 27 设备；上一版 APK 的设备前台服务探针证据仍保留，新的运行时订阅改动由主机测试覆盖。

### Yang 第 22/23 层输入草稿落盘子集（2026-12-19）

当前 Eta 的聊天输入正文保存在局部 `TextFieldState`，切换会话或进程被回收时不会恢复。本轮新增 `ChatDraftStore`，按会话 ID 将未发送文字写入应用私有 `SharedPreferences`（`eta_chat_drafts`，最多 500 条）；进入会话、新建会话和角色扮演开局时回填草稿，提交输入和删除会话时清理对应草稿。普通输入仍留在局部状态，不逐字重组消息列表；没有修改 Room schema、会话消息或历史归档。

`ChatDraftStoreTest` 3 项通过，覆盖按会话隔离、空键忽略、清空与 500 条上限淘汰。与既有回归合并后本轮定向 50 项通过（`ChatDraftStoreTest` 3、`AgentRuntimeSessionTest` 12、`CrashRecorderTest` 2、`AgentContextCompactionTest` 20、`AgentConversationCodecTest` 7、`ChunkedTextReferenceTest` 3、`ForegroundServiceCompatTest` 2、`PlatformVisualCapabilitiesTest` 1）。`:app:assembleDebug` 成功，当前 APK SHA-256 为 `4087F251E6FC9ED4D20407F1626F28058C325C632EF7FF31370A7FA0A1C73B5D`，大小 34,782,861 字节；`apkanalyzer` 仍为 `io.github.mangi.eta`、minSdk 27、targetSdk 37、versionCode `2026111302`。Room schema 仍为 26；源码锁校验通过：1,155 个文件，摘要 `EB23F1A6FB98829EC556933F7BF9C40BBC51634C9A519FE77AE5488042280D20`。

本次构建尚未重新安装到 API 27 设备；上一版 APK 的设备前台服务探针证据仍保留，新的草稿落盘改动由主机测试覆盖。第 22 层的预置提供商清理/转自定义和第 22 层的压缩轮次编号未移植，避免凭据/数据丢失及与当前压缩上限 UI 不一致。

### 草稿恢复修复与 API 27 设备复验（2026-12-19）

设备复验发现：进程重建后草稿文件仍在，但启动时 `AgentAppState` 直接由持久会话构造 `homeState`，绕过了 `selectConversation()` 的回填逻辑；同时输入栏首次组合若拿到空 `input`，其 `snapshotFlow` 的空字符串会先把磁盘草稿清掉。已补两处修复：启动和备份重载时对当前会话读取 `ChatDraftStore` 回填并递增 `inputSyncVersion`；输入栏首次组合时若 `input` 为空先从磁盘取草稿作为初始文本。

已在 Meizu Note 8/API 27 上使用当前 APK 覆盖安装并复验：启动 MainActivity（PID 1560）→ 点击输入框输入 `draftprobe20261219` → 读取 `shared_prefs/eta_chat_drafts.xml` 确认按会话键 `conv-95e3f463-43e6-44cf-a2b1-39f210986089` 落盘 → `kill -9 1560` 后重启（PID 1821）→ UI 层级 dump 中 `EditText` 的 text 为 `draftprobe20261219`，确认进程死亡后自动回填。随后清理测试草稿并重启，prefs 为空。证据：`eta-draft-device-20261219.json`、`eta-draft-final0-20261219.xml`、`eta-draft-final1-20261219.xml`。设备安装信息显示 versionCode `2026111302`、minSdk 27、targetSdk 37，`firstInstallTime` 保持 2026-12-18 15:05:52、`lastUpdateTime` 为 2026-12-19 18:20:07，确认数据保留覆盖安装。复验后 USB adb 连接间歇性掉线，故未采集最终进程的 fresh logcat；同代码路径启动的日志未出现 Eta fatal exception 或 linkage error。

当前 APK SHA-256 为 `BA9D9D35413223102C8CEEB3C5D585801E11FCA6CDCF8F05897E692A19182BC4`，大小 34,783,074 字节。修复后定向测试 50 项仍全部通过，源码锁校验通过：1,155 个文件，摘要 `ED3EA75D1ACBC58A4141CFE68560E99872174DAD02AC0B16662BDBB727322ADE`。

### Yang 05 工具串行、09 记忆自动精简开关与 27–29 记忆冷区压缩（2026-12-19）

继续按 Eta 3.4.4 的现有架构增量移植：

- 第 05 层补上 `AgentToolGate`：会改变手机/终端/文件状态的工具走公平全局锁，纯读取、等待、网络查询和子代理编排可并发；子代理循环内的设备工具仍逐个过闸。`AgentLoop` 的单工具与并行子代理两条执行路径都接入闸门。Eta 3.4.4 的工具目录与 3.3 不同，因此只读/编排分类按当前 71 个工具名适配，并排除 `subagent` 外层调用以免破坏并行子代理。
- 第 27–29 层移植 `MEMORY-ARCHIVE.md` 冷区与热区有界压缩：热区超过 48 KB 时把最旧段落正文移入冷区，目标 40 KB；保护段落保留标题与一行摘要；`正文已归档` 标记前缀保留并归一化旧长标记；启动时异步收敛存量超限文件；`memory_get` 检索在热区未命中时回落冷区并返回 `A` 行号。修正 Yang 日期提取只匹配 `YYYY-MM` 的问题，改为 `YYYY-MM-DD`，确保同月段落按真实日期排序。Room schema 仍为 26，冷区文件与应用私有目录不改。
- 第 09 层只移植记忆自动精简设置：`Settings.memoryAutoCompactEnabled`（默认开启）落在现有 preferences DataStore，记忆页加入“记忆自动精简”开关，关闭时 `maybeCompact` 不压缩；工具档/上下文策略/压缩轮次未移植。

主机测试：新增 `AgentToolGateTest` 4 项、`AgentMemoryCompactionTest` 6 项，连同既有回归共 76 项全部通过（含 `AgentMemoryStoreTest` 3、`AgentMemoryContextBuilderTest` 4、`ConversationMemoryPinsTest` 2、`SettingsTest` 2 以及上一轮 50 项）；`integration` 契约测试 4 项通过。`:app:assembleDebug` 成功，当前 APK SHA-256 为 `F479D6FECE6E2B2375AB1AA26A48EB1A5299EA3F7BDE959DE2880AF290BA566C`，大小 34,783,074 字节；`apkanalyzer` 仍为 `io.github.mangi.eta`、minSdk 27、targetSdk 37、versionCode `2026111302`、versionName `3.4.4-debug`。

已用 `adb install -r` 覆盖安装到 Meizu Note 8/API 27，保留数据（`firstInstallTime` 2026-12-18 15:05:52 不变，`lastUpdateTime` 2026-12-19 20:17:30）。设备上进入“设置 → 记忆”，确认显示“记忆自动精简”及 48 KB/MEMORY-ARCHIVE.md 说明，开关默认开启；关闭后层级 dump 为 `checked=false`，再次打开恢复 `checked=true`。`files/memory` 在操作前后均不存在，未创建或改写用户 MEMORY.md；采集的 logcat 无 Eta `FATAL EXCEPTION`。设备证据：`yang-port-device-20261219.json`、`yang-port-device-20261219-*.xml`、`yang-port-device-20261219-logcat.txt`、`yang-port-device-20261219-activity.txt`。工具闸门的并发行为由主机测试覆盖，未在设备上构造双会话并发场景。

源码锁已更新并校验通过：1,158 个文件，摘要 `7C49DDC302AF43D35150814F4791128313F01501F5BE507415098A51CEA810A2`。集成清单新增 09、27、28、29 层与 05 层工具闸门说明，迁移记录见 `YANG_PORT_ETA_3.4.4.md`。2026-12-22 完整 `:app:testDebugUnitTest` 在 2 GiB 测试堆下执行 2,175 项：2,093 通过、26 失败、0 错误、56 跳过；Windows 环境的 `/proc`、POSIX `sh`、Android `Log.w` mock 条件及一条旧 JSON 异常断言仍使整套测试非绿。完整 JUnit XML、失败/跳过原因见 `full-suite-20261222-2g/summary.md`、`summary.json`。新增工具闸门/记忆压缩测试均在全套中通过；其余层级按迁移记录中的兼容性理由保留为未移植。

### USB ADB API27 设备复验与记忆冷区压缩实测（2026-12-22）

USB 调试重新连接 Meizu Note 8（Android 8.1/API 27，序列号 `<redacted-device-serial>`）。当前 APK 以 `adb install -r` 覆盖安装，`firstInstallTime` 保持 2026-12-18 15:05:52，`lastUpdateTime` 更新为 2026-12-22 20:44:34，应用数据未清除；`MainActivity` 启动成功，进程存活。

- 前台服务兼容验收：通过 Debug 专用 `ForegroundCompatibilityAcceptanceActivity` 重跑，`recording`、`playback`、`readAloud` 均返回 `passed`，`sdk=27`，`cleanupCompleted=true`。该探针只验证前台提升，不进行真实录音、播放或云 API 调用。
- 记忆自动精简开关：进入“设置 → 记忆”，确认开关默认 `checked=true`；关闭后层级 dump 为 `checked=false`，偏好文件 SHA-256 由 `49419c86…` 变为 `e7bc6203…`；重新打开恢复 `checked=true` 且哈希回到 `49419c86…`。
- 启动收敛实测：测试前 `files/memory` 不存在，无用户 `MEMORY.md`。写入带唯一标记的合成 61,190 字节 / 275 行 `MEMORY.md` 后终止进程并重启 Eta，等待启动收敛；结果热区 `MEMORY.md` 变为 26,494 字节 / 126 行，冷区 `MEMORY-ARCHIVE.md` 为 34,912 字节 / 153 行。热区保留无标题前缀摘要、两个归档标记和新段落标记；冷区包含完整前缀与旧段落标记，不包含新段落标记。说明旧前缀与旧日期段落被移入冷区，新段落留在热区，热区已低于 40 KB 目标。
- 清理与恢复：删除合成 `MEMORY.md`、`MEMORY-ARCHIVE.md` 及 `files/memory` 目录，移除 `/data/local/tmp` 临时文件；重新进入记忆页显示 `0 B / 1 MiB`，开关仍为开启。采集的 logcat 中 Eta `FATAL EXCEPTION` 为 0。

本轮证据：`usb-20261222-device.json`、`usb-20261222-memory-hot.md`、`usb-20261222-memory-archive.md`、`usb-20261222-memory-fixture.md`、`usb-20261222-*.xml`、`usb-20261222-foreground.json`、`usb-20261222-logcat.txt` 和 `usb-20261222-activity.txt`。源码未改动，源码锁仍为 1,158 个文件、摘要 `7C49DDC302AF43D35150814F4791128313F01501F5BE507415098A51CEA810A2`。工具闸门双会话并发与冷区 `memory_get` 检索仍由主机测试覆盖，未在设备上构造对应场景。

### Yang 第 06 层功能自检移植与 API27 设备验收（2026-12-30）

在 `acceptance/eta-source-tree` 上完成第 06 层“功能自检”子集移植：新增 `FeatureSelfCheck` 路由与标题、设置 → 关于入口、COUI/MIUIX 双风格页面、三语字符串、纯规则模型与采集器。自检共 20 项：权限与环境 7 项（悬浮窗、通知、通知使用权、无障碍、后台运行、使用情况访问、Root），数据与存储 4 项（数据库结构版本与预期 26、会话/消息数、崩溃留证、记忆自动精简与冷热区大小、共享文件夹），已内置功能 9 项（工具串行锁、界面重连文本去重、上下文压缩、记忆冷热分区、草稿落盘、崩溃留证、文本库按需读取、损坏记录容错、多会话并发）。可操作项可跳转对应系统设置，Root 项跳转“系统增强”；刷新按钮重新采集。旧胶囊最近会话列表未移植，Room 仍为 26，构建身份未变。

- 主机测试：新增 `FeatureSelfCheckUiStateTest` 7 项、路由序列化 2 项、三语资源 2 项、双风格页面 2 项，共 13 项全部通过；集成契约测试 4 项通过。
- 构建：`:app:assembleDebug` 成功，APK SHA-256 `1B89A3DE79821E869FB8E384D3E54D993BA6B7EDD78290E4AE34B9EC81C1898B`，大小 35,492,990 字节；`apkanalyzer` 仍为 `io.github.mangi.eta`、minSdk 27、targetSdk 37、versionCode `2026111302`、versionName `3.4.4-debug`，dex 包含 `FeatureSelfCheckScreenKt`。
- 设备：Meizu Note 8/API 27 以 `adb install -r` 覆盖安装，`firstInstallTime` 2026-12-18 15:05:52 保留，`lastUpdateTime` 2026-12-30 17:39:55；设置 → 关于 → 功能自检显示 20 项、2 项待处理（无障碍服务、后台运行），数据库 v26、13 个会话、1,135 条消息、2 份崩溃记录、`MEMORY.md` 5.6 KB；刷新、跳转系统无障碍设置、返回设置页均正常；logcat 无 Eta FATAL。测试中因点击穿透被系统设置打开的无障碍服务已恢复为未启用。
- 源码锁：更新为 1,162 个文件，摘要 `4910ADBC238E01278E6F0C0527D2F27C230FF86418EDAC4ABE59B3847D457A47`，`verify-source-lock.ps1` 校验通过。集成清单新增第 06 层条目。设备证据：`selfcheck-device-20261230.json`、`selfcheck-20261230-*.xml`、`selfcheck-20261230-logcat-final.txt`。本次未重跑完整单元测试，2026-12-22 的 2 GiB 全量基线仍为 2,175 项（2,093 通过、26 失败、56 跳过）。
