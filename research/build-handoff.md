# Kairo v2 build — handoff

*Written 2026-11-28 at the end of the first build session. The v2 design is on the canvas (https://claude.ai/artifact/XuXAdkKY8P3N7g4Ps5GiHa); this file says what is built in code, how it is built, and what is next. The design notes stay in [redesign-handoff.md](redesign-handoff.md) and [redesign-tracker.md](redesign-tracker.md).*

## Start here (next session)

1. **Part 1 is committed** (390b351). Work after it (Finance drawer, Ivy import preview, v2 habit drawer; session 2) is uncommitted. Ask the owner before committing; commit author is `dixith-cxde`, never a Co-Authored-By line (memory).
2. **Build rules (owner):** every Kotlin file ≤ 300 lines (split by screen part); Gradle with `--max-workers=2`; no emulator; install the debug build on the vivo: `./gradlew :app:installDebug -q --max-workers=2`. Never a release build unless asked.
3. **Check on the phone** after each piece: `adb shell uiautomator dump` to find bounds, `adb shell input tap`, `adb exec-out screencap -p`. If adb says no device after a reconnect, `adb kill-server; adb start-server`. Don't save test data into the owner's real calendar/finance; if you add a test habit, delete it after.
4. **Read the canvas board before building a screen.** Copy `research/canvas/render.py` into the scratchpad with `project/Main.dc.html`, render a `startState` to HTML, screenshot it with `google-chrome-stable --headless=new`. Split `Main.dc.html` into helmet (CSS) / body (template) / logic (JS) to read exact sizes and rules.
5. **Name clash gotcha:** inside composables that have a local `app` (KairoApplication), never write `app.kairo.ui...` fully-qualified names; import instead (it fails to compile).
6. The vivo is **360dp wide**; the canvas boards are 390dp. Check every row/toolbar for overflow (labels clipped, numbers wrapping).

## Session 2026-12-23 (owner requests; compile-checked, not yet on the phone: adb saw no device)

- **Finance filters:** Account and Category chips over Activity (`ui/finance/FinanceFilters.kt`), each opens the Reports pick drawer (`PickSheet`, now internal), several can be on. Categories follow the type filter (Income → Salary etc.). Spent card, budget and bills follow the filters. The old single account InputChip is gone; tapping an account tile sets the Account chip.
- **Subtasks:** DB v16 `tasks.subtasks` (text, `data/model/Subtasks.kt`: `[ ] `, `[x] `, `• ` lines). Shared `ui/common/SubtaskEditor.kt` (Checklist | Bullets group, Enter adds, backspace on empty removes). Quick Add: ☑ toggle at the end of the Date · Remind · Repeat line opens it and the drawer goes full height. Task page: Subtasks section above Notes. The row's "2/5" counts follow checkbox items. Repeating tasks carry subtasks forward unchecked.
- **Priority alerts:** Medium / High tasks and events open a full-screen page (`reminders/AlertActivity.kt`, `PriorityAlerts.kt`). Tasks use their existing reminder alarm; events get priority from Kairo (DB v16 `event_priority`, set on the event page row or the New event drawer) and one exact alarm for the next occurrence (all-day → 9:00), re-synced on priority change, calendar change, boot and after each alert. No polling. Over the lock screen it's the full-screen intent; while the phone is in use Android only allows opening it with "Display over other apps", otherwise it shows as a heads-up. Settings → Reminders has a "Full-screen alerts" row for both permissions.
- **Focus:** ring keeps its wave the whole time (`amplitude = { 1f }`) at 2× the default stroke; mode menu is a tonal pill + grouped `SelectableDropdownMenuItem`s with a hint line; "Focus on…" chip moved under the timer, above Start.

## Owner instruction (2026-11-28, end of session 2)

**Build all remaining designed UI and functionality steps back to back, without testing each step on the phone.** Compile-check each step (`./gradlew :app:compileDebugKotlin -q --max-workers=2`), install on the vivo once at the end of a batch, check usage after each step and stop at 99% weekly / 95% 5-hour. Don't commit unless the owner says so. Skip anything not designed on the canvas (budgets, categories/tags management, account page, onboarding).

Done so far in this run (compile-checked, installed, not checked on screen): habit notes (DB v11 `habit_notes`), habit select + drag reorder (`ui/common/Reorder.kt`, `HabitSelect.kt`), habits in Search, New account sheet (`NewAccountSheet.kt`, AccountType.UPI), task row ⋮ grouped menu (`TaskRowMenu.kt`; old `TaskOptionsSheet` now unused).

Also done: widgets no longer turn into the Timer (`redraw()` in `widgets/Widgets.kt` asks Android for each receiver's ids instead of Glance's stored map). Not yet confirmed on the phone over time; if a widget still switches, look at Glance session/state next.

Owner (2026-11-28, last message): build Tasks (Quick Add, task page, date + repeat sheets, Trash), Focus boards, Calendar items and Widgets (habit widgets too, "clear and persistent"), then commit and make a **2.1.0 release** (versionCode 7). Release signing is set up (keystore props).

Also done: **Trash** (DB v12 `tasks.deletedAt`; Delete = Move to trash with Undo; purge after 30 days on app start; `ui/lists/TrashScreen.kt` via `ListRoute(TRASH_ID = -6)`; drawer item with count; ⋮ Restore | Delete forever). KairoApp.kt is now exactly 300 lines: move code out before adding to it.

Order (remaining):
1. ~~Habits~~ done.
2. Tasks: ~~row ⋮ grouped menu~~ done; ~~Trash~~ done; v2 Quick Add; v2 task page; date sheet and repeat sheet restyle; Trash (keep deleted 30 days, needs a DB step; the row menu's Delete becomes Move to trash then). (List shape picker dropped: the canvas "new list" board has none; shapes are auto-assigned.)
3. ~~Finance: New account sheet~~ done.
4. Focus tab: all canvas Focus boards (pick, timer/range/custom, run ring/liquid/minimal, stop, done, settings, stats, session).
5. Calendar: Kairo-owned events (DB step, editable, repeat/link/location), multi-select, search, event reminders, drag to move/resize, time-zone row.
6. Widgets: canvas Widgets board (habit widgets too).

## Decisions made this session (owner)

- **Nav pill is icons only**; the selected tab is a solid primary pill (CLAUDE.md rule 5 updated). Group is 16dp from the edges on 360dp.
- **Expressive time picker** everywhere (habit drawer, date sheet, event times): Kairo-drawn, Cookie-12 dial, wavy hand, M3 header boxes (`ui/common/ExpressiveTimePicker.kt`). M3 TimePicker can't change its dial shape.
- While the keyboard is open, a drawer shows the time as one line instead of the dial (the dial got squeezed).
- Habit/event/transaction pages hide the floating nav (they have their own toolbar); see `fullPage()` in `AppTabs.kt`.

## Database

- **v9** (habits): goal yes/count/time, target, unit, step, weekdays, perWeek, pause from/to, icon, hshape (MaterialShapes name), notes; `habit_checks.state` (1 logged / 0 not done) and `value`.
- **v10** (finance): `transactions.time`, `transactions.description` (`note` is the title).
- Settings (DataStore): `calHidden` (calendars drawer), `finExcluded` (accounts left out of the total).

## Built (v2) — all on the vivo, checked on screen

| Area | Files | Notes |
|---|---|---|
| Theme | `ui/theme/Color.kt`, `KairoColors.kt`, `Schemes.kt` | Google blue/green; chip, searchBg, chartBlue/Green tokens. Default seed ignores contrast. |
| Shell | `KairoApp.kt` (≤300), `AppTabs.kt`, `AppSheets.kt`, `ui/nav/FloatingNavBar.kt` | Tabs Tasks·Habits·Calendar·Finance·Focus; create menu inside the FAB; mic → Quick Add. `V2Page` hosts v2 detail pages. |
| Tasks | `ui/tasks/*` | Search bar, view group, hero, list row, sections, rows (swipe right complete / left delete). |
| Lists drawer | `ui/lists/ListsDrawer.kt`, `ListSheet.kt`, `EditListsScreen.kt` | New list, Edit lists (rename/recolour/↑/delete → tasks move to Inbox), Archived. |
| Habits | `habits/*`, `ui/habits/*` | Week rings card, shape-check rows, swipe done/not done, archived fold; habit page (stats, month/year history, timer, pause, delete confirm). |
| Calendar | `ui/calendar/*` | Month / Week / Day, summary card, week busy bars, hour timeline; event page (phone events, read-only); v2 New event drawer; calendars drawer. |
| Finance | `ui/finance/*` | Activity (spent card, bills row, filter, days), Accounts (total + tiles), add/edit drawer, transaction page, Reports (filters + bars + categories), Bills page. |
| Habit drawer | `ui/habits/HabitDrawer.kt`, `HabitDrawerParts.kt` | v2 New/Edit habit (replaces the 1.3.1 `HabitSheet`, same name): preview row (tap shape → 24-icon grid), name with clash check, Shape + Colour group, Goal (Yes/no · Count with amount + unit chips · Time with an M3 slider on the canvas stops), Repeat on (Every day / Weekdays / Times a week, day toggles or 1–6), Remind me (quick times + Other → Cookie dial), Delete habit row. Habit page's Reminder / Repeat rows open the focused one-item drawer (`part`). Draft survives rotation. Created + deleted a test habit on the vivo. |
| Finance drawer + Ivy | `ui/finance/FinanceDrawer.kt`, `IvyImportSheet.kt`, `data/money/IvyCsv.kt`, `IvyImport.kt` | ☰ on Finance: Bills, Reports, Add account (1.3.1 account drawer for now), Import (file picker → preview: counts, new accounts/categories, already-in-Kairo, planned payments → monthly bills switch), Export. Import now keeps time + description (v10); export writes them. Checked on the vivo with a test CSV, cancelled (nothing written). |

## Not built yet (designed on the canvas)

**Next up:** Finance extras need **design first** (not on the canvas): set budget, per-category budgets, categories & tags management, account page. Restyle Add account to the canvas "New account" sheet (name, Bank/UPI/Cash/Card/Wallet chips, balance now; Kairo has no UPI account type yet). Otherwise go on with Habits below.

Then, roughly in order:
- **Habits:** per-day notes; long-press select + reorder; habit search; habit widgets.
- **Tasks:** row ⋮ as the grouped DropdownMenuPopup (still the 1.3.1 sheet); Trash (needs "keep deleted 30 days" data); v2 Quick Add, task page, date sheet, repeat sheet restyle; shape picker for lists (official shapes only).
- **Calendar:** Kairo-owned events (in lists, repeat/link/location, editable) need a data step; drag to move/resize; multi-select; search; event reminders; time-zone row.
- **Focus tab:** the canvas Focus boards (ring / liquid / minimal run, pick, settings, stats, session) — the tab still shows the 1.3.1 focus screen.
- **Account page** (avatar): not designed; the avatar opens Settings for now. Onboarding: not designed (1.3.1 welcome still shows; the spotlight tour is off).
- **Widgets:** still 1.3.1.

## Known gaps / not verified

- Saving a new/edited event or transaction wasn't tested on the phone (to keep the owner's data clean). Same for actually running an Ivy import or export (preview only).
- In landscape, sheets keep their title and buttons outside the scroll, so the scroll area is short (usable, not designed).
- adb gotcha: the package is `app.kairo` (no `.debug` suffix); launch with `adb shell monkey -p app.kairo -c android.intent.category.LAUNCHER 1` and check `dumpsys activity activities | grep mResumedActivity` before tapping.
- Ivy planned payments always become *monthly* bills (Kairo bills are monthly only).
- Old 1.3.1 files over 300 lines still exist (CalendarScreen was rewritten; `ui/money/MoneyDetails.kt`, `MoneyScreen.kt`, `Widgets.kt`, `FocusScreen.kt`, `SettingsScreen.kt`, `StatsScreen.kt`…): split them when a step touches them. Unused 1.3.1 money screens (`MoneyScreen`, Insights) can be removed once Finance is complete.
- CLAUDE.md §1 still describes the design phase in places; the owner started the build on 2026-11-28.

## Session 2026-12-01 (uncommitted)

- **Onboarding v2**: `ui/onboarding/Welcome.kt` (4 pages + "What should we call you?" with photo and name), `Tour.kt` (8-step spotlight over v2 controls: views, hero, lists ☰, search, avatar, nav, +, swipe tip). New DataStore keys `onboardedV2` / `tourDoneV2`, so v1 users see it once. Settings → Help → Replay the tour. `FirstRun.kt` hosts welcome, tour and the update offer.
- **Profile**: name + photo (`data/settings/ProfilePhoto.kt`, 512px JPEG in app files; system photo picker, no permission). `ui/profile/Avatar.kt` on Cookie-9 everywhere the account button was; Settings top card opens `ProfileSheet`.
- **Greeting splash**: built, then dropped by the owner the same day ("not really working").
- **Finance**: "New category" (+) at the end of the Category menu in the amount drawer, and "New account" on the Account menu; `NewCategorySheet.kt`. `NoAccountCard.kt` on Activity and Accounts while there's no account. Finance drawer: Bills, Reports, Add account, Add category (Ivy import/export only in Settings → Data; Settings import now uses the preview drawer).
- **Habits**: reminders repeat through the day (Once · 2 h · 3 h · Custom 30 min–6 h, until 6–11 PM). DB v14 `habits.remindEvery` / `remindUntil`; one alarm per habit always set for the next slot (`HabitReminders.nextReminder`). UI in `ui/habits/HabitRemind.kt`.
- **Timer widget**: fixed 2x2, `resizeMode="none"`; the Pill keeps its proportions (ScaleToFit.CENTER). Wide/tall layouts removed. An already-placed widget may keep its old size until re-added.
- **Native button groups (owner, 2026-12-01)**: every connected choice row now goes through `ui/common/ConnectedGroup.kt` → `ExpressiveGroup` (real `ButtonGroup` + `animateWidth`: press springs the button wider and squeezes neighbours; connected shapes morph). Never hand-roll a Row of ToggleButtons again. Exception: the Tasks list filter (`ListRow`, a scrolling LazyRow) — ButtonGroup can't scroll; still hand-rolled, open question for the owner. Focus view switcher is capped at 280dp wide (estimate, not checked on screen).
- **Tour outline**: 8dp even gap, corners concentric with each control, 3dp ring drawn outside the hole; targets measure the control itself (views group's bottom gap moved outside the target).
- **Focus Ring view**: drawn by `ui/common/WavyRing.kt` (Canvas), not `CircularWavyProgressIndicator`: the M3 one's wave depth is locked to its wavelength (a fractional `amplitude` drew flat in material3 1.5.0), so at 284dp it was either packed tight or too squiggly. 6dp line, 2.5dp waves 24dp apart, 3dp gap, flat track, drifting waves. Owner approved look by iteration on 2026-12-01. Everywhere else keeps the real indicator.
- **Focus alarm re-arm**: `FocusController` re-sets the end alarm on app start (updates/reboots clear alarms).

## Released: 2.5.0 (versionCode 11, commit e6b19d4, 2026-12-01)

Everything in "Session 2026-12-01" above, plus: each tab has its own spotlight tour on first visit (`ui/onboarding/TourSteps.kt`, DataStore `toursSeen`; the old `tourDoneV2` counts as Tasks seen; Settings → Replay resets all), and Calendar remembers Month/Week/Day (SharedPreferences "calendar"/"view").

## Focus timer controls (owner, 2026-12-01) — built, uncommitted

Today the timer can only Start/Pause, Stop (throws the session away, nothing saved) and +5. A focus phase is saved only when it runs to the end (`finishPhase`). What the owner wants, and what goes with it:

| # | Item | Behaviour | Status |
|---|---|---|---|
| 1 | **Finish early and save** | Stop after ≥ 5 min focused opens a drawer: "Save N min" (focus_sessions row, counts for the linked task/habit) or Discard. Under 5 min Stop discards, as before. (No separate Done button: Stop covers it.) | built, not tried on the phone |
| 2 | **Skip to break** | `FocusController.skip()` in focus: saves the focused minutes (if ≥ 5) and starts the break now. | built, not tried on the phone |
| 3 | **Skip the break** | In a break: the next focus session starts right away (owner). | built, not tried on the phone |
| 4 | **Skip on the last session** | Skipping the last focus session saves (≥ 5 min) and ends the round. | built, not tried on the phone |
| 5 | **Notification actions** | Pause/Resume and Skip; the notification now also stays while paused ("Paused · 12:34 left"). | built, not tried on the phone |
| 6 | **Widget** | No Skip on the widget (owner). | decided |
| 7 | **Stop asks when it would lose time** | See #1 (`ui/focus/FocusControls.kt`, StopSheet). | built, not tried on the phone |
| 8 | **Where the controls go** | Stop · Start/Pause · Skip in one row (fits 360dp), "+5 min" tonal button under it. | built, not tried on the phone |

Also fixed: a session that ran to the end was saved at its configured length, so +5 minutes were never counted (`FocusState.totalMs` now tracks the real length). Files: `focus/Focus.kt` (controller), `focus/FocusModel.kt` (entity, DAO, state), `ui/focus/FocusControls.kt`, `ui/focus/FocusClocks.kt` (split out of FocusScreen).

## Session 2026-12-04: Focus tab v2 (uncommitted)

- **Finance blank page fixed**: editing a transaction deleted and re-inserted it (new id), so the open TxPage found nothing and drew nothing. `MoneyRepository.save` now updates in place (both transfer legs keep their ids).
- **Focus tab rebuilt to the canvas Focus boards**, with owner changes: no green (goal bar, finished, bars use primary), no check marks (picked rows only highlight; Done buttons have no icon), no Cookie shapes (Liquid is a circle, the done hero is `MaterialShapes.Arch`).
  - Tab (`ui/focus/FocusScreen.kt`, `FocusSetup.kt`, `FocusToday.kt`): Focus on row → pick drawer (`FocusPick.kt`: search, No item / Events today / Tasks / Habits); Pomodoro · Timer · From – To group + tune; clock card; presets (FilterChips) + Custom drawer, Timer slider 5 min–10 h, From → To with dial drawers ("Up to 10 hours", "Start at …" waits and starts by alarm); Start; Today card → stats. A running session shows a bar that opens the page.
  - Running page (`FocusPage.kt`, its own `Route.FocusRoute`): hide, Ring/Liquid/Minimal icon group, item, clock, dots, Stop · Pause · +5. Stop asks (Give up · Keep going · Save, Save from 5 min); in a break Stop skips it. Done state: Time for a break / Break over / All done with Start break, Skip break, Start focus n of N, Mark task done, Another round, Close. The on-page Skip button from 2.6.0 is gone (the design has none); Skip stays on the notification.
  - Settings drawer (`FocusSheets.kt`): daily goal, clock, when time is up (Chime / Vibrate / Silent), start breaks by themselves, Do not disturb (asks for DND access once), keep the screen on.
  - Stats (`FocusStats.kt`, `FocusStatsParts.kt`, `FocusSession.kt`, `Route.FocusStatsRoute`): week / 30 days, bars vs goal, finished / stopped / gave up, when you focus, by item (filters history), history → session drawer (timeline, Delete with Undo, Focus again).
  - Data: DB v15 adds `focus_sessions.outcome/plan/pauses/eventId/title`; `FocusState` has mode, timer/range, done, scheduled start, pause log; settings in `FocusPrefs` (prefs file "focus"). Notifications/DND/persistence in `focus/FocusNotify.kt`.
- Built and installed on the vivo; **not checked on screen** (the phone was locked).
- **Focus declutter (owner, same day):** tab is now mode group + tune, a small "Focus on" chip, the clock on the plain screen (no card), dots, Start, Today. Presets moved into the Timer drawer (tap the clock in Pomodoro). Ring waves grow from a flat track as time passes (as before); Liquid is the Cookie-12 again (owner wants the cookie here; done hero stays Arch); Minimal is smaller. Item tiles use secondaryContainer (no list accents). Stats bars are the Finance-report pills (2dp gaps, dashed goal line; met = primary, under = primaryContainer); "When you focus" is a 24-hour dial of twelve 2-hour arcs (`FocusCharts.kt`).
- **Timer widget:** back to the official diagonal `MaterialShapes.Pill`, fixed 2x2, 44dp buttons inside the shape. A web search found no Google timer widget to copy, so this follows the M3 Expressive shape itself. Not checked on the home screen; an already-placed 3x2 widget needs re-adding.
- **Focus tab, round 3 (owner):** mode is a small dropdown on the left (Expressive `DropdownMenuPopup` + `DropdownMenuGroup`, current mode tinted, no check), tune on the right; 10dp more gap before Today; the running bar is the grey card with a small `CircularWavyProgressIndicator`, not solid primaryContainer.
- **Colours from your photo:** Settings → Appearance shows "Colors from your photo" once a profile photo exists. `ui/theme/PhotoScheme.kt` runs Material's content-based dynamic colour (MDC 1.13 `QuantizerCelebi` → `Score` → `SchemeContent` at the chosen contrast; added `com.google.android.material:material`). Only accent roles; surfaces stay neutral. One source at a time: photo, wallpaper or seed. Not checked on the phone (no photo set).
- **Focus tab, round 4 (owner):** Today card gone from the tab; a stats icon (ic_bar_chart) sits beside settings in the top row and opens the stats page. The running session shows as plain detail (no card). Ring is now the native `CircularWavyProgressIndicator` (6dp stroke, 28dp wavelength, 6dp/s wave speed); `WavyRing` is no longer used by Focus. Controls: Stop and +5 are `FilledTonalIconButton` with large round → pressed shapes; Play/Pause is `FilledIconToggleButton` with extra-large round (paused) / square (running) / pressed shapes, primary both ways; sizes kept at 72dp and 120×96 (M3 large/XL overflow 360dp). Transaction drawer: "Title (optional)", "Add tag (optional)", "Description (optional)".

## Session 2026-12-05

- **Releases on GitHub Actions** (`.github/workflows/release.yml`, docs/build/release.md): manual run (minor/major/patch) or a `[release]` / `[major]` commit on main. Version comes from the latest tag and is passed to Gradle (`-PkairoVersionName/Code`, code = major*10000+minor*100+patch); nothing is committed, only the tag and the Release with the APK. Needs the four signing secrets.
- **AppFunctions for AI assistants** (`assistant/KairoAppFunctions.kt`, `AssistantModels.kt`; androidx.appfunctions 1.0.0): addTask, listOpenTasks, completeTask, logExpense, startFocus, stopFocus, getFocusStatus. On-device only; Android binds the generated `KairoAppFunctionService` for callers with EXECUTE_APP_FUNCTIONS (system assistants). Android 16+ only: the vivo is Android 12, so it was only checked to build (debug and R8 release) and not to crash there. Gemini's AppFunctions support was a private preview (May 2026). Test on an Android 16 device with `adb shell cmd app_function list-app-functions --package app.kairo`.

## Session 2026-12-24 (uncommitted): colour, round chips, reports, widgets

- **Default theme is amber and teal**: MDC `SchemeExpressive` on seed `#00666A` (`defaultScheme` in `ui/theme/Schemes.kt`). Wallpaper colour is off until picked.
- **Everything that isn't a card is fully round** (owner): `PillChip` and `PillMenu` in `ui/common/Pills.kt` for every chip and dropdown. Keep cards slim: the first pass was "too much room to breathe".
- **Finance**: slimmer Spent card with round Income / Net tiles; Account and Category are two equal pills above Upcoming bills; a row's time sits under its amount. `WavyBar` (7dp stroke) is the one progress line.
- **Reports**: bars and a donut to swipe between (green = under average, coral = over). Export (PDF or CSV) in `ReportExport.kt`, `ReportPdf.kt`, `ExportSheet.kt`: totals, statistics, month by month, by category, every transaction. Transfers are left out; months start at the first transaction. The PDF uses the app's own font, because vivo's system font made it 11 MB.
- **Widgets**: redrawn when the app's theme changes; Timer is 3x2; Actions regrouped; Today says "all done" only when it has nothing to list. Its rows come from `widgets/ListService.kt` on Android 12: Glance's own service waits on WorkManager, which vivo delays, so rows sat on "Loading…".
- Checked on the vivo: dark, and light on Finance and New report (with wallpaper colour). Exported totals matched the database. Not checked: the amber theme in light, high contrast.
- **After the code review (same day)**: the report's filters survive a rotation or Android closing the app, and saving is owned by the report screen (`rememberReportExport`), so the file is still written; a failed save deletes its empty file. Exports name every account, category and tag, and always show years. The PDF doesn't use "tnum" or joined letters, because PdfDocument then drops the characters from the text. Category waves are still (`WavyBar(track = false)`). `PillChip(opens = true)` is for chips that open or remove something. Widgets redraw on a dark-mode or wallpaper change, not on a rotation.
- **First unit tests**: `app/src/test/.../ReportTest.kt`; run `./gradlew :app:testDebugUnitTest --max-workers=2`.
