# v0.3.0 Handoff — State & Next Tasks

> **Read this first if you're a fresh agent picking up SimpleHomeScreen v0.3.0.**
> It records what is *verified done* vs. *claimed but unverified*, and the exact
> next steps. Do not trust the "done" list below without re-running the checks it names.

## Update 2026-12-12: the list below is done on branch `feat/v0.3.0`

Everything under "Remaining work", the test harness and ship checklist steps 1 to 4 are done on
`feat/v0.3.0` (one commit per item). The sections below are kept as the record of what was asked.
What is left is step 5 (tag `v0.3.0`) and step 6 (F-Droid), both after the PR merges.

- Swipe-up now works from anywhere on the home screen, not only the dock; see the comment on
  `DrawerSwipe` in `ui/DrawerSwipe.kt` for how and why. A swipe that starts on the system
  gesture bar at the very bottom edge belongs to the system and never reaches the app.
- Instrumented tests: `ANDROID_SERIAL=<emulator serial> ./gradlew connectedDebugAndroidTest`
  (27 tests, passing on `sh_test`). Set `ANDROID_SERIAL` so they never install on a phone.
  CI does not compile or run them.
- Not checked on a physical Fold; the dock was checked on an emulator at Fold screen sizes.

## Current git state (branch `master`, repo `StoneHub/SimpleHomeScreen`)

Unpushed commits, newest first:

| Commit | What it is | Verified? |
|--------|-----------|-----------|
| `c18e757` | Replace hand-authored icons with official Material Symbols | ✅ compile + lint + unit tests + release APK size all verified |
| `869aa41` | Slim the release APK (resource shrinking, locale filter, drop unused icons entry) | ✅ release APK measured at 3.5MB |
| `7a867b3` | Let app labels shrink further before truncating (`MIN_LABEL_SCALE` 0.76→0.70) | ✅ compiles |
| `619cb87` | v0.3.0 core: Finance category, swipe-up drawer, slimmer APK, clearer wallpaper | ✅ unit tests pass |

**Untracked (NOT yet committed):** `app/src/androidTest/` — a Compose UI instrumentation
test harness (4 files). It has a **known-broken draft** (`AppDrawerTest.kt`); see below.
It has **never been compiled or run** — treat it as a starting point, not working code.

## Environment

- **Project:** `/Users/monroe/Developer/GitRepos/SimpleHomeScreen`
- **Remote:** `https://github.com/StoneHub/SimpleHomeScreen.git`
- **SDK:** `sdk.dir=/Users/monroe/Library/Android/sdk`
- **Emulator (for instrumentation tests):** AVD `sh_test` — Pixel 6 profile, android-36,
  google_apis, arm64-v8a. Boot with:
  `emulator -avd sh_test -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect -no-snapshot-save -wipe-data`
- **Phone (real device):** Samsung Galaxy Z Fold 8 Ultra (`SM-F976U1`), Android 17, ADB over TLS.
  **Two devices are usually connected** — always target the Fold explicitly:
  - Fold: `adb-RFGL7122PBK-kMJolz._adb-tls-connect._tcp`
  - Other Samsung: `adb-R5CY74DR4DN-zZHLlm._adb-tls-connect._tcp`
  - adb path: `/Users/monroe/Library/Android/sdk/platform-tools/adb`
- **Phone currently has v0.2.0 (versionCode=5) installed, release-signed.** A debug-signed
  APK will NOT install over it (signature conflict) — needs the release pipeline or an uninstall.
- **F-Droid hub repo:** `StoneHub/fdroid` at `~/Developer/GitRepos/fdroid`
- **Release workflow:** `.github/workflows/release.yml` triggers on tag push `v*`.
  Signing key fingerprint `f4c96834ac4d6fdf1746c0313c66a505ec208ce250cab79e773dced2744a41e1`.
  Fastlane changelogs are named by **versionCode**.

## Build & quality gates (run ALL of these before any commit)

```
./gradlew compileDebugKotlin      # must be clean, no warnings
./gradlew lintDebug               # CI runs this every push; 0 errors required
./gradlew testDebugUnitTest       # unit tests must pass
./gradlew assembleRelease         # confirm APK size (currently 3.5MB unsigned)
```

Current lint baseline: **59 warnings, 0 errors** — all pre-existing (OldTargetApi,
obsolete Gradle/AGP deps, newer-library-available). Do not try to "fix" these as part of
unrelated work; they are the accepted baseline.

## ✅ Verified done (with the evidence)

1. **Finance as its own category** — `DefaultCategories`, `CategoryStrip`,
   `LauncherCategoryRules`, `LauncherCategoryRulesTest` all updated. Unit tests pass.
2. **Swipe-up drawer gesture** — bottom zone `Box` with `detectVerticalDragGestures`
   (32dp threshold) opens the drawer. *NOTE: a known issue remains — see #1 below.*
3. **Suggested apps in drawer (most-used)** — `suggestions` param threaded through
   `AppDrawer`/`AppListWithSections`; usage-stats permission with graceful fallback.
4. **Official Material Symbols icons** (commit `c18e757`) — the hand-authored
   `LocalIcons.kt` (17 hallucinated icons that rendered as broken shapes) was **deleted**
   and replaced with `Icons.Rounded.*` / `Icons.AutoMirrored.Rounded.*` from
   `material-icons-extended`. R8 tree-shakes the dependency back out: **release APK stays
   3.5MB** (verified icon classes + category strings survive in the release dex).
   - `Chat` and `Sort` use `AutoMirrored` variants (RTL-correct, clears deprecation).
   - `shopping_food` uses `ShoppingBasket` (`ShoppingCart` is not in the extended set).
5. **Global window blur removed**, **resume usage-refresh debounced** (15-min throttle),
   **CategoryStrip expanded-pill tabs**, **BottomDock content-hugging**, **DrawerHandlePill**
   replacing the "All Apps" TextButton, **locale filter** migration, **label shrink-before-truncate**.

## 🔧 Remaining work (in priority order)

These came from a Gemini 4 Neon polish audit. **None are fixed yet** except where noted.

### P0 — must fix before shipping
- ~~Hallucinated icons~~ → **DONE** in `c18e757`.
- **Dock left-aligned + clips 6 icons on the Fold.** In `HomeScreen.kt` (~line 549) the
  `BottomDock` sits in a `Column(Modifier.fillMaxWidth())` with no centering, and the
  `BottomDock`'s own `Box` has `widthIn(max = 520.dp)` but no `Alignment.CenterHorizontally`.
  Fix: center the dock horizontally. Verify on a Fold-width viewport, not just the emulator.

### P1 — fix before shipping
- **Swipe-up zone excludes the CategoryStrip area.** The bottom ~80dp (where the
  CategoryStrip lives) is not part of the swipe-up gesture target, but thumbs naturally
  swipe there. Extend the gesture zone to cover the strip.
- **CategoryStrip double-animation.** `animateContentSize` and `expandHorizontally` fight
  each other; right-edge tabs can expand off-screen. Pick one animation approach.
- **Cold-start double refresh.** `enqueueRefresh()` never stamps `lastUsageRefreshAt`, so
  `onResume` re-fires a full rescan every launch. Stamp the timestamp in `enqueueRefresh()`.

### P2 — nice to have
- **"Work & Finance" label** still says "& Finance" next to the new separate "Finance" tab.
  Rename to "Work".

### Test harness (untracked, needs work)
- `app/src/androidTest/java/com/stonecode/simplehomescreen/ui/` has 4 files:
  `TestHarness.kt`, `SwipeUpDrawerGestureTest.kt`, `CategoryStripTest.kt`, `AppDrawerTest.kt`.
- **Never compiled or run.** `AppDrawerTest.kt` is a known-broken draft:
  - uses a `mutableQueryState` hack instead of `remember`/`mutableStateOf` inside composition;
  - assertions reference "Suggested apps" but the string resource is "Suggestions";
  - `EmptySearchResults` text and the SearchBar `contentDescription("Search")` target are unverified.
- To run: `./gradlew connectedDebugAndroidTest` against the booted `sh_test` emulator.
- `HomeViewModel` is too heavy for JVM unit tests (needs real `LauncherApps`,
  `WidgetController`, `WorkspaceStore`) — instrumentation tests are the right layer.

## Ship checklist (v0.3.0) — do LAST, after all fixes verified
1. Bump version to `0.3.0` / versionCode `6`.
2. Add Fastlane changelog named by versionCode (`6`).
3. Run the full quality-gate block above.
4. Commit per-slice (NOT one giant commit — this was a prior mistake).
5. Push + tag `v0.3.0` → release pipeline builds the signed APK.
6. Publish to F-Droid hub repo.

## Process notes (lessons from this session — don't repeat these)
- **Do NOT hand-author Material vector path data from memory.** LLMs cannot reliably
  synthesize multi-subpath Bézier coordinates; the result renders as broken shapes. Use the
  official `material-icons-extended` library and let R8 shrink it.
- **Compile-verification ≠ interaction-verification.** A green build does not mean the UI
  behaves correctly. The instrumentation harness exists to close that gap — actually run it.
- **Run `lintDebug` before every commit** (CI does).
- **Commit per-slice**, not monolithic.
- **2-attempt escalation cap:** if two edit→test cycles fail to fix a bug (especially stateful
  UI / gesture / race conditions), stop, revert, and escalate rather than guessing.
- **Verify before claiming:** never infer a fix works without executing the new code path.