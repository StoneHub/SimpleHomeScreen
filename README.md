<p align="center">
  <img src="docs/assets/icon.png" alt="Simple Home icon" width="96" />
</p>

<h1 align="center">Simple Home</h1>

<p align="center">
  A calm Android 13+ launcher: a dashboard you arrange yourself, an app list that organizes itself, and a search that stays above the keyboard.
</p>

---

## Product Philosophy

- **Stable Dashboard:** Pin apps and widgets to one or more pages. Widgets come in three sizes and the apps flow around them. Nothing moves unless you move it, and everything survives a restart. Hold empty space to add a widget, rename the page, change its icon size (pinching does that too) or edit it: reorder items, move them to another page, or let **Auto sort** order the apps by smart ranking, most used, last used, name or icon color.
- **Self-Organizing App List:** Below the dashboard, or beside it on an unfolded phone: the five apps you most likely want now, and the five you used last. The guesses come from when you usually open each app and are worked out on the phone. Apps you pinned or docked are left out, so nothing shows up twice. It needs usage access, which is optional.
- **Moves With the Hinge:** On a phone that opens like a book, the home screen glides from the front screen to the inner one as you open it. The moving half looks like frosted glass on the way. It follows the hinge, also while you close the phone, if the phone tells apps the angle. Samsung's only say closed, half open and flat, so there it opens at its own pace.
- **Search Above the Keyboard:** Swipe up and type. The search field rides on the keyboard with the best match right above it, and Enter opens that match. It finds names, initials ("gm" for Google Maps) and names with a typo. The All Apps button opens the same sheet without the keyboard, to look through every app.
- **Deterministic Category Pages:** Installed apps are organized locally from Android metadata, maintained package rules and name keywords—no cloud sync, no opaque ML—into Games, Work, Finance, Communication, Media, Shopping & Food, Smart Home & Devices, AI, Health & Fitness, Tools, Personal Apps and Other. Hold any app and choose **Move to category** to put it somewhere else or in a new category of your own; hold empty space on your own category's page to rename or delete it. Optional usage access ranks apps *within* each category.
- **Polarized Acrylic Surface:** Shows your live Android system wallpaper through a two-layer polarized acrylic backdrop (opposing light-catching frost and contrast absorption layers) with separate light and dark treatments.
- **Configurable Navigation:** Switch live in Settings between a **Minimal** header + indicator dots or a horizontal **Category Strip** at the bottom.
- **Work-Profile Identity:** Profile-safe `AppId` (`componentName` + `userSerial`) keeps personal and work-profile apps distinct across pages, ranking, and persistence.

## Screenshots

Captured on an Android 16 emulator from the current build. The apps with letters for icons are made up.

| Home screen | Search | All Apps |
| :---: | :---: | :---: |
| <img src="docs/screenshots/dashboard.png" alt="Home screen: a clock widget and five pinned apps, and below them a panel with the rows Likely now and Recent" width="240" /> | <img src="docs/screenshots/search.png" alt="Search for ca: the results are between the top of the screen and the search field, which sits on the keyboard" width="240" /> | <img src="docs/screenshots/app-drawer.png" alt="All Apps: suggestions, then every app from A to Z, with the search field at the bottom" width="240" /> |
| **Edit mode** | **Long-press menu** | **Category page** |
| <img src="docs/screenshots/edit-mode.png" alt="Edit mode: every item has a frame, and a widget has buttons for its size" width="240" /> | <img src="docs/screenshots/long-press-menu.png" alt="Menu from holding empty space: Add widget, Edit dashboard, Move pins to bottom, Rename page and icon sizes" width="240" /> | <img src="docs/screenshots/category-page.png" alt="Category page with its title" width="240" /> |

<p align="center">
  <img src="docs/screenshots/settings.png" alt="Settings: layout, grid columns, bottom bar tabs and category toggles" width="240" />
</p>

## Status

Simple Home is in active pre-V1 development following an honest, gate-verified restart plan.

- Product & engineering brief: [`docs/SIMPLE_HOME_LAUNCHER.md`](docs/SIMPLE_HOME_LAUNCHER.md)
- Implementation status: [`docs/IMPLEMENTATION_NOTES.md`](docs/IMPLEMENTATION_NOTES.md)
- Restart specification & verification ledger: [`docs/restart-plan.html`](docs/restart-plan.html)

## Requirements & Build

- **Android:** 13+ (`minSdk 33`, `compileSdk` / `targetSdk 36`)
- **Toolchain:** Gradle 9.3.1, Android Gradle Plugin 9.1.0, Kotlin 2.2.10, JDK 17

```bash
# Run unit tests
./gradlew testDebugUnitTest

# Run Android lint
./gradlew lintDebug

# Build debug APK
./gradlew assembleDebug

# Run the UI tests. Name the emulator, or a connected phone gets the test build too.
ANDROID_SERIAL=emulator-5554 ./gradlew connectedDebugAndroidTest
```

`scripts/gradle.sh` takes the same tasks and prints only the result or the errors. Use it instead of piping `./gradlew` through `tail` or `grep`, which reports success for a failed build.

## Architecture

- `domain/` — Pure Kotlin models and engines (`AppId`, `CategoryRuleEngine`, `AppLikelihood` and `buildHomeList`, `AppSearch`, `UsageRanking`) with zero Android dependencies.
- `storage/` — Versioned, fsynced atomic `workspace.json` persistence, v0 migration with backup, the edits of the dashboard (`DashboardFlowOperations`), and Flow-backed `PreferencesStore`.
- `core/` — Platform adapters (`LauncherAppSource`, `AndroidUsageStats`, `IconCache`).
- `widgets/` — `AppWidgetHost` / `WidgetController` lifecycle and Compose hosting.
- `ui/` — Jetpack Compose home screen: dashboard with its edit mode, app list, category pages, the sheet with every app and the search, acrylic backdrop, and settings.

## License

MIT — see [`LICENSE`](LICENSE).
