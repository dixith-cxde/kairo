package app.kairo.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings

/**
 * The timer's "time's up": the phone's alarm tone on the alarm stream plus a long repeating
 * vibration (owner, 2026-11-30). Stops on the power button (screen off), any volume key, the
 * notification's Stop, opening the timer, or by itself after 30 s. [buzz] is the short firm
 * vibration for start and stop.
 */
object TimerAlarm {
    private var tone: Ringtone? = null
    private var vibrator: Vibrator? = null
    private var screenOff: BroadcastReceiver? = null
    private var volume: ContentObserver? = null
    private val main = Handler(Looper.getMainLooper())
    private val timeout = Runnable { stopNow() }
    private var appContext: Context? = null

    val ringing get() = tone != null || vibrator != null

    private fun vib(ctx: Context): Vibrator =
        (ctx.getSystemService(VibratorManager::class.java)).defaultVibrator

    fun buzz(ctx: Context) = runCatching {
        vib(ctx).vibrate(VibrationEffect.createOneShot(120, 255))
    }

    fun ring(
        context: Context,
        withTone: Boolean = true,
        uriString: String = "",
        useMediaVolume: Boolean = false,
    ) = main.post {
        stopNow()
        val ctx = context.applicationContext
        appContext = ctx
        val usage = if (useMediaVolume) AudioAttributes.USAGE_MEDIA else AudioAttributes.USAGE_ALARM
        val attrs = AudioAttributes.Builder()
            .setUsage(usage)
            .setContentType(if (useMediaVolume) AudioAttributes.CONTENT_TYPE_MUSIC else AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        if (withTone) runCatching {
            val uri = uriString.takeIf { it.isNotBlank() }?.let { runCatching { android.net.Uri.parse(it) }.getOrNull() }
                ?: RingtoneManager.getActualDefaultRingtoneUri(ctx, RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            tone = RingtoneManager.getRingtone(ctx, uri)?.apply { audioAttributes = attrs; isLooping = true; play() }
        }
        runCatching {
            val v = vib(ctx)
            val wave = VibrationEffect.createWaveform(longArrayOf(0, 800, 300, 800, 300, 800, 300, 900), -1)
            if (android.os.Build.VERSION.SDK_INT >= 33) v.vibrate(wave, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
            else @Suppress("DEPRECATION") v.vibrate(wave, attrs)
            vibrator = v
        }
        screenOff = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = stopNow() }
            .also { ctx.registerReceiver(it, IntentFilter(Intent.ACTION_SCREEN_OFF)) }
        // Volume keys change a volume setting; any change stops the alarm.
        volume = object : ContentObserver(main) { override fun onChange(selfChange: Boolean) = stopNow() }
            .also { ctx.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, it) }
        main.postDelayed(timeout, 30_000)
    }

    fun stop() = main.post { stopNow() }

    private fun stopNow() {
        main.removeCallbacks(timeout)
        runCatching { tone?.stop() }; tone = null
        runCatching { vibrator?.cancel() }; vibrator = null
        val ctx = appContext ?: return
        screenOff?.let { runCatching { ctx.unregisterReceiver(it) } }; screenOff = null
        volume?.let { runCatching { ctx.contentResolver.unregisterContentObserver(it) } }; volume = null
    }
}

/** Notification "Stop" / swipe-away: silences the alarm. */
class TimerAlarmStop : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = TimerAlarm.stop().let { }
}
