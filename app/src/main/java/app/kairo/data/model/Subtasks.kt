package app.kairo.data.model

/**
 * A task's subtasks (owner, 2026-12-23): checkbox items or plain bullet points, in order.
 * Stored as text in tasks.subtasks (DB v16), one item per line: "[ ] text", "[x] text" or "• text".
 * Only checkbox items count towards the row's "2/5".
 */
data class Subtask(val text: String, val check: Boolean = true, val done: Boolean = false)

object Subtasks {
    fun decode(s: String): List<Subtask> = s.lineSequence().filter { it.isNotBlank() }.map { l ->
        when {
            l.startsWith("[x] ") -> Subtask(l.drop(4), check = true, done = true)
            l.startsWith("[ ] ") -> Subtask(l.drop(4), check = true)
            l.startsWith("• ") -> Subtask(l.drop(2), check = false)
            else -> Subtask(l, check = false)
        }
    }.toList()

    /** Blank items are dropped. */
    fun encode(items: List<Subtask>): String = items.filter { it.text.isNotBlank() }.joinToString("\n") { i ->
        val t = i.text.replace('\n', ' ').trim()
        if (!i.check) "• $t" else if (i.done) "[x] $t" else "[ ] $t"
    }

    /** (done, total) over checkbox items. */
    fun counts(items: List<Subtask>): Pair<Int, Int> = items.filter { it.check && it.text.isNotBlank() }.let { c -> c.count { it.done } to c.size }
}

/** The task with these subtasks, its "2/5" counts kept in step (an empty list clears them). */
fun Task.withSubtasks(items: List<Subtask>): Task = Subtasks.counts(items).let { (d, n) -> copy(subtasks = items, subtasksDone = d, subtasksTotal = n) }
