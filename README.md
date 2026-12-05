<p align="center">
  <img src="docs/assets/icon.png" alt="Simple Home icon" width="96" />
</p>

<h1 align="center">Simple Home</h1>

<p align="center">
  A calm, dashboard-first Android 13+ launcher with a user-owned home grid and deterministic category pages.
</p>

---

## Product Philosophy

- **Stable Dashboard:** Pin apps and widgets to an editable grid. Drag app shortcuts to the edge in edit mode to move between Dashboard pages. Placements survive a restart. Hold empty space to edit, add a widget or rename the page; in edit mode, **Auto sort** reorders a page by smart ranking, most used, last used, name or icon color. Category pages can hold their own widgets too.
- **Deterministic Category Pages:** Installed apps are organized locally from Android metadata, maintained package rules and name keywords—no cloud sync, no opaque ML—into Games, Work & Finance, Communication, Media, Shopping & Food, Smart Home & Devices, AI, Health & Fitness, Tools, Personal Apps and Other. Hold any app and choose **Move to category** to put it somewhere else or in a new category of your own; hold empty space on your own category's page to rename or delete it. Optional usage access ranks apps *within* each category.
- **Polarized Acrylic Surface:** Shows your live Android system wallpaper through a two-layer polarized acrylic backdrop (opposing light-catching frost and contrast absorption layers) with separate light and dark treatments.
- **Configurable Navigation:** Switch live in Settings between a **Minimal** header + indicator dots or a horizontal **Category Strip** at the bottom.
- **Searchable All-Apps Drawer & Work-Profile Identity:** Profile-safe `AppId` (`componentName` + `userSerial`) keeps personal and work-profile apps distinct across grids, ranking, and persistence.

## Screenshots

Captured on an Android 17 emulator from the current build.

| Dashboard | Long-press menu | Edit mode |
| :---: | :---: | :---: |
| <img src="docs/screenshots/dashboard.png" alt="Dashboard page named Daily with apps, a clock widget and the glass category strip" width="240" /> | <img src="docs/screenshots/long-press-menu.png" alt="Glass menu from holding empty space: Edit dashboard, Add widget, Rename page" width="240" /> | <img src="docs/screenshots/edit-mode.png" alt="Dashboard edit mode with move and resize handles" width="240" /> |
| **Auto sort** | **Category page** | **All Apps drawer** |
| <img src="docs/screenshots/auto-sort.png" alt="Auto sort menu: Smart, Most used, Last used, Alphabetical, Icon color" width="240" /> | <img src="docs/screenshots/category-page.png" alt="Communication category page with its title" width="240" /> | <img src="docs/screenshots/app-drawer.png" alt="Searchable All Apps drawer" width="240" /> |

<p align="center">
  <img src="docs/screenshots/settings.png" alt="Settings: layout, grid columns and category toggles" width="240" />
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
```

## Architecture

- `domain/` — Pure Kotlin models and engines (`AppId`, `CategoryRuleEngine`, `DashboardPlacementEngine`, `UsageRanking`) with zero Android dependencies.
- `storage/` — Versioned, fsynced atomic `workspace.json` persistence, v0 migration with backup, transactional `DashboardEditSession`, and Flow-backed `PreferencesStore`.
- `core/` — Platform adapters (`LauncherAppSource`, `AndroidUsageStats`, `IconCache`, `SearchEngine`).
- `widgets/` — `AppWidgetHost` / `WidgetController` lifecycle and Compose hosting.
- `ui/` — Jetpack Compose home screen, polarized acrylic backdrop, editable dashboard grid, drawer, and settings.

## License

MIT — see [`LICENSE`](LICENSE).
