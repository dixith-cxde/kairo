# Redesign to the Expressive design-system (branch `redesign/expressive-ds`)

*Started 2026-12-22. Owner asked to recreate Kairo's UI from `design-system/` (a spec taken from PixelPlayer) in Kotlin + Compose + M3 Expressive, on a branch, not main.*

## Decisions (owner, 2026-12-22)

| Question | Decision |
|---|---|
| Scope | **New UI, keep data.** Room, repositories, ViewModels, notifications, widgets, calendar sync stay. Every screen, the theme and the shell are rebuilt. |
| Design-system vs CLAUDE.md rules | **The design-system wins, except the banned things.** Still banned: Puffy, PuffyDiamond, Heart and Burst/SoftBurst shapes (habits also no puffy/clover/cookie); AlertDialog / DatePickerDialog / TimePickerDialog (drawers stay). Everything else follows `design-system/`: wallpaper colour by default, tonal (not neutral gray) surfaces, its type scale, squircle corners, its springs and nav transitions, floating 90dp nav bar with labels, focus mini bar. |
| Uncommitted finance work | Committed on main first (c5402e1), branch made from there. |
| GPLv3 | Kairo writes its own code from the specs (sizes, colours, springs). Recipes are not pasted. The squircle shape is Kairo's own (no JitPack dependency). |

Kept from Kairo because the design-system says nothing against them: tabular digits, ₹ with Indian grouping, haptics on complete/delete/undo, files ≤ 300 lines.

## Order

1. **Theme foundations**: wallpaper colour default, tonal surface roles, Google Sans Flex rounded type scale, `SmoothCornerShape` + `ShapeCache` + segmented shapes, motion tokens (springs, easings, nav transitions), haptics levels. `KairoColors` surface tokens now map to scheme roles, so every screen moves at once.
2. **App shell**: floating nav bar (90dp, labels, bouncy pill indicator, 32dp smooth corners), ScreenSurface depth on pushed pages, DS push/pop + tab transitions, bottom fade scrim, create FAB above the bar.
3. **Shared components**: list rows, segmented groups, sheets, buttons, chips, top bars (collapsing large title), empty states, undo bar.
4. **Tasks** (collection pattern + task row/checkbox/quick-add extensions).
5. **Habits** (collection + stats tiles + week strip).
6. **Calendar** (week strip, timeline).
7. **Finance** (dashboard + stats pattern, charts).
8. **Focus** (expandable player sheet → focus mini bar ↔ full focus screen, wavy progress).
9. **Search, Settings, Onboarding** (patterns/).
10. Widgets last.

Each step: compile-check with `--max-workers=2`, install debug on the vivo at the end of a batch.

## Owner feedback

- 2026-12-22: "the UI still looks the same, nothing fun carried over". The fun parts (press-scale springs, shape badges, hero cards, morphing blobs, count-ups) must land with each screen rebuild, starting with Tasks.

## Progress

- [x] 1 Theme foundations (tonal surfaces, wallpaper default, DS type scale, SmoothCornerShape + Smooth.*, Segmented 24/8 on all SegmentedListItems, Motion tokens + DS push/pop)
- [x] 2 Floating nav bar (90dp squircle surfaceContainer bar, icon + label tabs, bouncy secondaryContainer pill, bottom fade; + FAB 16dp above its right end; `NavBarClearance` for list bottom padding). Hide-on-scroll dropped (design-system keeps the bar). Installed on the vivo, not yet seen on screen (phone was locked).
- [x] 2b Owner, 2026-12-22: nav back to the earlier v2 bar — icons-only pill sized to its tabs, solid primary selected pill, the + right beside it at the end, hide-on-scroll. The design-system 90dp labelled bar is dropped.
- [x] 2 checked on the vivo (Tasks, Finance): tonal surfaces, labelled bar, bottom fade all right.
- [~] 3 Shared components: done — every drawer goes through `ui/common/KairoSheet` (surfaceContainerLow, 32dp squircle top). Also done: `CollapsingTopBar` + `rememberCollapsingHeader` (180dp → 64dp, width-axis title; on Trash so far), empty state = 120dp shape badge on primaryContainer. Tasks List view: view chips above the week, list chips below (owner). Step 4a (Tasks fun parts): task rows have the expressive check (priority-coloured ring → bouncy primary Cookie-9 with tick) and press-scale; done titles fade; the week day pops with a bouncy spin. Collapsing top bar also on Settings, list pages and Finance detail pages (generic header for any scroll). Step 4b: Habits check-in bounces (overshoot + turn) and rows press-scale. `Modifier.pressBounce()` (watches the finger in the initial pass, consumes nothing) on every clickable segmented row in Calendar, Finance, Focus, Settings, lists, search and task detail (43 rows). Still to do: undo bar, (rows, sheets, top bars, empty states), then ScreenSurface depth on pushed pages

Notes: the owner's phone keeps its saved theme choices (Dark, wallpaper off) because only defaults changed; tonal surfaces show either way. Root-tab lists still use their old bottom padding (120–168dp): switch them to `NavBarClearance` + inset as each screen is rebuilt.
