package com.ujuary.AlarmShiftku
import androidx.compose.ui.platform.LocalContext

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomRotationBuilderScreen(
    initialSchedule: CustomRotationSchedule,
    templates: List<ShiftTemplate>,
    defaultSettings: AppNotificationSettings,
    onSaveSchedule: (CustomRotationSchedule) -> Unit
) {
    var scheduleName by remember(initialSchedule) { mutableStateOf(initialSchedule.scheduleName) }
    var startDate by remember(initialSchedule) { mutableStateOf(initialSchedule.startDate) }
    var steps by remember(initialSchedule) { mutableStateOf(initialSchedule.steps) }
    var editingStepIndex by remember { mutableStateOf<Int?>(null) }

    val previewSchedule = remember(scheduleName, startDate, steps) {
        CustomRotationSchedule(
            id = initialSchedule.id,
            scheduleName = scheduleName,
            startDate = startDate,
            steps = steps.mapIndexed { idx, step -> step.copy(dayNumber = idx + 1) }
        )
    }

    val context = LocalContext.current
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Atur Pola Shift Siklus", fontWeight = FontWeight.Bold)
                        Text(
                            "© Uju Ary",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Button(onClick = { AdMobManager.showInterstitialThen(context) { onSaveSchedule(previewSchedule) } }, modifier = Modifier.padding(end = 12.dp)) {
                        Text("Simpan & Pakai")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = scheduleName,
                onValueChange = { scheduleName = it },
                label = { Text("Nama Jadwal (misal: 3 Kerja 2 Libur)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            Text("Pratinjau 7 Hari ke Depan:", style = MaterialTheme.typography.labelLarge)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(7) { offset ->
                    val date = LocalDate.now().plusDays(offset.toLong())
                    val step = previewSchedule.getStepForDate(date, templates)
                    val isWork = step?.type == DayType.WORK
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isWork) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        ),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = date.format(DateTimeFormatter.ofPattern("EEE, dd MMM", Locale.forLanguageTag("id"))),
                                style = MaterialTheme.typography.labelSmall
                            )
                            Text(
                                text = if (isWork) String.format(Locale.getDefault(), "%02d.%02d", step?.hour, step?.minute) else "LIBUR",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(
                    onClick = {
                        val pagi = templates.firstOrNull() ?: ShiftTemplate.defaults().first()
                        steps = steps + CycleStep(
                            dayNumber = steps.size + 1,
                            type = DayType.WORK,
                            shiftTitle = pagi.name,
                            hour = pagi.startHour,
                            minute = pagi.startMinute,
                            endHour = pagi.endHour,
                            endMinute = pagi.endMinute,
                            remindMinutesBefore = defaultSettings.defaultRemindBeforeMinutes,
                            repeatIntervalMinutes = defaultSettings.defaultRepeatIntervalMinutes,
                            repeatMaxCount = defaultSettings.defaultRepeatMaxCount,
                            stopBeforeMinutes = defaultSettings.defaultStopBeforeMinutes,
                            templateKey = pagi.key
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Work, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("+ Hari Kerja")
                }
                OutlinedButton(
                    onClick = { steps = steps + CycleStep(steps.size + 1, DayType.OFF, "Libur") },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.BeachAccess, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("+ Hari Libur")
                }
            }

            Text("Urutan Siklus (${steps.size} Hari Berulang):", style = MaterialTheme.typography.titleSmall)

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(steps) { index, rawStep ->
                    val step = rawStep.resolveWithTemplates(templates)
                    Card(
                        onClick = { if (step.type == DayType.WORK) editingStepIndex = index },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Badge { Text("Hari ${index + 1}") }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (step.type == DayType.WORK) step.shiftTitle else "Hari Libur (Alarm Nonaktif)",
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (step.type == DayType.WORK) {
                                    val jamMasuk = String.format(Locale.getDefault(), "%02d.%02d", step.hour, step.minute)
                                    val jamPulang = String.format(Locale.getDefault(), "%02d.%02d", step.endHour, step.endMinute)
                                    val besokLabel = if (step.crossesMidnight) " (besok)" else ""
                                    val occ = step.generateAlarmOccurrenceTimes(LocalDate.now())
                                    val firstRing = occ.firstOrNull()?.let {
                                        String.format(Locale.getDefault(), "%02d.%02d", it.hour, it.minute)
                                    } ?: "-"
                                    val lastRing = occ.lastOrNull()?.let {
                                        String.format(Locale.getDefault(), "%02d.%02d", it.hour, it.minute)
                                    } ?: "-"
                                    Text(
                                        text = "Shift: $jamMasuk - $jamPulang$besokLabel",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    Text(
                                        text = "Alarm: $firstRing s/d $lastRing (tiap ${step.repeatIntervalMinutes} mnt, ${occ.size}x)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (steps.size > 1) {
                                IconButton(onClick = { steps = steps.filterIndexed { i, _ -> i != index } }) {
                                    Icon(Icons.Default.Close, contentDescription = "Hapus hari")
                                }
                            }
                        }
                    }
                }
            }
        }

        editingStepIndex?.let { idx ->
            val targetStep = steps[idx].resolveWithTemplates(templates)
            var selectedTemplateKey by remember { mutableStateOf(targetStep.templateKey) }
            val timeState = rememberTimePickerState(targetStep.hour, targetStep.minute, true)
            val endTimeState = rememberTimePickerState(targetStep.endHour, targetStep.endMinute, true)
            var titleInput by remember { mutableStateOf(targetStep.shiftTitle) }
            var remindInput by remember { mutableStateOf(targetStep.remindMinutesBefore.toString()) }
            var intervalInput by remember { mutableStateOf(targetStep.repeatIntervalMinutes.toString()) }
            var maxCountInput by remember { mutableStateOf(targetStep.repeatMaxCount.toString()) }
            var stopBeforeInput by remember { mutableStateOf(targetStep.stopBeforeMinutes.toString()) }

            AlertDialog(
                onDismissRequest = { editingStepIndex = null },
                title = { Text("Atur Shift & Alarm Hari ke-${idx + 1}") },
                text = {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 460.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Pilih Template Cepat:", style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            templates.forEach { tpl ->
                                FilterChip(
                                    selected = selectedTemplateKey == tpl.key,
                                    onClick = {
                                        selectedTemplateKey = tpl.key
                                        titleInput = tpl.name
                                        timeState.hour = tpl.startHour
                                        timeState.minute = tpl.startMinute
                                        endTimeState.hour = tpl.endHour
                                        endTimeState.minute = tpl.endMinute
                                    },
                                    label = { Text(tpl.name.removePrefix("Shift ")) }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = {
                                titleInput = it
                                selectedTemplateKey = "CUSTOM"
                            },
                            label = { Text("Label Shift") },
                            singleLine = true
                        )
                        Text("Jam Masuk:", style = MaterialTheme.typography.labelSmall)
                        TimeInput(state = timeState)
                        Text("Jam Pulang:", style = MaterialTheme.typography.labelSmall)
                        TimeInput(state = endTimeState)

                        HorizontalDivider()
                        Text("Pengaturan Alarm Berulang (Sebelum Masuk):", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = remindInput,
                                onValueChange = { remindInput = it.filter { c -> c.isDigit() } },
                                label = { Text("Mulai (mnt sblm)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = stopBeforeInput,
                                onValueChange = { stopBeforeInput = it.filter { c -> c.isDigit() } },
                                label = { Text("Batas (mnt sblm)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = intervalInput,
                                onValueChange = { intervalInput = it.filter { c -> c.isDigit() } },
                                label = { Text("Setiap (menit)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = maxCountInput,
                                onValueChange = { maxCountInput = it.filter { c -> c.isDigit() } },
                                label = { Text("Maks ulang (x)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        steps = steps.mapIndexed { i, s ->
                            if (i == idx) s.copy(
                                shiftTitle = titleInput.ifBlank { "Shift Kerja" },
                                hour = timeState.hour,
                                minute = timeState.minute,
                                endHour = endTimeState.hour,
                                endMinute = endTimeState.minute,
                                remindMinutesBefore = (remindInput.toIntOrNull() ?: 120).coerceIn(1, 360),
                                repeatIntervalMinutes = (intervalInput.toIntOrNull() ?: 10).coerceIn(1, 120),
                                repeatMaxCount = (maxCountInput.toIntOrNull() ?: 9).coerceIn(1, 50),
                                stopBeforeMinutes = (stopBeforeInput.toIntOrNull() ?: 40).coerceIn(0, 300),
                                templateKey = selectedTemplateKey
                            ) else s
                        }
                        editingStepIndex = null
                    }) { Text("Terapkan") }
                },
                dismissButton = { TextButton(onClick = { editingStepIndex = null }) { Text("Batal") } }
            )
        }
    }
}
