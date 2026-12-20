package com.punch.hours

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/** Ongoing "on the clock" notification with a live chronometer and Break / Clock out buttons. */
object Notifier {
    private const val CHANNEL = "shift"
    private const val ID = 1

    fun update(context: Context, data: AppData) {
        val nm = NotificationManagerCompat.from(context)
        val a = data.active
        if (a == null) { nm.cancel(ID); return }
        if (Build.VERSION.SDK_INT >= 26) {
            context.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(NotificationChannel(CHANNEL, "Active shift", NotificationManager.IMPORTANCE_LOW))
        }
        if (!nm.areNotificationsEnabled()) return

        val now = System.currentTimeMillis()
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        fun action(name: String, code: Int) = PendingIntent.getBroadcast(
            context, code, Intent(context, ClockActionReceiver::class.java).setAction(name),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val b = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_clock)
            .setContentTitle(if (a.onBreak) "On break" else "On the clock")
            .setContentText(if (a.note.isNotBlank()) a.note else "Shift started")
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, if (a.onBreak) "End break" else "Start break", action(ClockActionReceiver.BREAK, 1))
            .addAction(0, "Clock out", action(ClockActionReceiver.OUT, 2))
        if (!a.onBreak) {
            // Chronometer counts worked time (breaks excluded) by shifting its base.
            b.setUsesChronometer(true).setShowWhen(true).setWhen(now - a.workMs(now))
        } else b.setShowWhen(false)
        try { nm.notify(ID, b.build()) } catch (_: SecurityException) { }
    }
}

class ClockActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Repo.init(context)
        when (intent.action) {
            BREAK -> Repo.toggleBreak()
            OUT -> Repo.clockOut()
        }
    }
    companion object {
        const val BREAK = "com.punch.hours.BREAK"
        const val OUT = "com.punch.hours.OUT"
    }
}
