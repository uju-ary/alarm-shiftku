package com.ujuary.AlarmShiftku

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

object ScheduleStorage {
    private const val PREF_NAME = "work_alarm_prefs"
    private const val KEY_SCHEDULE = "active_rotation_schedule"
    private const val KEY_TEMPLATES = "shift_templates_v2"
    private const val KEY_SETTINGS = "notification_settings_v2"
    private const val KEY_CODE_RULES = "shift_code_rules_v3"
    private const val KEY_MONTHLY_RECORDS = "monthly_pdf_schedules_v3"
    private const val KEY_ACTIVE_SOURCE = "active_schedule_source_v3"
    private const val KEY_ACTIVE_PERIOD = "active_monthly_period_v3"

    fun saveActiveSource(context: Context, source: ActiveScheduleSource, activePeriodKey: String? = null) {
        val editor = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_SOURCE, source.name)
        if (activePeriodKey != null) {
            editor.putString(KEY_ACTIVE_PERIOD, activePeriodKey)
        }
        editor.apply()
    }

    fun loadActiveSource(context: Context): ActiveScheduleSource {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_SOURCE, ActiveScheduleSource.CYCLE.name)
        return runCatching { ActiveScheduleSource.valueOf(raw ?: ActiveScheduleSource.CYCLE.name) }
            .getOrDefault(ActiveScheduleSource.CYCLE)
    }

    fun loadActivePeriodKey(context: Context): String? {
        return context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_PERIOD, null)
    }

    fun saveCodeRules(context: Context, rules: List<ShiftCodeRule>) {
        val arr = JSONArray()
        rules.forEach { r ->
            arr.put(JSONObject().apply {
                put("code", r.normalizedCode)
                put("label", r.label)
                put("isOff", r.isOff)
                put("startHour", r.startHour)
                put("startMinute", r.startMinute)
                put("endHour", r.endHour)
                put("endMinute", r.endMinute)
                put("colorHex", r.colorHex)
            })
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_CODE_RULES, arr.toString()).apply()
    }

    fun loadCodeRules(context: Context): List<ShiftCodeRule> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CODE_RULES, null) ?: return ShiftCodeRule.defaults()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ShiftCodeRule>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    ShiftCodeRule(
                        code = o.getString("code"),
                        label = o.getString("label"),
                        isOff = o.getBoolean("isOff"),
                        startHour = o.optInt("startHour", 6),
                        startMinute = o.optInt("startMinute", 0),
                        endHour = o.optInt("endHour", 14),
                        endMinute = o.optInt("endMinute", 0),
                        colorHex = o.optLong("colorHex", 0xFF1565C0)
                    )
                )
            }
            if (list.isEmpty()) ShiftCodeRule.defaults() else list
        } catch (e: Exception) {
            ShiftCodeRule.defaults()
        }
    }

    /**
     * Menyimpan jadwal bulanan berdasarkan periode (YYYY-MM).
     * Nama karyawan TIDAK disimpan permanen di sini.
     */
    fun saveMonthlyRecord(context: Context, record: MonthlyScheduleRecord) {
        val all = loadAllMonthlyRecords(context).toMutableMap()
        all[record.periodKey] = record
        val root = JSONObject()
        all.forEach { (key, rec) ->
            root.put(key, serializeMonthlyRecord(rec))
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_MONTHLY_RECORDS, root.toString()).apply()
    }

    fun loadMonthlyRecord(context: Context, periodKey: String): MonthlyScheduleRecord? {
        return loadAllMonthlyRecords(context)[periodKey]
    }

    fun loadAllMonthlyRecords(context: Context): Map<String, MonthlyScheduleRecord> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MONTHLY_RECORDS, null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            val result = mutableMapOf<String, MonthlyScheduleRecord>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val rec = deserializeMonthlyRecord(root.getJSONObject(k))
                if (rec != null) result[k] = rec
            }
            result
        } catch (e: Exception) {
            emptyMap()
        }
    }

    private fun serializeMonthlyRecord(rec: MonthlyScheduleRecord): JSONObject {
        fun serializeEntries(list: List<DailyShiftEntry>): JSONArray {
            val arr = JSONArray()
            list.forEach { e ->
                arr.put(JSONObject().apply {
                    put("date", e.date.toString())
                    put("shiftCode", e.shiftCode)
                    put("isOff", e.isOff)
                    put("startHour", e.startHour)
                    put("startMinute", e.startMinute)
                    put("endHour", e.endHour)
                    put("endMinute", e.endMinute)
                    put("isUnknownCode", e.isUnknownCode)
                    put("colorHex", e.colorHex)
                })
            }
            return arr
        }

        return JSONObject().apply {
            put("year", rec.year)
            put("month", rec.month)
            put("sourceFileName", rec.sourceFileName)
            put("originalEntries", serializeEntries(rec.originalEntries))
            put("currentEntries", serializeEntries(rec.currentEntries))
            put("isConfirmedForAlarm", rec.isConfirmedForAlarm)
            put("updatedAtMillis", rec.updatedAtMillis)
        }
    }

    private fun deserializeMonthlyRecord(obj: JSONObject): MonthlyScheduleRecord? {
        fun parseEntries(arr: JSONArray): List<DailyShiftEntry> {
            val list = mutableListOf<DailyShiftEntry>()
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                list.add(
                    DailyShiftEntry(
                        date = LocalDate.parse(item.getString("date")),
                        shiftCode = item.getString("shiftCode"),
                        isOff = item.getBoolean("isOff"),
                        startHour = item.getInt("startHour"),
                        startMinute = item.getInt("startMinute"),
                        endHour = item.getInt("endHour"),
                        endMinute = item.getInt("endMinute"),
                        isUnknownCode = item.optBoolean("isUnknownCode", false),
                        colorHex = item.optLong("colorHex", 0xFF1565C0)
                    )
                )
            }
            return list
        }

        return try {
            MonthlyScheduleRecord(
                year = obj.getInt("year"),
                month = obj.getInt("month"),
                sourceFileName = obj.optString("sourceFileName", "Jadwal PDF"),
                originalEntries = parseEntries(obj.getJSONArray("originalEntries")),
                currentEntries = parseEntries(obj.getJSONArray("currentEntries")),
                isConfirmedForAlarm = obj.optBoolean("isConfirmedForAlarm", false),
                updatedAtMillis = obj.optLong("updatedAtMillis", System.currentTimeMillis())
            )
        } catch (e: Exception) {
            null
        }
    }

    fun saveSchedule(context: Context, schedule: CustomRotationSchedule) {
        val stepsArray = JSONArray()
        schedule.steps.forEach { step ->
            stepsArray.put(JSONObject().apply {
                put("dayNumber", step.dayNumber)
                put("type", step.type.name)
                put("shiftTitle", step.shiftTitle)
                put("hour", step.hour)
                put("minute", step.minute)
                put("endHour", step.endHour)
                put("endMinute", step.endMinute)
                put("remindMinutesBefore", step.remindMinutesBefore)
                put("repeatIntervalMinutes", step.repeatIntervalMinutes)
                put("repeatMaxCount", step.repeatMaxCount)
                put("stopBeforeMinutes", step.stopBeforeMinutes)
                put("templateKey", step.templateKey)
            })
        }
        val root = JSONObject().apply {
            put("id", schedule.id)
            put("scheduleName", schedule.scheduleName)
            put("startDate", schedule.startDate.toString())
            put("isEnabled", schedule.isEnabled)
            put("steps", stepsArray)
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SCHEDULE, root.toString()).apply()
    }

    fun loadSchedule(context: Context): CustomRotationSchedule? {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SCHEDULE, null) ?: return null
        return try {
            val root = JSONObject(raw)
            val stepsArray = root.getJSONArray("steps")
            val steps = mutableListOf<CycleStep>()
            for (i in 0 until stepsArray.length()) {
                val obj = stepsArray.getJSONObject(i)
                val title = obj.getString("shiftTitle")
                val startH = obj.getInt("hour")
                val defaultEndH = (startH + 8) % 24
                steps.add(
                    CycleStep(
                        dayNumber = obj.getInt("dayNumber"),
                        type = DayType.valueOf(obj.getString("type")),
                        shiftTitle = title,
                        hour = startH,
                        minute = obj.getInt("minute"),
                        endHour = obj.optInt("endHour", defaultEndH),
                        endMinute = obj.optInt("endMinute", obj.getInt("minute")),
                        remindMinutesBefore = obj.optInt("remindMinutesBefore", 120),
                        repeatIntervalMinutes = obj.optInt("repeatIntervalMinutes", 10),
                        repeatMaxCount = obj.optInt("repeatMaxCount", 9),
                        stopBeforeMinutes = obj.optInt("stopBeforeMinutes", 40),
                        templateKey = obj.optString("templateKey", ShiftTemplate.inferKeyFromTitle(title))
                    )
                )
            }
            CustomRotationSchedule(
                id = root.getInt("id"),
                scheduleName = root.getString("scheduleName"),
                startDate = LocalDate.parse(root.getString("startDate")),
                steps = steps,
                isEnabled = root.getBoolean("isEnabled")
            )
        } catch (e: Exception) {
            null
        }
    }

    fun saveTemplates(context: Context, templates: List<ShiftTemplate>) {
        val arr = JSONArray()
        templates.forEach { t ->
            arr.put(JSONObject().apply {
                put("key", t.key)
                put("name", t.name)
                put("startHour", t.startHour)
                put("startMinute", t.startMinute)
                put("endHour", t.endHour)
                put("endMinute", t.endMinute)
            })
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_TEMPLATES, arr.toString()).apply()
    }

    fun loadTemplates(context: Context): List<ShiftTemplate> {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TEMPLATES, null) ?: return ShiftTemplate.defaults()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<ShiftTemplate>()
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                list.add(
                    ShiftTemplate(
                        key = o.getString("key"),
                        name = o.getString("name"),
                        startHour = o.getInt("startHour"),
                        startMinute = o.getInt("startMinute"),
                        endHour = o.getInt("endHour"),
                        endMinute = o.getInt("endMinute")
                    )
                )
            }
            if (list.isEmpty()) ShiftTemplate.defaults() else list
        } catch (e: Exception) {
            ShiftTemplate.defaults()
        }
    }

    fun saveSettings(context: Context, settings: AppNotificationSettings) {
        val obj = JSONObject().apply {
            put("alarmSoundUri", settings.alarmSoundUri ?: "")
            put("alarmSoundName", settings.alarmSoundName)
            put("hMinusOneEnabled", settings.hMinusOneEnabled)
            put("hMinusOneHour", settings.hMinusOneHour)
            put("hMinusOneMinute", settings.hMinusOneMinute)
            put("checkInEnabled", settings.checkInEnabled)
            put("checkInMinutesBefore", settings.checkInMinutesBefore.coerceIn(1, AppNotificationSettings.MAX_ATTENDANCE_MINUTES))
            put("checkOutEnabled", settings.checkOutEnabled)
            put("checkOutMinutesBefore", settings.checkOutMinutesBefore.coerceIn(1, AppNotificationSettings.MAX_ATTENDANCE_MINUTES))
            put("defaultRemindBeforeMinutes", settings.defaultRemindBeforeMinutes.coerceIn(1, 360))
            put("defaultRepeatIntervalMinutes", settings.defaultRepeatIntervalMinutes.coerceIn(1, 120))
            put("defaultRepeatMaxCount", settings.defaultRepeatMaxCount.coerceIn(1, 50))
            put("defaultStopBeforeMinutes", settings.defaultStopBeforeMinutes.coerceIn(0, 300))
        }
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_SETTINGS, obj.toString()).apply()
    }

    fun loadSettings(context: Context): AppNotificationSettings {
        val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SETTINGS, null) ?: return AppNotificationSettings()
        return try {
            val obj = JSONObject(raw)
            val uriStr = obj.optString("alarmSoundUri", "")
            AppNotificationSettings(
                alarmSoundUri = uriStr.ifBlank { null },
                alarmSoundName = obj.optString("alarmSoundName", "Nada Alarm Default"),
                hMinusOneEnabled = obj.optBoolean("hMinusOneEnabled", true),
                hMinusOneHour = obj.optInt("hMinusOneHour", 19).coerceIn(0, 23),
                hMinusOneMinute = obj.optInt("hMinusOneMinute", 0).coerceIn(0, 59),
                checkInEnabled = obj.optBoolean("checkInEnabled", true),
                checkInMinutesBefore = obj.optInt("checkInMinutesBefore", 30).coerceIn(1, AppNotificationSettings.MAX_ATTENDANCE_MINUTES),
                checkOutEnabled = obj.optBoolean("checkOutEnabled", true),
                checkOutMinutesBefore = obj.optInt("checkOutMinutesBefore", 15).coerceIn(1, AppNotificationSettings.MAX_ATTENDANCE_MINUTES),
                defaultRemindBeforeMinutes = obj.optInt("defaultRemindBeforeMinutes", 120).coerceIn(1, 360),
                defaultRepeatIntervalMinutes = obj.optInt("defaultRepeatIntervalMinutes", 10).coerceIn(1, 120),
                defaultRepeatMaxCount = obj.optInt("defaultRepeatMaxCount", 9).coerceIn(1, 50),
                defaultStopBeforeMinutes = obj.optInt("defaultStopBeforeMinutes", 40).coerceIn(0, 300)
            )
        } catch (e: Exception) {
            AppNotificationSettings()
        }
    }
}
