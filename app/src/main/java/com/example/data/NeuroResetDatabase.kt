package com.example.data

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import android.content.Context
import kotlinx.coroutines.flow.Flow

enum class DayStatus {
    CLEAN_NIGHT,
    SYSTEM_PATCH_SLIP,
    UPCOMING
}

@Entity(tableName = "daily_logs")
data class DailyLogEntity(
    @PrimaryKey val dayNumber: Int, // 1 to 21
    val status: String, // "CLEAN_NIGHT" or "SYSTEM_PATCH_SLIP"
    val dateString: String, // e.g., "27 Nov 2026"
    val rootCauseTagsCsv: String, // Comma-separated root cause tags if slip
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
