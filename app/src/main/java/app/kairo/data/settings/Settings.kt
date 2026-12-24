package app.kairo.data.settings

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { System, Light, Dark }
enum class Contrast { Standard, Medium, High }
/** Default = Kairo's amber and teal (see defaultScheme); the six user seeds from the canvas Settings board. */
enum class Seed { Default, Indigo, Clay, Moss, Rose, Teal, Violet }

data class AppSettings(
    val theme: ThemeMode = ThemeMode.System, // design-system: follow the phone
    val wallpaperColor: Boolean = false,    // off until picked: Kairo has its own look (owner, 2026-12-24)
    /** Colours from the profile photo (content-based dynamic colour); only with a photo. */
    val photoColor: Boolean = false,
    val seed: Seed = Seed.Default,
    val contrast: Contrast = Contrast.Standard,
    val appLock: Boolean = false,
    val lockAfterSec: Int = 0,               // 0 = every time, 60, 300 (same choices as Stash)
    val blockScreenshots: Boolean = false,   // FLAG_SECURE: no screenshots, recordings or recents preview
    val onboarded: Boolean = false,          // welcome pages seen
    /** Tabs whose spotlight tour has been seen (Tab names); each tab explains itself on first visit. */
    val toursSeen: Set<String> = emptySet(),
    /** Your name, for the greeting and the avatar's initial ("" = not given). */
    val name: String = "",
    /** Bumped each time a photo is saved (busts the cache); 0 = no photo. See [ProfilePhoto]. */
    val avatar: Int = 0,
    /** Calendar tab: what the calendars drawer hides ("tasks", "list:<id>", "phone:<calendarId>"). */
    val calHidden: Set<String> = emptySet(),
    /** Finance: account ids left out of the total (the tick on each account tile). */
    val finExcluded: Set<String> = emptySet(),
    /** Habits: one 8 PM note listing what's still open today (owner, 2026-12-12: on by default). */
    val habitCatchUp: Boolean = true,
)

private val Context.store by preferencesDataStore("settings")

/** Small key-value settings on disk (DataStore), exposed as a Flow like the database. */
class SettingsStore(private val context: Context) {
    private val theme = stringPreferencesKey("theme")
    private val wallpaper = booleanPreferencesKey("wallpaper")
    private val photoColorKey = booleanPreferencesKey("photoColor")
    private val seed = stringPreferencesKey("seed")
    private val contrast = stringPreferencesKey("contrast")
    private val appLock = booleanPreferencesKey("appLock")
    private val lockAfter = androidx.datastore.preferences.core.intPreferencesKey("lockAfter")
    private val secure = booleanPreferencesKey("blockScreenshots")
    // v2 keys: everyone (v1 users too) sees the v2 welcome, profile page and tour once.
    private val onboardedKey = booleanPreferencesKey("onboardedV2")
    private val tourKey = booleanPreferencesKey("tourDoneV2") // the first, Tasks-only tour: counts as Tasks seen
    private val toursKey = androidx.datastore.preferences.core.stringSetPreferencesKey("toursSeen")
    private val nameKey = stringPreferencesKey("name")
    private val avatarKey = androidx.datastore.preferences.core.intPreferencesKey("avatar")
    private val calHiddenKey = androidx.datastore.preferences.core.stringSetPreferencesKey("calHidden")
    private val finExKey = androidx.datastore.preferences.core.stringSetPreferencesKey("finExcluded")
    private val catchUpKey = booleanPreferencesKey("habitCatchUp")

    val settings: Flow<AppSettings> = context.store.data.map { p: Preferences ->
        AppSettings(
            theme = p[theme]?.let(ThemeMode::valueOf) ?: ThemeMode.System,
            wallpaperColor = p[wallpaper] ?: false,
            photoColor = p[photoColorKey] ?: false,
            seed = p[seed]?.let(Seed::valueOf) ?: Seed.Default,
            contrast = p[contrast]?.let(Contrast::valueOf) ?: Contrast.Standard,
            appLock = p[appLock] ?: false,
            lockAfterSec = p[lockAfter] ?: 0,
            blockScreenshots = p[secure] ?: false,
            onboarded = p[onboardedKey] ?: false,
            toursSeen = (p[toursKey] ?: emptySet()) + (if (p[tourKey] == true) setOf("Tasks") else emptySet()),
            name = p[nameKey] ?: "",
            avatar = p[avatarKey] ?: 0,
            calHidden = p[calHiddenKey] ?: emptySet(),
            finExcluded = p[finExKey] ?: emptySet(),
            habitCatchUp = p[catchUpKey] ?: true,
        )
    }

    /** Picking a colour here turns the debug Theme lab off, or its pick would keep hiding this one. */
    private fun labOff() { if (app.kairo.ui.theme.ThemeLab.pick != null) app.kairo.ui.theme.ThemeLab.set(context, null) }

    suspend fun setTheme(v: ThemeMode) = context.store.edit { it[theme] = v.name }
    suspend fun setWallpaper(v: Boolean) { labOff(); context.store.edit { it[wallpaper] = v; if (v) it[photoColorKey] = false } }
    /** One colour source at a time: the photo turns wallpaper colour off. */
    suspend fun setPhotoColor(v: Boolean) { labOff(); context.store.edit { it[photoColorKey] = v; if (v) it[wallpaper] = false } }
    /** Picking a seed turns wallpaper color off (canvas). */
    suspend fun setSeed(v: Seed) { labOff(); context.store.edit { it[seed] = v.name; it[wallpaper] = false; it[photoColorKey] = false } }
    suspend fun setContrast(v: Contrast) = context.store.edit { it[contrast] = v.name }
    suspend fun setAppLock(v: Boolean) = context.store.edit { it[appLock] = v }
    suspend fun setLockAfter(sec: Int) = context.store.edit { it[lockAfter] = sec }
    suspend fun setBlockScreenshots(v: Boolean) = context.store.edit { it[secure] = v }
    suspend fun setHabitCatchUp(v: Boolean) = context.store.edit { it[catchUpKey] = v }
    suspend fun setOnboarded(v: Boolean) = context.store.edit { it[onboardedKey] = v }
    suspend fun setTourSeen(tab: String) = context.store.edit { it[toursKey] = (it[toursKey] ?: emptySet()) + tab }
    /** Settings → Replay the tour: every tab explains itself again on its next visit. */
    suspend fun resetTours() = context.store.edit { it[toursKey] = emptySet(); it[tourKey] = false }
    suspend fun setName(v: String) = context.store.edit { it[nameKey] = v.trim() }
    /** [photo] = true after [ProfilePhoto.save] wrote a new file; false after it was removed. */
    suspend fun setAvatar(photo: Boolean) = context.store.edit { it[avatarKey] = if (photo) (System.currentTimeMillis() % Int.MAX_VALUE).toInt().coerceAtLeast(1) else 0 }
    /** Counts one account in the Finance total, or leaves it out. */
    suspend fun setCounted(accountId: Long, counted: Boolean) = context.store.edit {
        val now = it[finExKey] ?: emptySet()
        it[finExKey] = if (counted) now - accountId.toString() else now + accountId.toString()
    }
    /** Shows or hides one calendar or list on the Calendar tab. */
    suspend fun setCalShown(key: String, shown: Boolean) = context.store.edit {
        val now = it[calHiddenKey] ?: emptySet()
        it[calHiddenKey] = if (shown) now - key else now + key
    }
}
