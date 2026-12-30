# Remaining issue disposition — 2026-12-19

This matrix supersedes the pre-recovery statements that described acceptance as having no build tree. The current acceptance build root is `acceptance/eta-source-tree/`, an official Eta 3.4.4 baseline with low-SDK compatibility fixes and selected Yang behavior ports documented in `YANG_PORT_ETA_3.4.4.md`.

| ID | Current disposition | Evidence / next action |
|---|---|---|
| P-001 | **Resolved for the official baseline** | `acceptance/eta-source-tree/` contains Gradle wrapper, settings, version catalog, `app/build.gradle.kts`, Manifest and source. `:app:assembleDebug` succeeds. This does not claim a three-source merge. |
| P-002 | **Open for Yang merge; not applicable to current baseline** | Yang `源码-30` still declares minSdk 33. The current acceptance baseline remains minSdk 27. A merge specification is required before changing the baseline build. |
| P-003 | **Open for Yang merge; not applicable to current baseline** | Yang references `libs.miuix.icons`, while the official catalog does not define that alias. No Yang build layer was imported. |
| P-004 | **Fixed** | `AssistantSpeechForeground` uses `startForegroundCompat`; API 27/28 use the two-argument overload and API 29+ use the typed overload. `ForegroundServiceCompatTest` covers API 27 and 29. The in-app API27 acceptance probe passed. |
| P-005 | **Fixed** | `ReadAloudPlaybackService` uses the same compatibility helper. Host test coverage, a fresh Debug build and the in-app API27 acceptance probe passed. |
| P-006 | **Open for Nexo merge; not applicable to current baseline** | Nexo has a different application id, namespace, minSdk and 21-module layout. It has not been overlaid onto Eta. |
| P-007 | **Partially resolved; feature ports underway** | Yang 03 hint subset, 04 crash-recording subset (with 08 seven-day retention), 05 runtime attach replay plus mutating-tool serialization subsets, 06 feature self-check subset, 09 memory auto-compact setting subset, 17 metadata-only subset, 19, 22/23 per-conversation draft persistence subset, 26, 27–29 memory archive compaction and 30 behavior have been adapted to 3.4.4. Room remains at schema 26 and the build identity is unchanged. The remaining layers are recorded with compatibility reasoning in `YANG_PORT_ETA_3.4.4.md`; this is not a full merge. |
| P-008 | **Fixed and API 27 page-retested** | Readiness checks catch `IOException`/`SecurityException`. The installed fix opened Settings > Linux 工具环境 and displayed Debian 13 without an Eta crash. |
| P-009 | **Mitigated in code; broad visual coverage remains open** | All four RuntimeShader capability probes now short-circuit below API 33 before calling Miuix blur. `PlatformVisualCapabilitiesTest` covers the pre-API33 boundary; API 27 main Activity and Linux settings page launched after the fix. Full theme/blur/floating-window coverage remains pending. |
| P-010 | **Partially resolved for the official baseline; Yang merge remains open** | Current official Manifest retains its override declarations and the integration gate checks them. Yang's alternate Manifest and extra permissions have not been selected for the acceptance baseline. |

## Current build and device state

- Current APK: `eta-source-tree/app/build/outputs/apk/debug/Eta-v3.4.4-debug.apk`
- Current APK SHA-256: `1B89A3DE79821E869FB8E384D3E54D993BA6B7EDD78290E4AE34B9EC81C1898B`
- Current APK size: 35,492,990 bytes
- Device: Meizu Note 8, Android 8.1/API 27, serial `<redacted-device-serial>`
- Installation: current build covered-installed over existing data via `adb install -r`; package not uninstalled and `firstInstallTime` 2026-12-18 15:05:52 preserved (lastUpdateTime 2026-12-30 17:39:55). Device versionCode `2026111302`, minSdk 27, targetSdk 37; Room schema 26.
- Host tests: the 2026-12-22 full Debug baseline completed 2,175 tests (2,093 passed, 26 failed, 56 skipped) at 2 GiB test-worker heap; the 26 failures are host-environment constraints plus one accepted malformed-JSON assertion. The Yang 06 self-check port adds 13 targeted tests, all passing: `FeatureSelfCheckUiStateTest` 7/7, `AppRouteSerializationTest` 2/2, `LocaleResourcesTest` 2/2 and `UiStyleThemeAndScreensTest` 2/2. Integration contract tests 4/4 pass.
- Source lock: 1,162 files, verified by `acceptance/verify-source-lock.ps1`; manifest SHA-256 `4910ADBC238E01278E6F0C0527D2F27C230FF86418EDAC4ABE59B3847D457A47`
- API27 foreground acceptance: recording/playback/readAloud all passed in-app; cleanup completed
- Latest Linux page evidence: `remaining-issues-linux-20261219.xml`, `remaining-issues-logcat-20261219.txt`, `remaining-issues-activity-20261219.txt`; Debian 13 page visible, Eta PID observed, and no relevant Eta crash pattern in the run log
- Draft restoration device evidence: `eta-draft-device-20261219.json`, `eta-draft-final0-20261219.xml`, `eta-draft-final1-20261219.xml`; typed draft survived `kill -9` and process relaunch, then the test draft was cleaned.
- Memory auto-compact device evidence: `yang-port-device-20261219.json` and `yang-port-device-20261219-memory*.xml`; the switch was shown on the memory page, toggled off and back on, and the new preference key was persisted. `files/memory` did not exist before or after, so no user memory content was touched.
- USB API27 recheck and compaction evidence: `usb-20261222-device.json`, `usb-20261222-memory-hot.md`, `usb-20261222-memory-archive.md`, `usb-20261222-memory-fixture.md`, `usb-20261222-foreground.json`, `usb-20261222-logcat.txt`; foreground probe passed, auto-compact toggle persisted, and a temporary synthetic 61,190-byte MEMORY.md compacted to 26,494-byte hot + 34,912-byte archive on startup. The synthetic memory files were removed; memory page returned to 0 B.
- Feature self-check device evidence: `selfcheck-device-20261230.json`, `selfcheck-20261230-*.xml`, `selfcheck-20261230-logcat-final.txt`. Settings → About → 功能自检 showed 20 items with 2 pending (accessibility, background), database v26 / 13 conversations / 1,135 messages, 2 crash records, and `MEMORY.md` 5.6 KB; refresh worked, the accessibility item opened the system Accessibility settings, and the back arrow returned to Settings. No Eta FATAL appeared in the captured log; the accessibility service setting changed by the tap-through was restored afterwards.

## Acceptance limits

The real microphone, read-aloud and assistant overlay foreground-service flows still require in-app triggers and suitable permissions/API keys. The three-source merge findings remain open until an explicit target tree and patch precedence are provided.
