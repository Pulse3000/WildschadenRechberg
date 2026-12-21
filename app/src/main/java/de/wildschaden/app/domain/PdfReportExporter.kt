package de.wildschaden.app.domain

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import de.wildschaden.app.data.local.DamageReport
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

object PdfReportExporter {
    fun shareReportAsPdf(context: Context, report: DamageReport) {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 @ 72dpi
        val page = document.startPage(pageInfo)
        drawReportPage(page.canvas, report)
        document.finishPage(page)

        val file = File(context.cacheDir, "wildschaden_bericht_${report.id}.pdf")
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Wildschadensmeldung #${report.id} – ${report.location}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "PDF-Protokoll teilen").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun drawReportPage(canvas: Canvas, report: DamageReport) {
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(0, 128, 95)
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 11f
        }
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(15, 23, 42)
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(30, 41, 59)
            textSize = 11.5f
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var y = 52f
        val left = 44f
        val right = 551f

        canvas.drawText("Wildschadensmeldung – Revier Rechberg", left, y, titlePaint)
        y += 18f
        val dateStr = DateFormats.formatDateTimeDe(report.timestamp)
        canvas.drawText("Bericht-ID: #${report.id}   •   Erfasst am: $dateStr   •   Status: ${report.status}", left, y, subtitlePaint)
        y += 14f
        canvas.drawLine(left, y, right, y, linePaint)
        y += 26f

        fun drawRow(label: String, value: String) {
            canvas.drawText(label, left, y, sectionPaint)
            canvas.drawText(value, left + 165f, y, bodyPaint)
            y += 20f
        }

        drawRow("Verursacher (Wildart):", report.animal)
        drawRow("Schadensart:", report.type)
        drawRow("Flurstück / Ort:", report.location)
        report.severity?.let { drawRow("Schweregrad:", it) }
        report.cropType?.let { drawRow("Kulturart:", it) }
        report.area?.let { drawRow("Geschädigte Fläche:", String.format(Locale.GERMANY, "%,.1f m²", it)) }
        report.estimatedDamage?.let { drawRow("Geschätzter Schaden:", String.format(Locale.GERMANY, "%,.2f €", it)) }
        if (report.latitude != null && report.longitude != null) {
            drawRow("GPS-Koordinaten:", String.format(Locale.US, "%.5f° N, %.5f° E", report.latitude, report.longitude))
        }
        if (report.weatherTemperature != null || !report.weatherDescription.isNullOrBlank()) {
            val w = "${report.weatherTemperature?.let { String.format(Locale.GERMANY, "%.1f °C", it) } ?: ""} ${report.weatherDescription.orEmpty()}".trim()
            drawRow("Wetter bei Erfassung:", w)
        }

        y += 10f
        canvas.drawLine(left, y, right, y, linePaint)
        y += 22f
        canvas.drawText("Beschreibung / Spuren:", left, y, sectionPaint)
        y += 18f

        val notesText = report.notes.ifBlank { "Keine weiteren Notizen hinterlegt." }
        notesText.chunked(78).take(12).forEach { line ->
            canvas.drawText(line, left, y, bodyPaint)
            y += 16f
        }

        y = 770f
        canvas.drawLine(left, y, right, y, linePaint)
        y += 16f
        canvas.drawText(
            "Hinweis (§ 29 BJagdG): Wildschäden an landwirtschaftlichen Flächen sind binnen 7 Tagen bei der Gemeinde anzumelden.",
            left,
            y,
            subtitlePaint
        )
    }
}
