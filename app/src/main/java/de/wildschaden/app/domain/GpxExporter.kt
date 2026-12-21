package de.wildschaden.app.domain

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File
import java.util.Locale

object GpxExporter {
    fun buildGpx(
        points: List<Pair<Double, Double>>,
        areaM2: Double,
        perimeterM: Double,
        radiusM: Double,
        name: String = "Wildschaden Rechberg Perimeter"
    ): String {
        val timestamp = DateFormats.formatIsoUtc()
        val escapedName = name.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

        return buildString {
            append("""<?xml version="1.0" encoding="UTF-8"?>""").append('\n')
            append("""<gpx version="1.1" creator="Wildschaden Rechberg" xmlns="http://www.topografix.com/GPX/1/1">""").append('\n')
            append("  <metadata>\n")
            append("    <name>$escapedName</name>\n")
            append(
                String.format(
                    Locale.US,
                    "    <desc>Fläche: %.1f m², Umfang: %.1f m, Ø Radius: %.1f m</desc>\n",
                    areaM2,
                    perimeterM,
                    radiusM
                )
            )
            append("    <time>$timestamp</time>\n")
            append("  </metadata>\n")

            points.forEachIndexed { index, (lat, lon) ->
                append(String.format(Locale.US, "  <wpt lat=\"%.6f\" lon=\"%.6f\">\n", lat, lon))
                append("    <name>Eckpunkt ${index + 1}</name>\n")
                append("  </wpt>\n")
            }

            if (points.isNotEmpty()) {
                append("  <trk>\n")
                append("    <name>$escapedName</name>\n")
                append("    <trkseg>\n")
                points.forEach { (lat, lon) ->
                    append(String.format(Locale.US, "      <trkpt lat=\"%.6f\" lon=\"%.6f\" />\n", lat, lon))
                }
                // Close polygon track
                val first = points.first()
                append(String.format(Locale.US, "      <trkpt lat=\"%.6f\" lon=\"%.6f\" />\n", first.first, first.second))
                append("    </trkseg>\n")
                append("  </trk>\n")
            }
            append("</gpx>\n")
        }
    }

    fun shareGpx(
        context: Context,
        points: List<Pair<Double, Double>>,
        areaM2: Double,
        perimeterM: Double,
        radiusM: Double
    ) {
        val gpxContent = buildGpx(points, areaM2, perimeterM, radiusM)
        val file = File(context.cacheDir, "wildschaden_perimeter.gpx")
        file.writeText(gpxContent, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/gpx+xml"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "GPX-Track teilen").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
