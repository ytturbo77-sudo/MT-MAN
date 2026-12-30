package com.example.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DeviceSnapshotDao {
    @Query("SELECT * FROM device_snapshots ORDER BY recordedAtMs DESC LIMIT 20")
    fun getAllSnapshots(): Flow<List<DeviceSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: DeviceSnapshotEntity): Long
}

@Dao
interface GamingSessionDao {
    @Query("SELECT * FROM gaming_sessions ORDER BY startedAtMs DESC")
    fun getAllSessions(): Flow<List<GamingSessionEntity>>

    @Query("SELECT * FROM gaming_sessions WHERE id = :id")
    suspend fun getSessionById(id: Long): GamingSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: GamingSessionEntity): Long

    @Update
    suspend fun updateSession(session: GamingSessionEntity)

    @Query("DELETE FROM gaming_sessions WHERE id = :id")
    suspend fun deleteSessionById(id: Long)
}

@Dao
interface PerformanceRecordDao {
    @Query("SELECT * FROM performance_records ORDER BY timestampMs DESC LIMIT :limit")
    fun getRecentRecords(limit: Int = 120): Flow<List<PerformanceRecordEntity>>

    @Query("SELECT * FROM performance_records WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    suspend fun getRecordsForSession(sessionId: Long): List<PerformanceRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: PerformanceRecordEntity): Long

    @Query("DELETE FROM performance_records WHERE timestampMs < :olderThanMs")
    suspend fun pruneOlderThan(olderThanMs: Long)
}

@Dao
interface NetworkRecordDao {
    @Query("SELECT * FROM network_records ORDER BY timestampMs DESC LIMIT :limit")
    fun getRecentRecords(limit: Int = 120): Flow<List<NetworkRecordEntity>>

    @Query("SELECT * FROM network_records WHERE sessionId = :sessionId ORDER BY timestampMs ASC")
    suspend fun getRecordsForSession(sessionId: Long): List<NetworkRecordEntity>

    @Query("SELECT * FROM network_records WHERE success = 0 ORDER BY timestampMs DESC LIMIT 30")
    fun getInterruptions(): Flow<List<NetworkRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: NetworkRecordEntity): Long

    @Query("DELETE FROM network_records")
    suspend fun clearAll()
}

@Dao
interface SensorDiagnosticDao {
    @Query("SELECT * FROM sensor_diagnostics ORDER BY timestampMs DESC LIMIT 50")
    fun getAllDiagnostics(): Flow<List<SensorDiagnosticEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDiagnostic(diagnostic: SensorDiagnosticEntity): Long
}

@Dao
interface UserProfileDao {
    @Query("SELECT * FROM user_profiles ORDER BY updatedAtMs DESC")
    fun getAllProfiles(): Flow<List<UserProfileEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity): Long

    @Query("DELETE FROM user_profiles WHERE id = :id")
    suspend fun deleteProfileById(id: Long)
}

@Dao
interface OptimizationHistoryDao {
    @Query("SELECT * FROM optimization_history ORDER BY timestampMs DESC LIMIT 50")
    fun getAllHistory(): Flow<List<OptimizationHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: OptimizationHistoryEntity): Long
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_logs ORDER BY timestampMs DESC LIMIT 100")
    fun getRecentLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: AuditLogEntity): Long

    @Query("DELETE FROM audit_logs")
    suspend fun clearAll()
}

@Database(
    entities = [
        DeviceSnapshotEntity::class,
        GamingSessionEntity::class,
        PerformanceRecordEntity::class,
        NetworkRecordEntity::class,
        SensorDiagnosticEntity::class,
        UserProfileEntity::class,
        OptimizationHistoryEntity::class,
        AuditLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MtManDatabase : RoomDatabase() {
    abstract fun deviceSnapshotDao(): DeviceSnapshotDao
    abstract fun gamingSessionDao(): GamingSessionDao
    abstract fun performanceRecordDao(): PerformanceRecordDao
    abstract fun networkRecordDao(): NetworkRecordDao
    abstract fun sensorDiagnosticDao(): SensorDiagnosticDao
    abstract fun userProfileDao(): UserProfileDao
    abstract fun optimizationHistoryDao(): OptimizationHistoryDao
    abstract fun auditLogDao(): AuditLogDao

    companion object {
        @Volatile
        private var INSTANCE: MtManDatabase? = null

        fun getInstance(context: Context): MtManDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MtManDatabase::class.java,
                    "mt_man_diagnostics.db"
                ).fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
