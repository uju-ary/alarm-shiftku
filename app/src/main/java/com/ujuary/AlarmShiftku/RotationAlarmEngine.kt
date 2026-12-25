package com.ujuary.AlarmShiftku

import android.content.Context
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

class RotationAlarmEngine(private val scheduler: WorkAlarmScheduler) {

    fun syncFromStorage(context: Context) {
        val schedule = ScheduleStorage.loadSchedule(context) ?: return
        val templates = ScheduleStorage.loadTemplates(context)
        val settings = ScheduleStorage.loadSettings(context)
        val source = ScheduleStorage.loadActiveSource(context)
        val monthlyRecords = ScheduleStorage.loadAllMonthlyRecords(context)
        syncAllSchedules(schedule, templates, settings, source, monthlyRecords)
    }

    private fun resolveStepForDate(
        date: LocalDate,
        schedule: CustomRotationSchedule,
        templates: List<ShiftTemplate>,
        settings: AppNotificationSettings,
        source: ActiveScheduleSource,
        monthlyRecords: Map<String, MonthlyScheduleRecord>
    ): CycleStep? {
        if (source == ActiveScheduleSource.MONTHLY_PDF) {
            val periodKey = String.format(Locale.US, "%04d-%02d", date.year, date.monthValue)
            val record = monthlyRecords[periodKey]
            if (record != null && record.isConfirmedForAlarm && !record.hasValidationIssues) {
                val entry = record.getEntryForDate(date)
                if (entry != null) {
                    return entry.toCycleStep(settings)
                }
            }
            return null
        }
        return schedule.getStepForDate(date, templates)
    }

    fun syncAllSchedules(
        schedule: CustomRotationSchedule,
        templates: List<ShiftTemplate>,
        settings: AppNotificationSettings,
        source: ActiveScheduleSource = ActiveScheduleSource.CYCLE,
        monthlyRecords: Map<String, MonthlyScheduleRecord> = emptyMap()
    ) {
        scheduleNextActiveAlarm(schedule, templates, settings, source, monthlyRecords)
        scheduleNextHMinusOne(schedule, templates, settings, source, monthlyRecords)
        scheduleNextCheckIn(schedule, templates, settings, source, monthlyRecords)
        scheduleNextCheckOut(schedule, templates, settings, source, monthlyRecords)
    }

    fun scheduleNextActiveAlarm(
        schedule: CustomRotationSchedule,
        templates: List<ShiftTemplate> = emptyList(),
        settings: AppNotificationSettings = AppNotificationSettings(),
        source: ActiveScheduleSource = ActiveScheduleSource.CYCLE,
        monthlyRecords: Map<String, MonthlyScheduleRecord> = emptyMap()
    ) {
        if (!schedule.isEnabled) {
            scheduler.cancelShift(schedule.id)
            return
        }
        val now = LocalDateTime.now()
        for (offset in 0..45) {
            val checkDate = now.toLocalDate().plusDays(offset.toLong())
            val step = resolveStepForDate(checkDate, schedule, templates, settings, source, monthlyRecords) ?: continue
            if (step.type == DayType.WORK) {
                val occurrences = step.generateAlarmOccurrenceTimes(checkDate)
                val nextIndex = occurrences.indexOfFirst { it.isAfter(now) }
                if (nextIndex >= 0) {
                    val nextTime = occurrences[nextIndex]
                    val triggerMillis = nextTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val formattedShiftStart = String.format(Locale.getDefault(), "%02d.%02d", step.hour, step.minute)
                    val formattedRing = String.format(Locale.getDefault(), "%02d.%02d", nextTime.hour, nextTime.minute)
                    val ringNum = nextIndex + 1
                    val totalRings = occurrences.size
                    val label = "${step.shiftTitle} ($formattedShiftStart) • Alarm ke-$ringNum/$totalRings ($formattedRing)"
                    scheduler.scheduleExactTimestamp(schedule.id, label, triggerMillis)
                    return
                }
            }
        }
        scheduler.cancelShift(schedule.id)
    }

    fun scheduleNextHMinusOne(
        schedule: CustomRotationSchedule,
        templates: List<ShiftTemplate>,
        settings: AppNotificationSettings,
        source: ActiveScheduleSource = ActiveScheduleSource.CYCLE,
        monthlyRecords: Map<String, MonthlyScheduleRecord> = emptyMap()
    ) {
        if (!settings.hMinusOneEnabled) {
            scheduler.cancelReminderNotification(WorkAlarmScheduler.REQ_H_MINUS_ONE)
            return
        }
        val now = LocalDateTime.now()
        for (offset in 0..45) {
            val triggerDate = now.toLocalDate().plusDays(offset.toLong())
            val triggerTime = triggerDate.atTime(settings.hMinusOneHour, settings.hMinusOneMinute)
            if (!triggerTime.isAfter(now)) continue

            val tomorrowDate = triggerDate.plusDays(1)
            val tomorrowStep = resolveStepForDate(tomorrowDate, schedule, templates, settings, source, monthlyRecords) ?: continue

            val title = "Pengingat Jadwal Kerja Besok"
            val body = if (tomorrowStep.type == DayType.WORK) {
                val jamMasuk = String.format(Locale.getDefault(), "%02d.%02d", tomorrowStep.hour, tomorrowStep.minute)
                "Besok Anda masuk ${tomorrowStep.shiftTitle}. Jam masuk: $jamMasuk."
            } else {
                "Besok adalah hari libur kerja."
            }

            val triggerMillis = triggerTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            scheduler.scheduleReminderNotification(
                requestCode = WorkAlarmScheduler.REQ_H_MINUS_ONE,
                reminderType = ReminderNotificationReceiver.TYPE_H_MINUS_ONE,
                title = title,
                body = body,
                triggerAtMillis = triggerMillis
            )
            return
        }
        scheduler.cancelReminderNotification(WorkAlarmScheduler.REQ_H_MINUS_ONE)
    }

    fun scheduleNextCheckIn(
        schedule: CustomRotationSchedule,
        templates: List<ShiftTemplate>,
        settings: AppNotificationSettings,
        source: ActiveScheduleSource = ActiveScheduleSource.CYCLE,
        monthlyRecords: Map<String, MonthlyScheduleRecord> = emptyMap()
    ) {
        if (!settings.checkInEnabled) {
            scheduler.cancelReminderNotification(WorkAlarmScheduler.REQ_CHECK_IN)
            return
        }
        val minutesBefore = settings.checkInMinutesBefore.coerceIn(1, AppNotificationSettings.MAX_ATTENDANCE_MINUTES)
        val now = LocalDateTime.now()
        for (offset in 0..45) {
            val shiftStartDate = now.toLocalDate().plusDays(offset.toLong())
            val step = resolveStepForDate(shiftStartDate, schedule, templates, settings, source, monthlyRecords) ?: continue
            if (step.type == DayType.WORK) {
                val shiftStart = step.startDateTimeOn(shiftStartDate)
                val reminderTime = shiftStart.minusMinutes(minutesBefore.toLong())
                if (reminderTime.isAfter(now)) {
                    val jamMasuk = String.format(Locale.getDefault(), "%02d.%02d", step.hour, step.minute)
                    val triggerMillis = reminderTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    scheduler.scheduleReminderNotification(
                        requestCode = WorkAlarmScheduler.REQ_CHECK_IN,
                        reminderType = ReminderNotificationReceiver.TYPE_CHECK_IN,
                        title = "Pengingat Absensi Masuk",
                        body = "Jangan lupa absen masuk ${step.shiftTitle} (Jam masuk $jamMasuk).",
                        triggerAtMillis = triggerMillis
                    )
                    return
                }
            }
        }
        scheduler.cancelReminderNotification(WorkAlarmScheduler.REQ_CHECK_IN)
    }

    fun scheduleNextCheckOut(
        schedule: CustomRotationSchedule,
        templates: List<ShiftTemplate>,
        settings: AppNotificationSettings,
        source: ActiveScheduleSource = ActiveScheduleSource.CYCLE,
        monthlyRecords: Map<String, MonthlyScheduleRecord> = emptyMap()
    ) {
        if (!settings.checkOutEnabled) {
            scheduler.cancelReminderNotification(WorkAlarmScheduler.REQ_CHECK_OUT)
            return
        }
        val minutesBefore = settings.checkOutMinutesBefore.coerceIn(1, AppNotificationSettings.MAX_ATTENDANCE_MINUTES)
        val now = LocalDateTime.now()
        for (offset in -1..45) {
            val shiftStartDate = now.toLocalDate().plusDays(offset.toLong())
            val step = resolveStepForDate(shiftStartDate, schedule, templates, settings, source, monthlyRecords) ?: continue
            if (step.type == DayType.WORK) {
                val shiftEnd = step.endDateTimeFrom(shiftStartDate)
                val reminderTime = shiftEnd.minusMinutes(minutesBefore.toLong())
                if (reminderTime.isAfter(now)) {
                    val jamPulang = String.format(Locale.getDefault(), "%02d.%02d", step.endHour, step.endMinute)
                    val triggerMillis = reminderTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    scheduler.scheduleReminderNotification(
                        requestCode = WorkAlarmScheduler.REQ_CHECK_OUT,
                        reminderType = ReminderNotificationReceiver.TYPE_CHECK_OUT,
                        title = "Pengingat Absensi Pulang",
                        body = "Jangan lupa absen pulang ${step.shiftTitle} (Jam pulang $jamPulang).",
                        triggerAtMillis = triggerMillis
                    )
                    return
                }
            }
        }
        scheduler.cancelReminderNotification(WorkAlarmScheduler.REQ_CHECK_OUT)
    }
}
