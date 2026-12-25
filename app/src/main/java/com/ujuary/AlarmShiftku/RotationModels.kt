package com.ujuary.AlarmShiftku

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit

enum class DayType(val label: String) {
    WORK("Kerja"),
    OFF("Libur")
}

enum class ActiveScheduleSource {
    CYCLE,
    MONTHLY_PDF
}

data class ShiftTemplate(
    val key: String,
    val name: String,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int
) {
    val crossesMidnight: Boolean
        get() = (endHour * 60 + endMinute) <= (startHour * 60 + startMinute)

    fun startDateTimeOn(date: LocalDate): LocalDateTime =
        date.atTime(startHour, startMinute)

    fun endDateTimeFrom(startDate: LocalDate): LocalDateTime {
        val endDate = if (crossesMidnight) startDate.plusDays(1) else startDate
        return endDate.atTime(endHour, endMinute)
    }

    companion object {
        fun defaults(): List<ShiftTemplate> = listOf(
            ShiftTemplate("PAGI", "Shift Pagi", 6, 0, 14, 0),
            ShiftTemplate("SIANG", "Shift Siang", 14, 0, 22, 0),
            ShiftTemplate("MALAM", "Shift Malam", 22, 0, 6, 0)
        )

        fun inferKeyFromTitle(title: String): String {
            val lower = title.lowercase()
            return when {
                lower.contains("pagi") || lower == "s1" -> "PAGI"
                lower.contains("siang") || lower.contains("sore") || lower == "s2" -> "SIANG"
                lower.contains("malam") || lower == "s3" -> "MALAM"
                else -> "CUSTOM"
            }
        }
    }
}

/**
 * Kode shift dinamis yang tidak mengunci angka 1 == Romawi I == PAGI tanpa konfigurasi eksplisit.
 */
data class ShiftCodeRule(
    val code: String,
    val label: String,
    val isOff: Boolean,
    val startHour: Int = 6,
    val startMinute: Int = 0,
    val endHour: Int = 14,
    val endMinute: Int = 0,
    val colorHex: Long = 0xFF1565C0
) {
    val normalizedCode: String
        get() = code.trim().uppercase()

    val crossesMidnight: Boolean
        get() = !isOff && ((endHour * 60 + endMinute) <= (startHour * 60 + startMinute))

    companion object {
        fun defaults(): List<ShiftCodeRule> = listOf(
            // Romawi (standar jadwal SPBU)
            ShiftCodeRule("I", "Shift I (Pagi)", false, 6, 0, 14, 0, 0xFF1565C0),
            ShiftCodeRule("II", "Shift II (Siang)", false, 14, 0, 22, 0, 0xFFEF6C00),
            ShiftCodeRule("III", "Shift III (Malam)", false, 22, 0, 6, 0, 0xFF4527A0),
            // Kata
            ShiftCodeRule("PAGI", "Shift Pagi", false, 6, 0, 14, 0, 0xFF1976D2),
            ShiftCodeRule("SIANG", "Shift Siang", false, 14, 0, 22, 0, 0xFFF57C00),
            ShiftCodeRule("MALAM", "Shift Malam", false, 22, 0, 6, 0, 0xFF512DA8),
            // Libur
            ShiftCodeRule("O", "OFF / Libur", true, 0, 0, 0, 0, 0xFF546E7A),
            ShiftCodeRule("OFF", "OFF / Libur", true, 0, 0, 0, 0, 0xFF546E7A),
            ShiftCodeRule("LIBUR", "Libur", true, 0, 0, 0, 0, 0xFF546E7A),
            // Kode khusus SPBU (dapat diubah jamnya kapan saja)
            ShiftCodeRule("N1", "Non-Shift 1", false, 8, 0, 17, 0, 0xFF00838F),
            ShiftCodeRule("MS2", "Middle Shift 2", false, 10, 0, 18, 0, 0xFF2E7D32),
            ShiftCodeRule("MS3", "Middle Shift 3", false, 11, 0, 19, 0, 0xFF2E7D32),
            ShiftCodeRule("MS4", "Middle Shift 4", false, 12, 0, 20, 0, 0xFF2E7D32),
            ShiftCodeRule("MS8", "Middle Shift 8", false, 8, 0, 16, 0, 0xFF00695C),
            ShiftCodeRule("MS9", "Middle Shift 9", false, 9, 0, 17, 0, 0xFF00695C),
            ShiftCodeRule("MS10", "Middle Shift 10", false, 10, 0, 18, 0, 0xFF00695C),
            ShiftCodeRule("MS11", "Middle Shift 11", false, 11, 0, 19, 0, 0xFF00695C),
            ShiftCodeRule("LS1", "Long/Khusus LS1", false, 6, 0, 18, 0, 0xFFAD1457),
            ShiftCodeRule("LS2", "Long/Khusus LS2", false, 7, 0, 19, 0, 0xFFAD1457),
            ShiftCodeRule("LS3", "Long/Khusus LS3", false, 8, 0, 20, 0, 0xFFAD1457),
            ShiftCodeRule("LS4", "Long/Khusus LS4", false, 9, 0, 21, 0, 0xFFAD1457),
            ShiftCodeRule("LS5", "Long/Khusus LS5", false, 10, 0, 22, 0, 0xFFAD1457),
            ShiftCodeRule("LS6", "Long/Khusus LS6", false, 14, 0, 2, 0, 0xFF6A1B9A),
            ShiftCodeRule("LS7", "Long/Khusus LS7", false, 15, 0, 3, 0, 0xFF6A1B9A),
            ShiftCodeRule("LS8", "Long/Khusus LS8", false, 18, 0, 6, 0, 0xFF283593),
            ShiftCodeRule("LS9", "Long/Khusus LS9", false, 19, 0, 7, 0, 0xFF283593),
            ShiftCodeRule("LS20", "Khusus LS20", false, 7, 0, 15, 0, 0xFF0277BD),
            ShiftCodeRule("LS21", "Khusus LS21", false, 15, 0, 23, 0, 0xFFD84315)
        )
    }
}

data class DailyShiftEntry(
    val date: LocalDate,
    val shiftCode: String,
    val isOff: Boolean,
    val startHour: Int,
    val startMinute: Int,
    val endHour: Int,
    val endMinute: Int,
    val isUnknownCode: Boolean = false,
    val colorHex: Long = if (isOff) 0xFF546E7A else 0xFF1565C0
) {
    val crossesMidnight: Boolean
        get() = !isOff && ((endHour * 60 + endMinute) <= (startHour * 60 + startMinute))

    fun toCycleStep(settings: AppNotificationSettings): CycleStep {
        return if (isOff) {
            CycleStep(
                dayNumber = date.dayOfMonth,
                type = DayType.OFF,
                shiftTitle = shiftCode.ifBlank { "OFF" }
            )
        } else {
            CycleStep(
                dayNumber = date.dayOfMonth,
                type = DayType.WORK,
                shiftTitle = "Shift $shiftCode",
                hour = startHour,
                minute = startMinute,
                endHour = endHour,
                endMinute = endMinute,
                remindMinutesBefore = settings.defaultRemindBeforeMinutes,
                repeatIntervalMinutes = settings.defaultRepeatIntervalMinutes,
                repeatMaxCount = settings.defaultRepeatMaxCount,
                stopBeforeMinutes = settings.defaultStopBeforeMinutes,
                templateKey = "CUSTOM"
            )
        }
    }
}

/**
 * Jadwal bulanan hasil impor PDF & hasil edit.
 * Nama karyawan TIDAK disimpan permanen di sini (hanya sesi aktif di memori).
 */
data class MonthlyScheduleRecord(
    val year: Int,
    val month: Int,
    val sourceFileName: String,
    val originalEntries: List<DailyShiftEntry>,
    val currentEntries: List<DailyShiftEntry>,
    val isConfirmedForAlarm: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val periodKey: String
        get() = String.format("%04d-%02d", year, month)

    val yearMonth: YearMonth
        get() = YearMonth.of(year, month)

    val unknownCodes: List<String>
        get() = currentEntries.filter { it.isUnknownCode }.map { it.shiftCode.uppercase() }.distinct()

    val hasValidationIssues: Boolean
        get() = currentEntries.size != yearMonth.lengthOfMonth() || unknownCodes.isNotEmpty()

    fun getEntryForDate(date: LocalDate): DailyShiftEntry? =
        currentEntries.find { it.date == date }
}

data class CycleStep(
    val dayNumber: Int,
    val type: DayType,
    val shiftTitle: String,
    val hour: Int = 6,
    val minute: Int = 0,
    val endHour: Int = 14,
    val endMinute: Int = 0,
    val remindMinutesBefore: Int = 120,
    val repeatIntervalMinutes: Int = 10,
    val repeatMaxCount: Int = 9,
    val stopBeforeMinutes: Int = 40,
    val templateKey: String = ShiftTemplate.inferKeyFromTitle(shiftTitle)
) {
    val crossesMidnight: Boolean
        get() = (endHour * 60 + endMinute) <= (hour * 60 + minute)

    fun resolveWithTemplates(templates: List<ShiftTemplate>): CycleStep {
        if (type == DayType.OFF) return this
        val matched = templates.find { it.key == templateKey }
            ?: templates.find { it.name.equals(shiftTitle, ignoreCase = true) }
        return if (matched != null) {
            copy(
                shiftTitle = matched.name,
                hour = matched.startHour,
                minute = matched.startMinute,
                endHour = matched.endHour,
                endMinute = matched.endMinute,
                templateKey = matched.key
            )
        } else {
            this
        }
    }

    fun startDateTimeOn(date: LocalDate): LocalDateTime =
        date.atTime(hour, minute)

    fun endDateTimeFrom(startDate: LocalDate): LocalDateTime {
        val endDate = if (crossesMidnight) startDate.plusDays(1) else startDate
        return endDate.atTime(endHour, endMinute)
    }

    fun generateAlarmOccurrenceTimes(shiftStartDate: LocalDate): List<LocalDateTime> {
        if (type == DayType.OFF) return emptyList()
        val shiftStart = startDateTimeOn(shiftStartDate)
        val firstAlarm = shiftStart.minusMinutes(remindMinutesBefore.coerceAtLeast(1).toLong())
        val latestAllowed = shiftStart.minusMinutes(stopBeforeMinutes.coerceAtLeast(0).toLong())
        val interval = repeatIntervalMinutes.coerceAtLeast(1).toLong()
        val maxRings = repeatMaxCount.coerceIn(1, 50)

        val times = mutableListOf<LocalDateTime>()
        for (i in 0 until maxRings) {
            val candidate = firstAlarm.plusMinutes(i * interval)
            if (candidate.isAfter(latestAllowed)) break
            if (!candidate.isBefore(shiftStart)) break
            times.add(candidate)
        }
        if (times.isEmpty() && firstAlarm.isBefore(shiftStart)) {
            times.add(firstAlarm)
        }
        return times
    }
}

data class CustomRotationSchedule(
    val id: Int,
    val scheduleName: String,
    val startDate: LocalDate,
    val steps: List<CycleStep>,
    val isEnabled: Boolean = true
) {
    fun getStepForDate(targetDate: LocalDate, templates: List<ShiftTemplate> = emptyList()): CycleStep? {
        if (steps.isEmpty()) return null
        val daysBetween = ChronoUnit.DAYS.between(startDate, targetDate)
        val index = ((daysBetween % steps.size) + steps.size).toInt() % steps.size
        val raw = steps[index]
        return if (templates.isNotEmpty()) raw.resolveWithTemplates(templates) else raw
    }
}

data class AppNotificationSettings(
    val alarmSoundUri: String? = null,
    val alarmSoundName: String = "Nada Alarm Default",
    val hMinusOneEnabled: Boolean = true,
    val hMinusOneHour: Int = 19,
    val hMinusOneMinute: Int = 0,
    val checkInEnabled: Boolean = true,
    val checkInMinutesBefore: Int = 30,
    val checkOutEnabled: Boolean = true,
    val checkOutMinutesBefore: Int = 15,
    val defaultRemindBeforeMinutes: Int = 120,
    val defaultRepeatIntervalMinutes: Int = 10,
    val defaultRepeatMaxCount: Int = 9,
    val defaultStopBeforeMinutes: Int = 40
) {
    companion object {
        const val MAX_ATTENDANCE_MINUTES = 110
    }
}
