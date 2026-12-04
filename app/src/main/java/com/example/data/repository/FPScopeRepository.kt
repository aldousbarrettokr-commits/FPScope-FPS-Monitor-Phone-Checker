package com.example.data.repository

import com.example.data.local.BenchmarkRunDao
import com.example.data.local.BenchmarkRunEntity
import com.example.data.local.DiagnosticResultDao
import com.example.data.local.DiagnosticResultEntity
import com.example.data.local.FpsSessionDao
import com.example.data.local.FpsSessionEntity
import kotlinx.coroutines.flow.Flow

class FPScopeRepository(
  private val fpsSessionDao: FpsSessionDao,
  private val diagnosticResultDao: DiagnosticResultDao,
  private val benchmarkRunDao: BenchmarkRunDao,
) {
  val fpsSessions: Flow<List<FpsSessionEntity>> = fpsSessionDao.observeAllSessions()
  val diagnosticResults: Flow<List<DiagnosticResultEntity>> = diagnosticResultDao.observeAllResults()
  val benchmarkRuns: Flow<List<BenchmarkRunEntity>> = benchmarkRunDao.observeAllRuns()

  suspend fun saveFpsSession(session: FpsSessionEntity): Long =
    fpsSessionDao.insertSession(session)

  suspend fun deleteFpsSession(id: Long) = fpsSessionDao.deleteSession(id)

  suspend fun saveDiagnosticResult(result: DiagnosticResultEntity) =
    diagnosticResultDao.upsertResult(result)

  suspend fun saveDiagnosticResults(results: List<DiagnosticResultEntity>) =
    diagnosticResultDao.upsertAll(results)

  suspend fun saveBenchmarkRun(run: BenchmarkRunEntity): Long = benchmarkRunDao.insertRun(run)

  suspend fun clearAllLocalData() {
    fpsSessionDao.clearAll()
    diagnosticResultDao.clearAll()
    benchmarkRunDao.clearAll()
  }
}
