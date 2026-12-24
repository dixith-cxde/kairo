package app.kairo.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.kairo.data.TaskRepository
import app.kairo.data.model.Subtask
import app.kairo.data.model.Subtasks
import app.kairo.data.model.Task
import app.kairo.data.model.withSubtasks
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TaskDetailViewModel(private val repo: TaskRepository, private val taskId: Long) : ViewModel() {
    val task: StateFlow<Task?> = repo.task(taskId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * Every edit is saved straight away; there is no separate "save" step. Each change applies to the row as it is in the database now, one at a time. It used to apply
     * to [task]'s last value, which lags a write by a moment, so an edit right after a tick
     * (typing, a subtask) could write the old "not done" back over it.
     */
    fun edit(change: (Task) -> Task) {
        viewModelScope.launch { writes.withLock { repo.task(taskId).first()?.let { repo.update(change(it)) } } }
    }

    fun toggleDone() {
        viewModelScope.launch { writes.withLock { repo.task(taskId).first()?.let { repo.setDone(it, !it.done) } } }
    }

    /** The Done button: completes the task if it is still open (a second tap changes nothing). */
    fun markDone() {
        viewModelScope.launch { writes.withLock { repo.task(taskId).first()?.takeIf { !it.done }?.let { repo.setDone(it, true) } } }
    }

    /**
     * Saves the subtasks. Ticking the last open checkbox item also completes the task (owner,
     * 2026-12-24). Unticking one later leaves the task as it is.
     */
    fun setSubtasks(items: List<Subtask>) {
        viewModelScope.launch {
            writes.withLock {
                val cur = repo.task(taskId).first() ?: return@withLock
                val next = cur.withSubtasks(items)
                repo.update(next)
                val (done, total) = Subtasks.counts(items)
                val (wasDone, wasTotal) = Subtasks.counts(cur.subtasks)
                val allNow = total > 0 && done == total
                val allBefore = wasTotal > 0 && wasDone == wasTotal
                if (allNow && !allBefore && !cur.done) repo.setDone(next, true)
            }
        }
    }

    private val writes = Mutex()

    fun delete(after: () -> Unit) { task.value?.let { t -> viewModelScope.launch { repo.delete(t); after() } } }
}
