# Simple Home implementation status

Last reviewed: 2026-12-23

Simple Home is an Android 13+ launcher actively executing its gate-verified restart plan. The home screen, the search, the categories and their persistence are implemented and tested; widget lifecycle hardening, the guided first run, recovery UI and full device acceptance remain.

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

- **Live wallpaper + polarized dual-alpha acrylic:** `HomeActivity` displays the user's Android wallpaper behind two opposing polarized alpha masks (light specular frost + opposing contrast veil) and Material 3 Dynamic Color. The wallpaper itself is not blurred.
- **Navigation layout setting:** Users can switch live between **Minimal** (clean page header + bottom dots) and **Category Strip** (scrollable bottom shortcuts to Dashboard and categories).
- **Two things on the home screen:** what the user pinned, and a list that organizes itself. The list never moves a pin, and it always has the same size, so nothing around it moves either. Which apps fill its rows changes only while nobody is looking or on the return to the home screen.
- **The search belongs to the thumb:** its field is at the bottom, on top of the keyboard, and the best match is right above it. The sheet is part of the home screen's own window, so it knows where the keyboard is on every frame. Material's bottom sheet opens a window of its own.
- **Ship-ready bar:** Treated as release-quality public software even when used primarily as a personal daily driver.

## What is implemented vs. remaining

Implemented, and covered by unit tests or by UI tests on an emulator:
- Pure domain engines: `CategoryRuleEngine` with `LauncherCategoryRules`, `UsageRanking` for category pages, `AppLikelihood` and `buildHomeList` for the app list, `AppSearch`, and `buildDashboardFlowBands` for the layout of a dashboard page.
- Versioned, fsynced atomic `workspace.json` persistence with v0 migration backup and `RecoveryRequired` reporting. Items arranged on the grid of 0.2.0 load in reading order.
- Dashboard pages with small, medium and large widgets and apps flowing around them, each page with its own name, icon size and place for the pins (top or bottom). Edit mode collects changes in a draft, which is saved or dropped as a whole.
- The app list, below the pins on a narrow screen and beside them on a wide one. `HomeListReplayTest` replays simulated phone use against simpler rules, to show that a change to `AppLikelihood` helps.
- The home screen's way from one screen of a folding phone to the other, see [Folding](#folding).
- The sheet with every app and the search, a dock of up to six apps, hidden apps, manual category overrides, the user's own categories, and widgets on category pages.
- Flow-backed `PreferencesStore` (columns, icon size per page, bottom bar tabs, category visibility, hidden apps, navigation layout, onboarding flag).
- R8 release builds through `.github/workflows/release.yml`. Run it by hand on a branch for a signed APK without a release.

Still remaining for V1:
- Move initial workspace file load off the main thread (saves now serialize off the main thread through a process-wide repository).
- Harden the widget lifecycle: widget ids that nothing uses, widgets whose app is gone, and a check with at least three providers (Gate 6).
- `IconCache` still renders every icon at 160 px (updated-app icons are now evicted on package callbacks and keyed by `userSerial`).
- Guided first-run flow, actionable failure and recovery UI, and safe cloud-backup exclusion for device-local widget and profile ids (Gate 7).
- AGP 9 flag cleanup, and UI tests in CI, which only runs unit tests and lint (Gate 8).
- A check on a physical Fold, above all of how smoothly it folds: an emulator draws that far slower than a phone. On a foldable emulator, unfolding keeps the search with its text and keyboard, All Apps and edit mode; an open menu closes.

## Folding

On a phone that opens like a book, the home screen follows the hinge from the front screen to the inner one and back.

- `FoldMotion` turns the angle of the hinge into `swap`: 0 where the home screen is at rest, 1 where one screen takes over from the other. A phone left half open counts as at rest too, so nothing stays blurred.
- `foldGlass` shows the moving half of the phone as a pane of frosted glass in front of a picture that stays where it is. The right half of the inner screen lies where the front screen was.
- `gliding` moves a thing from its place on the front screen to its place on the inner one, under the same key on both. What the front screen does not have fades in.
- `HomeActivity` takes a new screen without restarting, because a restart would lose all this halfway. The two screens can differ in more than their size, so the manifest lists everything that belongs to a screen.
- The first picture on the other screen stays for `LIGHT_UP_MILLIS`, since that screen is still dark at first and no app is told when it lights up. If the start of the movement is missing on a real phone, make it longer.
- Samsung's phones only report 0, 90 and 180 degrees, five times a second. The sensors with the exact angle are for Samsung's own apps. Opened slowly, a Galaxy Z Fold said 90 two to three seconds before the inner screen came on. Opened fast, the screen can be first. Closed, it said 90 only 0.2 seconds before the screen went dark. So on such a phone the front screen keeps changing until the inner one takes over, the inner one then moves at its own pace, and nothing moves while the phone is folded.

What it cannot do: an app cannot blur the wallpaper, so a haze in the wallpaper's own color covers it. The phone decides when a screen goes on or off, and if closing it locks it, only the inner screen's part is seen. Nothing moves while the phone is on its side, with animations turned off in Android, or on a phone that folds the other way.

To look at one angle, start a foldable emulator, make `REST_MILLIS` longer and turn the hinge with `adb emu sensor set hinge-angle0 100`. An emulator reports every angle, so also try it like a Samsung: `adb shell cmd device_state state 0` keeps the front screen on, set the hinge to 90, and `adb shell cmd device_state state reset` brings on the inner screen.

## Store text and pictures

The F-Droid hub (`StoneHub/fdroid`) reads `fastlane/metadata` from `master` each time it builds, not from the release tag. So the description and the pictures there have to match the released version: change them together with a release, not before. `changelogs/<versionCode>.txt` only shows once that version is out, so it can be written ahead.

The text and pictures were last updated for 0.3.0. The pictures are copies of those in `docs/screenshots`.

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
