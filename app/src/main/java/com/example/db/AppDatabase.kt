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
    val notes: String
)

@Dao
interface DamageReportDao {
    @Query("SELECT * FROM damage_reports ORDER BY timestamp DESC")
    fun getAllReports(): Flow<List<DamageReport>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: DamageReport)

    @Query("DELETE FROM damage_reports WHERE id = :id")
    suspend fun deleteReportById(id: Int)
}

@Database(entities = [DamageReport::class], version = 1, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun damageReportDao(): DamageReportDao
}

// Simple Repository
class DamageReportRepository(private val dao: DamageReportDao) {
    val allReports: Flow<List<DamageReport>> = dao.getAllReports()
    suspend fun insert(report: DamageReport) = dao.insertReport(report)
    suspend fun delete(id: Int) = dao.deleteReportById(id)
}
