package com.ujuary.AlarmShiftku

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

class WorkAlarmScheduler(private val context: Context) {
    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    companion object {
        const val REQ_MAIN_ALARM = 101
        const val REQ_H_MINUS_ONE = 201
        const val REQ_CHECK_IN = 202
        const val REQ_CHECK_OUT = 203
    }

    fun scheduleExactTimestamp(id: Int, title: String, triggerAtMillis: Long) {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra("SHIFT_ID", id)
            putExtra("SHIFT_TITLE", title)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactInternal(triggerAtMillis, pendingIntent)
    }

    fun cancelShift(id: Int) {
        val intent = Intent(context, AlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    fun scheduleReminderNotification(
        requestCode: Int,
        reminderType: String,
        title: String,
        body: String,
        triggerAtMillis: Long
    ) {
        val intent = Intent(context, ReminderNotificationReceiver::class.java).apply {
            putExtra("REMINDER_TYPE", reminderType)
            putExtra("NOTIF_ID", requestCode)
            putExtra("NOTIF_TITLE", title)
            putExtra("NOTIF_BODY", body)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactInternal(triggerAtMillis, pendingIntent)
    }

    fun cancelReminderNotification(requestCode: Int) {
        val intent = Intent(context, ReminderNotificationReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    private fun scheduleExactInternal(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            return
        }
        alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }
}
