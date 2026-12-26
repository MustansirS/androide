package com.frenchgate.app

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.frenchgate.core.SECOND
import com.frenchgate.core.Unlock

/** An optional notification at the moment an unlock ends. */
class TimeUpNotice : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // More time may have been earned since.
        if (!(context.applicationContext as App).isLocked()) return
        val blocked = (context.applicationContext as App).blockedApps
        val notices = context.getSystemService(NotificationManager::class.java)
        notices.createNotificationChannel(NotificationChannel(CHANNEL, "Time is up", NotificationManager.IMPORTANCE_DEFAULT))
        notices.notify(1, NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.notice)
            .setContentTitle("Time is up")
            .setContentText("${blocked.names} ${blocked.verb} locked again. Another exercise earns more time.")
            .setStyle(NotificationCompat.BigTextStyle())
            .setContentIntent(PendingIntent.getActivity(context, 0, MainActivity.open(context), PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .build())
    }

    companion object {
        private const val CHANNEL = "time-is-up"

        fun schedule(context: Context, unlock: Unlock?) {
            val alarms = context.getSystemService(AlarmManager::class.java)
            val alarm = PendingIntent.getBroadcast(context, 0, Intent(context, TimeUpNotice::class.java), PendingIntent.FLAG_IMMUTABLE)
            alarms.cancel(alarm)
            val now = System.currentTimeMillis()
            val left = unlock?.timeLeft(now) ?: 0
            if (left <= SECOND) return
            val exact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms()
            if (exact) alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, now + left, alarm)
            else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, now + left, alarm)
        }

        fun isAllowed(context: Context) =
            Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }
}
