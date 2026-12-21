package de.wildschaden.app.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Dao
interface DamageReportDao {
    @Query("SELECT * FROM damage_reports ORDER BY timestamp DESC")
    fun getAllReports(): Flow<List<DamageReport>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReport(report: DamageReport): Long

    @Update
    suspend fun updateReport(report: DamageReport)

    @Query("DELETE FROM damage_reports WHERE id = :id")
    suspend fun deleteReportById(id: Int)
}

@Dao
interface DamageReportDraftDao {
    @Query("SELECT * FROM damage_report_drafts WHERE id = 1 LIMIT 1")
    fun getDraft(): Flow<DamageReportDraft?>

    @Query("SELECT * FROM damage_report_drafts WHERE id = 1 LIMIT 1")
    suspend fun getDraftOnce(): DamageReportDraft?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveDraft(draft: DamageReportDraft)

    @Query("DELETE FROM damage_report_drafts")
    suspend fun clearDraft()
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

@Database(
    entities = [
        DamageReport::class,
        DamageReportDraft::class,
        Sighting::class,
        Harvest::class
    ],
    version = 8,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun damageReportDao(): DamageReportDao
    abstract fun damageReportDraftDao(): DamageReportDraftDao
    abstract fun sightingDao(): SightingDao
    abstract fun harvestDao(): HarvestDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_damage_reports_timestamp` ON `damage_reports` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_damage_reports_status` ON `damage_reports` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sightings_timestamp` ON `sightings` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_harvests_timestamp` ON `harvests` (`timestamp`)")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "wildschaden-db"
                )
                    .addMigrations(MIGRATION_7_8)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

class WildschadenRepository(private val db: AppDatabase) {
    val allReports: Flow<List<DamageReport>> = db.damageReportDao().getAllReports()
    val activeDraft: Flow<DamageReportDraft?> = db.damageReportDraftDao().getDraft()
    val allSightings: Flow<List<Sighting>> = db.sightingDao().getAllSightings()
    val allHarvests: Flow<List<Harvest>> = db.harvestDao().getAllHarvests()

    suspend fun insertReport(report: DamageReport): Long = db.damageReportDao().insertReport(report)
    suspend fun updateReport(report: DamageReport) = db.damageReportDao().updateReport(report)
    suspend fun deleteReport(id: Int) = db.damageReportDao().deleteReportById(id)

    suspend fun getDraftOnce(): DamageReportDraft? = db.damageReportDraftDao().getDraftOnce()
    suspend fun saveDraft(draft: DamageReportDraft) = db.damageReportDraftDao().saveDraft(draft)
    suspend fun clearDraft() = db.damageReportDraftDao().clearDraft()

    suspend fun insertSighting(sighting: Sighting) = db.sightingDao().insertSighting(sighting)
    suspend fun deleteSighting(id: Int) = db.sightingDao().deleteSightingById(id)

    suspend fun insertHarvest(harvest: Harvest) = db.harvestDao().insertHarvest(harvest)
    suspend fun deleteHarvest(id: Int) = db.harvestDao().deleteHarvestById(id)
}
