package app.kairo.assistant

import androidx.appfunctions.AppFunctionSerializable
import java.time.LocalDate
import java.time.LocalTime

/** A new task to add to Kairo. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class NewTask(
    /** What the task is, for example "Pay the electricity bill". Required. */
    val title: String,
    /** The day it is due, if any. */
    val dueDate: LocalDate?,
    /** The time it is due on that day, if any. Ignored without a due date. */
    val dueTime: LocalTime?,
    /** Longer notes for the task, if any. */
    val notes: String?,
)

/** A task in Kairo. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class TaskInfo(
    /** The task's ID, used to complete it. */
    val id: String,
    /** The task's title. */
    val title: String,
    /** The day it is due, or null when it has no date. */
    val dueDate: LocalDate?,
    /** The time it is due, or null. */
    val dueTime: LocalTime?,
    /** The name of the list it is in, or "Inbox". */
    val list: String,
    /** True once the task is done. */
    val done: Boolean,
)

/** An expense to record in Kairo's Finance tab. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class NewExpense(
    /** How much was spent, in the app's currency (Indian rupees by default), for example 249.5. Must be more than 0. */
    val amount: Double,
    /** What it was for, for example "Lunch". If empty, the category name is used. */
    val title: String?,
    /** The category name, for example "Food". Must match one of the user's expense categories; left empty when unsure. */
    val category: String?,
    /** The account name, for example "HDFC" or "Cash". If empty or unknown, the user's first account is used. */
    val account: String?,
    /** The day it was spent. Today when empty. */
    val date: LocalDate?,
)

/** An expense that was recorded. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class ExpenseInfo(
    /** The amount with its currency sign and Indian digit grouping, for example "₹1,249.50". */
    val amount: String,
    /** The title saved with it. */
    val title: String,
    /** The category it was filed under, or null. */
    val category: String?,
    /** The account it was taken from. */
    val account: String,
    /** The day it was recorded on. */
    val date: LocalDate,
)

/** The focus timer's state. */
@AppFunctionSerializable(isDescribedByKDoc = true)
data class FocusInfo(
    /** True while a focus session is running or paused. */
    val active: Boolean,
    /** True while the clock is counting down (false when paused or idle). */
    val running: Boolean,
    /** "Focus", "Break" or "Idle". */
    val phase: String,
    /** Whole minutes left in the current phase. */
    val minutesLeft: Int,
    /** The task's title being focused on, or null. */
    val task: String?,
)
