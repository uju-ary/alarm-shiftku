package com.example.workalarm

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.abs

data class PdfCandidateRow(
    val id: String,
    val pageNumber: Int,
    val matchedNameLine: String,
    val sectionContext: String,
    val dayCodes: Map<Int, String>,
    val isFromOcr: Boolean
)

data class PdfSearchBatchResult(
    val fileName: String,
    val detectedYear: Int,
    val detectedMonth: Int,
    val totalPagesScanned: Int,
    val usedOcr: Boolean,
    val candidates: List<PdfCandidateRow>
)

object PdfScheduleParser {

    private val monthMap = mapOf(
        "JANUARI" to 1, "JAN" to 1,
        "FEBRUARI" to 2, "FEB" to 2,
        "MARET" to 3, "MAR" to 3,
        "APRIL" to 4, "APR" to 4,
        "MEI" to 5, "MAY" to 5,
        "JUNI" to 6, "JUN" to 6,
        "JULI" to 7, "JUL" to 7,
        "AGUSTUS" to 8, "AGU" to 8, "AGT" to 8, "AUG" to 8,
        "SEPTEMBER" to 9, "SEP" to 9,
        "OKTOBER" to 10, "OKT" to 10, "OCT" to 10,
        "NOVEMBER" to 11, "NOV" to 11,
        "DESEMBER" to 12, "DES" to 12, "DEC" to 12
    )

    private data class WordToken(
        val text: String,
        val x: Float,
        val y: Float,
        val width: Float
    ) {
        val centerX: Float get() = x + (width / 2f)
    }

    private data class TableRowCluster(
        val y: Float,
        val tokens: List<WordToken>
    ) {
        val fullText: String
            get() = tokens.sortedBy { it.x }.joinToString(" ") { it.text }
    }

    fun getFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx) ?: "Jadwal_Shift.pdf"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Jadwal_Shift.pdf"
    }

    /**
     * Membaca seluruh halaman PDF (teks terstruktur + fallback OCR ML Kit jika PDF hasil scan/gambar),
     * mencari nama karyawan tanpa bergantung pada jabatan/bagian, lalu mengekstrak kode shift tanggal 1..akhir bulan.
     */
    fun searchEmployeeInPdf(
        context: Context,
        uri: Uri,
        employeeQuery: String,
        fallbackYear: Int = LocalDate.now().year,
        fallbackMonth: Int = LocalDate.now().monthValue
    ): PdfSearchBatchResult {
        val cleanQuery = employeeQuery.trim().uppercase(Locale.ROOT)
        val fileName = getFileName(context, uri)
        if (cleanQuery.isBlank()) {
            return PdfSearchBatchResult(fileName, fallbackYear, fallbackMonth, 0, false, emptyList())
        }

        PDFBoxResourceLoader.init(context.applicationContext)
        val pageTokensList = mutableListOf<List<WordToken>>()
        val allTextBuilder = StringBuilder()

        context.contentResolver.openInputStream(uri)?.use { inputStream ->
            PDDocument.load(inputStream).use { doc ->
                val pageCount = doc.numberOfPages
                for (p in 1..pageCount) {
                    val tokens = extractPositionedTokensFromPage(doc, p)
                    pageTokensList.add(tokens)
                    val stripper = PDFTextStripper().apply {
                        startPage = p
                        endPage = p
                    }
                    allTextBuilder.appendLine(stripper.getText(doc))
                }
            }
        }

        var usedOcr = false
        val totalExtractedWords = pageTokensList.sumOf { it.size }
        if (totalExtractedWords < 15) {
            // PDF hasil scan / gambar -> jalankan OCR ML Kit pada setiap halaman
            usedOcr = true
            pageTokensList.clear()
            allTextBuilder.clear()
            val ocrPages = extractTokensViaOcr(context, uri)
            pageTokensList.addAll(ocrPages)
            ocrPages.forEach { tokens ->
                allTextBuilder.appendLine(tokens.joinToString(" ") { it.text })
            }
        }

        val (detectedYear, detectedMonth) = detectPeriod(
            "$fileName\n${allTextBuilder}",
            fallbackYear,
            fallbackMonth
        )
        val daysInMonth = YearMonth.of(detectedYear, detectedMonth).lengthOfMonth()

        val candidates = mutableListOf<PdfCandidateRow>()
        pageTokensList.forEachIndexed { pageIdx, tokens ->
            val pageNum = pageIdx + 1
            val rows = clusterTokensIntoRows(tokens, toleranceY = if (usedOcr) 16f else 7.5f)
            candidates.addAll(
                findMatchingRowsInPage(
                    pageNum = pageNum,
                    rows = rows,
                    queryUpper = cleanQuery,
                    daysInMonth = daysInMonth,
                    isFromOcr = usedOcr
                )
            )
        }

        return PdfSearchBatchResult(
            fileName = fileName,
            detectedYear = detectedYear,
            detectedMonth = detectedMonth,
            totalPagesScanned = pageTokensList.size,
            usedOcr = usedOcr,
            candidates = candidates
        )
    }

    private fun extractPositionedTokensFromPage(doc: PDDocument, pageNumber: Int): List<WordToken> {
        val words = mutableListOf<WordToken>()
        val stripper = object : PDFTextStripper() {
            override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
                if (text.isNullOrBlank() || textPositions.isNullOrEmpty()) return
                var sb = StringBuilder()
                var startX = 0f
                var endX = 0f
                var avgY = 0f

                fun flushWord() {
                    val w = sb.toString().trim()
                    if (w.isNotEmpty()) {
                        words.add(
                            WordToken(
                                text = w,
                                x = startX,
                                y = avgY,
                                width = (endX - startX).coerceAtLeast(4f)
                            )
                        )
                    }
                    sb = StringBuilder()
                }

                for (pos in textPositions) {
                    val ch = pos.unicode ?: ""
                    if (ch.isBlank()) {
                        flushWord()
                    } else {
                        if (sb.isEmpty()) {
                            startX = pos.xDirAdj
                            avgY = pos.yDirAdj
                        }
                        sb.append(ch)
                        endX = pos.xDirAdj + pos.widthDirAdj
                    }
                }
                flushWord()
            }
        }
        stripper.startPage = pageNumber
        stripper.endPage = pageNumber
        stripper.getText(doc)
        return words
    }

    private fun extractTokensViaOcr(context: Context, uri: Uri): List<List<WordToken>> {
        val resultPages = mutableListOf<List<WordToken>>()
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    for (i in 0 until renderer.pageCount) {
                        renderer.openPage(i).use { page ->
                            val scale = 2
                            val bmp = Bitmap.createBitmap(
                                page.width * scale,
                                page.height * scale,
                                Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                            val image = InputImage.fromBitmap(bmp, 0)
                            val visionText = Tasks.await(recognizer.process(image))
                            val pageTokens = mutableListOf<WordToken>()
                            for (block in visionText.textBlocks) {
                                for (line in block.lines) {
                                    for (el in line.elements) {
                                        val box = el.boundingBox ?: continue
                                        pageTokens.add(
                                            WordToken(
                                                text = el.text,
                                                x = box.left.toFloat(),
                                                y = box.centerY().toFloat(),
                                                width = box.width().toFloat().coerceAtLeast(4f)
                                            )
                                        )
                                    }
                                }
                            }
                            resultPages.add(pageTokens)
                            bmp.recycle()
                        }
                    }
                }
            }
        } catch (_: Exception) {
        } finally {
            runCatching { recognizer.close() }
        }
        return resultPages
    }

    private fun clusterTokensIntoRows(tokens: List<WordToken>, toleranceY: Float): List<TableRowCluster> {
        if (tokens.isEmpty()) return emptyList()
        val sorted = tokens.sortedWith(compareBy({ it.y }, { it.x }))
        val clusters = mutableListOf<MutableList<WordToken>>()
        val clusterYs = mutableListOf<Float>()

        for (tok in sorted) {
            var matchedIdx = -1
            var bestDist = Float.MAX_VALUE
            for (i in clusterYs.indices) {
                val dist = abs(tok.y - clusterYs[i])
                if (dist <= toleranceY && dist < bestDist) {
                    bestDist = dist
                    matchedIdx = i
                }
            }
            if (matchedIdx >= 0) {
                clusters[matchedIdx].add(tok)
                clusterYs[matchedIdx] = clusters[matchedIdx].map { it.y }.average().toFloat()
            } else {
                clusters.add(mutableListOf(tok))
                clusterYs.add(tok.y)
            }
        }

        return clusters.indices
            .map { idx -> TableRowCluster(clusterYs[idx], clusters[idx].sortedBy { it.x }) }
            .sortedBy { it.y }
    }

    private fun detectPeriod(text: String, fallbackYear: Int, fallbackMonth: Int): Pair<Int, Int> {
        val upper = text.uppercase(Locale.ROOT)
        var foundMonth: Int? = null
        for ((name, num) in monthMap) {
            val regex = Regex("\b$name\b")
            if (regex.containsMatchIn(upper)) {
                foundMonth = num
                break
            }
        }
        val yearMatch = Regex("\b(20\\d{2})\b").find(upper)
        val foundYear = yearMatch?.groupValues?.get(1)?.toIntOrNull()
        return (foundYear ?: fallbackYear) to (foundMonth ?: fallbackMonth)
    }

    private fun findMatchingRowsInPage(
        pageNum: Int,
        rows: List<TableRowCluster>,
        queryUpper: String,
        daysInMonth: Int,
        isFromOcr: Boolean
    ): List<PdfCandidateRow> {
        val found = mutableListOf<PdfCandidateRow>()
        val queryWords = queryUpper.split(Regex("\\s+")).filter { it.isNotBlank() }

        for (rowIdx in rows.indices) {
            val row = rows[rowIdx]
            val rowUpper = row.fullText.uppercase(Locale.ROOT)
            val isMatch = if (queryWords.size == 1) {
                Regex("\b${Regex.escape(queryUpper)}\b").containsMatchIn(rowUpper) ||
                    rowUpper.contains(queryUpper)
            } else {
                queryWords.all { w -> rowUpper.contains(w) }
            }
            if (!isMatch) continue

            // Cari header tanggal (1..31) terdekat di atas baris karyawan ini (mendukung banyak tabel dalam 1 halaman)
            var bestHeaderMap: Map<Int, Float>? = null
            var bestHeaderRowIdx = -1
            for (hIdx in (rowIdx - 1) downTo maxOf(0, rowIdx - 35)) {
                val candidateHeader = extractDateHeaderColumns(rows[hIdx], daysInMonth)
                if (candidateHeader.size >= 15) {
                    bestHeaderMap = candidateHeader
                    bestHeaderRowIdx = hIdx
                    break
                }
            }

            // Ambil konteks bagian/jabatan di atas header tabel jika tersedia (hanya sebagai info penjelas bila nama kembar)
            val sectionLabel = if (bestHeaderRowIdx > 0) {
                (maxOf(0, bestHeaderRowIdx - 4) until bestHeaderRowIdx)
                    .map { rows[it].fullText.trim() }
                    .firstOrNull { line ->
                        line.length in 3..60 &&
                            !line.all { c -> c.isDigit() || c.isWhitespace() }
                    } ?: "Tabel Halaman $pageNum"
            } else {
                "Tabel Halaman $pageNum"
            }

            // Kumpulkan token shift pada baris ini (dan baris lanjutan sangat dekat jika multiline)
            val rowTokens = row.tokens.toMutableList()
            if (rowIdx + 1 < rows.size && abs(rows[rowIdx + 1].y - row.y) <= (if (isFromOcr) 18f else 9f)) {
                val nextText = rows[rowIdx + 1].fullText.uppercase(Locale.ROOT)
                if (!nextText.contains(queryUpper)) {
                    rowTokens.addAll(rows[rowIdx + 1].tokens)
                }
            }

            val dayCodes = if (bestHeaderMap != null && bestHeaderMap.isNotEmpty()) {
                mapTokensByHeaderColumns(rowTokens, bestHeaderMap, queryUpper)
            } else {
                mapTokensSequentially(rowTokens, queryUpper, daysInMonth)
            }

            if (dayCodes.isNotEmpty()) {
                val nameSummary = rowTokens
                    .filter { tok ->
                        val u = tok.text.uppercase(Locale.ROOT)
                        u.length >= 2 && u.any { it.isLetter() } && !isLikelyShiftCode(u)
                    }
                    .take(5)
                    .joinToString(" ") { it.text }
                    .ifBlank { queryUpper }

                found.add(
                    PdfCandidateRow(
                        id = "p${pageNum}_r${rowIdx}_${dayCodes.size}",
                        pageNumber = pageNum,
                        matchedNameLine = nameSummary,
                        sectionContext = sectionLabel,
                        dayCodes = dayCodes,
                        isFromOcr = isFromOcr
                    )
                )
            }
        }
        return found
    }

    private fun extractDateHeaderColumns(row: TableRowCluster, daysInMonth: Int): Map<Int, Float> {
        val dateCols = mutableMapOf<Int, Float>()
        for (tok in row.tokens) {
            val clean = tok.text.trim().removeSuffix(".")
            val num = clean.toIntOrNull()
            if (num != null && num in 1..daysInMonth && !dateCols.containsKey(num)) {
                dateCols[num] = tok.centerX
            }
        }
        return dateCols
    }

    private fun mapTokensByHeaderColumns(
        rowTokens: List<WordToken>,
        headerColumns: Map<Int, Float>,
        queryUpper: String
    ): Map<Int, String> {
        val minDateX = (headerColumns.values.minOrNull() ?: 0f) - 14f
        val sortedCols = headerColumns.entries.sortedBy { it.value }
        val avgColSpacing = if (sortedCols.size >= 2) {
            (sortedCols.last().value - sortedCols.first().value) / (sortedCols.size - 1).coerceAtLeast(1)
        } else {
            20f
        }
        val maxColSnapDist = (avgColSpacing * 0.75f).coerceAtLeast(14f)

        val result = mutableMapOf<Int, String>()
        for (tok in rowTokens) {
            if (tok.centerX < minDateX) continue
            val cleanCode = normalizeShiftToken(tok.text)
            if (cleanCode.isBlank()) continue
            if (queryUpper.contains(cleanCode) && cleanCode.length >= 4) continue

            val nearest = sortedCols.minByOrNull { abs(tok.centerX - it.value) } ?: continue
            if (abs(tok.centerX - nearest.value) <= maxColSnapDist) {
                val existing = result[nearest.key]
                if (existing == null) {
                    result[nearest.key] = cleanCode
                } else if (existing.length + cleanCode.length <= 5) {
                    result[nearest.key] = existing + cleanCode
                }
            }
        }
        return result
    }

    private fun mapTokensSequentially(
        rowTokens: List<WordToken>,
        queryUpper: String,
        daysInMonth: Int
    ): Map<Int, String> {
        val sorted = rowTokens.sortedBy { it.x }
        val queryIdx = sorted.indexOfLast { it.text.uppercase(Locale.ROOT).contains(queryUpper.substringBefore(" ")) }
        val startIdx = if (queryIdx >= 0) queryIdx + 1 else 0
        val result = mutableMapOf<Int, String>()
        var day = 1
        for (i in startIdx until sorted.size) {
            if (day > daysInMonth) break
            val code = normalizeShiftToken(sorted[i].text)
            if (code.isNotBlank()) {
                result[day++] = code
            }
        }
        return result
    }

    private fun normalizeShiftToken(raw: String): String {
        return raw.trim()
            .uppercase(Locale.ROOT)
            .replace("|", "")
            .replace("[", "")
            .replace("]", "")
            .replace("(", "")
            .replace(")", "")
            .replace(",", "")
            .trim()
    }

    private fun isLikelyShiftCode(tokenUpper: String): Boolean {
        if (tokenUpper in setOf("I", "II", "III", "1", "2", "3", "O", "OFF", "LIBUR", "PAGI", "SIANG", "MALAM", "N1")) {
            return true
        }
        return Regex("^(MS|LS)\\d{1,2}$").matches(tokenUpper)
    }

    /**
     * Mengubah hasil pilihan kandidat menjadi MonthlyScheduleRecord dengan validasi kode shift dinamis.
     */
    fun buildMonthlyScheduleRecord(
        fileName: String,
        year: Int,
        month: Int,
        candidate: PdfCandidateRow,
        codeRules: List<ShiftCodeRule>
    ): MonthlyScheduleRecord {
        val ym = YearMonth.of(year, month)
        val ruleMap = codeRules.associateBy { it.normalizedCode }
        val entries = mutableListOf<DailyShiftEntry>()

        for (day in 1..ym.lengthOfMonth()) {
            val date = LocalDate.of(year, month, day)
            val rawCode = candidate.dayCodes[day]?.trim()?.uppercase(Locale.ROOT).orEmpty()
            val matchedRule = if (rawCode.isNotBlank()) ruleMap[rawCode] else null

            if (matchedRule != null) {
                entries.add(
                    DailyShiftEntry(
                        date = date,
                        shiftCode = matchedRule.normalizedCode,
                        isOff = matchedRule.isOff,
                        startHour = matchedRule.startHour,
                        startMinute = matchedRule.startMinute,
                        endHour = matchedRule.endHour,
                        endMinute = matchedRule.endMinute,
                        isUnknownCode = false,
                        colorHex = matchedRule.colorHex
                    )
                )
            } else {
                // Kode kosong atau belum dikenal: tandai sebagai unknown agar user mengonfigurasi/mengedit sebelum aktif
                entries.add(
                    DailyShiftEntry(
                        date = date,
                        shiftCode = rawCode.ifBlank { "?" },
                        isOff = false,
                        startHour = 6,
                        startMinute = 0,
                        endHour = 14,
                        endMinute = 0,
                        isUnknownCode = true,
                        colorHex = 0xFFC62828
                    )
                )
            }
        }

        return MonthlyScheduleRecord(
            year = year,
            month = month,
            sourceFileName = fileName,
            originalEntries = entries,
            currentEntries = entries,
            isConfirmedForAlarm = false
        )
    }

    /**
     * Menyegarkan pemetaan kode shift jika pengguna baru saja menambah/mengubah kode di Pengaturan Kode Shift.
     */
    fun reapplyRulesToEntries(
        entries: List<DailyShiftEntry>,
        codeRules: List<ShiftCodeRule>
    ): List<DailyShiftEntry> {
        val ruleMap = codeRules.associateBy { it.normalizedCode }
        return entries.map { entry ->
            val rule = ruleMap[entry.shiftCode.trim().uppercase(Locale.ROOT)]
            if (rule != null) {
                entry.copy(
                    shiftCode = rule.normalizedCode,
                    isOff = rule.isOff,
                    startHour = rule.startHour,
                    startMinute = rule.startMinute,
                    endHour = rule.endHour,
                    endMinute = rule.endMinute,
                    isUnknownCode = false,
                    colorHex = rule.colorHex
                )
            } else {
                entry.copy(isUnknownCode = true, colorHex = 0xFFC62828)
            }
        }
    }
}
