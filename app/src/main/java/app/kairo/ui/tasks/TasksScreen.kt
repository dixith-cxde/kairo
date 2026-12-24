@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package app.kairo.ui.tasks

import androidx.compose.material3.MaterialTheme

import app.kairo.ui.common.TabSearchBar

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.kairo.R
import app.kairo.ui.onboarding.tourTarget
import app.kairo.data.model.Task
import app.kairo.ui.common.DateChoice
import app.kairo.ui.common.DateSheet
import app.kairo.ui.common.EmptyState
import app.kairo.ui.common.LocalAppSnackbar
import app.kairo.ui.common.LocalKairoApp
import app.kairo.ui.common.SelectionTopBar
import app.kairo.ui.common.TaskSelectionToolbar
import app.kairo.ui.common.rememberSelection
import app.kairo.ui.theme.KairoTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
/** The date view (connected group at the top). Today is the default view (canvas v65). */
enum class TaskView { All, Overdue, Today, Upcoming, Done }

/** One titled group of rows. */
internal data class Section(val key: String, val title: String, val tasks: List<Task>, val error: Boolean = false, val reschedule: Boolean = false)

/**
 * v2 Tasks tab (canvas v65, approved 2026-11-26): search bar + avatar, the date view group, the
 * compact hero, a single-select list filter row, then sections of segmented rows. Rows have no
 * checkbox: swipe right completes, swipe left deletes, long-press selects, ⋮ opens the row menu.
 */
@Composable
fun TasksScreen(
    onOpen: (Task) -> Unit,
    onSearch: () -> Unit,
    onVoice: () -> Unit,
    onLists: () -> Unit,
    onAccount: () -> Unit,
) {
    val app = LocalKairoApp.current
    val all by app.repository.tasks.collectAsStateWithLifecycle(initialValue = null)
    val lists by app.repository.lists.collectAsStateWithLifecycle(initialValue = emptyList())
    var view by rememberSaveable { mutableStateOf(TaskView.Today) }
    // List or Timeline, remembered across launches (like Calendar's view); Timeline unless you picked List (owner, 2026-12-12).
    val prefs = androidx.compose.ui.platform.LocalContext.current.let { remember { it.getSharedPreferences("tasks", android.content.Context.MODE_PRIVATE) } }
    var mode by rememberSaveable { mutableStateOf(TasksMode.entries.firstOrNull { it.name == prefs.getString("mode", null) } ?: TasksMode.Timeline) }
    // The week strip's day; null = today, so an app left open past midnight moves on with the date.
    var dayEpoch by rememberSaveable { mutableStateOf<Long?>(null) }
    val now = rememberNow()
    // null = every list; 0 = Inbox (tasks with no list); else a list id.
    var pickedList by rememberSaveable { mutableStateOf<Long?>(null) }
    val selection = rememberSelection()
    val snackbar = LocalAppSnackbar.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var rescheduleOverdue by remember { mutableStateOf<List<Long>?>(null) }
    val tasks0 = all ?: return
    val today = LocalDate.now()
    val day = dayEpoch?.let(LocalDate::ofEpochDay) ?: today
    val listMap = lists.associateBy { it.id }
    val tasks = when (pickedList) {
        null -> tasks0
        0L -> tasks0.filter { it.listId == null || it.listId !in listMap }
        else -> tasks0.filter { it.listId == pickedList }
    }

    // Complete / not done with Undo (rule 9: haptic on complete and undo).
    val toggle: (Task) -> Unit = { t ->
        haptic.performHapticFeedback(if (!t.done) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff) // check / uncheck
        scope.launch { app.repository.setDone(t, !t.done) }
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val r = snackbar.showSnackbar(if (t.done) "Marked not done" else "Completed", actionLabel = "Undo", duration = SnackbarDuration.Short)
            if (r == SnackbarResult.ActionPerformed) {
                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                app.repository.setDone(t.copy(done = !t.done), t.done)
            }
        }
    }

    val byTime = compareBy<Task, java.time.LocalTime?>(nullsLast()) { it.time }
    val byDay = compareBy<Task>({ it.due }, { it.time ?: java.time.LocalTime.MAX })
    val open = tasks.filter { !it.done }
    val overdue = open.filter { it.due != null && it.due < today }.sortedWith(byDay)
    val todayOpen = open.filter { it.due == today }.sortedWith(byTime)
    val dayOpen = open.filter { it.due == day }.sortedWith(byTime)
    val dayDone = tasks.filter { it.done && (it.due == null || !it.due.isAfter(day)) && doneOn(it, day) }
    val upcoming = open.filter { it.due != null && it.due > today && it.due <= today.plusDays(7) }.sortedWith(byDay)
    val later = open.filter { it.due != null && it.due > today.plusDays(7) }.sortedWith(byDay)
    val noDate = open.filter { it.due == null }
    val doneToday = tasks.filter { it.done && (it.due == null || !it.due.isAfter(today)) && doneOn(it, today) }

    val sections = when (view) {
        TaskView.All -> listOf(
            Section("o", "Overdue", overdue, error = true, reschedule = true), Section("t", "Today", todayOpen),
            Section("u", "Next 7 days", upcoming), Section("l", "Later", later), Section("n", "No date", noDate),
            Section("d", "Done", doneToday),
        )
        TaskView.Overdue -> listOf(Section("o", "Overdue", overdue, error = true, reschedule = true))
        TaskView.Today -> listOf(Section("t", "To do", dayOpen), Section("d", if (day == today) "Done today" else "Done", dayDone))
        TaskView.Upcoming -> upcoming.groupBy { it.due!! }.map { (d, ts) ->
            Section("u$d", if (d == today.plusDays(1)) "Tomorrow" else d.format(Weekday), ts.sortedWith(byTime))
        } + Section("l", "Later", later)
        TaskView.Done -> listOf(Section("d", "Done today", doneToday))
    }.filter { it.tasks.isNotEmpty() }

    val hadToday = tasks.any { it.done && it.due == day } || dayOpen.isNotEmpty()
    val openDays = remember(open) { open.mapNotNull { it.due }.toSet() }
    val k = KairoTheme.colors
    Box(Modifier.fillMaxSize().background(k.bg)) {
        Column(Modifier.fillMaxSize()) {
            TabSearchBar("Search in tasks", onSearch = onSearch, onVoice = onVoice, onMenu = onLists, onAccount = onAccount)
            androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            // Height the timeline can spread into: from where it starts on screen down to the nav, measured
            // (not guessed), so a taller header, a bigger font or a smaller phone all fit.
            val listState = androidx.compose.foundation.lazy.rememberLazyListState()
            val density = androidx.compose.ui.platform.LocalDensity.current
            // Measured from the page top only (scroll offset added back), so scrolling never changes it.
            var room by remember { mutableStateOf(maxHeight - 292.dp) }
            androidx.compose.runtime.LaunchedEffect(listState, maxHeight) {
                androidx.compose.runtime.snapshotFlow {
                    val info = listState.layoutInfo
                    if (listState.firstVisibleItemIndex != 0) null
                    else info.visibleItemsInfo.firstOrNull { it.key == "tl-gap" }
                        ?.let { info.viewportEndOffset - (it.offset + listState.firstVisibleItemScrollOffset) - it.size }
                }.collect { px -> if (px != null) room = with(density) { px.toDp() } - 168.dp }
            }
            val timeW = rememberTimeWidth(tasks.filter { it.due == today && it.time != null }.mapNotNull { it.time }, now)
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 168.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                val timeline = mode == TasksMode.Timeline
                item(key = "head") {
                    TasksHead(if (timeline || view != TaskView.Today) today else day, today, mode) { m ->
                        mode = m; selection.clear(); prefs.edit().putString("mode", m.name).commit() // written now, so closing the app right after can't lose it
                    }
                }
                if (timeline) {
                    item(key = "lists") { ListRow(lists, pickedList) { pickedList = it; selection.clear() } }
                    item(key = "tl-gap") { Spacer(Modifier.height(16.dp)) }
                    timeline(today, now, tasks, listMap, selection, room, timeW, toggle, onOpen)
                    return@LazyColumn
                }
                // Owner, 2026-12-22: the view chips sit above the week, the list chips below it.
                // The bottom gap sits outside the tour target, so the outline hugs the 40dp group.
                item(key = "views") {
                    ViewGroup(view, Modifier.padding(top = 8.dp, bottom = 18.dp).tourTarget("views", 20.dp)) { view = it; dayEpoch = null; selection.clear() }
                }
                // The week replaces the blue hero card (owner, 2026-12-11); picking a day shows that day.
                // While a chip view shows, no day is picked in the week.
                item(key = "week") {
                    TaskWeek(if (view == TaskView.Today) day else null, today, { it in openDays }) { d ->
                        dayEpoch = d.toEpochDay().takeIf { d != today }; view = TaskView.Today; selection.clear()
                    }
                }
                // Nothing to show: the filters fold away, leaving the empty state (owner, 2026-12-04).
                // A picked list keeps its filters so you can switch back.
                item(key = "lists") { TopFold(sections.isNotEmpty() || pickedList != null) { ListRow(lists, pickedList) { pickedList = it; selection.clear() } } }
                sections.forEachIndexed { si, s ->
                    item(key = "h-${s.key}") {
                        SectionTitle(s.title, s.tasks.size, s.error, Modifier.animateItem()) {
                            if (s.reschedule) TextButton(
                                onClick = { rescheduleOverdue = s.tasks.map { it.id } }, shapes = ButtonDefaults.shapes(),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                            ) {
                                Icon(painterResource(R.drawable.ic_event_upcoming), null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (s.tasks.size > 1) "Reschedule all" else "Reschedule")
                            }
                        }
                    }
                    rows(s, listMap, today, selection, toggle, onOpen, si)
                }
                if (sections.isEmpty()) item(key = "empty") { Empty(view, hadToday, day == today) }
            }
            }
        }
        // Select all covers what's on screen: in Timeline only today's Anytime rows can be selected.
        val selectable = if (mode == TasksMode.Timeline) tasks.filter { it.due == today && it.time == null }.map { it.id } else sections.flatMap { s -> s.tasks.map { it.id } }
        SelectionTopBar(selection, selectable, Modifier.align(Alignment.TopCenter).statusBarsPadding())
        TaskSelectionToolbar(selection, tasks, lists, onOpen, modifier = Modifier.align(Alignment.BottomCenter))
    }
    rescheduleOverdue?.let { ids ->
        DateSheet(
            initial = DateChoice(today, null, true),
            title = if (ids.size > 1) "Reschedule ${ids.size} tasks" else "Reschedule",
            onDismiss = { rescheduleOverdue = null },
        ) { ch ->
            scope.launch { app.repository.reschedule(ids, ch.date, ch.time, ch.reminder) }
            rescheduleOverdue = null
        }
    }
}

/** Done today: completed today (or a done task due today when the completion time is unknown). */
internal fun doneOn(t: Task, today: LocalDate): Boolean {
    val at = t.completedAt ?: return t.due == today
    val day = java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    return day == today
}

// ---------------------------------------------------------------- header
/** Folds [content] away (shrink + fade) when [shown] turns false, and back in when it returns. */
@Composable
private fun TopFold(shown: Boolean, content: @Composable () -> Unit) {
    val motion = MaterialTheme.motionScheme
    androidx.compose.animation.AnimatedVisibility(
        visible = shown,
        enter = androidx.compose.animation.expandVertically(motion.defaultSpatialSpec()) + androidx.compose.animation.fadeIn(motion.defaultEffectsSpec()),
        exit = androidx.compose.animation.shrinkVertically(motion.defaultSpatialSpec()) + androidx.compose.animation.fadeOut(motion.fastEffectsSpec()),
    ) { content() }
}

@Composable
internal fun Empty(view: TaskView, hadToday: Boolean, isToday: Boolean = true) {
    val (title, body) = when (view) {
        TaskView.Today -> if (hadToday) "All done" to (if (isToday) "The rest of the day is yours." else "Nothing left that day.")
            else "A clear day" to (if (isToday) "Nothing due today." else "Nothing due.")
        TaskView.Overdue -> "Nothing overdue" to "You're caught up."
        TaskView.Upcoming -> "Nothing coming up" to "The week ahead is open."
        TaskView.Done -> "Nothing done yet" to "Finished tasks show here."
        TaskView.All -> "No tasks" to "Add one with +."
    }
    EmptyState(title = title, body = body, modifier = Modifier.padding(top = 24.dp),
        icon = if (view == TaskView.Overdue || view == TaskView.Done) R.drawable.ic_check else R.drawable.ic_task_alt)
}

internal val Clock: DateTimeFormatter = DateTimeFormatter.ofPattern("h:mm a")
internal val Weekday: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE")
internal val ShortDay: DateTimeFormatter = DateTimeFormatter.ofPattern("EEE d MMM")
