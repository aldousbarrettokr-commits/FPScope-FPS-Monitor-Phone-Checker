package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class DiagnosticStatus {
  PASSED,
  FAILED,
  UNSUPPORTED,
  UNTESTED,
}

@Entity(tableName = "fps_sessions")
data class FpsSessionEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val timestampMillis: Long = System.currentTimeMillis(),
  val durationSeconds: Int,
  val modeLabel: String,
  val engineLabel: String,
  val displayRefreshHz: Int,
  val avgFps: Float,
  val minFps: Float,
  val maxFps: Float,
  val avgFrameTimeMs: Float,
  val stabilityPercent: Float,
  val jankFramesCount: Int,
)

@Entity(tableName = "diagnostic_results")
data class DiagnosticResultEntity(
  @PrimaryKey val testId: String,
  val category: String,
  val title: String,
  val status: DiagnosticStatus,
  val summary: String,
  val details: String,
  val updatedAtMillis: Long = System.currentTimeMillis(),
)

@Entity(tableName = "benchmark_runs")
data class BenchmarkRunEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val timestampMillis: Long = System.currentTimeMillis(),
  val singleCoreScore: Int,
  val multiCoreScore: Int,
  val renderFpsScore: Float,
  val storageWriteMbPerSec: Float,
  val storageReadMbPerSec: Float,
  val compositeScore: Int,
  val peakThermalLabel: String,
  val startBatteryTempC: Float,
  val endBatteryTempC: Float,
)
