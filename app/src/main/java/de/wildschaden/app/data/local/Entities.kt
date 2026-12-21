package de.wildschaden.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object WildlifeCatalog {
    val WILDLIFE_SPECIES = listOf(
        "Schwarzwild (Wildschwein)",
        "Rehwild",
        "Rotwild",
        "Damwild",
        "Dachs",
        "Feldhase",
        "Fuchs / Raubwild",
        "Sonstige Wildart"
    )

    val DAMAGE_TYPES = listOf(
        "Wiesenumbruch (Schwarzwildschaden)",
        "Feldfraß / Maisschaden",
        "Getreideschaden (Weizen, Gerste)",
        "Forstschaden (Verbiss / Schäle)",
        "Kartoffelumbruch / -fraß",
        "Rapsfraß",
        "Silageschaden / Ballenfraß",
        "Sonstiger Wildschaden"
    )
}

@Entity(
    tableName = "damage_reports",
    indices = [
        Index(value = ["timestamp"]),
        Index(value = ["status"])
    ]
)
@Serializable
data class DamageReport(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val type: String,
    val animal: String,
    val location: String,
    val notes: String,
    val status: String = STATUS_NEW,
    val photoUri: String? = null,
    val area: Double? = null,
    val cropType: String? = null,
    val severity: String? = null,
    val lossIntensity: Float? = null,
    val estimatedDamage: Double? = null,
    val weatherTemperature: Double? = null,
    val weatherDescription: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val followUpCount: Int = 0,
    val lastFollowUpTimestamp: Long? = null,
    val followUpHistoryJson: String? = null
) {
    companion object {
        const val STATUS_NEW = "Neu"
        const val STATUS_IN_PROGRESS = "In Bearbeitung"
        const val STATUS_DONE = "Erledigt"
        val ALL_STATUSES = listOf(STATUS_NEW, STATUS_IN_PROGRESS, STATUS_DONE)
    }
}

@Entity(tableName = "damage_report_drafts")
@Serializable
data class DamageReportDraft(
    @PrimaryKey val id: Int = 1,
    val updatedAt: Long = System.currentTimeMillis(),
    val type: String = "",
    val animal: String = "",
    val location: String = "",
    val notes: String = "",
    val dateMillis: Long = System.currentTimeMillis(),
    val photoUri: String? = null,
    val area: Double? = null,
    val cropType: String? = null,
    val severity: String? = null,
    val lossIntensity: Float? = null,
    val estimatedDamage: Double? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val addCalculation: Boolean = false,
    val damageCategory: String = "Wiese"
)

@Entity(
    tableName = "sightings",
    indices = [Index(value = ["timestamp"])]
)
@Serializable
data class Sighting(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val animal: String,
    val count: Int,
    val location: String,
    val notes: String
)

@Entity(
    tableName = "harvests",
    indices = [Index(value = ["timestamp"])]
)
@Serializable
data class Harvest(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val species: String,
    val gender: String,
    val ageClass: String,
    val weight: Double,
    val location: String
)

data class WalkedPerimeterResult(
    val areaM2: Double,
    val perimeterM: Double,
    val radiusM: Double,
    val maxRadiusM: Double = radiusM,
    val centerLat: Double,
    val centerLon: Double,
    val waypointsCount: Int,
    val points: List<Pair<Double, Double>> = emptyList()
) {
    val areaAr: Double
        get() = areaM2 / 100.0
}

@Serializable
data class FollowUp(
    val timestamp: Long,
    val note: String,
    val status: String
)

object FollowUpCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun parse(jsonStr: String?): List<FollowUp> {
        if (jsonStr.isNullOrBlank()) return emptyList()
        return runCatching {
            json.decodeFromString<List<FollowUp>>(jsonStr)
                .sortedByDescending { it.timestamp }
        }.getOrDefault(emptyList())
    }

    fun serialize(items: List<FollowUp>): String {
        return json.encodeToString(items.sortedByDescending { it.timestamp })
    }
}
