package com.qingke.timetable.notification

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.qingke.timetable.MainActivity
import com.qingke.timetable.R

class CourseReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) return
        }

        val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE) ?: "即将上课"
        val body = intent.getStringExtra(ReminderScheduler.EXTRA_BODY) ?: "请提前前往教室"
        val notifId = intent.getIntExtra(ReminderScheduler.EXTRA_NOTIF_ID, 4001)
        val channelId = intent.getStringExtra(ReminderScheduler.EXTRA_CHANNEL_ID) ?: ReminderScheduler.CHANNEL_ID

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            context,
            notifId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        ReminderScheduler.ensureChannel(context)
        val priority = if (channelId == ReminderScheduler.CHANNEL_EVENING_ID) {
            NotificationCompat.PRIORITY_DEFAULT
        } else {
            NotificationCompat.PRIORITY_HIGH
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_qingke)
            .setColor(0xFF5E6AD2.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(contentPi)
            .build()

        NotificationManagerCompat.from(context).notify(notifId, notification)
    }
}
