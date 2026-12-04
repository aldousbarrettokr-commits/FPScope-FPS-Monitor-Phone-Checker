package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.coroutines.flow.Flow

class DiagnosticConverters {
  @TypeConverter
  fun fromStatus(status: DiagnosticStatus): String = status.name

  @TypeConverter
  fun toStatus(value: String): DiagnosticStatus =
    runCatching { DiagnosticStatus.valueOf(value) }.getOrDefault(DiagnosticStatus.UNTESTED)
}

@Dao
interface FpsSessionDao {
  @Query("SELECT * FROM fps_sessions ORDER BY timestampMillis DESC")
  fun observeAllSessions(): Flow<List<FpsSessionEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSession(session: FpsSessionEntity): Long

  @Query("DELETE FROM fps_sessions WHERE id = :id")
  suspend fun deleteSession(id: Long)

  @Query("DELETE FROM fps_sessions")
  suspend fun clearAll()
}

@Dao
interface DiagnosticResultDao {
  @Query("SELECT * FROM diagnostic_results ORDER BY category ASC, title ASC")
  fun observeAllResults(): Flow<List<DiagnosticResultEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertResult(result: DiagnosticResultEntity)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertAll(results: List<DiagnosticResultEntity>)

  @Query("DELETE FROM diagnostic_results")
  suspend fun clearAll()
}

@Dao
interface BenchmarkRunDao {
  @Query("SELECT * FROM benchmark_runs ORDER BY timestampMillis DESC")
  fun observeAllRuns(): Flow<List<BenchmarkRunEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertRun(run: BenchmarkRunEntity): Long

  @Query("DELETE FROM benchmark_runs")
  suspend fun clearAll()
}

@Database(
  entities = [FpsSessionEntity::class, DiagnosticResultEntity::class, BenchmarkRunEntity::class],
  version = 1,
  exportSchema = false,
)
@TypeConverters(DiagnosticConverters::class)
abstract class FPScopeDatabase : RoomDatabase() {
  abstract fun fpsSessionDao(): FpsSessionDao
  abstract fun diagnosticResultDao(): DiagnosticResultDao
  abstract fun benchmarkRunDao(): BenchmarkRunDao
}
