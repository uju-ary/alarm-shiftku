package com.ujuary.AlarmShiftku

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

object PdfScheduleExporter {

    private const val WATERMARK_OWNER = "Uju Ary"
    private val idLocale = Locale.forLanguageTag("id")
    private val dateFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy", idLocale)
    private val dayFormatter = DateTimeFormatter.ofPattern("EEEE", idLocale)
    private val monthFormatter = DateTimeFormatter.ofPattern("MMMM", idLocale)

    fun buildExportFileName(employeeName: String, startDate: LocalDate): String {
        val cleanName = employeeName.trim()
            .ifBlank { WATERMARK_OWNER }
            .replace(Regex("[^a-zA-Z0-9 _-]"), "")
            .replace(Regex("\\s+"), "_")
        val monthName = startDate.format(monthFormatter)
            .replaceFirstChar { it.uppercase() }
        val year = startDate.year
        return "jadwal-$cleanName-$monthName-$year.pdf"
    }

    fun createPdfDocument(
        schedule: CustomRotationSchedule,
        templates: List<ShiftTemplate>,
        startDate: LocalDate,
        endDate: LocalDate,
        employeeName: String = ""
    ): PdfDocument {
        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val rowHeight = 24f

        val greenPrimary = Color.rgb(27, 94, 32)
        val titlePaint = Paint().apply {
            color = Color.BLACK
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint().apply {
            color = Color.DKGRAY
            textSize = 11f
        }
        val ownerHeaderPaint = Paint().apply {
            color = greenPrimary
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerBgPaint = Paint().apply {
            color = greenPrimary
            style = Paint.Style.FILL
        }
        val headerTextPaint = Paint().apply {
            color = Color.WHITE
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowTextPaint = Paint().apply {
            color = Color.BLACK
            textSize = 10f
        }
        val offRowPaint = Paint().apply {
            color = Color.rgb(241, 248, 242)
            style = Paint.Style.FILL
        }
        val borderPaint = Paint().apply {
            color = Color.LTGRAY
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val watermarkDiagonalPaint = Paint().apply {
            color = Color.argb(24, 27, 94, 32)
            textSize = 38f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        val footerPaint = Paint().apply {
            color = Color.GRAY
            textSize = 9f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.ITALIC)
        }

        val colWidths = floatArrayOf(92f, 95f, 130f, 95f, 111f)
        val headers = arrayOf("Tanggal", "Hari", "Jenis Shift", "Jam Masuk", "Jam Pulang")

        val totalDays = ChronoUnit.DAYS.between(startDate, endDate).coerceAtLeast(0).toInt()
        var currentIndex = 0
        var pageNumber = 1
        val displayEmployee = employeeName.trim().ifBlank { WATERMARK_OWNER }

        while (currentIndex <= totalDays) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas: Canvas = page.canvas

            var y = margin + 12f
            canvas.drawText("JADWAL KERJA SHIFT - ${displayEmployee.uppercase()}", margin, y, titlePaint)
            y += 16f
            canvas.drawText(
                "Pola: ${schedule.scheduleName} | Periode: ${startDate.format(dateFormatter)} s/d ${endDate.format(dateFormatter)}",
                margin,
                y,
                subtitlePaint
            )
            y += 14f
            canvas.drawText(
                "Dokumen Resmi Milik: $WATERMARK_OWNER • Dilarang Menggandakan / Membajak Tanpa Izin",
                margin,
                y,
                ownerHeaderPaint
            )
            y += 14f

            canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, headerBgPaint)
            var x = margin
            for (i in headers.indices) {
                canvas.drawText(headers[i], x + 6f, y + 16f, headerTextPaint)
                x += colWidths[i]
            }
            y += rowHeight

            while (currentIndex <= totalDays && y + rowHeight <= pageHeight - (margin + 22f)) {
                val date = startDate.plusDays(currentIndex.toLong())
                val step = schedule.getStepForDate(date, templates)
                val isWork = step?.type == DayType.WORK

                if (!isWork) {
                    canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, offRowPaint)
                }
                canvas.drawRect(margin, y, pageWidth - margin, y + rowHeight, borderPaint)

                val jamMasuk = if (isWork) {
                    String.format(Locale.getDefault(), "%02d.%02d", step?.hour, step?.minute)
                } else "-"

                val jamPulang = if (isWork && step != null) {
                    val base = String.format(Locale.getDefault(), "%02d.%02d", step.endHour, step.endMinute)
                    if (step.crossesMidnight) "$base (besok)" else base
                } else "-"

                val rowValues = arrayOf(
                    date.format(dateFormatter),
                    date.format(dayFormatter).replaceFirstChar { it.uppercase() },
                    if (isWork) (step?.shiftTitle ?: "Kerja") else "Libur",
                    jamMasuk,
                    jamPulang
                )

                var cellX = margin
                for (i in rowValues.indices) {
                    canvas.drawText(rowValues[i], cellX + 6f, y + 16f, rowTextPaint)
                    cellX += colWidths[i]
                }

                y += rowHeight
                currentIndex++
            }

            val watermarkPositions = floatArrayOf(240f, 460f, 680f)
            for (wy in watermarkPositions) {
                canvas.save()
                canvas.rotate(-32f, pageWidth / 2f, wy)
                canvas.drawText("© $WATERMARK_OWNER • ORIGINAL SCHEDULE", pageWidth / 2f, wy, watermarkDiagonalPaint)
                canvas.restore()
            }

            canvas.drawText(
                "Watermark Hak Cipta: $WATERMARK_OWNER  |  Halaman $pageNumber",
                margin,
                pageHeight - 18f,
                footerPaint
            )

            pdfDocument.finishPage(page)
            pageNumber++
        }

        return pdfDocument
    }

    fun writeToUri(
        context: Context,
        targetUri: Uri,
        schedule: CustomRotationSchedule,
        templates: List<ShiftTemplate>,
        startDate: LocalDate,
        endDate: LocalDate,
        employeeName: String = ""
    ): Boolean {
        val doc = createPdfDocument(schedule, templates, startDate, endDate, employeeName)
        return try {
            context.contentResolver.openOutputStream(targetUri)?.use { out ->
                doc.writeTo(out)
            }
            true
        } catch (e: Exception) {
            false
        } finally {
            doc.close()
        }
    }

    fun sharePdf(
        context: Context,
        schedule: CustomRotationSchedule,
        templates: List<ShiftTemplate>,
        startDate: LocalDate,
        endDate: LocalDate,
        employeeName: String = ""
    ) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val fileName = buildExportFileName(employeeName, startDate)
        val outFile = File(exportDir, fileName)

        val doc = createPdfDocument(schedule, templates, startDate, endDate, employeeName)
        try {
            FileOutputStream(outFile).use { out -> doc.writeTo(out) }
        } finally {
            doc.close()
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Jadwal Kerja Shift - ${employeeName.ifBlank { WATERMARK_OWNER }}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Bagikan Jadwal PDF"))
    }
}
