# Future Steps · خطوات مستقبلية (Android)

Native **Kotlin + Jetpack Compose** app by Silva.AI — 100 % offline life-partitioning planner.

* **Min Android:** 6.0 Marshmallow (API 23) · **Target/Compile SDK:** 34
* **Permissions:** only VIBRATE (no INTERNET, no wake-lock, no services, no cloud backup)
* **Toolchain:** Gradle 8.9 · AGP 8.5.2 · Kotlin 2.0.21 · Compose BOM 2024.09.03 · JDK 17

## Features
Tasks with sub-checklists · **real attachments (v1.6): pick the storage folder ONCE in Settings — the app
opens the system folder picker — no storage permission is requested (internal memory, memory card,
USB OTG); every task gets its own subfolder named after it, and each attached document (PDF, image, video,
anything — from the file manager or the gallery) is COPIED inside, so the copy survives; links are pasted
into a field and open in the browser when tapped on the card** · 24-hour equalizer (disc / strip toggle —
v1.7: both words now full-size and fully readable, task colours, tap-for-summary HUD) · weekly rhythm ·
monthly days table (v1.4: day number centred in each cell; tap the cell body to cross a day out / tap
again to undo; **v1.9: the per-cell pencil button is gone — the whole cell is one clean tap target,
and a pencil button in the section header (next to the export and "!" buttons) opens the month's day
list: one row per day with number chip in its rating colour, weekday name, passed strike and
task/note markers; tapping a day opens the same day window — rate it excellent→bad with cell
colours, link task cards to the day, day notes**; **v1.8: a "file-down" button next to the "!" button opens the month-options window —
give the month your own optional title (shown in the card header, persisted), and export the month as a
PDF: title + month number within the year + year, a picture of the days table with its rating colours
and passed-day diagonals, then one entry per day with the note and the names of the linked tasks; files
are written into a "Monthly Days Table" subfolder (named in the app's language) inside the storage
folder chosen in Settings — the folder picker can be launched right from the window**) · **v1.9: task attachments —
"from gallery" now opens the device's own gallery app (Samsung Gallery / Google Photos / MIUI Gallery /
Huawei/Honor/OPPO/vivo Gallery, per manufacturer) and "from file manager" opens the system files UI the
device ships with (Samsung My Files etc.), with the same copy-into-task-folder flow and safe fallbacks
when an app is missing** · **floating quick bar on
Tasks & Achievement Tracks (v1.5: expandable — a second add button, and a sort window: by classification —
pick any category incl. the custom ones, or by time: newest/oldest × descending/ascending; plan cards now
carry a category + creation date, shown as a chip and pickable in the plan editor — all persisted offline)** ·
stats · Pomodoro focus timer (vibrates at the end) · achievement tracks

## What's new in v2.0
* **Monthly days table**: opens **expanded by default** on the Home screen; the "Good" (yellow) rating
  now keeps the same white text and strike-line colour as every other rating cell; the day window
  gained a **"Link achievement plans"** button (right under "Link task cards") listing the plans you
  created in the Tracks screen; linked plans show a route marker on the cell and appear in the
  **PDF export under an explicit "Achievement-track plans linked to this day" heading, one name per line**
  (same for tasks under "Tasks linked to this day").
* **Whiteboard** (new): a third button in the expandable floating bar of Tasks & Achievement Tracks
  opens a full-screen drawing editor — pen (full HSV colour panel + thickness), text (keyboard input,
  colour/size/bold/italic/underline), gallery photos, a 20-shape catalogue (rectangle, circle, triangle,
  line, arrow, parallelogram, car, person, house, laptop, bulb, circuit, code, braces, terminal, AI,
  neural net, Wi-Fi, cloud, network — each with its own colour + thickness panel), eraser, move/resize
  handles for every placed item, one-step undo, reset-to-blank behind a confirmation warning, and
  pinch-to-zoom like the system photo viewer. The tool bars auto-hide while you draw and return when
  you lift your finger. Exports: **PDF (same pipeline as the month table) or PNG**, saved into a
  "Whiteboard FS files" subfolder of the storage folder chosen in Settings.
* **System harmony**: the app no longer keeps the screen awake by default — the device sleeps exactly
  when the user's Android screen-timeout says; the ONLY exception is a *running* focus phase (like
  every clock app), and the flag is dropped the moment it pauses or the app goes to the background.
* **About the team**: app description and version refreshed to v2.0 in all four languages.
* **Size & battery**: R8 minification + resource shrinking keep the signed release at ~1.9 MB.

## Security & Google Play readiness (part of v2.0.8)
* **Signing key and passwords removed from the repository.** The release is signed only with a key
  supplied by CI secrets (`CM_KEYSTORE_*`) or by `FS_STORE_*` properties in your own
  `~/.gradle/gradle.properties`; there is no fallback to the debug key any more.
* **Storage permissions are kept (owner's decision)**: one shared flow (`rememberFolderChooser`): a plain-language
  notice in the four app languages, then the classic runtime dialogs, then the folder picker. If the user
  denies, he stays where he is and is asked again on the next tap; if Android blocks the dialog for good, a card
  opens the app's system settings page; if it is already granted (even by hand in the settings) it is not asked again. Google Play requires a Play Console declaration for READ_MEDIA_IMAGES /
  READ_MEDIA_VIDEO — if it is refused, delete those two lines in `AndroidManifest.xml` and in
  `Storage.permissionSet()`; nothing else changes.
* **Attachments open the device's OWN apps**: "from gallery" opens the manufacturer's gallery (Samsung Gallery,
  Google Photos, MIUI Gallery…), "from file manager" opens the manufacturer's file manager (Samsung My Files,
  MIUI File Manager…); only PRE-INSTALLED apps are pinned, and the system document browser answers if none is found.
* **targetSdk / compileSdk 36** (required by Google Play since 31 Aug 2026), AGP 8.13.2, Gradle 8.13
  (distribution checksum pinned), Play bundle (AAB) output.
* Third-party Maven mirrors removed: only Google + Maven Central are used.
* Hardening: backup import is size-capped and attachments from a backup are only opened as `content://`;
  picker results must be `content://` (or a plain file on shared storage, never the app's own folders); folder / file names can no longer be `.` / `..`; photos added to the
  whiteboard are decoded at most 2048 px (≤ ~16 MB each) and never crash on low memory.

## What's new in v2.0.8 (the whiteboard round 7 — texts & full-content exports)

**85 unit / Robolectric tests, all green** (see `TEST-NOTES.md`):

* **The text box is DYNAMIC — it hugs the wording**: the box's width now comes
  from the REAL measured text (the same StaticLayout the renderer paints with),
  so it grows and shrinks with every keystroke with a balanced inner padding —
  like Word / PicsArt — instead of a rigid fixed column. The engine measures
  multi-line, bidi (Arabic RTL) and bold/italic/underline properly, and the
  measurement is CACHED so drag/typing loops stay light on old 6.0 phones.
* **A commit never moves the wording**: tapping outside (or any button) leaves
  the text at EXACTLY the coordinates it was typed at — the old code
  re-anchored x from a wrong estimated width, which produced the visible
  leftward jump the moment the field closed. The committed text's own bounds
  are exactly where the dotted box was.
* **The selection frame matches the text with no phantom gap**: the selection
  rectangle, the eight handles, the hit-test and the export box all wrap the
  wording's REAL measured bounds — the old `len × 0.6 × size` guess inflated
  the frame up to ~30 px beyond the ink on one side. Select, drag (smooth
  single-gesture move), double-tap to edit — all on the true box.
* **Exports (PNG / PDF) cover EVERYTHING — nothing cropped**: the export page
  is computed from the UNION of all items' bounds in ORIGINAL board
  coordinates — content drawn LEFT / ABOVE the origin (outside the current
  view after panning / zooming) is included exactly like content on the
  right — plus an even 40 px margin ring on every side, uniformly downscaled
  (never above 4096 px per side) so huge boards export completely without
  memory spikes. An empty board exports a clean blank page. Text renders
  through the same StaticLayout on export: RTL and multi-line wording come out
  exactly as drawn.
* versionCode 19, versionName 2.0.8
  (installs as an update over every earlier version).

## What's new in v2.0.7 (the whiteboard round 6)

**76 unit / Robolectric tests, all green** (see `TEST-NOTES.md`):

* **ONE dotted text box, never drifting**: the solid frame/handles no longer wrap
  a text being typed, and the overlay now rides an LTR-positioning frame (in RTL
  it used to be pushed off the right edge). The box keeps a FIXED centred width
  while typing; the wording anchors at the reading edge; tap outside — or any
  button — commits; a DOUBLE-TAP on a placed text opens the editor with the
  cursor in the wording and the keyboard open.
* **Shapes pick-and-go**: choosing a shape closes the strip immediately; the
  new "Set shape properties" pill (beside the zoom bar) styles the SELECTED
  shape — even one placed long ago — or the defaults; the zoom row vanishes the
  instant any panel opens (no more strip covering it).
* **Day notes accept spaces and ENTER lines** (the store trimmed every
  keystroke); notes are stored exactly as typed.
* **A fresh install starts EMPTY**: no factory tasks or plans any more (the
  home quotes stay); both empty screens teach how to add the first item.

## What's new in v2.0.6 (the whiteboard round 5)

**71 unit / Robolectric tests, all green** (see `TEST-NOTES.md`):

* **The tools activate the moment you tap them**: pen and eraser work at once, and
  their panels (colour + thickness / eraser size) moved to a new **"edit its
  properties" pill beside the zoom control**.
* **The text button drops a Word-style live box**: a dotted-border text box with the
  eight handles appears directly on the paper and the keyboard types straight into
  it — placed where the open keyboard can never hide what you write (a low tap pans
  the view). A tap outside commits; an emptied box vanishes; the look panel (colour /
  size / bold / italic / underline) lives behind the same pill and restyles the text
  as you type.
* **The emoji button pre-picks** an emoji inside the shapes so "use it" stamps the
  chosen glyph on the very next tap (this round also fixed a hole where "use it"
  could stamp the previous shape instead of the emoji).
* **Nothing is selected on arrival any more**: photos, shapes and emoji are selected
  by the DOUBLE tap only, and a tap anywhere outside a selection cancels it at once —
  free-hand drawing over everything stays a single gesture.
* **The month-days card shows the notes under the day cells** (day number + the note
  in full, in the app only), and the PDF export's per-day block became TAB-indented
  paragraphs: "Notes:" with the note under it, "Linked task cards:" with one name
  per line, "Achievement-track plan cards:" with one plan name per line.
* **Zoom 100 %, system bars and split-screen audited**: the page IS the window at
  100 %, every screen reads the Android system-bar sizes LIVE through WindowInsets
  (3-button bars, gesture bars, notches, split-screen halves — any manufacturer),
  and the half-window test suite keeps proving the reflow.

## What's new in v2.0.5 (the whiteboard round 4)

**68 unit / Robolectric tests, all green** (see `TEST-NOTES.md`):

* **Draw over shapes, photos and emoji with ONE gesture**: with the pen, a single
  tap-drag over an unselected item is INK — the touch stays undecided at
  touch-down and resolves by movement, so annotating an idea on top of a shape,
  a photo or an emoji needs no mode switch and no extra tap. A clean TAP (no
  movement) selects the item instead.
* **The selection moves with a SINGLE tap-drag**: an already-selected item is
  grabbed by one touch in any direction (no second tap). Combined with the
  clean-tap-selects rule above, the natural flow is: tap it once → drag it
  wherever. The double tap still grabs an unselected item outright, text keeps
  its single-tap workflow in the TEXT tool, and the empty-paper double tap
  still resets the zoom.
* **Split-screen / free-form window support**: `resizeableActivity` is declared
  and every surface was audited for short windows — dialogs cap at
  `screenHeightDp − 64` of the CURRENT window, the board's panels cap at 62 %
  of the window height, the tool bars scroll horizontally, and the board
  reflows to any aspect. Verified by composing the real board on a half-height
  window in the test suite.

## What's new in v2.0.4 (the whiteboard round 3)

Everything driven by the user's requests; **68 unit / Robolectric tests, all green** (see `TEST-NOTES.md`):

* **A selected freehand stroke no longer disappears when moved** — freehand ink is committed
  NORMALISED now: the bounds' top-left becomes the stroke's origin, a move rewrites just that
  origin and a resize rescales the relative points around the anchored corner. (Zoom already
  worked; move read the wrong box — fixed and proven by the new `WbV204Test` suite.)
* **Double tap selects, single tap paints**: shapes, photos and freehand ink are grabbed
  (move / resize / delete) only when the SAME item is tapped twice quickly; a single tap-drag
  with the pen / text / shape tool always paints — annotate over anything directly. The first
  tap of the double tap paints nothing at all. The old double-tap-on-empty-paper zoom reset
  still works, on its own timestamp — no conflict. Text keeps its single-tap workflow in the
  TEXT tool (tap the selected text again to edit it).
* **New shapes**: a REAL car (a smooth side-view sedan with windows, wheel arches and lights —
  the schematic car stays), MOUNTAINS (three peaks with snow caps) and WAVES (three stacked
  curves; an open shape, so it takes no fill). Plus the **system emoji**: the "Emoji" entry in
  the shapes strip opens a picker that accepts ANY emoji the keyboard supports — type it, paste
  it, or tap one of the 50 quick picks — and stamps it on the page (tap = default size, drag =
  the size you draw). Emoji rendering uses the platform font, so every keyboard (Samsung,
  Gboard, HiSense…) shows its own native set.
* **Shapes draw in ANY direction**: the box is the rect between the touch-down point and the
  finger — left, right, up, down, diagonal. (v2.0.3 supported right-down only.)
* **The eraser carries a real SIZE**: its panel has a slider from a pin-point 6 px to a
  page-wiper 300 px, five preset chips and a live preview circle in the exact on-screen scale;
  a ghost circle of the exact erase radius follows the finger while rubbing. Whole items still
  vanish on any edge touch; freehand ink is wiped only where the finger passes.
* **Export toast**: exporting to PNG / PDF shows a message under the top bar — green with the
  file name on success, red with the reason on failure — that fades away on its own after
  3.5 s (the same lifetime as the floating eye); no tap involved.
* **The whole board follows the app's APPEARANCE ENGINE**: the top bar, the bottom tool bar,
  every tool panel (colour, thickness, text, shapes, emoji, eraser, page), the shapes strip
  and the zoom row are painted from the ACTIVE theme's surfaces, lines, text colours and
  accent, with the app's font family (Tajawal for Arabic / the Tajawal engine, Outfit
  otherwise). The system status bar is styled by the same theme while the board is open
  instead of being forced white. Ink on the paper is untouched — only the chrome is themed.
* **Release signing reads its key from OUTSIDE the repository** (see "Security & Google Play readiness").
  versionCode 19, versionName 2.0.8.

## What's new in v2.0.3
* **The whiteboard is built around the tools**: the PEN button opens the colour & thickness panel,
  the TEXT button opens bold / italic / underline + size + the full colour panel (the same options
  live inside the text editor), and the SHAPES button slides a secondary strip ABOVE the toolbar
  with all 20 shapes — picking one opens its style panel with separate OUTLINE and FILL colours,
  outline thickness, a "no fill" choice and a live preview. Every panel is a sheet attached above
  the bottom bar with an explicit Save (X drops the draft; the Page panel previews live and
  restores on X), and every colour tool carries a dot in its current colour.
* **Tapping works like an editor**: any placed text / photo / shape is grabbed by a tap-drag in
  every tool (the move tool is still there), a clean tap on a selected text re-opens its editor,
  and every selection shows EIGHT resize handles — four corners (both axes) + four edge midpoints
  (one axis) with the OPPOSITE side anchored; photos keep their aspect ratio from the corners and
  stretch from the edges, texts grow their font from every handle, freehand ink scales uniformly.
* **The colour panel no longer lies**: the "inverted palette" (green picked → blue drawn; presets
  not showing their true colours) is fixed at the root — all board colours are stored as 0xAARRGGBB
  and every panel draws/reads PHYSICAL coordinates, so a right-to-left language can never mirror
  it. The same fix re-paints the card colour picker used by the wisdom island, task cards, plan
  cards and the track charts. Every colour rectangle carries a ringed cursor that shows exactly
  where you stand (kept inside the square even for fully saturated colours), the hue strip carries
  a thumb filled with the exact hue, and each panel shows the current colour as a chip + hex code.
* **Page button with a colour dot** + live paper preview (blank / millimetre grid) — exactly what
  the PNG / PDF exports get.
* **Verified**: 55 unit/UI tests green, including 14 Robolectric Compose UI tests that compose the
  real panels in Arabic RTL, touch the real positions and assert the rendered pixels (green = the
  left third of the hue strip, blue = two thirds, a touch a quarter from the left = 25 % saturation,
  …) — see `TEST-NOTES.md`. (bars flat/3D, dots linked/separate,
custom chart + card colours; **v1.7: every plan card carries a labelled Edit button — the exact same editor
window as "add plan", pre-filled — and a Delete button guarded by a red confirm window; a long description
grows a chevron that expands the full text in place, exactly like on task cards**) ·
**v1.7: deleting a task asks for confirmation too — a red "delete permanently" window with the task name,
nothing disappears by accident** · wisdom island (auto-rotating) · 5 themes · 5 font engines ·
4 languages (EN / AR / ES / FR) · backup export / import · collapsible settings.
See `docs/DEVELOPER_GUIDE.md` for the architecture and “where to change what”.

## Build on Codemagic
1. Push this folder to a GitHub repo (see `push_to_github.sh`, or upload via the GitHub web UI).
2. In Codemagic: *Add application* → pick the repo → choose **"codemagic.yaml"** configuration.
3. Upload your **upload key** under *Teams → Code signing identities → Android keystores* with the
   reference name `futuresteps_upload` (never commit a keystore or a password to the repository).
4. For a quick installable test build run the workflow **android-debug-apk** (no key needed, produces
   `FutureSteps-v2.0.8-debug.apk`). For Google Play run **android-release** (manual, needs the key). It builds; artifacts:
   * `app-release.aab` – the bundle you upload to Google Play (enable *Play App Signing*).
   * `app-release.apk` – R8-minified, signed with the upload key, for testers.
   * `mapping.txt` – R8 mapping, upload it to Play Console for readable crash reports.

## Build locally
```bash
./gradlew assembleDebug      # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease    # app/build/outputs/apk/release/app-release.apk (release-signed)
./gradlew testDebugUnitTest  # the 76-test verification suite
```

## Why it is light on RAM / CPU / battery / network
* No network code and no permissions at all.
* No infinite animations anywhere; every animation is one-shot and ends in < 1 s.
* Focus timer stores an *end timestamp* and wakes once per second **only while the Focus tab is visible and
  the app is in the foreground**; nothing runs in the background. Ticks are never written to disk.
* Disk writes are coalesced into a single low-priority daemon thread that dies when idle.
* R8 shrinking + resource shrinking in release; fonts and icons are loaded lazily.
