package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "queued_sos")
data class QueuedSosEntity(
    @PrimaryKey val localId: String,
    val citizenName: String,
    val contactPhone: String,
    val emergencyContact: String,
    val disasterType: String,
    val assistanceTypesCsv: String,
    val peopleCount: Long,
    val injuredPresent: String,
    val injuredCount: Long,
    val urgentInjuryNotes: String,
    val vulnerableGroupsCsv: String,
    val additionalNotes: String,
    val voiceTranscript: String,
    val voiceAudioBase64: String = "",
    val voiceDurationSec: Long = 0L,
    val photoSummary: String,
    val latitude: Double,
    val longitude: Double,
    val gpsAccuracy: Double,
    val nearbyAddress: String,
    val locationSharingEnabled: Boolean,
    val queueStatus: String, // "DRAFT" or "QUEUED"
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Dao
interface QueuedSosDao {
    @Query("SELECT * FROM queued_sos ORDER BY createdAtMillis DESC")
    fun observeQueuedSos(): Flow<List<QueuedSosEntity>>

    @Query("SELECT * FROM queued_sos WHERE queueStatus = 'QUEUED' ORDER BY createdAtMillis ASC")
    suspend fun getPendingQueue(): List<QueuedSosEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: QueuedSosEntity)

    @Query("DELETE FROM queued_sos WHERE localId = :localId")
    suspend fun deleteById(localId: String)
}

@Database(entities = [QueuedSosEntity::class], version = 2, exportSchema = false)
abstract class AstraLocalDatabase : RoomDatabase() {
    abstract fun queuedSosDao(): QueuedSosDao

    companion object {
        @Volatile
        private var INSTANCE: AstraLocalDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE queued_sos ADD COLUMN voiceAudioBase64 TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE queued_sos ADD COLUMN voiceDurationSec INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AstraLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AstraLocalDatabase::class.java,
                    "astra_offline_queue.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}
