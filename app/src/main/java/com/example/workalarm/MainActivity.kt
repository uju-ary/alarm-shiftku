package com.example.workalarm

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.net.Uri
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Send
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Loop
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import java.time.LocalDate
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        PDFBoxResourceLoader.init(applicationContext)
        AdMobManager.initialize(this)
        requestSystemPermissions()

        val scheduler = WorkAlarmScheduler(this)
        val engine = RotationAlarmEngine(scheduler)

        val prefs = getSharedPreferences("work_alarm_ui_prefs", MODE_PRIVATE)
        setContent {
            var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "LIGHT") ?: "LIGHT") }
            var themeAccent by remember { mutableStateOf(prefs.getString("theme_accent", "HIJAU") ?: "HIJAU") }
            var savedExportName by remember { mutableStateOf(prefs.getString("export_employee_name", "") ?: "") }
            val greenLight = lightColorScheme(
                primary = Color(0xFF1B5E20), onPrimary = Color.White,
                primaryContainer = Color(0xFFC8E6C9), onPrimaryContainer = Color(0xFF0A330E),
                secondary = Color(0xFF2E7D32), onSecondary = Color.White,
                secondaryContainer = Color(0xFFDCEDC8), onSecondaryContainer = Color(0xFF103814),
                background = Color.White, onBackground = Color(0xFF111411),
                surface = Color.White, onSurface = Color(0xFF111411),
                surfaceVariant = Color(0xFFF1F8F2), onSurfaceVariant = Color(0xFF2E3B30),
                surfaceContainer = Color(0xFFF2F7F3), surfaceContainerHigh = Color(0xFFE8F3EA)
            )
            val greenDark = darkColorScheme(
                primary = Color(0xFF81C784), onPrimary = Color(0xFF00390F),
                primaryContainer = Color(0xFF1B5E20), onPrimaryContainer = Color(0xFFC8E6C9),
                secondary = Color(0xFFA5D6A7), onSecondary = Color(0xFF0B3814),
                secondaryContainer = Color(0xFF234F28), onSecondaryContainer = Color(0xFFDCEDC8),
                background = Color(0xFF121613), onBackground = Color(0xFFE3E8E4),
                surface = Color(0xFF121613), onSurface = Color(0xFFE3E8E4),
                surfaceVariant = Color(0xFF1E2620), onSurfaceVariant = Color(0xFFC0CBC2),
                surfaceContainer = Color(0xFF1C221D), surfaceContainerHigh = Color(0xFF242C26)
            )
            val greenAmoled = greenDark.copy(
                background = Color.Black, surface = Color.Black,
                surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF070A08),
                surfaceContainer = Color(0xFF0D120E), surfaceContainerHigh = Color(0xFF141B16),
                surfaceVariant = Color(0xFF121813)
            )
            data class AccentPalette(
                val pLight: Color, val pContainerLight: Color, val sLight: Color,
                val pDark: Color, val pContainerDark: Color, val sDark: Color
            )
            val activeScheme = remember(themeMode, themeAccent) {
                val pal = when (themeAccent) {
                    "KUNING" -> AccentPalette(Color(0xFFF57F17), Color(0xFFFFF9C4), Color(0xFFFBC02D), Color(0xFFFFEE58), Color(0xFFF57F17), Color(0xFFFFF59D))
                    "PINK" -> AccentPalette(Color(0xFFAD1457), Color(0xFFFCE4EC), Color(0xFFD81B60), Color(0xFFF48FB1), Color(0xFF880E4F), Color(0xFFF8BBD0))
                    "BIRU" -> AccentPalette(Color(0xFF1565C0), Color(0xFFE3F2FD), Color(0xFF1E88E5), Color(0xFF90CAF9), Color(0xFF0D47A1), Color(0xFF64B5F6))
                    "ORANGE" -> AccentPalette(Color(0xFFE65100), Color(0xFFFFE0B2), Color(0xFFFB8C00), Color(0xFFFFB74D), Color(0xFFBF360C), Color(0xFFFFCC80))
                    else -> AccentPalette(Color(0xFF1B5E20), Color(0xFFC8E6C9), Color(0xFF2E7D32), Color(0xFF81C784), Color(0xFF1B5E20), Color(0xFFA5D6A7))
                }
                when (themeMode) {
                    "DARK" -> greenDark.copy(primary = pal.pDark, primaryContainer = pal.pContainerDark, secondary = pal.sDark, onPrimary = Color(0xFF111111), onPrimaryContainer = Color.White)
                    "AMOLED" -> greenAmoled.copy(primary = pal.pDark, primaryContainer = pal.pContainerDark, secondary = pal.sDark, onPrimary = Color(0xFF111111), onPrimaryContainer = Color.White)
                    else -> greenLight.copy(primary = pal.pLight, primaryContainer = pal.pContainerLight, secondary = pal.sLight, onPrimary = Color.White, onPrimaryContainer = Color(0xFF111111))
                }
            }
                when (themeMode) {
                    "DARK" -> greenDark.copy(primary = pDark, primaryContainer = pContainerDark, secondary = sDark, onPrimary = Color(0xFF111111), onPrimaryContainer = Color.White)
                    "AMOLED" -> greenAmoled.copy(primary = pDark, primaryContainer = pContainerDark, secondary = sDark, onPrimary = Color(0xFF111111), onPrimaryContainer = Color.White)
                    else -> greenLight.copy(primary = pLight, primaryContainer = pContainerLight, secondary = sLight, onPrimary = Color.White, onPrimaryContainer = Color(0xFF111111))
                }
            }
            var themeColor by remember { mutableStateOf(ThemeColorManager.getThemeColor(this@MainActivity)) }
            var logoTintColor by remember { mutableStateOf(ThemeColorManager.getLogoTintColor(this@MainActivity)) }
            var logoTintEnabled by remember { mutableStateOf(ThemeColorManager.isLogoTintEnabled(this@MainActivity)) }
            var showColorWheel by remember { mutableStateOf(false) }
            val customScheme = activeScheme.copy(
                primary = themeColor,
                secondary = themeColor
            )
            MaterialTheme(colorScheme = customScheme) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                var templates by remember {
                    mutableStateOf(ScheduleStorage.loadTemplates(this))
                }
                var notifSettings by remember {
                    mutableStateOf(ScheduleStorage.loadSettings(this))
                }
                var codeRules by remember {
                    mutableStateOf(ScheduleStorage.loadCodeRules(this))
                }
                var monthlyRecords by remember {
                    mutableStateOf(ScheduleStorage.loadAllMonthlyRecords(this))
                }
                var activeSource by remember {
                    mutableStateOf(ScheduleStorage.loadActiveSource(this))
                }
                var activeMonthlyPeriodKey by remember {
                    mutableStateOf(ScheduleStorage.loadActivePeriodKey(this))
                }

                // Nama karyawan hanya disimpan sementara di memori sesi (tidak disimpan permanen)
                var sessionEmployeeName by remember { mutableStateOf(savedExportName) }

                val defaultPeriodKey = remember {
                    val now = LocalDate.now()
                    String.format(Locale.US, "%04d-%02d", now.year, now.monthValue)
                }
                var selectedCheckPeriodKey by remember {
                    mutableStateOf(activeMonthlyPeriodKey ?: monthlyRecords.keys.maxOrNull() ?: defaultPeriodKey)
                }

                // Tab 0: Pola Siklus (fitur lama), Tab 1: Cek & Edit Jadwal PDF
                var selectedTab by remember {
                    mutableIntStateOf(if (activeSource == ActiveScheduleSource.MONTHLY_PDF) 1 else 0)
                }

                var showSettingsDialog by remember { mutableStateOf(false) }
                var showHelpDialog by remember { mutableStateOf(false) }
                var showImportPdfDialog by remember { mutableStateOf(false) }
                var showCodeRulesDialog by remember { mutableStateOf(false) }

                var currentSchedule by remember {
                    mutableStateOf(
                        ScheduleStorage.loadSchedule(this) ?: run {
                            val defaults = ShiftTemplate.defaults()
                            val pagi = defaults[0]
                            val siang = defaults[1]
                            val malam = defaults[2]
                            CustomRotationSchedule(
                                id = 101,
                                scheduleName = "Pola Pagi-Siang-Malam-Libur",
                                startDate = LocalDate.now(),
                                steps = listOf(
                                    CycleStep(1, DayType.WORK, pagi.name, pagi.startHour, pagi.startMinute, pagi.endHour, pagi.endMinute, 120, 10, 9, 40, pagi.key),
                                    CycleStep(2, DayType.WORK, siang.name, siang.startHour, siang.startMinute, siang.endHour, siang.endMinute, 120, 10, 9, 40, siang.key),
                                    CycleStep(3, DayType.WORK, malam.name, malam.startHour, malam.startMinute, malam.endHour, malam.endMinute, 120, 10, 9, 40, malam.key),
                                    CycleStep(4, DayType.OFF, "Libur"),
                                    CycleStep(5, DayType.OFF, "Libur")
                                ),
                                isEnabled = true
                            )
                        }
                    )
                }

                LaunchedEffect(Unit) {
                    engine.syncAllSchedules(currentSchedule, templates, notifSettings, activeSource, monthlyRecords)
                }

                val textMeasurer = rememberTextMeasurer()

                Box(modifier = Modifier.fillMaxSize()) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Surface(tonalElevation = 2.dp) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Switch(
                                            checked = currentSchedule.isEnabled,
                                            onCheckedChange = { active ->
                                                val updated = currentSchedule.copy(isEnabled = active)
                                                currentSchedule = updated
                                                ScheduleStorage.saveSchedule(this@MainActivity, updated)
                                                engine.syncAllSchedules(updated, templates, notifSettings, activeSource, monthlyRecords)
                                            }
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Column {
                                            Text(
                                                if (currentSchedule.isEnabled) "Alarm Aktif" else "Alarm Nonaktif",
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Text(
                                                if (activeSource == ActiveScheduleSource.MONTHLY_PDF)
                                                    "Sumber: Jadwal PDF (${activeMonthlyPeriodKey ?: "-"})"
                                                else
                                                    "Sumber: Pola Siklus",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        FilledTonalButton(onClick = { AdMobManager.showInterstitialThen(this@MainActivity) { showImportPdfDialog = true } }) {
                                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Import PDF")
                                        }
                                        OutlinedButton(onClick = { AdMobManager.showInterstitialThen(this@MainActivity) { showSettingsDialog = true } }, contentPadding = PaddingValues(horizontal = 10.dp)) {
                                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }

                                // Navigasi Utama: Pola Siklus vs Cek Jadwal PDF
                                TabRow(selectedTabIndex = selectedTab) {
                                    Tab(
                                        selected = selectedTab == 0,
                                        onClick = { AdMobManager.showInterstitialThen(this@MainActivity) { selectedTab = 0 } },
                                        text = { Text("Pola Siklus") },
                                        icon = { Icon(Icons.Default.Loop, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                    )
                                    Tab(
                                        selected = selectedTab == 1,
                                        onClick = { selectedTab = 1 },
                                        text = { Text("Cek Jadwal") },
                                        icon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp)) }
                                    )
                                }
                            }
                        }

                        if (selectedTab == 0) {
                            CustomRotationBuilderScreen(
                                initialSchedule = currentSchedule,
                                templates = templates,
                                defaultSettings = notifSettings,
                                onSaveSchedule = { saved ->
                                    val finalSchedule = saved.copy(isEnabled = currentSchedule.isEnabled)
                                    currentSchedule = finalSchedule
                                    activeSource = ActiveScheduleSource.CYCLE
                                    ScheduleStorage.saveSchedule(this@MainActivity, finalSchedule)
                                    ScheduleStorage.saveActiveSource(this@MainActivity, ActiveScheduleSource.CYCLE)
                                    engine.syncAllSchedules(finalSchedule, templates, notifSettings, ActiveScheduleSource.CYCLE, monthlyRecords)
                                    Toast.makeText(this@MainActivity, "Pola siklus disimpan & diaktifkan ke alarm!", Toast.LENGTH_SHORT).show()
                                }
                            )
                        } else {
                            CheckAndEditMonthlyScheduleScreen(
                                sessionEmployeeName = sessionEmployeeName,
                                allRecords = monthlyRecords,
                                selectedPeriodKey = selectedCheckPeriodKey,
                                activeAlarmPeriodKey = activeMonthlyPeriodKey,
                                isUsingMonthlyAlarm = activeSource == ActiveScheduleSource.MONTHLY_PDF,
                                codeRules = codeRules,
                                onSelectPeriod = { selectedCheckPeriodKey = it },
                                onOpenImportPdf = { AdMobManager.showInterstitialThen(this@MainActivity) { showImportPdfDialog = true } },
                                onOpenCodeSettings = { showCodeRulesDialog = true },
                                onSaveEditedRecord = { editedRecord ->
                                    ScheduleStorage.saveMonthlyRecord(this@MainActivity, editedRecord)
                                    val updatedMap = ScheduleStorage.loadAllMonthlyRecords(this@MainActivity)
                                    monthlyRecords = updatedMap
                                    if (activeSource == ActiveScheduleSource.MONTHLY_PDF && activeMonthlyPeriodKey == editedRecord.periodKey) {
                                        val syncedSteps = editedRecord.currentEntries.sortedBy { it.date }.map { it.toCycleStep(notifSettings) }
                                        if (syncedSteps.isNotEmpty()) {
                                            val syncedSchedule = currentSchedule.copy(
                                                scheduleName = "Jadwal PDF (${editedRecord.periodKey})",
                                                startDate = editedRecord.currentEntries.minOf { it.date },
                                                steps = syncedSteps
                                            )
                                            currentSchedule = syncedSchedule
                                            ScheduleStorage.saveSchedule(this@MainActivity, syncedSchedule)
                                        }
                                        engine.syncAllSchedules(currentSchedule, templates, notifSettings, ActiveScheduleSource.MONTHLY_PDF, updatedMap)
                                    }
                                },
                                onActivateScheduleForAlarm = { confirmedRecord ->
                                    val syncedSteps = confirmedRecord.currentEntries.sortedBy { it.date }.map { it.toCycleStep(notifSettings) }
                                    if (syncedSteps.isNotEmpty()) {
                                        val syncedSchedule = currentSchedule.copy(
                                            scheduleName = "Jadwal PDF (${confirmedRecord.periodKey})",
                                            startDate = confirmedRecord.currentEntries.minOf { it.date },
                                            steps = syncedSteps
                                        )
                                        currentSchedule = syncedSchedule
                                        ScheduleStorage.saveSchedule(this@MainActivity, syncedSchedule)
                                    }
                                    ScheduleStorage.saveMonthlyRecord(this@MainActivity, confirmedRecord)
                                    val updatedMap = ScheduleStorage.loadAllMonthlyRecords(this@MainActivity)
                                    monthlyRecords = updatedMap
                                    activeSource = ActiveScheduleSource.MONTHLY_PDF
                                    activeMonthlyPeriodKey = confirmedRecord.periodKey
                                    ScheduleStorage.saveActiveSource(this@MainActivity, ActiveScheduleSource.MONTHLY_PDF, confirmedRecord.periodKey)
                                    engine.syncAllSchedules(currentSchedule, templates, notifSettings, ActiveScheduleSource.MONTHLY_PDF, updatedMap)
                                }
                            )
                        }
                    }

                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val watermarkLayout = textMeasurer.measure(
                            text = "© Uju Ary",
                            style = TextStyle(
                                color = Color.Gray.copy(alpha = 0.08f),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        val stepX = watermarkLayout.size.width + 90f
                        val stepY = watermarkLayout.size.height + 130f
                        var y = 60f
                        while (y < size.height) {
                            var x = 20f
                            while (x < size.width) {
                                rotate(degrees = -28f, pivot = Offset(x, y)) {
                                    drawText(watermarkLayout, topLeft = Offset(x, y))
                                }
                                x += stepX
                            }
                            y += stepY
                        }
                    }
                }

                // Dialog Import PDF & Pencarian Nama Sementara
                if (showImportPdfDialog) {
                    ImportPdfEmployeeDialog(
                        sessionEmployeeName = sessionEmployeeName,
                        onSessionEmployeeNameChange = { sessionEmployeeName = it; if (it.isNotBlank()) { savedExportName = it; prefs.edit().putString("export_employee_name", it).apply() } },
                        codeRules = codeRules,
                        existingRecords = monthlyRecords,
                        onDismiss = { showImportPdfDialog = false },
                        onScheduleImported = { importedRecord ->
                            ScheduleStorage.saveMonthlyRecord(this@MainActivity, importedRecord)
                            monthlyRecords = ScheduleStorage.loadAllMonthlyRecords(this@MainActivity)
                            selectedCheckPeriodKey = importedRecord.periodKey
                            showImportPdfDialog = false
                            selectedTab = 1
                            Toast.makeText(
                                this@MainActivity,
                                "Jadwal berhasil dibaca! Silakan periksa di tab Cek Jadwal sebelum mengaktifkan alarm.",
                                Toast.LENGTH_LONG
                            ).show()
                        },
                        onOpenCodeSettings = { showCodeRulesDialog = true }
                    )
                }

                // Dialog Pengaturan Kode Shift Dinamis
                if (showCodeRulesDialog) {
                    ShiftCodeRulesDialog(
                        rules = codeRules,
                        onDismiss = { showCodeRulesDialog = false },
                        onSaveRules = { newRules ->
                            codeRules = newRules
                            ScheduleStorage.saveCodeRules(this@MainActivity, newRules)

                            // Perbarui kode yang belum dikenal pada jadwal bulanan yang ada
                            val refreshedRecords = monthlyRecords.mapValues { (_, rec) ->
                                val updatedEntries = PdfScheduleParser.reapplyRulesToEntries(rec.currentEntries, newRules)
                                val updatedRec = rec.copy(currentEntries = updatedEntries)
                                ScheduleStorage.saveMonthlyRecord(this@MainActivity, updatedRec)
                                updatedRec
                            }
                            monthlyRecords = refreshedRecords
                            if (activeSource == ActiveScheduleSource.MONTHLY_PDF) {
                                engine.syncAllSchedules(currentSchedule, templates, notifSettings, ActiveScheduleSource.MONTHLY_PDF, refreshedRecords)
                            }
                            showCodeRulesDialog = false
                            Toast.makeText(this@MainActivity, "Aturan kode shift disimpan!", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                // Dialog Pengaturan Umum
                if (showSettingsDialog) {
                if (showColorWheel) {
                    ColorCustomizationDialog(
                        currentThemeColor = themeColor,
                        currentLogoTint = logoTintColor,
                        logoTintEnabled = logoTintEnabled,
                        onDismiss = { showColorWheel = false },
                        onApply = { newTheme, newLogoTint, enabled ->
                            themeColor = newTheme
                            logoTintColor = newLogoTint
                            logoTintEnabled = enabled
                            ThemeColorManager.setThemeColor(this@MainActivity, newTheme)
                            ThemeColorManager.setLogoTintColor(this@MainActivity, newLogoTint)
                            ThemeColorManager.setLogoTintEnabled(this@MainActivity, enabled)
                            showColorWheel = false
                            Toast.makeText(this@MainActivity, "Warna tema & ikon logo diperbarui!", Toast.LENGTH_SHORT).show()
                        },
                        onResetDefault = {
                            ThemeColorManager.resetToDefault(this@MainActivity)
                            themeColor = ThemeColorManager.DEFAULT_GREEN
                            logoTintColor = ThemeColorManager.DEFAULT_LOGO_TINT
                            logoTintEnabled = true
                            showColorWheel = false
                            Toast.makeText(this@MainActivity, "Warna dikembalikan ke hijau bawaan!", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                    ShiftSettingsDialog(
                        schedule = currentSchedule,
                        templates = templates,
                        settings = notifSettings,
                        themeMode = themeMode,
                        onThemeModeChange = { mode -> themeMode = mode; prefs.edit().putString("theme_mode", mode).apply() },
                        themeAccent = themeAccent,
                        onThemeAccentChange = { acc -> themeAccent = acc; prefs.edit().putString("theme_accent", acc).apply() },
                        exportName = savedExportName.ifBlank { sessionEmployeeName },
                        onExportNameChange = { name -> savedExportName = name; prefs.edit().putString("export_employee_name", name).apply() },
                        onOpenCodeRules = {
                            showSettingsDialog = false
                            showCodeRulesDialog = true
                        },
                        onDismiss = { showSettingsDialog = false },
                        onApplyChanges = { updatedTemplates, updatedSettings, applyRepeatAll ->
                            templates = updatedTemplates
                            notifSettings = updatedSettings
                            ScheduleStorage.saveTemplates(this@MainActivity, updatedTemplates)
                            ScheduleStorage.saveSettings(this@MainActivity, updatedSettings)
                            val syncedSteps = currentSchedule.steps.map { step ->
                                val resolved = step.resolveWithTemplates(updatedTemplates)
                                if (applyRepeatAll && resolved.type == DayType.WORK) {
                                    resolved.copy(
                                        remindMinutesBefore = updatedSettings.defaultRemindBeforeMinutes,
                                        repeatIntervalMinutes = updatedSettings.defaultRepeatIntervalMinutes,
                                        repeatMaxCount = updatedSettings.defaultRepeatMaxCount,
                                        stopBeforeMinutes = updatedSettings.defaultStopBeforeMinutes
                                    )
                                } else {
                                    resolved
                                }
                            }
                            val syncedSchedule = currentSchedule.copy(steps = syncedSteps)
                            currentSchedule = syncedSchedule
                            ScheduleStorage.saveSchedule(this@MainActivity, syncedSchedule)
                            engine.syncAllSchedules(syncedSchedule, updatedTemplates, updatedSettings, activeSource, monthlyRecords)
                            showSettingsDialog = false
                            Toast.makeText(this@MainActivity, "Pengaturan & alarm diperbarui!", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    }
    private fun requestSystemPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = getSystemService(ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
            }
        }
    }
}
