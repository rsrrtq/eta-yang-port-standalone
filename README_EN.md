# Eta × Yang 3.3 — Selected Feature Ports to Eta 3.4.4

> Selected features from the *Yang modified 3.3.0* patch stack, re-implemented against the architecture of **official Eta 3.4.4**. The latest result is the layer 06 **Feature Self-Check** page.

This repository contains the buildable full source tree (official Eta 3.4.4 + completed ports), porting records, a diff patch and API 27 device acceptance evidence.

- Baseline: official Eta 3.4.4 (`io.github.mangi.eta`, minSdk 27, targetSdk/compileSdk 37, Room schema 26), GPL-3.0.
- Latest result (2026-12-30): layer 06 Feature Self-Check implemented, tested, built and accepted on an Android 8.1 / API 27 device.

## Latest result: Feature Self-Check (layer 06)

Entry: **Settings → About → Feature self-check**. Dual UI style (COUI / MIUIX), a *Run check again* action, and actionable items that open the relevant system settings (Root opens *System Enhance*).

20 checks in 3 groups:

- **① Permissions and environment (7)**: overlay, notifications, notification access, accessibility service, background running, usage access, Root.
- **② Data and storage (4)**: database (schema v26 against expected 26, conversation/message counts), crash records, memory auto-compact (hot/cold sizes), shared folders.
- **③ Built-in features confirmed in this package (9)**: tool serialization lock, attach replay deduplication, context compaction, hot/cold memory archive, chat draft persistence, crash recording, metadata-only chunked text reads, corrupt-record tolerance, multi-session concurrency.

Implementation: [FeatureSelfCheckUiState.kt](source/app/src/main/kotlin/io/github/mangi/eta/ui/model/FeatureSelfCheckUiState.kt), [FeatureSelfCheckCollector.kt](source/app/src/main/kotlin/io/github/mangi/eta/ui/screens/selfcheck/FeatureSelfCheckCollector.kt), [FeatureSelfCheckScreen.kt](source/app/src/main/kotlin/io/github/mangi/eta/ui/screens/selfcheck/FeatureSelfCheckScreen.kt); wired into `AppRoute.FeatureSelfCheck`, route titles, the Settings entry and zh-Hans / zh-Hant / en strings.

Not imported: the old recent-session capsule list and static claims for Yang-only features absent from 3.4.4 (automatic backup, usage statistics, virtual screen). Room schema stays at 26 and the build identity is unchanged.

## Verification (2026-12-30)

- Targeted host tests: **13/13 passed** (`FeatureSelfCheckUiStateTest` 7, `AppRouteSerializationTest` 2, `LocaleResourcesTest` 2, `UiStyleThemeAndScreensTest` 2); integration contract tests **4/4 passed**.
- `:app:assembleDebug` succeeded; APK SHA-256 `1B89A3DE79821E869FB8E384D3E54D993BA6B7EDD78290E4AE34B9EC81C1898B`, 35,492,990 bytes.
- Source lock: 1,162 files verified; manifest SHA-256 `4910ADBC238E01278E6F0C0527D2F27C230FF86418EDAC4ABE59B3847D457A47`.
- API 27 device (Meizu Note 8): covered install over retained data; page showed 20 items with 2 pending (accessibility, background); database v26 / 13 conversations / 1,135 messages, 2 crash records, `MEMORY.md` 5.6 KB; refresh, jump to Accessibility settings and back navigation worked; no Eta FATAL in logcat.
- The full Debug suite was not rerun for this port; the 2026-12-22 2 GiB baseline remains 2,175 tests (2,093 passed, 26 failed, 56 skipped). See [docs/baseline-full-suite-20261222/summary.md](docs/baseline-full-suite-20261222/summary.md).

Evidence: [evidence/selfcheck-20261230/](evidence/selfcheck-20261230/) (device serial redacted).

## Repository layout

```text
README.md / README_EN.md     Project overview (Chinese / English)
CREDITS.md                   Sources, references and credits
LICENSE                      GPL-3.0 (inherited from Eta)
source/                      Full source tree (official Eta 3.4.4 + ports; 1,162 files)
docs/                        Port record, acceptance status, remaining issues, inventory, source lock
docs/patches/                Diff patch from official 3.4.4 and apply instructions
evidence/selfcheck-20261230/ Test/build logs, device JSON, UI XML dumps, logcat
evidence/verification/       Source-lock and integration verification scripts
```

## Build

Requires JDK 25 and Android SDK (compileSdk 37, NDK `30.0.16248370`). From `source/`:

```bash
./gradlew :app:assembleDebug
```

Or apply [docs/patches/eta-3.4.4-yang-port.patch](docs/patches/eta-3.4.4-yang-port.patch) to the official 3.4.4 sources (see [docs/patches/README.md](docs/patches/README.md)).

## References

- Official Eta — <https://github.com/Mangi-11/Eta> (version 3.4.4, author 蛮吉 / Mangi-11, GPL-3.0).
- Yang modified 3.3.0 patch pack — 31 layered patches and feature commits, based on the Eta PR #142 feature set (<https://github.com/Mangi-11/Eta/pull/142>); original features were developed on 3.2.0 (`d840f06`) and adapted to 3.3.0 (`9de3a3f`). The old patches are not replayed; selected behavior is re-implemented for 3.4.4.
- Origin session — DeepSeek Harness session `session-79f8e294-60d5-4e9f-adc2-b6c73ab8daf8` (continuing `session-2d66e2c9-8058-4b98-bfe0-1dfd3628a6c2`).

See [CREDITS.md](CREDITS.md) for details. Licensed under GPL-3.0 ([LICENSE](LICENSE)).
