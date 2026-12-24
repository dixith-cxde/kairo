package app.kairo

import android.app.Application
import android.content.pm.ApplicationInfo
import app.kairo.data.TaskRepository
import app.kairo.data.db.KairoDatabase
import app.kairo.data.calendar.PhoneCalendar
import app.kairo.data.settings.SettingsStore
import app.kairo.data.money.MoneyRepository
import app.kairo.reminders.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import app.kairo.widgets.updateAllWidgets

/** App-wide objects, created once. (Manual wiring: small app, no DI framework needed.) */
class KairoApplication : Application() {
    val appScope = CoroutineScope(SupervisorJob())
    val database by lazy { KairoDatabase.create(this) }
    val repository by lazy { TaskRepository(database, appScope) }
    val reminders by lazy { ReminderScheduler(this) }
    val phoneCalendar by lazy { PhoneCalendar(this) }
    val settings by lazy { SettingsStore(this) }
    val money by lazy { MoneyRepository(database, appScope) }
    val habits by lazy { app.kairo.habits.HabitRepository(this, appScope) }
    val focus by lazy { app.kairo.focus.FocusController(this) }
    val updater by lazy { app.kairo.update.Updater(this) }

    /**
     * Bumped when colours change outside Settings: a new wallpaper or dark mode (a configuration
     * change) or a Theme lab pick. The widgets redraw on it, so they always wear the app's colours.
     */
    val themeTick = kotlinx.coroutines.flow.MutableStateFlow(0)

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        val now = systemLook()
        if (now != look) { look = now; themeTick.value++ } // not for a rotation or a font size
    }

    /** What the phone adds to the widgets' colours: dark mode and the wallpaper palette. */
    private fun systemLook() = listOf(resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) +
        listOf(android.R.color.system_accent1_500, android.R.color.system_accent2_500, android.R.color.system_accent3_500, android.R.color.system_neutral1_500).map(::getColor)
    private var look: List<Int> = emptyList()

    override fun onCreate() {
        super.onCreate()
        look = systemLook()
        app.kairo.ui.theme.ThemeLab.init(this)
        val debug = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        ReminderScheduler.createChannel(this)
        app.kairo.focus.FocusController.createChannels(this)
        app.kairo.habits.HabitReminders.createChannel(this)
        app.kairo.reminders.PriorityAlerts.createChannel(this)
        // Full-screen alerts for prioritized events follow the phone calendar (push-based, no polling).
        appScope.launch {
            runCatching { app.kairo.reminders.EventAlertScheduler(this@KairoApplication).sync() }
            runCatching { phoneCalendar.changes().collect { runCatching { app.kairo.reminders.EventAlertScheduler(this@KairoApplication).sync() } } }
        }
        // Habit reminders follow the habits (new time, removed, checked today).
        appScope.launch { habits.habits.collect { app.kairo.habits.HabitReminders(this@KairoApplication).sync(it) } }
        // The 8 PM habit catch-up follows its setting (on by default).
        appScope.launch {
            settings.settings.map { it.habitCatchUp }.distinctUntilChanged()
                .collect { app.kairo.habits.HabitCatchUp.schedule(this@KairoApplication, it) }
        }
        appScope.launch {
            // One-time cleanup of the old default lists/accounts (only ones never used).
            val prefs = getSharedPreferences("seed", MODE_PRIVATE)
            val clean = !debug && !prefs.getBoolean("defaultsCleaned", false)
            repository.seedIfEmpty(sampleTasks = debug, cleanDefaults = clean)
            money.seedIfEmpty(sample = debug, cleanDefaults = clean)
            if (clean) prefs.edit().putBoolean("defaultsCleaned", true).apply()
            // Keep alarms in step with the database: any change to a task re-syncs its reminder.
            repository.tasks.collect { reminders.sync(it) }
        }
        // Widgets follow the data: refresh shortly after tasks or money change.
        appScope.launch {
            // Content changes, or settings (palette, theme) so the widgets match the app.
            // Only the widgets whose data changed are redrawn.
            var last: List<Any?>? = null
            val theme = settings.settings.combine(themeTick) { s, t -> s to t }
            combine(repository.tasks, money.transactions, money.budgets, theme, habits.habits) { a, b, c, s, h -> listOf(a, b, c, s, h) }.collectLatest { now ->
                delay(500)
                val prev = last
                updateAllWidgets(
                    this@KairoApplication,
                    tasks = prev == null || prev[0] != now[0],
                    money = prev == null || prev[1] != now[1] || prev[2] != now[2],
                    theme = prev == null || prev[3] != now[3],
                    habits = prev == null || prev[4] != now[4],
                )
                last = now
            }
        }
        appScope.launch { runCatching { app.kairo.widgets.publishWidgetPreviews(this@KairoApplication) } }
        appScope.launch { runCatching { repository.purgeOldTrash() } } // Trash keeps tasks 30 days
    }
}
