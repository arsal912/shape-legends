package com.zunogen.shapelegends

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.zunogen.shapelegends.game.content.SeasonGenerator
import com.zunogen.shapelegends.game.util.dayOf
import com.zunogen.shapelegends.game.util.localDay
import com.zunogen.shapelegends.game.save.DailyLogin
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Optional local reminders, both off by default. No network and no tracking: inexact alarms that
 * check the save before showing anything.
 *  - Daily: in the evening, only if today's login reward is still unclaimed.
 *  - Season: once, the evening before the current season ends.
 */
object Reminders {
    private const val CHANNEL = "reminders"
    const val ACTION_DAILY = "com.zunogen.shapelegends.REMIND_DAILY"
    const val ACTION_SEASON = "com.zunogen.shapelegends.REMIND_SEASON"
    private const val HOUR = 19

    private fun pending(context: Context, action: String) = PendingIntent.getBroadcast(
        context, if (action == ACTION_DAILY) 1 else 3,
        Intent(context, ReminderReceiver::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun alarms(context: Context) = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun eveningOf(day: LocalDate, zone: ZoneId): Long = day.atTime(LocalTime.of(HOUR, 0)).atZone(zone).toInstant().toEpochMilli()

    /** Brings both alarms in line with the settings. Safe to call any time (app start, boot, toggles). */
    fun sync(app: AppContainer) {
        val st = app.store.settings.value
        if (st.reminders) scheduleDaily(app.app) else alarms(app.app).cancel(pending(app.app, ACTION_DAILY))
        if (st.seasonReminder) scheduleSeason(app) else alarms(app.app).cancel(pending(app.app, ACTION_SEASON))
    }

    private fun scheduleDaily(context: Context) {
        val zone = ZoneId.systemDefault()
        var at = eveningOf(LocalDate.now(zone), zone)
        if (at <= System.currentTimeMillis()) at = eveningOf(LocalDate.now(zone).plusDays(1), zone)
        alarms(context).setInexactRepeating(AlarmManager.RTC, at, AlarmManager.INTERVAL_DAY, pending(context, ACTION_DAILY))
    }

    private fun scheduleSeason(app: AppContainer) {
        val zone = app.time.zone()
        val today = app.time.localDay()
        val b = app.balance
        var end = SeasonGenerator.generate(SeasonGenerator.indexFor(today, b), 0, b).endDay
        var at = eveningOf(LocalDate.ofEpochDay(end - 1), zone)
        if (at <= System.currentTimeMillis()) {
            end += b.season.lengthDays
            at = eveningOf(LocalDate.ofEpochDay(end - 1), zone)
        }
        alarms(app.app).set(AlarmManager.RTC, at, pending(app.app, ACTION_SEASON))
    }

    /** Receiver side: decides whether the reminder is still relevant, then shows it. */
    suspend fun fire(app: AppContainer, action: String?) {
        val s = runCatching { app.store.current }.getOrNull() ?: app.store.load()
        val st = app.store.settings.value
        when (action) {
            ACTION_SEASON -> {
                if (!st.seasonReminder) return
                show(app.app, 4, "The season ends tomorrow", "Claim your season pass rewards in Shape Legends before it ends.")
                scheduleSeason(app)
            }
            else -> {
                if (!st.reminders) return
                val day = app.time.localDay()
                val week = DailyLogin.cycleStart(day, app.time.dayOf(s.createdAt))
                if (s.ftue.tutorialDone || s.ftue.tutorialSkipped) {
                    if (DailyLogin.available(s, day, week)) show(app.app, 1, "Your daily reward is ready", "Come back and claim today's gift in Shape Legends.")
                }
            }
        }
    }

    private fun show(context: Context, id: Int, title: String, text: String) {
        val nm = NotificationManagerCompat.from(context)
        context.getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(CHANNEL, "Reminders", NotificationManager.IMPORTANCE_DEFAULT))
        if (!nm.areNotificationsEnabled()) return
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) return
        val open = PendingIntent.getActivity(context, 2, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.mipmap.ic_launcher_monochrome)
            .setContentTitle(title).setContentText(text)
            .setContentIntent(open).setAutoCancel(true).build()
        runCatching { nm.notify(id, n) }
    }
}

/** Handles the two reminder alarms (not exported; only our own PendingIntents reach it). */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = (context.applicationContext as ShapeLegendsApp).container
        val done = goAsync()
        app.scope.launch { try { Reminders.fire(app, intent.action) } finally { done.finish() } }
    }
}

/** Alarms do not survive a reboot or an update, so they are re-armed from the saved settings. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val app = (context.applicationContext as ShapeLegendsApp).container
        val done = goAsync()
        app.scope.launch {
            try { runCatching { app.store.current }.getOrNull() ?: app.store.load(); Reminders.sync(app) } finally { done.finish() }
        }
    }
}
