package app.kairo.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Debug test events (owner, 2026-12-19). They live in their own on-device calendar, "Kairo test"
 * (a local account, so it never syncs to Google). Removing it deletes the calendar, and its
 * events go with it; your real calendars are never written to.
 */
internal object TestEvents {
    private const val ACCOUNT = "Kairo test"

    private fun asSyncAdapter(uri: android.net.Uri) = uri.buildUpon()
        .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(Calendars.ACCOUNT_NAME, ACCOUNT)
        .appendQueryParameter(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL).build()

    /** Makes the calendar and a week of events around today. Returns the calendar id, or null. */
    suspend fun add(context: Context): Long? = withContext(Dispatchers.IO) {
        runCatching {
            val r = context.contentResolver
            val zone = ZoneId.systemDefault()
            val cal = r.insert(asSyncAdapter(Calendars.CONTENT_URI), ContentValues().apply {
                put(Calendars.ACCOUNT_NAME, ACCOUNT); put(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
                put(Calendars.NAME, ACCOUNT); put(Calendars.CALENDAR_DISPLAY_NAME, ACCOUNT)
                put(Calendars.CALENDAR_COLOR, 0xFF8E24AA.toInt()); put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER)
                put(Calendars.OWNER_ACCOUNT, ACCOUNT); put(Calendars.VISIBLE, 1); put(Calendars.SYNC_EVENTS, 1)
                put(Calendars.CALENDAR_TIME_ZONE, zone.id)
            })?.let { ContentUris.parseId(it) } ?: return@runCatching null
            val today = LocalDate.now()
            fun ev(title: String, day: Long, start: LocalTime, minutes: Long, where: String = "", rrule: String? = null) {
                val s = today.plusDays(day).atTime(start).atZone(zone).toInstant().toEpochMilli()
                r.insert(Events.CONTENT_URI, ContentValues().apply {
                    put(Events.CALENDAR_ID, cal); put(Events.TITLE, title); put(Events.EVENT_LOCATION, where)
                    put(Events.DTSTART, s); put(Events.EVENT_TIMEZONE, zone.id)
                    if (rrule != null) { put(Events.RRULE, rrule); put(Events.DURATION, "PT${minutes}M") } else put(Events.DTEND, s + minutes * 60_000)
                })
            }
            fun allDay(title: String, day: Long, days: Long = 1) {
                val s = today.plusDays(day).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
                r.insert(Events.CONTENT_URI, ContentValues().apply {
                    put(Events.CALENDAR_ID, cal); put(Events.TITLE, title); put(Events.ALL_DAY, 1)
                    put(Events.DTSTART, s); put(Events.DTEND, s + days * 86_400_000); put(Events.EVENT_TIMEZONE, "UTC")
                })
            }
            ev("Daily standup", -14, LocalTime.of(9, 45), 15, "Google Meet", rrule = "FREQ=WEEKLY;BYDAY=MO,TU,WE,TH,FR")
            ev("Design review", 0, LocalTime.of(11, 0), 60, "Room 4B")
            ev("Coffee with Priya", 0, LocalTime.of(15, 30), 45, "Blue Tokai, Indiranagar")
            ev("Yoga class", 0, LocalTime.of(19, 0), 60)
            ev("Dentist", 1, LocalTime.of(10, 30), 30, "Smile Dental")
            ev("Sprint planning", 1, LocalTime.of(14, 0), 90)
            ev("Dinner at Meera's", 2, LocalTime.of(20, 0), 120)
            ev("Team lunch", 3, LocalTime.of(13, 0), 60, "Toit")
            ev("Flight to Goa", 5, LocalTime.of(7, 15), 90, "BLR T2")
            ev("1:1 with manager", -1, LocalTime.of(16, 0), 30)
            ev("Movie night", -2, LocalTime.of(21, 0), 150, "PVR Orion")
            allDay("Goa trip", 5, days = 3)
            allDay("Ananya's birthday", 4)
            cal
        }.getOrNull()
    }

    suspend fun remove(context: Context, calendarId: Long) = withContext(Dispatchers.IO) {
        runCatching { context.contentResolver.delete(asSyncAdapter(ContentUris.withAppendedId(Calendars.CONTENT_URI, calendarId)), null, null) }
    }
}
