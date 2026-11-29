package com.example.data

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
import kotlinx.coroutines.flow.Flow

enum class DayStatus(val displayLabel: String) {
    ROUTINE_FOLLOWED("Routine Followed"),
    ROUTINE_NEEDS_ADJUSTMENT("Routine Needs Adjustment"),
    UPCOMING("No Check-in Recorded"),
    CLEAN_NIGHT("Routine Followed"),
    SYSTEM_PATCH_SLIP("Routine Needs Adjustment");

    fun normalized(): DayStatus = when (this) {
        ROUTINE_FOLLOWED, CLEAN_NIGHT -> ROUTINE_FOLLOWED
        ROUTINE_NEEDS_ADJUSTMENT, SYSTEM_PATCH_SLIP -> ROUTINE_NEEDS_ADJUSTMENT
        UPCOMING -> UPCOMING
    }

    companion object {
        fun fromStoredStatus(rawStatus: String?): DayStatus {
            return when (rawStatus?.trim()?.uppercase()) {
                "ROUTINE_FOLLOWED", "CLEAN_NIGHT" -> ROUTINE_FOLLOWED
                "ROUTINE_NEEDS_ADJUSTMENT", "SYSTEM_PATCH_SLIP" -> ROUTINE_NEEDS_ADJUSTMENT
                else -> UPCOMING
            }
        }

        fun toDisplayLabel(rawStatus: String?): String {
            return fromStoredStatus(rawStatus).displayLabel
        }

        fun isRoutineFollowed(rawStatus: String?): Boolean {
            return fromStoredStatus(rawStatus) == ROUTINE_FOLLOWED
        }

        fun isRoutineNeedsAdjustment(rawStatus: String?): Boolean {
            return fromStoredStatus(rawStatus) == ROUTINE_NEEDS_ADJUSTMENT
        }
    }
}

@Entity(tableName = "daily_logs")
data class DailyLogEntity(
    @PrimaryKey val dayNumber: Int, // 1 to 21
    val status: String, // Supports legacy "CLEAN_NIGHT"/"SYSTEM_PATCH_SLIP" and neutral "ROUTINE_FOLLOWED"/"ROUTINE_NEEDS_ADJUSTMENT"
    val dateString: String, // e.g., "27 Nov 2026"
    val rootCauseTagsCsv: String, // Comma-separated optional context observations
    val timestamp: Long = System.currentTimeMillis()
)

@Dao
interface DailyLogDao {
    @Query("SELECT * FROM daily_logs ORDER BY dayNumber ASC")
    fun getAllLogs(): Flow<List<DailyLogEntity>>

    @Query("SELECT * FROM daily_logs ORDER BY timestamp DESC")
    fun getLogsRecentFirst(): Flow<List<DailyLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: DailyLogEntity)

    @Query("DELETE FROM daily_logs WHERE dayNumber = :dayNumber")
    suspend fun deleteLogForDay(dayNumber: Int)

    @Query("DELETE FROM daily_logs")
    suspend fun clearAllLogs()
}

@Database(entities = [DailyLogEntity::class], version = 1, exportSchema = false)
abstract class NeuroResetDatabase : RoomDatabase() {
    abstract fun dailyLogDao(): DailyLogDao

    companion object {
        @Volatile
        private var INSTANCE: NeuroResetDatabase? = null

        fun getInstance(context: Context): NeuroResetDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    NeuroResetDatabase::class.java,
                    "neuroreset_21_db"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
