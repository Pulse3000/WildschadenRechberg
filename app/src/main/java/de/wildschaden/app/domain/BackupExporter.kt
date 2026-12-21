package de.wildschaden.app.domain

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import de.wildschaden.app.data.local.DamageReport
import de.wildschaden.app.data.local.Harvest
import de.wildschaden.app.data.local.Sighting
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class RevierBackupPayload(
    val exportedAt: Long = System.currentTimeMillis(),
    val revier: String = "Rechberg",
    val reports: List<DamageReport>,
    val sightings: List<Sighting>,
    val harvests: List<Harvest>
)

object BackupExporter {
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
    }

    fun buildBackupJson(
        reports: List<DamageReport>,
        sightings: List<Sighting>,
        harvests: List<Harvest>
    ): String {
        return json.encodeToString(
            RevierBackupPayload(
                reports = reports,
                sightings = sightings,
                harvests = harvests
            )
        )
    }

    fun shareBackupJson(
        context: Context,
        reports: List<DamageReport>,
        sightings: List<Sighting>,
        harvests: List<Harvest>
    ) {
        val content = buildBackupJson(reports, sightings, harvests)
        val file = File(context.cacheDir, "wildschaden_rechberg_backup.json")
        file.writeText(content, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "Revier-Backup (.json) teilen").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }
}
