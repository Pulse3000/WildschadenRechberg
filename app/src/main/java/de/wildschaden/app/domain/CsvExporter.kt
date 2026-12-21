package de.wildschaden.app.domain

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import de.wildschaden.app.data.local.DamageReport
import java.io.File
import java.util.Locale

object CsvExporter {
    fun buildCsv(reports: List<DamageReport>): String {
        return buildString {
            append("ID,Art,Tier,Ort,Datum,Status,Fläche(m2),Kultur,Schadenswert(EUR),Breitengrad,Längengrad,Temperatur(C),Wetter,Notizen\n")
            reports.forEach { r ->
                val date = DateFormats.formatDateTimeDe(r.timestamp)
                val area = r.area?.let { String.format(Locale.US, "%.2f", it) } ?: ""
                val crop = r.cropType ?: ""
                val damage = r.estimatedDamage?.let { String.format(Locale.US, "%.2f", it) } ?: ""
                val lat = r.latitude?.let { String.format(Locale.US, "%.5f", it) } ?: ""
                val lon = r.longitude?.let { String.format(Locale.US, "%.5f", it) } ?: ""
                val temp = r.weatherTemperature?.let { String.format(Locale.US, "%.1f", it) } ?: ""
                val weather = r.weatherDescription ?: ""
                append(
                    listOf(
                        r.id.toString(),
                        escapeCsv(r.type),
                        escapeCsv(r.animal),
                        escapeCsv(r.location),
                        escapeCsv(date),
                        escapeCsv(r.status),
                        escapeCsv(area),
                        escapeCsv(crop),
                        escapeCsv(damage),
                        escapeCsv(lat),
                        escapeCsv(lon),
                        escapeCsv(temp),
                        escapeCsv(weather),
                        escapeCsv(r.notes)
                    ).joinToString(",")
                )
                append('\n')
            }
        }
    }

    fun escapeCsv(raw: String): String {
        val cleaned = raw.replace("\r\n", " ").replace('\n', ' ').replace("\"", "\"\"")
        return "\"$cleaned\""
    }

    fun shareCsv(context: Context, reports: List<DamageReport>) {
        val csvContent = buildCsv(reports)
        val file = File(context.cacheDir, "wildschaden_export.csv")
        file.writeText(csvContent, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(sendIntent, "CSV Exportieren").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
