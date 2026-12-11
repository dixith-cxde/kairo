package app.kairo.ui.onboarding

import app.kairo.R
import app.kairo.navigation.Tab

/** One spotlight: the [tourTarget] id it points at (null = a centred tip about gestures). */
internal class Step(val id: String?, val icon: Int, val title: String, val body: String)

/**
 * Each tab explains itself the first time you open it (owner, 2026-12-01). Tasks, the first tab,
 * also shows what every tab shares: search, you, the nav and +. A step whose control isn't on
 * screen (no habits yet, say) is skipped.
 */
internal fun tourSteps(tab: Tab): List<Step> = when (tab) {
    Tab.Tasks -> listOf(
        Step("tasks.mode", R.drawable.ic_schedule, "List or timeline", "See every task, or just today in time order."),
        Step("tasks.week", R.drawable.ic_today, "Your week", "Tap a day to see what's due then."),
        Step("views", R.drawable.ic_today, "Slice your day", "Today, upcoming, overdue or done. Tap one to switch."),
        Step("lists", R.drawable.ic_menu, "Lists and Trash", "Open the drawer for your lists, archived lists and Trash."),
        Step("search", R.drawable.ic_search, "Search everything", "Tasks, lists, habits and money. The mic adds a task by voice."),
        Step("account", R.drawable.ic_person_filled, "That's you", "Your profile, colours, app lock and imports live here."),
        Step("nav", R.drawable.ic_explore, "Five tabs", "Tasks, Habits, Calendar, Finance and Focus. Each shows you around the first time."),
        Step("add", R.drawable.ic_add_bold, "Create anything", "A task, habit, event, expense or list, from any tab."),
        Step(null, R.drawable.ic_swipe, "Swipe to act", "On a task: swipe right to complete, left to delete. Long-press to select several."),
    )
    Tab.Habits -> listOf(
        Step("habits.week", R.drawable.ic_today, "Your week", "Each day's ring fills as you check habits off. Tap a day to see it."),
        Step("habits.row", R.drawable.ic_check_circle, "Check it off", "Tap the shape to log today. Tap the name for its history and settings."),
        Step(null, R.drawable.ic_swipe, "Swipe and hold", "Swipe right for done, left for not done. Long-press to select, then drag to reorder."),
        Step("add", R.drawable.ic_add_bold, "New habit", "Tap + and pick Habit: a yes/no, a count or a time, with reminders."),
    )
    Tab.Calendar -> listOf(
        Step("cal.views", R.drawable.ic_calendar_month, "Month, week or day", "Switch how much you see at once."),
        Step("cal.month", R.drawable.ic_today, "Pick a day", "Dots mark tasks and events. Swipe sideways for the next month."),
        Step("cal.summary", R.drawable.ic_event_available, "The day at a glance", "What's planned on the day you picked."),
        Step("lists", R.drawable.ic_menu, "Your calendars", "Show or hide your phone's calendars and your task lists."),
    )
    Tab.Finance -> listOf(
        Step("fin.views", R.drawable.ic_account_balance_wallet, "Activity and accounts", "Every transaction, or your balances by account."),
        Step("fin.month", R.drawable.ic_bar_chart, "Months and reports", "‹ › move by month. The chart opens Reports."),
        Step("fin.spent", R.drawable.ic_payments, "This month", "What went out and what came in."),
        Step("lists", R.drawable.ic_menu, "Bills and more", "Bills, Reports, and adding an account or a category."),
        Step(null, R.drawable.ic_swipe, "Swipe and hold", "Swipe a transaction left to delete. Long-press to select several."),
    )
    Tab.Focus -> listOf(
        Step("focus.task", R.drawable.ic_task_alt, "Focus on something", "Link a task or habit; the time counts towards it."),
        Step("focus.clock", R.drawable.ic_timer, "Your timer", "While it's stopped or paused, tap it to change the length and sessions."),
        Step("focus.views", R.drawable.ic_explore, "Three looks", "Ring, Liquid or Minimal."),
        Step("focus.controls", R.drawable.ic_play_arrow_filled, "Start, stop, skip", "Skip keeps what you focused (from 5 min) and goes to the break, or ends a break early. Stop can save it too."),
    )
}
