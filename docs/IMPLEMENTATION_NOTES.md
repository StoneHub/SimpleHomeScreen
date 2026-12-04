# Simple Home implementation status

Last reviewed: 2026-12-04

Simple Home is an Android 13+ launcher actively executing its gate-verified restart plan. The core domain and persistence foundations are implemented and unit-tested; the UI shell, widget lifecycle hardening, category override controls, and full device acceptance are in progress.

The decision-complete restart plan and checkpoint ledger live in [`restart-plan.html`](restart-plan.html). [`SIMPLE_HOME_LAUNCHER.md`](SIMPLE_HOME_LAUNCHER.md) is the compact product and engineering brief.

## Current baseline

- Android application ID: `com.stonecode.simplehomescreen`
- Minimum SDK: 33 (Android 13)
- Compile and target SDK: 36
- Build matrix: AGP 9.1.0, Gradle 9.3.1, Kotlin 2.2.10
- Compose libraries use BOM `2024.09.03`; individual Compose artifacts do not declare competing versions.
- Java and Kotlin bytecode target JVM 17.
- The Kotlin Compose plugin owns compiler configuration; there is no legacy `composeOptions.kotlinCompilerExtensionVersion` setting.
- Widget binding uses the platform consent flow. The app does not request the signature-only `BIND_APPWIDGET` permission.

## Locked visual & surface decisions

- **Live wallpaper + polarized dual-alpha acrylic:** `HomeActivity` displays the user's Android wallpaper behind two opposing polarized alpha masks (light specular frost + opposing contrast veil, with optional API 33+ blur-behind) and Material 3 Dynamic Color.
- **Navigation layout setting:** Users can switch live between **Minimal** (clean page header + bottom dots) and **Category Strip** (scrollable bottom shortcuts to Dashboard and categories).
- **Ship-ready bar:** Treated as release-quality public software even when used primarily as a personal daily driver.

## What is implemented vs. remaining

Implemented and unit-tested:
- Pure domain engines (`AppId`, `CategoryRuleEngine`, `LauncherCategoryRules`, `UsageRanking`, `DashboardPlacementEngine`).
- Versioned, fsynced atomic `workspace.json` persistence with v0 migration backup and `RecoveryRequired` reporting.
- Saved Dashboard pages with pin/remove and cross-page app moves, unplaced overflow preservation, and transactional `DashboardEditSession` move/resize editing with RTL & accessibility actions.
- Flow-backed `PreferencesStore` (columns, category visibility, navigation layout, dismissible usage prompt, onboarding flag).
- Adaptive + Android 13 monochrome launcher icon, `SimpleHomeTheme`, polarized acrylic backdrop, and retired prototype FAB/tab chrome.

Still remaining for V1:
- Move workspace file I/O off the main thread into a repository.
- Device-verify dashboard move/resize gestures and widget redraw (Gate 5).
- Harden complete widget lifecycle (guarded `updateAppWidgetSize`, `targetCellWidth`/`targetCellHeight`, orphan ID reconciliation, stale-provider repair, ≥3 providers verified — Gate 6).
- Add category override UI, domain-level `SearchEngine` across label/package/category, Back priority order, work-profile `startAppDetailsActivity`, and density-aware `IconCache`.
- Implement guided first-run flow, actionable failure/recovery UI, column-reflow confirmation, and safe cloud-backup exclusion for device-local widget/profile IDs (Gate 7).
- Compose UI tests, AGP 9 flag cleanup, R8 release build, and physical-device smoke test (Gate 8).

## Development gates

Work proceeds in this order. A failed gate is recorded and fixed before moving on.

1. Android Studio sync and debug build.
2. Domain model, versioned persistence, and preference migration.
3. Static Compose state previews approved in Android Studio.
4. App discovery, categories, profile identity, and usage ranking on device.
5. Dashboard placement and editing on device.
6. Complete widget lifecycle with multiple providers.
7. Integrated launcher navigation, settings, recovery states, and reboot restoration.
8. Release build and installed-artifact smoke test.

## Verification record

Do not convert checklist items into completion claims without evidence. Record the date, device or Android Studio surface, build variant, command or interaction, and result in the HTML checkpoint ledger.

For command-line verification, keep logs under `build/codex-logs/` and inspect focused excerpts. Android Studio and the installed app on Monroe's device remain the visual and behavioral authority.
