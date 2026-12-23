package app.kairo.data.calendar

import app.kairo.KairoApplication
import app.kairo.data.db.EventPriorityEntity
import app.kairo.data.model.Priority
import app.kairo.reminders.EventAlertScheduler

/** Priority Kairo keeps for a phone-calendar event (None removes it), then re-sets the event alarms. */
suspend fun KairoApplication.setEventPriority(eventId: Long, p: Priority) {
    if (p == Priority.None) database.eventPriority().clear(eventId) else database.eventPriority().set(EventPriorityEntity(eventId, p))
    runCatching { EventAlertScheduler(this).sync() }
}

/** Priority choices for an event, in the order the chips show them. */
val EventPriorityChoices = listOf(Priority.None to "None", Priority.Low to "Low", Priority.Medium to "Medium", Priority.High to "High")
