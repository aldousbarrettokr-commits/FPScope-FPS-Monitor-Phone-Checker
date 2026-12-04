package com.example.diagnostics

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class StorageBenchmarkResult(
  val writeMbPerSec: Float,
  val readMbPerSec: Float,
)

class BenchmarkEngine(private val context: Context) {

  suspend fun runSingleCoreCpuTest(onProgress: (Float) -> Unit): Int =
    withContext(Dispatchers.Default) {
      onProgress(0.1f)
      val startNs = System.nanoTime()
      var checksum = 0.0
      val iterations = 4
      for (round in 0 until iterations) {
        checksum += cpuKernel(120_000 + round * 17)
        onProgress(0.1f + ((round + 1).toFloat() / iterations) * 0.9f)
      }
      val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000.0).coerceAtLeast(10.0)
      // Reference calibration: ~220ms on modern mid/high cores -> ~1500 pts
      val rawScore = (330_000.0 / elapsedMs).roundToInt()
      if (checksum.isNaN()) 0 else rawScore.coerceIn(100, 9999)
    }

  suspend fun runMultiCoreCpuTest(onProgress: (Float) -> Unit): Int =
    withContext(Dispatchers.Default) {
      val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
      onProgress(0.1f)
      val startNs = System.nanoTime()
      val results = coroutineScope {
        (0 until cores).map { idx ->
          async { cpuKernel(160_000 + idx * 13) }
        }.awaitAll()
      }
      onProgress(1f)
      val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000.0).coerceAtLeast(10.0)
      val workUnits = cores * 160_000.0
      val score = ((workUnits / elapsedMs) * 0.65).roundToInt()
      if (results.any { it.isNaN() }) 0 else score.coerceIn(150, 25000)
    }

  suspend fun runStorageIoTest(): StorageBenchmarkResult =
    withContext(Dispatchers.IO) {
      val tempFile = File(context.cacheDir, "fpscope_io_bench.tmp")
      val totalBytes = 8 * 1024 * 1024 // 8 MB test file
      val chunk = ByteArray(256 * 1024) { idx -> ((idx * 31) and 0xFF).toByte() }
      return@withContext try {
        val writeStart = System.nanoTime()
        FileOutputStream(tempFile).use { fos ->
          var written = 0
          while (written < totalBytes) {
            fos.write(chunk)
            written += chunk.size
          }
          fos.flush()
          runCatching { fos.fd.sync() }
        }
        val writeSec = ((System.nanoTime() - writeStart) / 1_000_000_000.0).coerceAtLeast(0.005)
        val writeMbPerSec = ((totalBytes / (1024.0 * 1024.0)) / writeSec).toFloat()

        val readBuffer = ByteArray(256 * 1024)
        val readStart = System.nanoTime()
        FileInputStream(tempFile).use { fis ->
          while (fis.read(readBuffer) > 0) {
            // consume bytes
          }
        }
        val readSec = ((System.nanoTime() - readStart) / 1_000_000_000.0).coerceAtLeast(0.005)
        val readMbPerSec = ((totalBytes / (1024.0 * 1024.0)) / readSec).toFloat()

        StorageBenchmarkResult(
          writeMbPerSec = writeMbPerSec,
          readMbPerSec = readMbPerSec,
        )
      } catch (_: Exception) {
        StorageBenchmarkResult(0f, 0f)
      } finally {
        runCatching { tempFile.delete() }
      }
    }

  private fun cpuKernel(count: Int): Double {
    var acc = 1.0
    var primes = 0
    for (i in 2 until count) {
      val x = i * 0.00013
      acc += sin(x) * cos(x) + sqrt(i.toDouble()) * 0.001
      if (i % 2 != 0 && i % 3 != 0 && i % 5 != 0) {
        primes++
      }
    }
    return acc + primes
  }
}
