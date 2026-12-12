# Future Steps — Developer Guide

Native Kotlin + Jetpack Compose. 100 % offline. This guide tells you **where to change things** so new
features / fixes do not break the rest of the app.

## 1. Architecture in one minute

```
UI (Composables)  ──dispatch(Action)──▶  AppStore.reduce()  ──▶  AppState (immutable)
      ▲                                       │                        │
      └──────────── State<AppState> ◀─────────┘                        ▼
                                                              Repository.save()  (JSON in SharedPreferences,
                                                              coalesced, background daemon thread)
```

| Folder | What lives there |
|---|---|
| `data/Models.kt` | `AppState`, `Task`, `Plan`, `Settings`, `FocusState` … + helpers (`currentStreak`, `durText`) |
| `data/Repository.kt` | JSON save / load / backup export-import. **Add a field to a model ⇒ add it here too** (`toJson` + `fromJson` with a default value so old saves still load) |
| `data/Seed.kt` | first-run demo data |
| `state/AppStore.kt` | `Action` classes + the single `reduce()` function |
| `i18n/Strings.kt` | every visible text in `en / ar / es / fr` (149+ keys — a key must exist in **all four**) |
| `ui/theme/` | the 5 themes (`FsTheme.kt`), the 5 font engines and `FsEnv` (`Type.kt`) |
| `ui/components/` | reusable design system: `MetalFrame` (cards), `Buttons.kt` (chrome buttons), `Controls.kt` (segments, switch, progress), `Equalizer.kt` (24-h disc/strip + HUD), `PlanChart.kt`, `Island.kt`, `Logo.kt`, `Dock.kt`, `Modal.kt` |
| `ui/paint/` | the card colour system (`PaintSpec`, `PaintPicker`, `drawPaint`) used by tasks, plans, island |
| `ui/screens/` | Home, Tasks (+TaskCard), Stats, Focus, Tracks, Settings, Onboarding |
| `MainActivity.kt` | app shell: header, island overlay, dock, system bars, screen switching |

## 2. Recipes

* **Restyle the collapsed wisdom island** (e.g. match the app background): edit the three functions of
  `object IslandStyle` in `ui/components/Island.kt` (`collapsedBackground / collapsedBorder / collapsedContent`).
* **Add a theme:** new `FsColors` in `FsTheme.kt` + one line in the theme lookup + one entry in `ThemeOpts`
  (`Settings.kt`) + `thXxx` string in 4 languages.
* **Add a font engine:** handle the id in `FsText` / `baseFamily` + `FontOpts` in `Settings.kt` + string.
* **Add a setting:** field in `Settings` (Models) → JSON in `Repository` → a row inside a `SettingItem` in `Settings.kt`.
* **Add a screen:** composable in `ui/screens`, one `when` branch in `MainActivity`, a `DockItem`.
* **Monthly days table:** `ui/components/MonthTable.kt` — grid, day window and "!" help window. Data is
  `DayEntry` (Models) keyed `yyyy-MM-dd` in `AppState.dayEntries`, persisted by `Repository` and included in
  backups. Week start follows the language (Saturday for Arabic, Sunday otherwise); month/year come from the
  real system clock.
* **Floating quick bar + sort (Tasks / Tracks):** `ui/components/QuickBar.kt` — `FloatingQuickBar`
  (expand / collapse, second add button) + `SortPopup` + the display-only `applySort()` helper
  (`SortSpec`: none / category / time × 4 orders — the store order is never rewritten). The two screens own
  their scroll (`MainActivity` skips its host `verticalScroll` for them) so the bar stays pinned over the
  list. Plan cards carry `category` + `createdAt` (same classification system as tasks), shown as a chip
  (`PlanCard`) and pickable in the plan editor.
* **Real attachments + storage folder (v1.6):** `data/Storage.kt` is the whole engine. The folder is a SAF
  tree Uri chosen once in Settings (`StorageSection`: `OpenDocumentTree`, no runtime permission →
  `takePersistableUriPermission`, the Uri itself lives in `Settings.storagePath`). Each task lazily gets
  `<folder>/<task title>/` (`ensureTaskDir`); picked documents are COPIED there on `Dispatchers.IO`
  (`copyDoc`) and the attachment keeps the copy's Uri (`Attachment.uri`, persisted). Links are plain
  `Attachment(kind = "link", uri = url)`. Opening anything = `Storage.open` (`ACTION_VIEW`, the system
  resolves the app). The pickers: `OpenMultipleDocuments` (file manager) and `PickVisualMedia` (gallery);
  when no folder is set yet, `beginPick` chains permission → folder → document picker.
* **Delete confirmations + plan edit (v1.7):** `ConfirmCard` (in `Modal.kt`) is the shared red "delete
  permanently" window — `TaskCard` and `PlanCard` both route their delete button through it and only
  dispatch `Action.DeleteTask` / `Action.DeletePlan` on explicit confirm. `PlanCard` shows labelled
  Edit / Delete buttons in their own row: Edit opens the SAME `PlanEditor` modal as "add plan"
  (pre-filled, title switches via `base.name.isBlank()`).
* **Plan description expansion (v1.7):** `PlanCard` mirrors `TaskCard`'s overflow pattern — the one-line
  preview reports `hasVisualOverflow` via `onTextLayout`; a chevron button appears only then and toggles
  `maxLines` between 1 and unlimited so the full text expands in place.
* **Month table cell size (v1.7):** `MonthDayCell` uses `aspectRatio(0.8f)` (taller than wide) with 4dp
  grid gaps — comfortable tapping. Keep the gaps in the weekday header in sync. v1.9 removed the
  per-cell pencil button entirely (the whole cell is one tap target); the day window now opens from
  the header pencil button → `MonthDaysPickerPopup` (one row per day: rating-coloured number chip,
  weekday name, passed strike, task/note markers; tapping a row sets `openDayKey`, and the day
  window Dialog stacks on top of the list Dialog so several days can be edited in a row).
* **Attachment sources (security pass):** "from gallery" and "from file manager" first try the device's
  OWN apps through `Storage.galleryPickIntent` / `Storage.filesPickIntent` (manufacturer package lists,
  pinned with `setPackage`, PRE-INSTALLED apps only, made visible on Android 11+ by the `<queries>` block of
  the manifest) and are received by `rawPicker` in `Tasks.kt`. If none resolves, the system document browser
  (`OpenMultipleDocuments`) answers — never the Photo Picker, which can bounce to the Play Store.
  `Storage.copyDoc` accepts only `content://` uris (or a plain file on shared storage, never the app's own
  folders). Every folder choice goes through ONE composable, `rememberFolderChooser` (`ui/components/FolderChooser.kt`):
  notice (`FolderExplainCard`) -> permission dialogs (`Storage.permissionSet()`) -> folder picker. A denied
  permission keeps the user where he is (toast) and the next tap asks again; when Android blocks its dialog
  for good, `PermissionBlockedCard` opens the app page in the system settings; a permission already granted
  (also by hand in the settings) is never asked again.
* **Month title + PDF export (v1.8):** `monthNames` (AppState, key "yyyy-MM") holds the user's optional
  month title, set via `Action.SetMonthName` (blank clears) — it replaces the locale month name in the
  card header. The "file-down" button next to "!" opens `MonthExportPopup` (in `MonthTable.kt`):
  name input + `MonthPdf.build(spec)` on `Dispatchers.IO`, then `Storage.ensureMonthDir` (a
  "<monthTable>" subfolder named in the app language) + `Storage.writeBytes` inside the SAF folder from
  Settings. `data/MonthPdf.kt` is a pure-Kotlin A4 PDF painter (PdfDocument + StaticLayout with
  FIRSTSTRONG for Arabic bidi): header (title / month number / year), the days table picture with
  rating colours + passed diagonals, then one entry per day (note + linked task names), paginated.
  All strings are resolved in composable scope before the coroutine — `t()` reads a composition local
  and cannot be called inside a plain lambda.
* **Segment label legibility:** `SegLabel` takes an optional `idleColor` for the unselected label;
  the Home equalizer toggle passes `env.theme.text` (the word "strip"/"شريط" was 12sp dim gray before).
* **Add an icon:** `vec("name") { p("<svg path d>") }` in `FsIcons.kt` + register it in `iconMap`.
* **Change the 24-h equalizer HUD:** `EqHud` in `Equalizer.kt`. Task colours come from `taskStops()`.
* **Chart styles:** `PlanChart.kt` (flat / 3D bars, linked / separate dots). Persisted in `Plan.chart / bar3d / dotsLinked`.

## 3. Rules that keep the app light (RAM · CPU · battery · network)

1. **No infinite animations.** Every animation is one-shot (< 1 s). Never use `rememberInfiniteTransition`.
2. **No background work.** Tickers must stop when `store.foreground == false` (see `FocusScreen`, `QuoteIsland`).
3. **Never write to disk on a timer.** Dispatch ticks with `FocusPatch(persist = false)`.
4. **No network, no `INTERNET` permission.** Declared: `VIBRATE` plus the storage permissions (v1.6) that
   feed the classic runtime dialogs when the attachments folder is chosen; the folder itself is granted by
   the system folder picker (SAF), and file copies go through `DocumentsContract` — never raw paths.
5. Do not add libraries lightly: Compose UI + Foundation + Material3 + Activity-Compose + DocumentFile is
   all we use.
6. Always-LTR logo: keep the `LayoutDirection.Ltr` provider in `SilvaLogo`.

## 4. Build

```bash
./gradlew assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease    # R8-minified, debug-signed → installable
```
Codemagic: `codemagic.yaml` (workflow `android-apk`) builds both and publishes the APKs as artifacts.
Bump `versionCode` / `versionName` in `app/build.gradle.kts` for every release — the welcome button
says “Start Achieving” on the first launch after every install **or update** (it compares `versionCode`).
