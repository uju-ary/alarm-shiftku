package com.ujuary.AlarmShiftku

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val idLocale = Locale.forLanguageTag("id")

private val colorPaletteOptions = listOf(
    "Biru (Shift I/Pagi)" to 0xFF1565C0,
    "Oranye (Shift II/Siang)" to 0xFFEF6C00,
    "Ungu (Shift III/Malam)" to 0xFF4527A0,
    "Hijau (Middle Shift)" to 0xFF2E7D32,
    "Toska (Non-Shift)" to 0xFF00838F,
    "Pink Tua (Long Shift)" to 0xFFAD1457,
    "Abu-abu (OFF/Libur)" to 0xFF546E7A
)

/**
 * 1. DIALOG IMPORT PDF + PENCARIAN NAMA KARYAWAN SEMENTARA (TANPA DISIMPAN PERMANEN)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportPdfEmployeeDialog(
    sessionEmployeeName: String,
    onSessionEmployeeNameChange: (String) -> Unit,
    codeRules: List<ShiftCodeRule>,
    existingRecords: Map<String, MonthlyScheduleRecord>,
    onDismiss: () -> Unit,
    onScheduleImported: (MonthlyScheduleRecord) -> Unit,
    onOpenCodeSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var selectedFileName by remember { mutableStateOf("") }
    var targetYear by remember { mutableIntStateOf(LocalDate.now().year) }
    var targetMonth by remember { mutableIntStateOf(LocalDate.now().monthValue) }
    var isScanning by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var batchResult by remember { mutableStateOf<PdfSearchBatchResult?>(null) }
    var pendingOverwriteRecord by remember { mutableStateOf<MonthlyScheduleRecord?>(null) }

    val pickPdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let {
            selectedUri = it
            selectedFileName = PdfScheduleParser.getFileName(context, it)
            batchResult = null
            statusMessage = "File dipilih: $selectedFileName. Ketik nama karyawan lalu tekan CARI JADWAL."
        }
    }

    fun finalizeCandidateSelection(res: PdfSearchBatchResult, candidate: PdfCandidateRow) {
        val newRecord = PdfScheduleParser.buildMonthlyScheduleRecord(
            fileName = res.fileName,
            year = targetYear,
            month = targetMonth,
            candidate = candidate,
            codeRules = codeRules
        )
        if (existingRecords.containsKey(newRecord.periodKey)) {
            pendingOverwriteRecord = newRecord
        } else {
            onScheduleImported(newRecord)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Import PDF & Cari Jadwal", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 500.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Langkah 1: Pilih PDF
                FilledTonalButton(
                    onClick = { pickPdfLauncher.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (selectedFileName.isBlank()) "1. Pilih File PDF Jadwal" else "Ganti PDF: $selectedFileName", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }

                // Langkah 2: Input Nama Karyawan (Sementara, tidak disimpan permanen)
                OutlinedTextField(
                    value = sessionEmployeeName,
                    onValueChange = { onSessionEmployeeNameChange(it) },
                    label = { Text("2. Nama Karyawan (contoh: TEGUH)") },
                    placeholder = { Text("Ketik nama sesuai PDF...") },
                    trailingIcon = {
                        if (sessionEmployeeName.isNotEmpty()) {
                            IconButton(onClick = {
                                onSessionEmployeeNameChange("")
                                batchResult = null
                                statusMessage = "Nama pencarian direset."
                            }) {
                                Icon(Icons.Default.Clear, contentDescription = "Reset nama")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Catatan privasi: Nama karyawan hanya dipakai mencari baris di PDF dan tidak disimpan permanen.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                // Pilihan Periode Bulan & Tahun (otomatis terdeteksi dari PDF, bisa disesuaikan)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val ym = YearMonth.of(targetYear, targetMonth).minusMonths(1)
                            targetYear = ym.year
                            targetMonth = ym.monthValue
                        },
                        modifier = Modifier.weight(0.25f)
                    ) { Text("<") }

                    Text(
                        YearMonth.of(targetYear, targetMonth)
                            .format(DateTimeFormatter.ofPattern("MMMM yyyy", idLocale))
                            .replaceFirstChar { it.uppercase() },
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(0.5f)
                    )

                    OutlinedButton(
                        onClick = {
                            val ym = YearMonth.of(targetYear, targetMonth).plusMonths(1)
                            targetYear = ym.year
                            targetMonth = ym.monthValue
                        },
                        modifier = Modifier.weight(0.25f)
                    ) { Text(">") }
                }

                // Tombol CARI JADWAL
                Button(
                    onClick = {
                        val uri = selectedUri
                        if (uri == null) {
                            statusMessage = "Silakan pilih file PDF terlebih dahulu."
                            return@Button
                        }
                        if (sessionEmployeeName.isBlank()) {
                            statusMessage = "Silakan ketik nama karyawan yang ingin dicari."
                            return@Button
                        }
                        isScanning = true
                        statusMessage = "Membaca seluruh halaman PDF & mencari '${sessionEmployeeName.trim()}'..."
                        scope.launch {
                            val res = withContext(Dispatchers.IO) {
                                PdfScheduleParser.searchEmployeeInPdf(
                                    context = context,
                                    uri = uri,
                                    employeeQuery = sessionEmployeeName,
                                    fallbackYear = targetYear,
                                    fallbackMonth = targetMonth
                                )
                            }
                            isScanning = false
                            targetYear = res.detectedYear
                            targetMonth = res.detectedMonth
                            batchResult = res

                            when {
                                res.candidates.isEmpty() -> {
                                    statusMessage = "Nama '${sessionEmployeeName.trim()}' tidak ditemukan di ${res.totalPagesScanned} halaman PDF${if (res.usedOcr) " (Mode OCR)" else ""}. Periksa ejaan nama."
                                }
                                res.candidates.size == 1 -> {
                                    statusMessage = "Ditemukan 1 baris jadwal untuk '${sessionEmployeeName.trim()}'."
                                    finalizeCandidateSelection(res, res.candidates.first())
                                }
                                else -> {
                                    statusMessage = "Ditemukan ${res.candidates.size} baris dengan nama '${sessionEmployeeName.trim()}'. Pilih baris yang sesuai di bawah:"
                                }
                            }
                        }
                    },
                    enabled = !isScanning,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isScanning) "Memindai PDF..." else "CARI JADWAL")
                }

                if (isScanning) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                statusMessage?.let { msg ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                // Jika ditemukan lebih dari 1 nama yang sama, tampilkan pilihan baris
                val res = batchResult
                if (res != null && res.candidates.size > 1) {
                    Text("Pilih Baris Karyawan yang Benar:", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    res.candidates.forEachIndexed { idx, cand ->
                        Card(
                            onClick = { finalizeCandidateSelection(res, cand) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    "Opsi ${idx + 1}: ${cand.matchedNameLine}",
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Halaman ${cand.pageNumber} • ${cand.sectionContext} • Terbaca ${cand.dayCodes.size} tanggal",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                val sample = (1..minOf(7, cand.dayCodes.size)).joinToString(" ") { d ->
                                    "$d:${cand.dayCodes[d] ?: "-"}"
                                }
                                Text("Contoh tgl 1-7: $sample", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onOpenCodeSettings,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pengaturan Kode Shift (I, II, MS2, LS1, dll)")
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )

    // Konfirmasi jika periode bulan & tahun sudah memiliki jadwal tersimpan
    pendingOverwriteRecord?.let { incoming ->
        val periodTitle = incoming.yearMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy", idLocale))
        AlertDialog(
            onDismissRequest = { pendingOverwriteRecord = null },
            title = { Text("Timpa Jadwal Tersimpan?") },
            text = {
                Text("Jadwal untuk periode $periodTitle sudah tersimpan sebelumnya. Apakah Anda yakin ingin menggantinya dengan hasil impor PDF baru ini?")
            },
            confirmButton = {
                Button(onClick = {
                    pendingOverwriteRecord = null
                    onScheduleImported(incoming)
                }) {
                    Text("Ya, Ganti Jadwal")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingOverwriteRecord = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

/**
 * 2. MENU CEK JADWAL (KALENDER BULANAN + DAFTAR HARIAN + EDIT JADWAL + AKTIFKAN ALARM)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckAndEditMonthlyScheduleScreen(
    sessionEmployeeName: String,
    allRecords: Map<String, MonthlyScheduleRecord>,
    selectedPeriodKey: String,
    activeAlarmPeriodKey: String?,
    isUsingMonthlyAlarm: Boolean,
    codeRules: List<ShiftCodeRule>,
    onSelectPeriod: (String) -> Unit,
    onOpenImportPdf: () -> Unit,
    onOpenCodeSettings: () -> Unit,
    onSaveEditedRecord: (MonthlyScheduleRecord) -> Unit,
    onActivateScheduleForAlarm: (MonthlyScheduleRecord) -> Unit
) {
    val context = LocalContext.current
    val currentRecord = allRecords[selectedPeriodKey]

    var isCalendarView by remember { mutableStateOf(true) }
    var isEditMode by remember { mutableStateOf(false) }
    var draftEntries by remember(currentRecord) {
        mutableStateOf(currentRecord?.currentEntries ?: emptyList())
    }
    var editingDateEntry by remember { mutableStateOf<DailyShiftEntry?>(null) }
    var showResetConfirm by remember { mutableStateOf(false) }

    // Sinkronkan ulang jika user baru mengubah Pengaturan Kode Shift
    LaunchedEffect(codeRules, currentRecord) {
        if (currentRecord != null && !isEditMode) {
            draftEntries = currentRecord.currentEntries
        }
    }

    val currentYm = remember(selectedPeriodKey) {
        runCatching { YearMonth.parse(selectedPeriodKey) }.getOrDefault(YearMonth.now())
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header Navigasi Bulan & Tombol Aksi
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = {
                        val prev = currentYm.minusMonths(1)
                        onSelectPeriod(String.format(Locale.US, "%04d-%02d", prev.year, prev.monthValue))
                        isEditMode = false
                    }) {
                        Icon(Icons.Default.ChevronLeft, contentDescription = "Bulan sebelumnya")
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = currentYm.format(DateTimeFormatter.ofPattern("MMMM yyyy", idLocale))
                                .replaceFirstChar { it.uppercase() },
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium
                        )
                        val empLabel = if (sessionEmployeeName.isNotBlank()) {
                            "Karyawan (sesi): ${sessionEmployeeName.uppercase()}"
                        } else {
                            "Karyawan (sesi): Belum diisi"
                        }
                        Text(empLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }

                    IconButton(onClick = {
                        val next = currentYm.plusMonths(1)
                        onSelectPeriod(String.format(Locale.US, "%04d-%02d", next.year, next.monthValue))
                        isEditMode = false
                    }) {
                        Icon(Icons.Default.ChevronRight, contentDescription = "Bulan berikutnya")
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalButton(onClick = onOpenImportPdf, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import PDF", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(onClick = onOpenCodeSettings, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kode Shift", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        if (currentRecord == null) {
            // Belum ada jadwal PDF untuk bulan terpilih
            Card(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Default.EventBusy, contentDescription = null, modifier = Modifier.size(40.dp))
                    Text(
                        "Belum ada jadwal PDF untuk ${currentYm.format(DateTimeFormatter.ofPattern("MMMM yyyy", idLocale))}",
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        "Tekan tombol Import PDF untuk memilih file jadwal bulanan dan mencari nama karyawan.",
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = onOpenImportPdf) {
                        Text("Import PDF Sekarang")
                    }
                }
            }
            return@Column
        }

        // Validasi sebelum jadwal bisa dipakai untuk alarm
        val unknownCodes = draftEntries.filter { it.isUnknownCode }.map { it.shiftCode }.distinct()
        val isDateCountValid = draftEntries.size == currentYm.lengthOfMonth()
        val isReadyForAlarm = unknownCodes.isEmpty() && isDateCountValid

        if (!isReadyForAlarm) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Peringatan Validasi Jadwal:",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.labelLarge
                    )
                    if (!isDateCountValid) {
                        Text(
                            "• Jumlah tanggal terbaca (${draftEntries.size}) tidak sesuai jumlah hari bulan (${currentYm.lengthOfMonth()}).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    if (unknownCodes.isNotEmpty()) {
                        Text(
                            "• Kode shift belum dikenal: ${unknownCodes.joinToString(", ")}. Atur di 'Kode Shift' atau edit tanggal terkait.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        // Baris Kontrol Tampilan (Kalender vs Daftar) + Tombol Edit / Aktifkan Jadwal
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = isCalendarView,
                    onClick = { isCalendarView = true },
                    label = { Text("Kalender") },
                    leadingIcon = { Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
                FilterChip(
                    selected = !isCalendarView,
                    onClick = { isCalendarView = false },
                    label = { Text("Daftar Harian") },
                    leadingIcon = { Icon(Icons.Default.ViewList, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }

            if (!isEditMode) {
                FilledTonalButton(onClick = {
                    draftEntries = currentRecord.currentEntries
                    isEditMode = true
                }) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit Jadwal")
                }
            }
        }

        // Baris Tombol Mode Edit (SIMPAN PERUBAHAN, BATAL, KEMBALIKAN PDF AWAL)
        if (isEditMode) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "Mode Edit Aktif: Ketuk tanggal mana saja untuk mengubah kode shift, jam masuk/pulang, atau status OFF.",
                        style = MaterialTheme.typography.labelSmall
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Button(
                            onClick = {
                                val updatedRecord = currentRecord.copy(
                                    currentEntries = draftEntries,
                                    updatedAtMillis = System.currentTimeMillis()
                                )
                                isEditMode = false
                                onSaveEditedRecord(updatedRecord)
                                Toast.makeText(context, "Perubahan jadwal tersimpan!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("SIMPAN PERUBAHAN", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = {
                                draftEntries = currentRecord.currentEntries
                                isEditMode = false
                            },
                            modifier = Modifier.weight(0.65f)
                        ) {
                            Text("BATAL", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    TextButton(
                        onClick = { showResetConfirm = true },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Kembalikan ke Hasil Impor PDF Awal", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        } else {
            // Tombol Konfirmasi & Aktifkan Jadwal ke Sistem Alarm
            val isThisPeriodActive = isUsingMonthlyAlarm && activeAlarmPeriodKey == currentRecord.periodKey && currentRecord.isConfirmedForAlarm
            Button(
                onClick = {
                    val confirmed = currentRecord.copy(
                        currentEntries = draftEntries,
                        isConfirmedForAlarm = true,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    AdMobManager.showInterstitialThen(context) {
                        onActivateScheduleForAlarm(confirmed)
                        Toast.makeText(context, "Jadwal dikonfirmasi & alarm otomatis diset!", Toast.LENGTH_SHORT).show()
                    }
                },
                enabled = isReadyForAlarm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isThisPeriodActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    if (isThisPeriodActive) Icons.Default.CheckCircle else Icons.Default.AlarmOn,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    if (isThisPeriodActive) "JADWAL AKTIF DI ALARM (PERBARUI)"
                    else "AKTIFKAN JADWAL KE ALARM"
                )
            }
        }

        // Konten Utama: Kalender Bulanan atau Daftar Jadwal Harian
        if (isCalendarView) {
            MonthlyCalendarGrid(
                yearMonth = currentYm,
                entries = draftEntries,
                onEntryClick = { entry ->
                    editingDateEntry = entry
                }
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(draftEntries, key = { it.date.toString() }) { entry ->
                    DailyShiftRowCard(
                        entry = entry,
                        onClick = { editingDateEntry = entry }
                    )
                }
            }
        }
    }

    // Dialog Edit Tanggal Tertentu
    editingDateEntry?.let { target ->
        EditSingleDateDialog(
            entry = target,
            codeRules = codeRules,
            onDismiss = { editingDateEntry = null },
            onApply = { updatedEntry ->
                draftEntries = draftEntries.map {
                    if (it.date == updatedEntry.date) updatedEntry else it
                }
                if (!isEditMode) {
                    // Jika user mengetuk langsung dari mode cek jadwal, langsung simpan perubahan
                    val savedRec = currentRecord!!.copy(
                        currentEntries = draftEntries,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    onSaveEditedRecord(savedRec)
                    Toast.makeText(context, "Tanggal ${updatedEntry.date.dayOfMonth} diperbarui", Toast.LENGTH_SHORT).show()
                }
                editingDateEntry = null
            }
        )
    }

    // Konfirmasi Reset ke Hasil Impor PDF Awal
    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("Kembalikan ke PDF Awal?") },
            text = { Text("Semua perubahan edit pada bulan ini akan dikembalikan ke data asli hasil impor PDF.") },
            confirmButton = {
                Button(onClick = {
                    draftEntries = currentRecord!!.originalEntries
                    val restored = currentRecord!!.copy(
                        currentEntries = currentRecord!!.originalEntries,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    onSaveEditedRecord(restored)
                    isEditMode = false
                    showResetConfirm = false
                    Toast.makeText(context, "Jadwal dikembalikan ke hasil PDF awal", Toast.LENGTH_SHORT).show()
                }) { Text("Ya, Kembalikan") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun MonthlyCalendarGrid(
    yearMonth: YearMonth,
    entries: List<DailyShiftEntry>,
    onEntryClick: (DailyShiftEntry) -> Unit
) {
    val firstDayOfWeek = yearMonth.atDay(1).dayOfWeek.value // 1=Senin .. 7=Minggu
    val leadingBlanks = firstDayOfWeek - 1
    val entryMap = entries.associateBy { it.date.dayOfMonth }
    val dayHeaders = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            dayHeaders.forEach { d ->
                Text(
                    text = d,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        val totalCells = leadingBlanks + yearMonth.lengthOfMonth()
        val rowsCount = (totalCells + 6) / 7

        for (r in 0 until rowsCount) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (c in 0 until 7) {
                    val cellIndex = r * 7 + c
                    val dayNum = cellIndex - leadingBlanks + 1
                    val entry = if (dayNum in 1..yearMonth.lengthOfMonth()) entryMap[dayNum] else null

                    if (entry == null) {
                        Box(modifier = Modifier.weight(1f).height(62.dp))
                    } else {
                        val bgColor = Color(entry.colorHex).copy(alpha = if (entry.isOff) 0.16f else 0.22f)
                        val borderColor = if (entry.isUnknownCode) Color.Red else Color(entry.colorHex)
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .height(62.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bgColor)
                                .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                                .clickable { onEntryClick(entry) }
                                .padding(3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = dayNum.toString(),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = entry.shiftCode,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = borderColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (entry.isOff) "LIBUR" else String.format(Locale.getDefault(), "%02d.%02d", entry.startHour, entry.startMinute),
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyShiftRowCard(
    entry: DailyShiftEntry,
    onClick: () -> Unit
) {
    val badgeColor = Color(entry.colorHex)
    val dayName = entry.date.format(DateTimeFormatter.ofPattern("EEEE", idLocale))
        .replaceFirstChar { it.uppercase() }
    val dateStr = entry.date.format(DateTimeFormatter.ofPattern("dd MMM yyyy", idLocale))

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(badgeColor),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = entry.shiftCode,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("$dayName, $dateStr", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    if (entry.isUnknownCode) {
                        Text(
                            "Kode belum dikenal! Ketuk untuk atur jam kerja.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall
                        )
                    } else if (entry.isOff) {
                        Text("Status: OFF / LIBUR (Alarm masuk nonaktif)", style = MaterialTheme.typography.bodySmall)
                    } else {
                        val jamIn = String.format(Locale.getDefault(), "%02d.%02d", entry.startHour, entry.startMinute)
                        val jamOut = String.format(Locale.getDefault(), "%02d.%02d", entry.endHour, entry.endMinute)
                        val nextDay = if (entry.crossesMidnight) " (besok)" else ""
                        Text("Masuk: $jamIn  •  Pulang: $jamOut$nextDay", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Icon(Icons.Default.Edit, contentDescription = "Edit tanggal", tint = MaterialTheme.colorScheme.primary)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditSingleDateDialog(
    entry: DailyShiftEntry,
    codeRules: List<ShiftCodeRule>,
    onDismiss: () -> Unit,
    onApply: (DailyShiftEntry) -> Unit
) {
    var codeInput by remember { mutableStateOf(entry.shiftCode) }
    var isOff by remember { mutableStateOf(entry.isOff) }
    var selectedColor by remember { mutableLongStateOf(entry.colorHex) }
    val startPicker = rememberTimePickerState(entry.startHour, entry.startMinute, true)
    val endPicker = rememberTimePickerState(entry.endHour, entry.endMinute, true)

    val dateTitle = entry.date.format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", idLocale))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Jadwal: $dateTitle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Pilih Cepat dari Kode Shift:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    codeRules.take(6).forEach { rule ->
                        FilterChip(
                            selected = codeInput.equals(rule.normalizedCode, ignoreCase = true),
                            onClick = {
                                codeInput = rule.normalizedCode
                                isOff = rule.isOff
                                selectedColor = rule.colorHex
                                if (!rule.isOff) {
                                    startPicker.hour = rule.startHour
                                    startPicker.minute = rule.startMinute
                                    endPicker.hour = rule.endHour
                                    endPicker.minute = rule.endMinute
                                }
                            },
                            label = { Text(rule.normalizedCode) }
                        )
                    }
                }

                OutlinedTextField(
                    value = codeInput,
                    onValueChange = { raw ->
                        val up = raw.uppercase(Locale.ROOT)
                        codeInput = up
                        val matched = codeRules.find { it.normalizedCode == up.trim() }
                        if (matched != null) {
                            isOff = matched.isOff
                            selectedColor = matched.colorHex
                            if (!matched.isOff) {
                                startPicker.hour = matched.startHour
                                startPicker.minute = matched.startMinute
                                endPicker.hour = matched.endHour
                                endPicker.minute = matched.endMinute
                            }
                        }
                    },
                    label = { Text("Kode Shift (misal: I, II, III, OFF, MS2, LS1)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Status OFF / LIBUR", fontWeight = FontWeight.SemiBold)
                    Switch(
                        checked = isOff,
                        onCheckedChange = { off ->
                            isOff = off
                            if (off && codeInput == "?") codeInput = "OFF"
                        }
                    )
                }

                if (!isOff) {
                    Text("Jam Masuk (24 Jam):", style = MaterialTheme.typography.labelSmall)
                    TimeInput(state = startPicker)
                    Text("Jam Pulang (24 Jam):", style = MaterialTheme.typography.labelSmall)
                    TimeInput(state = endPicker)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val finalCode = codeInput.trim().uppercase(Locale.ROOT).ifBlank { if (isOff) "OFF" else "I" }
                onApply(
                    entry.copy(
                        shiftCode = finalCode,
                        isOff = isOff,
                        startHour = if (isOff) 0 else startPicker.hour,
                        startMinute = if (isOff) 0 else startPicker.minute,
                        endHour = if (isOff) 0 else endPicker.hour,
                        endMinute = if (isOff) 0 else endPicker.minute,
                        isUnknownCode = false,
                        colorHex = if (isOff) 0xFF546E7A else selectedColor
                    )
                )
            }) { Text("Terapkan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

/**
 * 3. MENU PENGATURAN KODE SHIFT DINAMIS
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShiftCodeRulesDialog(
    rules: List<ShiftCodeRule>,
    onDismiss: () -> Unit,
    onSaveRules: (List<ShiftCodeRule>) -> Unit
) {
    var draftRules by remember { mutableStateOf(rules) }
    var editingRule by remember { mutableStateOf<ShiftCodeRule?>(null) }
    var isAddingNew by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pengaturan Kode Shift Dinamis", fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Pemetaan kode eksplisit (Romawi I, II, III, Angka 1, 2, 3, MS2..MS11, LS1..LS21, OFF). Kode belum dikenal tidak akan ditebak otomatis.",
                    style = MaterialTheme.typography.bodySmall
                )

                Button(
                    onClick = {
                        isAddingNew = true
                        editingRule = ShiftCodeRule("", "Shift Baru", false, 6, 0, 14, 0, 0xFF1565C0)
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Tambah Kode Shift Baru")
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(draftRules, key = { it.normalizedCode }) { rule ->
                        Card(
                            onClick = {
                                isAddingNew = false
                                editingRule = rule
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(Color(rule.colorHex))
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text("${rule.normalizedCode} — ${rule.label}", fontWeight = FontWeight.Bold)
                                        val timeDesc = if (rule.isOff) {
                                            "Status: OFF / LIBUR"
                                        } else {
                                            val s = String.format(Locale.getDefault(), "%02d.%02d", rule.startHour, rule.startMinute)
                                            val e = String.format(Locale.getDefault(), "%02d.%02d", rule.endHour, rule.endMinute)
                                            "Jam: $s - $e${if (rule.crossesMidnight) " (besok)" else ""}"
                                        }
                                        Text(timeDesc, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                IconButton(onClick = {
                                    draftRules = draftRules.filterNot { it.normalizedCode == rule.normalizedCode }
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Hapus kode")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSaveRules(draftRules) }) {
                Text("Simpan Kode Shift")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )

    editingRule?.let { target ->
        var codeText by remember { mutableStateOf(target.normalizedCode) }
        var labelText by remember { mutableStateOf(target.label) }
        var isOff by remember { mutableStateOf(target.isOff) }
        var colorHex by remember { mutableLongStateOf(target.colorHex) }
        val startPicker = rememberTimePickerState(target.startHour, target.startMinute, true)
        val endPicker = rememberTimePickerState(target.endHour, target.endMinute, true)

        AlertDialog(
            onDismissRequest = { editingRule = null },
            title = { Text(if (isAddingNew) "Tambah Kode Shift" else "Ubah Kode ${target.normalizedCode}") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 430.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = codeText,
                        onValueChange = { codeText = it.uppercase(Locale.ROOT) },
                        label = { Text("Kode (misal: 1, I, MS2, LS20)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = labelText,
                        onValueChange = { labelText = it },
                        label = { Text("Keterangan Shift") },
                        singleLine = true
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Status OFF / LIBUR")
                        Switch(checked = isOff, onCheckedChange = { isOff = it })
                    }
                    if (!isOff) {
                        Text("Jam Masuk:", style = MaterialTheme.typography.labelSmall)
                        TimeInput(state = startPicker)
                        Text("Jam Pulang:", style = MaterialTheme.typography.labelSmall)
                        TimeInput(state = endPicker)
                    }
                    Text("Warna Penanda:", style = MaterialTheme.typography.labelSmall)
                    colorPaletteOptions.forEach { (cName, hex) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { colorHex = hex }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = colorHex == hex, onClick = { colorHex = hex })
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(cName, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val cleanCode = codeText.trim().uppercase(Locale.ROOT)
                    if (cleanCode.isNotEmpty()) {
                        val newRule = ShiftCodeRule(
                            code = cleanCode,
                            label = labelText.ifBlank { "Shift $cleanCode" },
                            isOff = isOff,
                            startHour = if (isOff) 0 else startPicker.hour,
                            startMinute = if (isOff) 0 else startPicker.minute,
                            endHour = if (isOff) 0 else endPicker.hour,
                            endMinute = if (isOff) 0 else endPicker.minute,
                            colorHex = colorHex
                        )
                        draftRules = if (isAddingNew) {
                            draftRules.filterNot { it.normalizedCode == cleanCode } + newRule
                        } else {
                            draftRules.map {
                                if (it.normalizedCode == target.normalizedCode) newRule else it
                            }
                        }
                    }
                    editingRule = null
                }) { Text("Simpan") }
            },
            dismissButton = {
                TextButton(onClick = { editingRule = null }) { Text("Batal") }
            }
        )
    }
}
