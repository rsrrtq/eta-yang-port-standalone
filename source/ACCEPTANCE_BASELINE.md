# Acceptance build-source baseline

**Initial baseline date:** 2026-12-19  
**Current project root:** `acceptance/eta-source-tree/`  
**Source origin:** `../../官方Eta-3.4.4/` (the local Eta 3.4.4 project)

## Project and lock

This is an independent single-module Gradle source tree based on official Eta 3.4.4. It includes the wrapper, settings, version catalog, application module, Manifest, main source, tests, documentation, and native build inputs. It omits machine-local `local.properties`, caches and generated build outputs. Original acceptance evidence and APKs remain in place.

The source directory had no Git metadata, so there is no verifiable commit id. `../SOURCE_LOCK.json` pins the current source inputs with a SHA-256 manifest digest; `../verify-source-lock.ps1` checks additions, removals and content changes while excluding generated directories. Run from `acceptance/`:

```powershell
powershell -ExecutionPolicy Bypass -File .\verify-source-lock.ps1
```

## Build coordinates

| Setting | Value |
|---|---|
| applicationId / namespace | `io.github.mangi.eta` |
| minSdk / targetSdk / compileSdk | 27 / 37 / 37 |
| versionName / versionCode | `3.4.4` / `2026111302` |
| ABI filter | `arm64-v8a` |
| Gradle wrapper / Android Gradle Plugin | 9.7.1 / 9.5.1 |
| Kotlin / KSP | 2.4.21 / 2.3.13 |
| Java toolchain / NDK | 25 / 30.0.16248370 |

This machine uses `E:\Android\Sdk` and JDK 25. For another machine, install the listed SDK/NDK and configure `ANDROID_HOME` or a local-only `local.properties`; do not commit machine-specific paths.

## P-008 fix (2026-12-19)

`linuxPackageProfileReady` now treats unreadable profile-marker checks as not ready instead of propagating permission errors: it catches `IOException` (including `FileNotFoundException`) and `SecurityException` around both the file-type check and marker read. This prevents the Linux environment page's readiness probe from crashing when rootfs files have root ownership or incompatible SELinux labels. The check does not change file permissions or write into the rootfs.

A regression test covers `FileNotFoundException`, `SecurityException`, and the success case. All 11 tests in `AlpineEnvironmentInstallerTest` passed. The test JVM needed a temporary 256 MB heap limit and Git for Windows' `sh` added to PATH for the host-only POSIX-shell test; these were not committed as project configuration. The full unit-test suite was not rerun.

## API 27 foreground-service compatibility (2026-12-19)

`AssistantSpeechForeground` and `ReadAloudPlaybackService` now call the shared `startForegroundCompat` helper. API 27 and 28 use the legacy two-argument `startForeground(id, notification)` overload; API 29 and above use the typed three-argument overload. `AgentExecutionService` already had its own API 34 guard and was left unchanged. `ForegroundServiceCompatTest` covers API 27 and API 29 with Robolectric; both tests passed.

## Fixed Debug APK

A post-fix `:app:assembleDebug` build succeeded on 2026-12-19. The output is `app/build/outputs/apk/debug/Eta-v3.4.4-debug.apk` (35,275,905 bytes; SHA-256 `EDFF77B7FB363779753690BD269D8E75A0591BBF4C1F2EFB01DD11437483C1C7`). `apkanalyzer` confirms application id `io.github.mangi.eta`, minSdk 27, targetSdk 37, version `3.4.4-debug`, versionCode `2026111302`.

The APK contains P-008, API 27 foreground-service compatibility, and pre-API33 RuntimeShader guards. It was covered-installed on the Meizu Note 8 through `mcp-mt mt_apk_install` without clearing app data or uninstalling the package. The debug-only in-app acceptance activity called production recording, playback and read-aloud foreground promotion paths and returned `passed=true` on SDK 27; it performs no audio capture or network request and cleans up its services.

For provenance, before the P-008 source change the initial baseline build had SHA-256 `B227178CB30FE6672F6A7BFA7C55AD1B2AF9FA3AFB93A8306471009969BE437B`; its 481 ZIP entry payloads matched those of the then-current archived reference APK (SHA-256 `62FE917D296AE0640C7CDA9C3E795B6774C0F53F9BB9472DEBC6ED978FCDA136`). The post-fix APK necessarily contains changed code and has not been asserted byte-identical or payload-identical to that older APK. The historical status report's `bdab56d...` hash also differs from the currently archived reference; that record remains preserved for reconciliation.

## Low-SDK visual compatibility and integration gates (2026-12-19)

All RuntimeShader/Miuix blur probes now call `runtimeShaderSupportedForDevice()`, which returns false before API 33 without entering the blur library. `PlatformVisualCapabilitiesTest` covers the pre-API33 boundary. `acceptance/verify-integration.py` validates the official target's application identity, minSdk/targetSdk/compileSdk, Manifest override libraries, Nexo provider authority separation and the complete 01–31 Yang layer inventory. The tool intentionally does not apply Yang 3.3 patches to the 3.4.4 tree; it records SHA-256 and repeated paths so a later semantic port is reviewable.

## Integration boundary

The current tree started as the official Eta baseline plus the narrowly scoped P-008 readiness fix, API 27 foreground-service compatibility fix, and regression tests. It now also carries selected Yang 3.3 behavior ports (including 05 tool serialization, 09 memory auto-compact setting and 27–29 memory archive compaction) documented in `../YANG_PORT_ETA_3.4.4.md`. Nexo and the Yang family's ordered patch snapshots are not merged wholesale; this does not claim to be the final three-source integration. Other known acceptance findings, full unit-test regression and device dynamic verification for the remaining foreground-service paths remain outstanding.

## Useful commands

From `acceptance/eta-source-tree/`:

```powershell
.\gradlew.bat --no-daemon :app:assembleDebug
.\gradlew.bat --no-daemon :app:testDebugUnitTest --tests 'io.github.mangi.eta.agent.terminal.AlpineEnvironmentInstallerTest'
```
