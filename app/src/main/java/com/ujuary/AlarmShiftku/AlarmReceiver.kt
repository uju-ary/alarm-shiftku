package com.ujuary.AlarmShiftku

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra("SHIFT_TITLE") ?: "Waktunya Persiapan Masuk Kerja"
        val serviceIntent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_START
            putExtra("SHIFT_TITLE", title)
        }
        ContextCompat.startForegroundService(context, serviceIntent)
        RotationAlarmEngine(WorkAlarmScheduler(context)).syncFromStorage(context)
    }
}
