# Porting guide: from a music player to any app

This kit came from a music player, but almost every component is a general pattern. This guide maps each pattern to its general role and shows worked examples for a **to-do / task app** and a few other app types.

---

## 1. Concept map

| Music concept | General role | To-do app | Notes app | Fitness app | Finance app |
|---|---|---|---|---|---|
| Song | primary item | task | note | workout | transaction |
| Album / playlist | collection | project / list | notebook | program | account / budget |
| Artist | owner/category with avatar | person / assignee / area | tag | coach / muscle group | payee |
| Genre | category tile | label / context | topic | activity type | category |
| Album art | item cover image | project cover / emoji / color | note thumbnail | exercise image | merchant logo |
| Now playing | the one active item | focused task / running timer | open draft | active workout | — |
| Mini player | persistent active-item bar | focus timer bar | draft-in-progress bar | live workout bar | sync/upload bar |
| Full player | expanded active-item screen | focus mode screen | distraction-free editor | workout screen | — |
| Queue | ordered upcoming items | today's plan / up next | — | set list | scheduled payments |
| Lyrics (synced) | time-synced text | subtasks / checklist with progress | outline | coaching cues | — |
| Seek bar (wavy) | progress over time | timer / completion % | reading progress | set progress | budget used |
| Shuffle / repeat toggles | mode toggles | sort mode / recurring | — | — | — |
| Library tabs | collection type tabs | Today / Upcoming / Projects / Labels | All / Notebooks / Tags | Plans / History | Accounts / Categories |
| Recently played | recent activity carousel | recently completed | recently edited | recent workouts | recent transactions |
| Daily mix | generated collection | smart list (due soon, high priority) | resurfaced notes | suggested workout | insights |
| Stats screen | insights | productivity stats | writing stats | progress | spending |
| Recap (story slides) | periodic summary | weekly review | year in notes | monthly recap | monthly report |
| Equalizer | many-slider control panel | — | — | — | budget allocation |
| Sleep timer sheet | time-option picker | snooze / reminder picker | reminder | rest timer | reminder |
| Song info sheet | item detail sheet | task details | note info | exercise info | transaction details |
| Edit song sheet | item edit form | edit task | — | edit workout | edit transaction |
| Swipe to queue | swipe row action | swipe to complete / schedule | swipe to archive | — | swipe to categorize |
| Multi-select | bulk actions | bulk move/complete | bulk tag | — | bulk categorize |
| Search with genre grid | search + browse categories | search + label grid | search + tag grid | search + type grid | search + category grid |
| Setup screen | onboarding pager with permission cards | onboarding (notifications, calendar) | onboarding | health permissions | bank linking |

---

## 2. Which doc to open for which need

| I need… | Open |
|---|---|
| Theme, colors, fonts, shapes | `foundations/*` and `recipes/project-setup.md` |
| App shell, bottom bar, top bars, drawer, scrollbar, undo bar | `components/navigation-and-chrome.md` |
| Rows, cards, covers, grids, selection, swipe, empty states | `components/lists-cards-and-media.md` |
| Buttons, toggles, chips, menus, sheets, dialogs, fields, reorder | `components/controls-sheets-and-dialogs.md` |
| Persistent bottom bar that expands to a full screen | `components/expandable-player-sheet.md` |
| Charts, stat tiles, story progress, category tiles, decorative shapes | `components/data-viz-and-decorative.md` |
| Per-item colors from an image or a seed | `foundations/dynamic-color-from-content.md` |
| A list screen with tabs + a detail screen with hero | `patterns/collection-and-detail-screens.md` |
| Dashboard / home, search, stats, weekly recap | `patterns/home-search-and-insights.md` |
| Settings and onboarding | `patterns/settings-and-onboarding.md` |

---

## 3. Worked example: a to-do app

### Screens

| To-do screen | Built from |
|---|---|
| **Home / Today** | Home pattern: greeting top bar → "Up next" hero card (like the Daily Mix card, with a collage of project colors) → horizontal carousel "Recently completed" (recently-played carousel) → stats overview card (tasks done this week). |
| **Projects (library)** | Collection screen: tab row (Today · Upcoming · Projects · Labels), sort/filter row, segmented list of task rows or a 2-column grid of project cards with cover collages. FAB "New task". |
| **Project detail** | Detail screen: hero with cover/color (MediaDetailHero) that collapses into the top bar, action row (primary pill "Start focus", tonal "Add task", icon buttons), segmented task list. |
| **Label/person page** | Artist-detail pattern: cookie-shaped avatar, counts, list. |
| **Focus mode** | Expandable player sheet: mini bar shows the active task + timer + play/pause; expanded shows big task title over the project cover, wavy timer progress, hero play/pause, skip to next task, "up next" queue sheet, subtasks in the lyrics pane (current subtask highlighted). |
| **Search** | Search pattern: pill search bar, recent search chips, result sections, label grid with per-label colors and icons. |
| **Insights** | Stats pattern: range selector (Day/Week/Month/Year), stat tiles, bar chart of completions per day, ranked list of projects. |
| **Weekly review** | Recap story slides: segmented progress bar, tap zones, slide templates (big number, top list, persona, quiz), share card. |
| **Settings** | Settings pattern: category cards with shaped icon badges, category pages with switch/slider/choice rows, settings search with highlight. |
| **Onboarding** | Setup pager: welcome with expressive title, permission cards (notifications, exact alarms), finish page. |

### Component swaps

| Music component | Task version |
|---|---|
| Song list item (thumbnail, title, artist · duration, playing EQ icon, more button) | Task row: checkbox in the thumbnail slot (or project-color square), title, "Project · due date", priority dot, more button. Replace the "playing" EQ bars with a "running timer" pulse. |
| Swipe to queue | Swipe right = complete (primary container + check icon), swipe left = schedule. Keep the threshold haptic. |
| Album card (cover + title + artist) | Project card: cover collage of task colors or emoji, name, "12 tasks · 3 due". |
| Playlist cover collage | Project cover made from the first 4 tasks' colors/icons with the collage patterns. |
| Morphing play/pause hero button | Start/pause focus timer. |
| Wavy seek bar | Timer progress (wave amplitude 0 when paused). |
| Queue sheet with drag reorder and swipe to remove | "Up next" plan with reorder and swipe-to-remove plus undo bar. |
| Sleep timer sheet | Reminder / snooze picker. |
| Song info sheet | Task details sheet (notes, subtasks, dates, attachments). |
| Edit song sheet | Edit task form (fields, chips, date pickers). |
| Genre tile grid | Label grid. |

---

## 4. Rules that keep the look consistent

1. **Use roles, not hex.** Surfaces in the `surfaceContainer*` ladder, accents in `*Container` pairs.
2. **Smooth corners everywhere** (`AbsoluteSmoothCornerShape`, 60%); segmented 24/8 for grouped lists.
3. **One expressive accent per screen**: an M3 shape badge, a morphing blob, or a stretched hero title. Not all three.
4. **Rounded Google Sans Flex** for UI text; bold titles, plain secondary text in `onSurfaceVariant`.
5. **Springy touch, emphasized navigation**: press scale with a bouncy spring, 450ms emphasized screen transitions.
6. **Haptic weight follows action weight.**
7. **Floating bottom chrome:** content pads for nav bar + mini bar + 30dp.
8. **Optional per-item color:** derive a scheme from the item's cover/seed and apply it to that item's detail/active screen only.
9. **Empty states are minimal:** one shaped icon badge, one line, one action.
10. **Performance:** cached shapes, draw-phase animation reads, `animateItem()` in lists, stable/immutable list params.

---

## 5. Building a component you can't find here

Compose from the primitives in this order:
1. Container: `Surface`/`Box` with a `ShapeCache` shape and a `surfaceContainer*` color.
2. Content: `Row`/`Column` with 12–16dp padding and 8–12dp gaps.
3. Text: `titleMedium` SemiBold + `bodyMedium` `onSurfaceVariant`.
4. Accent: a `*Container` pill button or an icon in a `MaterialShapes` badge.
5. Motion: press scale (`springBouncy`), `AnimatedVisibility`/`AnimatedContent` for changes, `animateContentSize`.
6. Haptic from the table in `foundations/motion-and-haptics.md`.
