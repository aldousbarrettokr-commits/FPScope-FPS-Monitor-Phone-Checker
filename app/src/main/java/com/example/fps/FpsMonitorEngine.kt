package com.example.fps

import android.content.Context
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.Choreographer
import android.view.Display
import android.view.FrameMetrics
import android.view.Window
import com.example.data.preferences.FpsEngineMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class FpsWorkloadMode(val label: String, val entityCount: Int, val description: String) {
  PASSIVE_UI("UI Idle / Live", 0, "Measures actual app UI frame callbacks during normal interaction"),
  LIGHT_60("Light Canvas (80)", 80, "Lightweight 2D vector particle field to verify baseline smoothness"),
  MEDIUM_120("High-Refresh Stress (260)", 260, "Tests 90/120/144Hz stability with physics & trail rendering"),
  HEAVY_LOAD("Heavy Render (650)", 650, "Intensive multi-layer canvas workload to expose frame drops & thermal throttling"),
}

data class FpsSample(
  val fps: Float,
  val frameTimeMs: Float,
  val renderDurationMs: Float,
  val isJank: Boolean,
)

data class FpsLiveTelemetry(
  val isMonitoring: Boolean = false,
  val isRecording: Boolean = false,
  val recordingSeconds: Int = 0,
  val currentFps: Float = 0f,
  val avgFps: Float = 0f,
  val minFps: Float = 0f,
  val maxFps: Float = 0f,
  val frameTimeMs: Float = 0f,
  val renderPipelineMs: Float = 0f,
  val stabilityPercent: Float = 100f,
  val jankFramesCount: Int = 0,
  val displayRefreshHz: Float = 60f,
  val supportedRefreshRates: List<Int> = listOf(60),
  val engineMode: FpsEngineMode = FpsEngineMode.HYBRID_FRAMEMETRICS,
  val workloadMode: FpsWorkloadMode = FpsWorkloadMode.LIGHT_60,
  val history: List<FpsSample> = emptyList(),
)

class FpsMonitorEngine(private val context: Context) {

  private val _telemetry = MutableStateFlow(FpsLiveTelemetry())
  val telemetry: StateFlow<FpsLiveTelemetry> = _telemetry.asStateFlow()

  private val displayManager = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
  private val mainHandler = Handler(Looper.getMainLooper())

  private var metricsThread: HandlerThread? = null
  private var metricsHandler: Handler? = null
  private var attachedWindow: Window? = null

  private var isRunning = false
  private var isRecording = false
  private var recordingStartMs = 0L

  private var lastFrameNanos = 0L
  private val recentIntervalsMs = ArrayDeque<Float>(120)
  private val sessionFpsWindow = ArrayList<Float>(512)
  private val historyQueue = ArrayDeque<FpsSample>(90)

  @Volatile private var latestRenderPipelineMs = 0f
  private var jankCount = 0
  private var lastUiEmitMs = 0L

  private val displayListener =
    object : DisplayManager.DisplayListener {
      override fun onDisplayAdded(displayId: Int) = refreshDisplaySpecs()

      override fun onDisplayRemoved(displayId: Int) = refreshDisplaySpecs()

      override fun onDisplayChanged(displayId: Int) {
        if (displayId == Display.DEFAULT_DISPLAY) refreshDisplaySpecs()
      }
    }

  private val frameMetricsListener =
    Window.OnFrameMetricsAvailableListener { _, frameMetrics, _ ->
      if (!isRunning) return@OnFrameMetricsAvailableListener
      val totalNanos = frameMetrics.getMetric(FrameMetrics.TOTAL_DURATION)
      if (totalNanos > 0) {
        val totalMs = totalNanos / 1_000_000f
        latestRenderPipelineMs = totalMs
        val budgetMs = 1000f / _telemetry.value.displayRefreshHz.coerceAtLeast(30f)
        if (totalMs > budgetMs * 1.25f) {
          jankCount++
        }
      }
    }

  private val choreographerCallback =
    object : Choreographer.FrameCallback {
      override fun doFrame(frameTimeNanos: Long) {
        if (!isRunning) return
        if (lastFrameNanos > 0L) {
          val deltaMs = (frameTimeNanos - lastFrameNanos) / 1_000_000f
          if (deltaMs in 1f..500f) {
            if (recentIntervalsMs.size >= 45) recentIntervalsMs.removeFirst()
            recentIntervalsMs.addLast(deltaMs)

            val nowMs = System.currentTimeMillis()
            if (nowMs - lastUiEmitMs >= 160L) {
              lastUiEmitMs = nowMs
              emitSnapshot(latestIntervalMs = deltaMs, nowMs = nowMs)
            }
          }
        }
        lastFrameNanos = frameTimeNanos
        Choreographer.getInstance().postFrameCallback(this)
      }
    }

  init {
    refreshDisplaySpecs()
    displayManager.registerDisplayListener(displayListener, mainHandler)
  }

  fun refreshDisplaySpecs() {
    val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY)
    val currentHz = display?.mode?.refreshRate ?: display?.refreshRate ?: 60f
    val supported =
      display?.supportedModes
        ?.map { it.refreshRate.roundToInt() }
        ?.distinct()
        ?.sorted()
        ?: listOf(currentHz.roundToInt())
    _telemetry.value =
      _telemetry.value.copy(
        displayRefreshHz = currentHz,
        supportedRefreshRates = supported,
      )
  }

  fun applyPreferredRefreshRate(window: Window?, preferHigh: Boolean) {
    if (window == null) return
    val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return
    val params = window.attributes
    if (preferHigh) {
      val bestMode =
        display.supportedModes.maxWithOrNull(
          compareBy<Display.Mode> { it.refreshRate }.thenBy { it.physicalWidth * it.physicalHeight }
        )
      if (bestMode != null) {
        params.preferredDisplayModeId = bestMode.modeId
      }
    } else {
      params.preferredDisplayModeId = 0
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      params.preferredRefreshRate = if (preferHigh) {
        display.supportedModes.maxOfOrNull { it.refreshRate } ?: 0f
      } else {
        0f
      }
    }
    window.attributes = params
    refreshDisplaySpecs()
  }

  fun setEngineMode(mode: FpsEngineMode) {
    _telemetry.value = _telemetry.value.copy(engineMode = mode)
  }

  fun setWorkloadMode(mode: FpsWorkloadMode) {
    _telemetry.value = _telemetry.value.copy(workloadMode = mode)
  }

  fun start(window: Window?) {
    if (isRunning) return
    isRunning = true
    lastFrameNanos = 0L
    lastUiEmitMs = 0L
    recentIntervalsMs.clear()
    refreshDisplaySpecs()

    if (window != null && attachedWindow !== window) {
      attachedWindow = window
      val thread = HandlerThread("FPScopeFrameMetrics").apply { start() }
      metricsThread = thread
      val handler = Handler(thread.looper)
      metricsHandler = handler
      runCatching { window.addOnFrameMetricsAvailableListener(frameMetricsListener, handler) }
    }

    _telemetry.value = _telemetry.value.copy(isMonitoring = true)
    mainHandler.post { Choreographer.getInstance().postFrameCallback(choreographerCallback) }
  }

  fun stop() {
    isRunning = false
    isRecording = false
    mainHandler.post { Choreographer.getInstance().removeFrameCallback(choreographerCallback) }
    attachedWindow?.let { w ->
      runCatching { w.removeOnFrameMetricsAvailableListener(frameMetricsListener) }
    }
    attachedWindow = null
    metricsThread?.quitSafely()
    metricsThread = null
    metricsHandler = null
    _telemetry.value = _telemetry.value.copy(isMonitoring = false, isRecording = false)
  }

  fun resetStats() {
    sessionFpsWindow.clear()
    historyQueue.clear()
    recentIntervalsMs.clear()
    jankCount = 0
    latestRenderPipelineMs = 0f
    _telemetry.value =
      _telemetry.value.copy(
        avgFps = 0f,
        minFps = 0f,
        maxFps = 0f,
        stabilityPercent = 100f,
        jankFramesCount = 0,
        history = emptyList(),
      )
  }

  fun startRecording() {
    resetStats()
    isRecording = true
    recordingStartMs = System.currentTimeMillis()
    _telemetry.value = _telemetry.value.copy(isRecording = true, recordingSeconds = 0)
  }

  fun stopRecording(): FpsLiveTelemetry {
    isRecording = false
    val finalSnapshot = _telemetry.value.copy(isRecording = false)
    _telemetry.value = finalSnapshot
    return finalSnapshot
  }

  fun release() {
    stop()
    runCatching { displayManager.unregisterDisplayListener(displayListener) }
  }

  private fun emitSnapshot(latestIntervalMs: Float, nowMs: Long) {
    if (recentIntervalsMs.isEmpty()) return
    val avgInterval = recentIntervalsMs.average().toFloat().coerceAtLeast(1f)
    val measuredFps = (1000f / avgInterval).coerceIn(1f, 360f)

    if (sessionFpsWindow.size >= 600) sessionFpsWindow.removeAt(0)
    sessionFpsWindow.add(measuredFps)

    val avgFps = sessionFpsWindow.average().toFloat()
    val minFps = sessionFpsWindow.minOrNull() ?: measuredFps
    val maxFps = sessionFpsWindow.maxOrNull() ?: measuredFps

    // Stability based on coefficient of variation across recent FPS samples
    val stability =
      if (sessionFpsWindow.size >= 3 && avgFps > 1f) {
        val variance = sessionFpsWindow.map { (it - avgFps).pow(2) }.average()
        val stdDev = sqrt(variance).toFloat()
        val cv = (stdDev / avgFps) * 100f
        (100f - cv * 1.4f).coerceIn(0f, 100f)
      } else {
        100f
      }

    val refreshHz = _telemetry.value.displayRefreshHz.coerceAtLeast(30f)
    val budgetMs = 1000f / refreshHz
    val renderMs =
      if (_telemetry.value.engineMode == FpsEngineMode.HYBRID_FRAMEMETRICS && latestRenderPipelineMs > 0f) {
        latestRenderPipelineMs
      } else {
        latestIntervalMs
      }
    val isJank = latestIntervalMs > budgetMs * 1.3f

    if (historyQueue.size >= 90) historyQueue.removeFirst()
    historyQueue.addLast(
      FpsSample(
        fps = measuredFps,
        frameTimeMs = latestIntervalMs,
        renderDurationMs = renderMs,
        isJank = isJank,
      )
    )

    val recSec = if (isRecording) ((nowMs - recordingStartMs) / 1000L).toInt() else 0

    _telemetry.value =
      _telemetry.value.copy(
        isMonitoring = isRunning,
        isRecording = isRecording,
        recordingSeconds = recSec,
        currentFps = measuredFps,
        avgFps = avgFps,
        minFps = minFps,
        maxFps = maxFps,
        frameTimeMs = avgInterval,
        renderPipelineMs = renderMs,
        stabilityPercent = stability,
        jankFramesCount = jankCount,
        history = historyQueue.toList(),
      )
  }
}
