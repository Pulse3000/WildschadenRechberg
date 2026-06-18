package com.example.db

import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable

@Entity(tableName = "damage_reports")
@Serializable
data class DamageReport(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val type: String, // e.g., "Wiesenschaden", "Feldschaden"
    val animal: String, // e.g., "Schwarzwild"
    val location: String, // simple text for now
    val notes: String,
    val status: String = "Neu",
    val photoUri: String? = null,
    
    // Financial calculation fields
    val area: Double? = null,
    val cropType: String? = null,
    val severity: String? = null, // "Gering", "Mittel", "Schwer"
    val lossIntensity: Float? = null, // ratio 0.0 - 1.0 or percent
    val estimatedDamage: Double? = null,
    
    // Environmental / weather conditions context
    val weatherTemperature: Double? = null,
    val weatherDescription: String? = null,

    // Coordinates for location
    val latitude: Double? = null,
    val longitude: Double? = null,

    // Follow-up information fields
    val followUpCount: Int = 0,
    val lastFollowUpTimestamp: Long? = null,
    val followUpHistoryJson: String? = null
)

@Entity(tableName = "sightings")
@Serializable
data class Sighting(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val animal: String,
    val count: Int,
    val location: String,
    val notes: String
)

@Entity(tableName = "harvests")
@Serializable
data class Harvest(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val species: String,
    val gender: String, // e.g., "Männlich", "Weiblich"
    val ageClass: String, // e.g., "Frischling", "Bache"
    val weight: Double, // in kg
    val location: String
)

@Dao
interface DamageReportDao {
    @Query("SELECT * FROM damage_reports ORDER BY timestamp DESC")
    fun getAllReports(): Flow<List<DamageReport>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: DamageReport)

    @Query("DELETE FROM damage_reports WHERE id = :id")
    suspend fun deleteReportById(id: Int)

    @Update
    suspend fun updateReport(report: DamageReport)
}

@Dao
interface SightingDao {
    @Query("SELECT * FROM sightings ORDER BY timestamp DESC")
    fun getAllSightings(): Flow<List<Sighting>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSighting(sighting: Sighting)

    @Query("DELETE FROM sightings WHERE id = :id")
    suspend fun deleteSightingById(id: Int)
}

@Dao
interface HarvestDao {
    @Query("SELECT * FROM harvests ORDER BY timestamp DESC")
    fun getAllHarvests(): Flow<List<Harvest>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHarvest(harvest: Harvest)

    @Query("DELETE FROM harvests WHERE id = :id")
    suspend fun deleteHarvestById(id: Int)
}

@Database(entities = [DamageReport::class, Sighting::class, Harvest::class], version = 6, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun damageReportDao(): DamageReportDao
    abstract fun sightingDao(): SightingDao
    abstract fun harvestDao(): HarvestDao
}

// Simple Repository combining all services
class DamageReportRepository(private val db: AppDatabase) {
    val allReports: Flow<List<DamageReport>> = db.damageReportDao().getAllReports()
    suspend fun insert(report: DamageReport) = db.damageReportDao().insertReport(report)
    suspend fun update(report: DamageReport) = db.damageReportDao().updateReport(report)
    suspend fun delete(id: Int) = db.damageReportDao().deleteReportById(id)

    val allSightings: Flow<List<Sighting>> = db.sightingDao().getAllSightings()
    suspend fun insertSighting(sighting: Sighting) = db.sightingDao().insertSighting(sighting)
    suspend fun deleteSighting(id: Int) = db.sightingDao().deleteSightingById(id)

    val allHarvests: Flow<List<Harvest>> = db.harvestDao().getAllHarvests()
    suspend fun insertHarvest(harvest: Harvest) = db.harvestDao().insertHarvest(harvest)
    suspend fun deleteHarvest(id: Int) = db.harvestDao().deleteHarvestById(id)
}
