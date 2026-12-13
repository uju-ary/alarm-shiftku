package com.example.workalarm
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Send

import android.app.Activity
import android.media.Ringtone
import android.media.RingtoneManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftSettingsDialog(
    schedule: CustomRotationSchedule,
    templates: List<ShiftTemplate>,
    settings: AppNotificationSettings,
    themeMode: String,
    onThemeModeChange: (String) -> Unit,
    exportName: String,
    onExportNameChange: (String) -> Unit,
    onOpenCodeRules: () -> Unit,
    onDismiss: () -> Unit,
    onApplyChanges: (List<ShiftTemplate>, AppNotificationSettings, Boolean) -> Unit
) {
    val context = LocalContext.current
    var draftTemplates by remember { mutableStateOf(templates) }
    var draftExportName by remember { mutableStateOf(exportName) }
    var draftSettings by remember { mutableStateOf(settings) }
    var applyRepeatToAllSteps by remember { mutableStateOf(true) }
    var editingTemplateIdx by remember { mutableStateOf<Int?>(null) }
    var showH1TimePicker by remember { mutableStateOf(false) }

    var previewRingtone by remember { mutableStateOf<Ringtone?>(null) }
    var isPreviewPlaying by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { previewRingtone?.stop() }
        }
    }

    var exportByMonth by remember { mutableStateOf(true) }
    var selectedYearMonth by remember { mutableStateOf(YearMonth.now()) }
    var customStartDate by remember { mutableStateOf(LocalDate.now()) }
    var customEndDate by remember { mutableStateOf(LocalDate.now().plusDays(13)) }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }

    val exportRange: Pair<LocalDate, LocalDate> = if (exportByMonth) {
        selectedYearMonth.atDay(1) to selectedYearMonth.atEndOfMonth()
    } else {
        val end = if (customEndDate.isBefore(customStartDate)) customStartDate else customEndDate
        customStartDate to end
    }

    val savePdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        uri?.let {
            val ok = PdfScheduleExporter.writeToUri(
                context, it, schedule, draftTemplates, exportRange.first, exportRange.second, draftExportName
            )
            Toast.makeText(
                context,
                if (ok) "PDF dengan watermark Uju Ary berhasil disimpan" else "Gagal menyimpan PDF",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val systemRingtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedUri: Uri? = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            if (pickedUri != null) {
                val title = runCatching {
                    RingtoneManager.getRingtone(context, pickedUri)?.getTitle(context)
                }.getOrNull() ?: "Nada Bawaan Pilihan"
                draftSettings = draftSettings.copy(
                    alarmSoundUri = pickedUri.toString(),
                    alarmSoundName = title
                )
            } else {
                draftSettings = draftSettings.copy(
                    alarmSoundUri = null,
                    alarmSoundName = "Nada Alarm Default"
                )
            }
        }
    }

    val audioFileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    it, Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val label = it.lastPathSegment?.substringAfterLast('/') ?: "Audio Perangkat"
            draftSettings = draftSettings.copy(
                alarmSoundUri = it.toString(),
                alarmSoundName = label
            )
        }
    }

    AlertDialog(
        onDismissRequest = {
            runCatching { previewRingtone?.stop() }
            onDismiss()
        },
        title = { Text("Pengaturan Shift, Alarm & PDF", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Mode Tema (Putih - Hijau)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("LIGHT" to "Light", "DARK" to "Dark", "AMOLED" to "AMOLED").forEach { (k, l) ->
                        FilterChip(selected = themeMode == k, onClick = { onThemeModeChange(k) }, label = { Text(l) }, modifier = Modifier.weight(1f))
                    }
                }
                OutlinedButton(
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("RGB", "RYB").forEach { mode ->
                        FilterChip(
                            label = { Text(mode) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().height(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                    }
                }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("HIJAU" to "Hijau", "KUNING" to "Kuning", "BIRU" to "Biru").forEach { (key, label) ->
                        FilterChip(
                            label = { Text(label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("PINK" to "Pink", "ORANGE" to "Orange").forEach { (key, label) ->
                        FilterChip(
                            label = { Text(label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().height(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                    }
                }
                var selectedAccent by remember { mutableStateOf("HIJAU") }
                val accentColor = remember(selectedAccent) {
                    when (selectedAccent) {
                        "KUNING" -> androidx.compose.ui.graphics.Color(0xFFFBC02D)
                        "PINK" -> androidx.compose.ui.graphics.Color(0xFFD81B60)
                        "BIRU" -> androidx.compose.ui.graphics.Color(0xFF1E88E5)
                        "ORANGE" -> androidx.compose.ui.graphics.Color(0xFFFB8C00)
                        else -> androidx.compose.ui.graphics.Color(0xFF2E7D32)
                    }
                }
                val previewBg = remember(themeMode) {
                    when (themeMode) {
                        "DARK" -> androidx.compose.ui.graphics.Color(0xFF1C1F1D)
                        "AMOLED" -> androidx.compose.ui.graphics.Color(0xFF000000)
                        else -> androidx.compose.ui.graphics.Color(0xFFFFFFFF)
                    }
                }
                val previewFg = remember(themeMode) {
                    if (themeMode == "LIGHT") androidx.compose.ui.graphics.Color(0xFF111111) else androidx.compose.ui.graphics.Color(0xFFFFFFFF)
                }
                Text("Warna Pasangan Tema", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("HIJAU" to "Hijau", "KUNING" to "Kuning", "PINK" to "Pink").forEach { (key, label) ->
                        FilterChip(
                            selected = selectedAccent == key,
                            onClick = { selectedAccent = key },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("BIRU" to "Biru", "ORANGE" to "Orange").forEach { (key, label) ->
                        FilterChip(
                            selected = selectedAccent == key,
                            onClick = { selectedAccent = key },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Surface(
                    color = previewBg,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth().height(40.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Text(
                            text = "$themeMode + $selectedAccent",
                            color = accentColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                HorizontalDivider()
                // AKSES CEPAT KODE SHIFT DINAMIS PDF
                FilledTonalButton(
                    onClick = onOpenCodeRules,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Pengaturan Kode Shift PDF (I, II, III, MS2, LS1, dll)")
                }

                HorizontalDivider()

                // 1. TEMPLATE JADWAL SHIFT
                Text("1. Template Jadwal Shift Siklus (24 Jam)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                draftTemplates.forEachIndexed { idx, tpl ->
                    Card(
                        onClick = { editingTemplateIdx = idx },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(tpl.name, fontWeight = FontWeight.SemiBold)
                                val masuk = String.format(Locale.getDefault(), "%02d.%02d", tpl.startHour, tpl.startMinute)
                                val pulangBase = String.format(Locale.getDefault(), "%02d.%02d", tpl.endHour, tpl.endMinute)
                                val pulang = if (tpl.crossesMidnight) "$pulangBase (besok)" else pulangBase
                                Text("Masuk: $masuk  •  Pulang: $pulang", style = MaterialTheme.typography.bodySmall)
                            }
                            Icon(Icons.Default.Edit, contentDescription = "Ubah jam")
                        }
                    }
                }
                OutlinedButton(
                    onClick = { draftTemplates = ShiftTemplate.defaults() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Template ke Default")
                }

                HorizontalDivider()

                // 2. ALARM BERULANG SEBELUM JAM MASUK
                Text("2. Alarm Berulang Sebelum Masuk", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text(
                    "Berlaku untuk jadwal siklus maupun jadwal bulanan PDF. Alarm tidak bunyi lagi di jam masuk shift.",
                    style = MaterialTheme.typography.bodySmall
                )

                var startBeforeText by remember(draftSettings.defaultRemindBeforeMinutes) {
                    mutableStateOf(draftSettings.defaultRemindBeforeMinutes.toString())
                }
                var intervalText by remember(draftSettings.defaultRepeatIntervalMinutes) {
                    mutableStateOf(draftSettings.defaultRepeatIntervalMinutes.toString())
                }
                var maxCountText by remember(draftSettings.defaultRepeatMaxCount) {
                    mutableStateOf(draftSettings.defaultRepeatMaxCount.toString())
                }
                var stopBeforeText by remember(draftSettings.defaultStopBeforeMinutes) {
                    mutableStateOf(draftSettings.defaultStopBeforeMinutes.toString())
                }

                OutlinedTextField(
                    value = draftExportName,
                    onValueChange = { draftExportName = it; onExportNameChange(it) },
                    label = { Text("Nama untuk File Export PDF") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Nama file: ${PdfScheduleExporter.buildExportFileName(draftExportName, exportRange.first)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startBeforeText,
                        onValueChange = { raw ->
                            val d = raw.filter { it.isDigit() }
                            startBeforeText = d
                            d.toIntOrNull()?.let {
                                draftSettings = draftSettings.copy(defaultRemindBeforeMinutes = it.coerceIn(1, 360))
                            }
                        },
                        label = { Text("Mulai (mnt sblm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = stopBeforeText,
                        onValueChange = { raw ->
                            val d = raw.filter { it.isDigit() }
                            stopBeforeText = d
                            d.toIntOrNull()?.let {
                                draftSettings = draftSettings.copy(defaultStopBeforeMinutes = it.coerceIn(0, 300))
                            }
                        },
                        label = { Text("Batas akhir (mnt sblm)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = intervalText,
                        onValueChange = { raw ->
                            val d = raw.filter { it.isDigit() }
                            intervalText = d
                            d.toIntOrNull()?.let {
                                draftSettings = draftSettings.copy(defaultRepeatIntervalMinutes = it.coerceIn(1, 120))
                            }
                        },
                        label = { Text("Interval (menit)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxCountText,
                        onValueChange = { raw ->
                            val d = raw.filter { it.isDigit() }
                            maxCountText = d
                            d.toIntOrNull()?.let {
                                draftSettings = draftSettings.copy(defaultRepeatMaxCount = it.coerceIn(1, 50))
                            }
                        },
                        label = { Text("Maks pengulangan (x)") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = applyRepeatToAllSteps,
                        onCheckedChange = { applyRepeatToAllSteps = it }
                    )
                    Text("Terapkan pola alarm berulang ini ke semua hari kerja aktif", style = MaterialTheme.typography.bodySmall)
                }

                HorizontalDivider()

                // 3. KUSTOMISASI NADA ALARM
                Text("3. Nada Alarm Utama", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Text("Terpilih: ${draftSettings.alarmSoundName}", style = MaterialTheme.typography.bodySmall)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = {
                            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                                draftSettings.alarmSoundUri?.let {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it))
                                }
                            }
                            systemRingtoneLauncher.launch(intent)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Nada Bawaan")
                    }
                    FilledTonalButton(
                        onClick = { audioFileLauncher.launch(arrayOf("audio/*")) },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("File Audio")
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (isPreviewPlaying) {
                            runCatching { previewRingtone?.stop() }
                            isPreviewPlaying = false
                        } else {
                            val fallback = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                            val targetUri = draftSettings.alarmSoundUri?.let { Uri.parse(it) } ?: fallback
                            val rt = runCatching { RingtoneManager.getRingtone(context, targetUri) }.getOrNull()
                                ?: RingtoneManager.getRingtone(context, fallback)
                            previewRingtone = rt
                            runCatching {
                                rt?.play()
                                isPreviewPlaying = true
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        if (isPreviewPlaying) Icons.Default.Stop else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (isPreviewPlaying) "Hentikan Preview" else "Preview Nada Alarm")
                }

                HorizontalDivider()

                // 4. NOTIFIKASI PENGINGAT JADWAL H-1
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("4. Notifikasi Jadwal H-1", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Switch(
                        checked = draftSettings.hMinusOneEnabled,
                        onCheckedChange = { draftSettings = draftSettings.copy(hMinusOneEnabled = it) }
                    )
                }
                if (draftSettings.hMinusOneEnabled) {
                    OutlinedButton(
                        onClick = { showH1TimePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val h1Time = String.format(Locale.getDefault(), "%02d.%02d", draftSettings.hMinusOneHour, draftSettings.hMinusOneMinute)
                        Text("Jam Notifikasi H-1: $h1Time (Ubah)")
                    }
                }

                HorizontalDivider()

                // 5. PENGINGAT ABSENSI MASUK (MAKS 110 MENIT)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("5. Pengingat Absensi Masuk", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Switch(
                        checked = draftSettings.checkInEnabled,
                        onCheckedChange = { draftSettings = draftSettings.copy(checkInEnabled = it) }
                    )
                }
                if (draftSettings.checkInEnabled) {
                    var inText by remember(draftSettings.checkInMinutesBefore) {
                        mutableStateOf(draftSettings.checkInMinutesBefore.toString())
                    }
                    OutlinedTextField(
                        value = inText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }
                            inText = digits
                            val num = digits.toIntOrNull()
                            if (num != null) {
                                val clamped = num.coerceIn(1, AppNotificationSettings.MAX_ATTENDANCE_MINUTES)
                                draftSettings = draftSettings.copy(checkInMinutesBefore = clamped)
                            }
                        },
                        label = { Text("Menit sebelum jam masuk (1 - 110 mnt)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()

                // 6. PENGINGAT ABSENSI PULANG (MAKS 110 MENIT)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("6. Pengingat Absensi Pulang", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    Switch(
                        checked = draftSettings.checkOutEnabled,
                        onCheckedChange = { draftSettings = draftSettings.copy(checkOutEnabled = it) }
                    )
                }
                if (draftSettings.checkOutEnabled) {
                    var outText by remember(draftSettings.checkOutMinutesBefore) {
                        mutableStateOf(draftSettings.checkOutMinutesBefore.toString())
                    }
                    OutlinedTextField(
                        value = outText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }
                            outText = digits
                            val num = digits.toIntOrNull()
                            if (num != null) {
                                val clamped = num.coerceIn(1, AppNotificationSettings.MAX_ATTENDANCE_MINUTES)
                                draftSettings = draftSettings.copy(checkOutMinutesBefore = clamped)
                            }
                        },
                        label = { Text("Menit sebelum jam pulang (1 - 110 mnt)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider()

                // 7. EXPORT JADWAL KE PDF
                Text("7. Export Jadwal ke PDF (Watermark: Uju Ary)", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = exportByMonth,
                        onClick = { exportByMonth = true },
                        label = { Text("Per Bulan") }
                    )
                    FilterChip(
                        selected = !exportByMonth,
                        onClick = { exportByMonth = false },
                        label = { Text("Rentang Tanggal") }
                    )
                }

                if (exportByMonth) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(onClick = { selectedYearMonth = selectedYearMonth.minusMonths(1) }) {
                            Icon(Icons.Default.ChevronLeft, contentDescription = "Bulan lalu")
                        }
                        Text(
                            selectedYearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.forLanguageTag("id"))),
                            fontWeight = FontWeight.SemiBold
                        )
                        IconButton(onClick = { selectedYearMonth = selectedYearMonth.plusMonths(1) }) {
                            Icon(Icons.Default.ChevronRight, contentDescription = "Bulan depan")
                        }
                    }
                } else {
                    val fmt = DateTimeFormatter.ofPattern("dd-MM-yyyy")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showStartDatePicker = true }, modifier = Modifier.weight(1f)) {
                            Text("Dari: ${customStartDate.format(fmt)}", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(onClick = { showEndDatePicker = true }, modifier = Modifier.weight(1f)) {
                            Text("Sampai: ${exportRange.second.format(fmt)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            savePdfLauncher.launch(PdfScheduleExporter.buildExportFileName(draftExportName, exportRange.first))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Simpan PDF")
                    }
                    FilledTonalButton(
                        onClick = {
                            PdfScheduleExporter.sharePdf(
                                context, schedule, draftTemplates, exportRange.first, exportRange.second, draftExportName
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Bagikan")
                    }
                }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text("Status Iklan: ${AdMobManager.lastLoadStatus}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Jika ada masalah hubungi", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse("https://saweria.co/ujuary"))
                                intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                context.startActivity(intent)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Dukung via Saweria (saweria.co/ujuary)")
                    }
                    Text("Silakan hubungi pengembang jika menemukan kendala atau saran fitur:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    fun openContactUrl(url: String) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            .onFailure { Toast.makeText(context, "Tidak dapat membuka tautan", Toast.LENGTH_SHORT).show() }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        }
                        FilledTonalButton(onClick = { openContactUrl("https://t.me/UjuAry") }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Send, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Telegram (@UjuAry)")
                        }
                        OutlinedButton(onClick = {
                            val ok = runCatching {
                                val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:mtsl8ary@gmail.com")).apply { putExtra(Intent.EXTRA_SUBJECT, "Kendala Aplikasi Alarm Shift") }
                                context.startActivity(Intent.createChooser(i, "Kirim Email"))
                            }.isSuccess
                            if (!ok) Toast.makeText(context, "Aplikasi Email tidak ditemukan", Toast.LENGTH_SHORT).show()
                        }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Email, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Email (mtsl8ary@gmail.com)")
                        }
                        OutlinedButton(onClick = { openContactUrl("https://github.com/uju-ary") }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Code, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("GitHub (uju-ary)")
                        }
            }
        },
        confirmButton = {
            Button(onClick = {
                runCatching { previewRingtone?.stop() }
                onApplyChanges(draftTemplates, draftSettings, applyRepeatToAllSteps)
            }) {
                Text("Simpan Pengaturan")
            }
        },
        dismissButton = {
            TextButton(onClick = {
                runCatching { previewRingtone?.stop() }
                onDismiss()
            }) {
                Text("Tutup")
            }
        }
    )

    editingTemplateIdx?.let { idx ->
        val target = draftTemplates[idx]
        val startPicker = rememberTimePickerState(target.startHour, target.startMinute, true)
        val endPicker = rememberTimePickerState(target.endHour, target.endMinute, true)

        AlertDialog(
            onDismissRequest = { editingTemplateIdx = null },
            title = { Text("Ubah Jam ${target.name}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Jam Masuk (24 Jam):", fontWeight = FontWeight.SemiBold)
                    TimeInput(state = startPicker)
                    Text("Jam Pulang (24 Jam):", fontWeight = FontWeight.SemiBold)
                    TimeInput(state = endPicker)
                }
            },
            confirmButton = {
                Button(onClick = {
                    draftTemplates = draftTemplates.mapIndexed { i, t ->
                        if (i == idx) t.copy(
                            startHour = startPicker.hour,
                            startMinute = startPicker.minute,
                            endHour = endPicker.hour,
                            endMinute = endPicker.minute
                        ) else t
                    }
                    editingTemplateIdx = null
                }) { Text("Terapkan") }
            },
            dismissButton = {
                TextButton(onClick = { editingTemplateIdx = null }) { Text("Batal") }
            }
        )
    }

    if (showH1TimePicker) {
        val h1Picker = rememberTimePickerState(draftSettings.hMinusOneHour, draftSettings.hMinusOneMinute, true)
        AlertDialog(
            onDismissRequest = { showH1TimePicker = false },
            title = { Text("Jam Pengingat H-1") },
            text = { TimeInput(state = h1Picker) },
            confirmButton = {
                Button(onClick = {
                    draftSettings = draftSettings.copy(hMinusOneHour = h1Picker.hour, hMinusOneMinute = h1Picker.minute)
                    showH1TimePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showH1TimePicker = false }) { Text("Batal") } }
        )
    }

    if (showStartDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = customStartDate.toEpochDay() * 86_400_000L
        )
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        customStartDate = LocalDate.ofEpochDay(millis / 86_400_000L)
                    }
                    showStartDatePicker = false
                }) { Text("Pilih") }
            }
        ) { DatePicker(state = pickerState) }
    }

    if (showEndDatePicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = customEndDate.toEpochDay() * 86_400_000L
        )
        DatePickerDialog(
            onDismissRequest = { showEndDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { millis ->
                        customEndDate = LocalDate.ofEpochDay(millis / 86_400_000L)
                    }
                    showEndDatePicker = false
                }) { Text("Pilih") }
            }
        ) { DatePicker(state = pickerState) }
    }
}
