package app.kairo.assistant

import androidx.annotation.RequiresApi
import androidx.appfunctions.AppFunctionDeclaration
import androidx.appfunctions.AppFunctionElementNotFoundException
import androidx.appfunctions.AppFunctionInvalidArgumentException
import androidx.appfunctions.AppFunctionService
import androidx.appfunctions.AppFunctionServiceEntryPoint
import app.kairo.KairoApplication
import app.kairo.data.db.TxKind
import app.kairo.data.model.Task
import app.kairo.data.money.Money
import app.kairo.focus.FocusMode
import app.kairo.focus.FocusState
import app.kairo.focus.Phase
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.roundToLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Kairo's actions for AI assistants such as Gemini, through Android AppFunctions (owner,
 * 2026-12-05). Everything runs on the phone: no server, no network (rule §6). Only callers that
 * Android grants EXECUTE_APP_FUNCTIONS (system assistants) can find or run these. Android 16+;
 * on older phones the system never starts this service.
 *
 * Try one on an Android 16 phone:
 * adb shell "cmd app_function execute-app-function --package app.kairo \
 *   --function 'app.kairo.assistant.KairoAppFunctions#addTask' \
 *   --parameters '{\"task\": {\"title\": \"Buy milk\"}}'"
 */
@RequiresApi(36)
@AppFunctionServiceEntryPoint(serviceName = "KairoAppFunctionService", appFunctionXmlFileName = "kairo_app_functions")
abstract class KairoAppFunctions : AppFunctionService() {
    private val app get() = applicationContext as KairoApplication

    /**
     * Adds a task to Kairo's Inbox.
     *
     * @param task The task's title, and optionally its due date, time and notes.
     * @return The task as saved, with its ID.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun addTask(task: NewTask): TaskInfo = withContext(Dispatchers.IO) {
        val title = task.title.trim()
        if (title.isEmpty()) throw AppFunctionInvalidArgumentException("A task needs a title.")
        val id = app.repository.add(Task(id = 0, title = title, listId = null, due = task.dueDate,
            time = task.dueTime.takeIf { task.dueDate != null }, notes = task.notes?.trim().orEmpty()))
        find(id).info()
    }

    /**
     * Lists the user's open tasks: overdue and due today, or every open task when [includeLater] is true.
     *
     * @param includeLater True to also list tasks due later or with no date.
     * @return Open tasks, earliest due first.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun listOpenTasks(includeLater: Boolean): List<TaskInfo> = withContext(Dispatchers.IO) {
        val today = LocalDate.now()
        app.repository.tasks.first()
            .filter { !it.done && (includeLater || (it.due != null && !it.due.isAfter(today))) }
            .sortedWith(compareBy({ it.due ?: LocalDate.MAX }, { it.time ?: LocalTime.MAX }))
            .take(50)
            .map { it.info() }
    }

    /**
     * Marks a task as done.
     *
     * @param taskId The task's ID, from listOpenTasks or addTask.
     * @return The task, now done.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun completeTask(taskId: String): TaskInfo = withContext(Dispatchers.IO) {
        val id = taskId.toLongOrNull() ?: throw AppFunctionInvalidArgumentException("Unknown task ID: $taskId")
        val t = find(id)
        if (!t.done) app.repository.setDone(listOf(id), true)
        t.info().copy(done = true)
    }

    /**
     * Records an expense in Kairo's Finance tab.
     *
     * @param expense The amount, and optionally what it was for, its category, account and day.
     * @return The expense as recorded.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun logExpense(expense: NewExpense): ExpenseInfo = withContext(Dispatchers.IO) {
        val paise = (expense.amount * 100).roundToLong()
        if (paise <= 0) throw AppFunctionInvalidArgumentException("The amount must be more than 0.")
        val money = app.money
        val accounts = money.accounts.first()
        val acc = accounts.firstOrNull { it.name.equals(expense.account?.trim(), ignoreCase = true) } ?: accounts.firstOrNull()
            ?: throw AppFunctionElementNotFoundException("There is no account in Kairo yet; add one in the Finance tab first.")
        val cat = expense.category?.trim()?.takeIf { it.isNotEmpty() }?.let { name ->
            money.categories.first().firstOrNull { !it.income && it.name.equals(name, ignoreCase = true) }
        }
        val date = expense.date ?: LocalDate.now()
        val title = expense.title?.trim().orEmpty().ifEmpty { cat?.name ?: "Expense" }
        money.save(null, TxKind.Expense, paise, acc.id, null, cat?.id, date,
            if (date == LocalDate.now()) LocalTime.now().withSecond(0).withNano(0) else null, title, "", "")
        ExpenseInfo(Money.format(paise), title, cat?.name, acc.name, date)
    }

    /**
     * Starts a focus session. With [minutes], a single timer of that length (5 to 600); without, a
     * Pomodoro round with the user's own timing.
     *
     * @param minutes The length in minutes, or 0 for the user's Pomodoro.
     * @param taskId The ID of a task to focus on, or empty for none.
     * @return The timer, now running.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun startFocus(minutes: Int, taskId: String?): FocusInfo {
        if (minutes != 0 && minutes !in 5..600) throw AppFunctionInvalidArgumentException("Minutes must be between 5 and 600.")
        val task = taskId?.takeIf { it.isNotBlank() }?.let { s ->
            withContext(Dispatchers.IO) { find(s.toLongOrNull() ?: throw AppFunctionInvalidArgumentException("Unknown task ID: $s")) }
        }
        return withContext(Dispatchers.Main) {
            val focus = app.focus
            if (focus.state.value.active) throw AppFunctionInvalidArgumentException("A focus session is already running.")
            if (task != null) focus.setTask(task.id)
            if (minutes > 0) { focus.setMode(FocusMode.Timer); focus.setTimer(minutes) } else focus.setMode(FocusMode.Pomodoro)
            focus.start()
            focusInfo(focus.state.value, task?.title)
        }
    }

    /**
     * Stops the running focus session.
     *
     * @param keepMinutes True to keep the minutes focused so far (kept from 5 minutes up); false to give up.
     * @return The timer, now idle.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun stopFocus(keepMinutes: Boolean): FocusInfo = withContext(Dispatchers.Main) {
        val focus = app.focus
        if (!focus.state.value.active) throw AppFunctionElementNotFoundException("No focus session is running.")
        if (keepMinutes) focus.stopAndSave() else focus.giveUp()
        focusInfo(focus.state.value, null)
    }

    /**
     * Tells whether a focus session is running, its phase and the minutes left.
     *
     * @return The focus timer's state.
     */
    @AppFunctionDeclaration(isDescribedByKDoc = true)
    suspend fun getFocusStatus(): FocusInfo {
        val s = app.focus.state.value
        val title = s.taskId?.let { id -> withContext(Dispatchers.IO) { app.repository.tasks.first().firstOrNull { it.id == id }?.title } }
        return focusInfo(s, title)
    }

    // ── helpers ──

    private suspend fun find(id: Long): Task = app.repository.tasks.first().firstOrNull { it.id == id }
        ?: throw AppFunctionElementNotFoundException("No task with ID $id.")

    private suspend fun Task.info(): TaskInfo {
        val list = listId?.let { lid -> app.repository.lists.first().firstOrNull { it.id == lid }?.name } ?: "Inbox"
        return TaskInfo(id.toString(), title, due, time, list, done)
    }

    private fun focusInfo(s: FocusState, task: String?) = FocusInfo(
        active = s.active, running = s.running,
        phase = when (s.phase) { Phase.Idle -> "Idle"; Phase.Focus -> "Focus"; Phase.Break -> "Break" },
        minutesLeft = if (s.active) ((s.leftMs() + 59_999) / 60_000).toInt() else 0,
        task = task,
    )
}
