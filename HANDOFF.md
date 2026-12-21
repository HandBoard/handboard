# HandBoard — handoff

Everything needed to pause and resume work. This doc, the source, the APKs and the screenshots are
all online at **https://github.com/HandBoard/handboard**.

## What it is
HandBoard is a themeable Android launcher for tablets, phones and foldables with a crisp
retro-bitmap default look. It is the real thing — a registered HOME app that lists and launches the
device's installed apps — not a mockup. It has its own layout engine, a bitmap icon renderer, a
theme engine, and a full, searchable Settings app with live previews.

## Where everything lives
- **Code / source of truth:** this repo. Local working copy: the project directory (the directory name is
  legacy; the product is HandBoard). Package `com.handboard.launcher`.
- **Releases (APK + screenshots + notes):** GitHub Releases, semantic versioning. Latest is the top
  of `gh release list`. APKs are built into `dist/` and attached to releases (not committed).
- **Screenshots:** `docs/screenshots/` (committed, referenced by README + release notes).
- **Design spec / inspiration material:** kept locally under `reference/`, which is **git-ignored on
  purpose and must stay out of the repo and releases.** Nothing online should name or hint at what
  the look is modeled on — keep all public text neutral (the code uses internal names like "Board").

## Architecture (all under `app/src/main/java/com/handboard/launcher/board/`)
- `BoardEngine.kt` — the layout engine. Pure function `layout(W,H,{nav})` → tile sizes, leaf columns,
  bottom-dock vs side-rail, margins. Verified against fixed vectors + a 446,988-combination sweep
  (`BoardEngineTest.kt`). Picks a **bottom dock** on tall screens, a **side rail** on short/wide ones.
- `BoardLauncherActivity.kt` — the HOME activity: loads apps, pins/dock, folders, hidden apps, custom
  labels, widgets (AppWidgetHost), night mode, backup/restore, undo, system-bar tinting, wires all
  Settings callbacks.
- `BoardLauncherView.kt` — the custom-drawn home: wallpaper, paged tile grid, rail + bottom dock,
  A-Z key, touch/drag state machine, gestures (swipe up→drawer, down→shade), badges, live clock,
  accessibility (`ExploreByTouchHelper`), and the live-settings fields (`applyPrefs()`).
- `BoardArt.kt` / `BoardArtData.kt` — bitmap tile renderer (16-colour palette, stepped corners,
  bevel) + the glyph set (Phosphor, MIT) and the app→glyph map. Real apps fall back to a quantised
  icon. Clock/Calendar are code-drawn and live.
- `BoardThemes.kt` — the theme engine: 8 built-in `Def` themes (Classic, Midnight, Paper, Terminal,
  Blueprint, Sunset, Grape, Mono), each with day/night tokens + wallpaper tones; the bundled OFL
  font registry (`FONTS`) + `fontOverride`/`fontAsset()`.
- `BoardTheme.kt` — thin facade over `BoardThemes.active` with the day/night swap. **All colour reads
  go through this** — if you add a theme token, add it here and in `Def`.
- `BoardSettings.kt` / `BoardSettingsSpec.kt` — the full-screen Settings app (sidebar + search +
  category list, main pane with back/title/Done, grouped cards, nav drill-down) and its generated
  14-category / 250-row spec. Controls persist to prefs under `set:<key>`; live-wired keys bridge to
  activity callbacks. `BoardPreview.kt` draws the compact live preview pinned on each page.
- `BoardIndex.kt` (all-apps drawer), `BoardFolder.kt`, `BoardMenu.kt` (long-press), `BoardMargin.kt`
  (widget panel), `BoardPrompt.kt` (rename modal), `BoardWallpaper.kt`, `BoardNotifications.kt`
  (badge listener), `BoardAnim.kt` (grow open/close).

## How settings flow
A control in `BoardSettings` writes `set:<key>` to the `board` SharedPreferences. For live features,
`onApply(key)` tells the activity to re-read (`view.applyPrefs()` + invalidate; `loadApps()` for sort).
Theme/font changes call `recreate()`. To wire a new setting: it already persists — just read
`set:<key>` where it should take effect and, if it changes app lists, handle it in `onApply`.

## Build / run / release
```
export JAVA_HOME=/opt/homebrew/opt/openjdk@17 ANDROID_HOME=~/Library/Android/sdk
cd <project-dir>
./gradlew assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell cmd package set-home-activity com.handboard.launcher/com.handboard.launcher.board.BoardLauncherActivity
```
Release a bolt (feature = minor, fix = patch — never bump major for a normal feature):
1. Bump `versionCode` + `versionName` in `app/build.gradle.kts`.
2. Build, copy APK to `dist/handboard-vX.Y.Z.apk`, capture on-device screenshot(s) into `docs/screenshots/`.
3. Commit (one bolt per commit), push.
4. `gh release create vX.Y.Z dist/handboard-vX.Y.Z.apk --repo HandBoard/handboard --title ... --notes ...`
   with the APK + screenshots embedded (raw.githubusercontent URLs) + feature notes.
5. Update the README "Updates" list.

## Testing notes / constraints
- Test device: a Fire tablet ("roselite"), **locked landscape, no Google Play Services**. 1006×601 dp.
- Force a **bottom-shelf (portrait/phone) layout** on it with `adb shell wm size 1400x1200`
  (reset with `wm size reset`). It can also render true portrait if rotated.
- No emulator: the AVD needs ~12 GB free; the disk has ~4 GB. For true portrait/GMS testing use a
  real phone/foldable or free disk, then `sdkmanager emulator` + an AVD.
- Verify accessibility with `adb shell uiautomator dump` (check nodes have content-desc + clickable).
- **Always verify on-device (install + screenshot) before claiming a feature done.**

## Current state
Shipped through the latest release on GitHub: full launcher, 8 working themes, Google-font picker,
full-screen Settings with live previews + nav drill-down, accessibility (home screen-reader nodes,
font-scale, reduce-motion), app icon, phone/foldable bottom dock, gestures, framed widgets, drawer
sort, icon/label sizing, label backgrounds. See README "Updates" and the releases page.

## Backlog / what's next (also in BACKLOG.md)
- **Accessibility:** home nodes, font-scale, reduce-motion, and Settings controls (toggles/selects/
  steppers/slider as a SeekBar range node) are all done + verified. Remaining: a full **WCAG contrast
  audit** across the 8 themes (label/badge/ink on each wallpaper), and a11y nodes for the long-press
  menu / folder / index windows.
- Night schedule (sunset→sunrise); page indicator styles; folder auto-dissolve at one app.
- Custom theme editor; icon packs (ADW appfilter); the full Google Fonts library via Downloadable
  Fonts (needs Play Services, so untestable on the Fire).
- Harden `BoardWallpaper` cache for unusual window sizes.

## Release history
The README "Updates" section is the canonical, human-readable changelog (v0.5.0 → latest). Earlier
integer tags (v1–v4) were pre-semver and have been deleted. **Current version:** `versionCode`/
`versionName` live in `app/build.gradle.kts` — bump both for the next release (next after 0.19.0 is
0.20.0, versionCode 23).

## SharedPreferences ("board") keys
- Launcher state: `theme`, `night` (system/on/off), `labels` (bool), `badges` (bool), `pins`
  (csv of packages), `widgets` (csv of appWidgetIds), `clabels` (JSON custom labels), `hidden`
  (csv of hidden packages), `folders`/layout order keys, `fontOverride` (asset file or absent).
- Every Settings control persists under `set:<key>` (e.g. `set:homeIconSize`, `set:homeLabelBg`,
  `set:badgeColor`, `set:drSort`, `set:gridRows`, …). Keys match `BoardSettingsSpec`.
- Backup/restore writes a JSON of these to app storage.

## Known issues / caveats
- **Test device is not at defaults.** During testing the Fire's prefs were left non-default (icon
  size ~150%, label pill, maybe a non-Classic theme/font). The **shipped APK defaults are correct**
  (100% / None / Classic / Jersey 25); this only affects that device. Clear app data or toggle the
  settings to reset. (`run-as … sed` on the prefs file is finicky to quote — easier to use the UI.)
- **Notification-shade swipe** uses `StatusBarManager.expandNotificationsPanel` via reflection +
  `EXPAND_STATUS_BAR`; some OEMs/Fire may deny it (gesture then no-ops). Swipe-up→drawer is reliable.
- **Wallpaper** can fall back to the system wallpaper at unusual forced window sizes (cache miss).
- **`homeLabelFont`** (per-label font select) still shows spec option names and isn't wired to the
  bundled fonts; the global **Font** picker (Look and feel) is the working one.
- Full Downloadable-Fonts + any GMS-dependent feature can't be verified on the Fire (no Play Services).

## Verifying the layout engine without a device
The reference layout script lives under the git-ignored `reference/` dir; running it with `node`
across form-factor vectors (phone/foldable/tablet) matches the Kotlin `BoardEngine`.
`BoardEngineTest.kt` is the committed JVM unit test (`./gradlew test`) — use that as the public check.

## GitHub / tooling
- Org **HandBoard**; repo **handboard** (public). Auth: `gh` as `tktino` (org member). Token scopes
  include `repo`/`workflow` but **not `delete_repo`** (can't delete repos via CLI; archive instead).
- Releases are cut with `gh release create vX.Y.Z dist/handboard-vX.Y.Z.apk --repo HandBoard/handboard`.
- `scripts/build.sh` builds a versioned APK into `dist/`.

## Project memory
Persistent notes for future Claude sessions live at
`~/.claude/projects/-Users-tino/memory/` — `board-launcher.md` (this project), `feedback-no-premature-done.md`
(the review bar: verify on-device before claiming done; engineer↔designer loop). Keep them current.

## Automation
An hourly in-session cron (fires at :47) checks that a release went out in the last hour and, if
not, diagnoses the blocker (build/adb/git) and resumes. It is **session-only and expires after 7
days** — it does not survive Claude exiting, so on resume re-create it if you want the heartbeat.
(To stop it now: it will simply stop when the session ends.)
