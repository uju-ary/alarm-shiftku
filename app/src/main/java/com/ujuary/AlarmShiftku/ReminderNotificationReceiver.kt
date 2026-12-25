package com.ujuary.AlarmShiftku

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

class ReminderNotificationReceiver : BroadcastReceiver() {

    companion object {
        const val REMINDER_CHANNEL_ID = "WORK_SHIFT_REMINDER_CHANNEL"
        const val TYPE_H_MINUS_ONE = "TYPE_H_MINUS_ONE"
        const val TYPE_CHECK_IN = "TYPE_CHECK_IN"
        const val TYPE_CHECK_OUT = "TYPE_CHECK_OUT"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val notifId = intent.getIntExtra("NOTIF_ID", 201)
        val title = intent.getStringExtra("NOTIF_TITLE") ?: "Pengingat Jadwal Kerja"
        val body = intent.getStringExtra("NOTIF_BODY") ?: ""

        createReminderChannel(context)

        val openAppIntent = PendingIntent.getActivity(
            context,
            notifId,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, REMINDER_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))
            .setAutoCancel(true)
            .setContentIntent(openAppIntent)
            .build()

        val hasPermission = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }

        RotationAlarmEngine(WorkAlarmScheduler(context)).syncFromStorage(context)
    }

    private fun createReminderChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                "Pengingat Jadwal & Absensi",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Notifikasi informasi jadwal H-1 serta pengingat absensi masuk/pulang"
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                    null
                )
            }
            val manager = context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }
}
