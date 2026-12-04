package com.example.ui

import android.app.Application
import android.content.Context
import android.hardware.Sensor
import android.os.BatteryManager
import android.os.PowerManager
import android.view.Window
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.FPScopeApplication
import com.example.data.local.BenchmarkRunEntity
import com.example.data.local.DiagnosticResultEntity
import com.example.data.local.DiagnosticStatus
import com.example.data.local.FpsSessionEntity
import com.example.data.preferences.FpsEngineMode
import com.example.data.preferences.UserSettings
import com.example.diagnostics.BatteryMonitor
import com.example.diagnostics.BatteryTelemetry
import com.example.diagnostics.BenchmarkEngine
import com.example.diagnostics.ConnectivityMonitor
import com.example.diagnostics.ConnectivitySnapshot
import com.example.diagnostics.HardwareInfoProvider
import com.example.diagnostics.HardwareSnapshot
import com.example.diagnostics.PhysicalTestHelpers
import com.example.diagnostics.SensorHardwareInfo
import com.example.diagnostics.SensorLiveReadings
import com.example.diagnostics.SensorMonitor
import com.example.diagnostics.SpeakerChannel
import com.example.fps.FpsLiveTelemetry
import com.example.fps.FpsMonitorEngine
import com.example.fps.FpsWorkloadMode
import com.example.service.FloatingFpsOverlayService
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class HealthSummary(
  val conditionLabel: String,
  val scorePercent: Int,
  val passedCount: Int,
  val failedCount: Int,
  val unsupportedCount: Int,
  val untestedCount: Int,
  val totalCount: Int,
)

data class BenchmarkLiveState(
  val isRunning: Boolean = false,
  val currentPhase: String = "Ready",
  val progress: Float = 0f,
  val singleCoreScore: Int? = null,
  val multiCoreScore: Int? = null,
  val renderAvgFps: Float? = null,
  val storageWriteMb: Float? = null,
  val storageReadMb: Float? = null,
  val compositeScore: Int? = null,
  val isRenderStressActive: Boolean = false,
  val lastError: String? = null,
)

data class PhysicalButtonTestState(
  val volumeUpPressed: Boolean = false,
  val volumeDownPressed: Boolean = false,
  val powerCycleObserved: Boolean = false,
  val awaitingPowerCycle: Boolean = false,
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

  private val app = application as FPScopeApplication
  private val repository = app.repository
  private val prefsRepo = app.preferencesRepository

  private val hardwareProvider = HardwareInfoProvider(application)
  private val batteryMonitor = BatteryMonitor(application)
  private val sensorMonitor = SensorMonitor(application)
  private val connectivityMonitor = ConnectivityMonitor(application)
  private val benchmarkEngine = BenchmarkEngine(application)
  val physicalHelpers = PhysicalTestHelpers(application)
  val fpsEngine = FpsMonitorEngine(application)

  val settings: StateFlow<UserSettings> =
    prefsRepo.settingsFlow.stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

  val fpsTelemetry: StateFlow<FpsLiveTelemetry> = fpsEngine.telemetry

  val battery: StateFlow<BatteryTelemetry> =
    batteryMonitor.observeBattery().stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      BatteryTelemetry(),
    )

  val overlayRunning: StateFlow<Boolean> = FloatingFpsOverlayService.isRunning

  private val _hardware = MutableStateFlow<HardwareSnapshot?>(null)
  val hardware: StateFlow<HardwareSnapshot?> = _hardware.asStateFlow()

  private val _connectivity = MutableStateFlow<ConnectivitySnapshot?>(null)
  val connectivity: StateFlow<ConnectivitySnapshot?> = _connectivity.asStateFlow()

  private val _sensorInventory = MutableStateFlow<List<SensorHardwareInfo>>(emptyList())
  val sensorInventory: StateFlow<List<SensorHardwareInfo>> = _sensorInventory.asStateFlow()

  private val _sensorLive = MutableStateFlow(SensorLiveReadings())
  val sensorLive: StateFlow<SensorLiveReadings> = _sensorLive.asStateFlow()

  private var sensorStreamJob: Job? = null

  private val _gpsTestResult = MutableStateFlow<String?>(null)
  val gpsTestResult: StateFlow<String?> = _gpsTestResult.asStateFlow()

  private val _isQuickDiagRunning = MutableStateFlow(false)
  val isQuickDiagRunning: StateFlow<Boolean> = _isQuickDiagRunning.asStateFlow()

  private val _benchmarkState = MutableStateFlow(BenchmarkLiveState())
  val benchmarkState: StateFlow<BenchmarkLiveState> = _benchmarkState.asStateFlow()

  private val _buttonTestState = MutableStateFlow(PhysicalButtonTestState())
  val buttonTestState: StateFlow<PhysicalButtonTestState> = _buttonTestState.asStateFlow()

  private val _micLevelDb = MutableStateFlow(0f)
  val micLevelDb: StateFlow<Float> = _micLevelDb.asStateFlow()
  private var micJob: Job? = null

  private val _isTorchOn = MutableStateFlow(false)
  val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

  val fpsSessions: StateFlow<List<FpsSessionEntity>> =
    repository.fpsSessions.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val benchmarkRuns: StateFlow<List<BenchmarkRunEntity>> =
    repository.benchmarkRuns.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      emptyList(),
    )

  val diagnosticResults: StateFlow<List<DiagnosticResultEntity>> =
    repository.diagnosticResults.stateIn(
      viewModelScope,
      SharingStarted.Eagerly,
      defaultDiagnosticCatalog(),
    )

  val healthSummary: StateFlow<HealthSummary> =
    diagnosticResults
      .combine(MutableStateFlow(Unit)) { list, _ -> computeHealthSummary(list) }
      .stateIn(
        viewModelScope,
        SharingStarted.Eagerly,
        computeHealthSummary(defaultDiagnosticCatalog()),
      )

  init {
    viewModelScope.launch {
      // Seed catalog if database is empty
      repository.diagnosticResults.collectLatest { existing ->
        if (existing.isEmpty()) {
          repository.saveDiagnosticResults(defaultDiagnosticCatalog())
        }
      }
    }
    viewModelScope.launch {
      settings.collectLatest { s -> fpsEngine.setEngineMode(s.fpsEngineMode) }
    }
    refreshSystemSnapshots()
    // Periodic lightweight memory & thermal refresh while app is open
    viewModelScope.launch {
      while (true) {
        delay(2500L)
        _hardware.value = hardwareProvider.collectSnapshot()
      }
    }
  }

  fun refreshSystemSnapshots() {
    viewModelScope.launch {
      _hardware.value = hardwareProvider.collectSnapshot()
      _connectivity.value = connectivityMonitor.inspectAll()
      _sensorInventory.value = sensorMonitor.getHardwareInventory()
    }
  }

  fun startSensorMonitoring() {
    if (sensorStreamJob?.isActive == true) return
    sensorStreamJob =
      viewModelScope.launch {
        sensorMonitor.observeSensors().collectLatest { readings -> _sensorLive.value = readings }
      }
  }

  fun stopSensorMonitoring() {
    sensorStreamJob?.cancel()
    sensorStreamJob = null
  }

  fun startFpsMonitoring(window: Window?) {
    fpsEngine.applyPreferredRefreshRate(window, settings.value.preferHighRefreshRate)
    fpsEngine.start(window)
  }

  fun stopFpsMonitoring() {
    fpsEngine.stop()
  }

  fun setWorkloadMode(mode: FpsWorkloadMode) {
    fpsEngine.setWorkloadMode(mode)
  }

  fun toggleFpsRecording() {
    val current = fpsTelemetry.value
    if (!current.isMonitoring) return
    if (current.isRecording) {
      val snapshot = fpsEngine.stopRecording()
      viewModelScope.launch {
        repository.saveFpsSession(
          FpsSessionEntity(
            durationSeconds = snapshot.recordingSeconds.coerceAtLeast(1),
            modeLabel = snapshot.workloadMode.label,
            engineLabel = snapshot.engineMode.label,
            displayRefreshHz = snapshot.displayRefreshHz.roundToInt(),
            avgFps = snapshot.avgFps,
            minFps = snapshot.minFps,
            maxFps = snapshot.maxFps,
            avgFrameTimeMs = snapshot.frameTimeMs,
            stabilityPercent = snapshot.stabilityPercent,
            jankFramesCount = snapshot.jankFramesCount,
          )
        )
      }
    } else {
      fpsEngine.startRecording()
    }
  }

  fun deleteFpsSession(id: Long) {
    viewModelScope.launch { repository.deleteFpsSession(id) }
  }

  fun runQuickDiagnostic() {
    if (_isQuickDiagRunning.value) return
    viewModelScope.launch {
      _isQuickDiagRunning.value = true
      val hw = hardwareProvider.collectSnapshot()
      _hardware.value = hw
      val conn = connectivityMonitor.inspectAll()
      _connectivity.value = conn
      val sensors = sensorMonitor.getHardwareInventory()
      _sensorInventory.value = sensors
      val batt = battery.value

      val updates = mutableListOf<DiagnosticResultEntity>()
      val existingMap = diagnosticResults.value.associateBy { it.testId }

      fun upsert(
        id: String,
        status: DiagnosticStatus,
        summary: String,
        details: String? = null,
      ) {
        val base =
          existingMap[id]
            ?: defaultDiagnosticCatalog().first { it.testId == id }
        updates.add(
          base.copy(
            status = status,
            summary = summary,
            details = details ?: base.details,
            updatedAtMillis = System.currentTimeMillis(),
          )
        )
      }

      // Display Refresh Rate
      upsert(
        id = DiagnosticTestIds.DISPLAY_REFRESH_RATE,
        status = DiagnosticStatus.PASSED,
        summary =
          "Active ${hw.display.currentRefreshRateHz.roundToInt()}Hz • Supported: ${
            hw.display.supportedRefreshRatesHz.joinToString("/") { "${it}Hz" }
          }",
        details =
          "Resolution ${hw.display.widthPx}×${hw.display.heightPx} @ ${hw.display.densityDpi}dpi • HDR: ${if (hw.display.hdrSupported) "Yes" else "No"}",
      )

      // Processor & GPU
      upsert(
        id = DiagnosticTestIds.HARDWARE_PROCESSOR_GPU,
        status = DiagnosticStatus.PASSED,
        summary = "${hw.socName} (${hw.cpuCores} cores) • ${hw.gpuRenderer}",
        details = "ABIs: ${hw.abis} • GPU Vendor: ${hw.gpuVendor}",
      )

      // Memory & Storage
      upsert(
        id = DiagnosticTestIds.HARDWARE_MEMORY_STORAGE,
        status = if (hw.memory.totalMb > 0 && hw.storage.totalGb > 0f) DiagnosticStatus.PASSED else DiagnosticStatus.FAILED,
        summary =
          "RAM ${String.format(Locale.US, "%.1f", hw.memory.totalMb / 1024f)} GB (${hw.memory.availableMb} MB free) • Storage ${
            String.format(Locale.US, "%.1f", hw.storage.availableGb)
          }/${String.format(Locale.US, "%.1f", hw.storage.totalGb)} GB",
      )

      // Battery
      val battOk = batt.healthLabel == "Good" || batt.healthLabel == "Unknown"
      upsert(
        id = DiagnosticTestIds.BATTERY_HEALTH,
        status = if (battOk) DiagnosticStatus.PASSED else DiagnosticStatus.FAILED,
        summary =
          "${batt.levelPercent}% • ${batt.healthLabel} • ${String.format(Locale.US, "%.1f", batt.temperatureC)}°C • ${batt.voltageMv}mV",
        details =
          "Status: ${batt.statusLabel} (${batt.pluggedSource}) • Cycles: ${batt.cycleCount?.toString() ?: "Not exposed by OS"}",
      )

      // Thermal
      upsert(
        id = DiagnosticTestIds.THERMAL_STATUS,
        status =
          when {
            !hw.thermal.supported -> DiagnosticStatus.UNSUPPORTED
            hw.thermal.statusLevel >= PowerManager.THERMAL_STATUS_SEVERE -> DiagnosticStatus.FAILED
            else -> DiagnosticStatus.PASSED
          },
        summary = hw.thermal.statusLabel,
        details =
          hw.thermal.headroom?.let { "Thermal headroom forecast: ${String.format(Locale.US, "%.2f", it)}" }
            ?: "PowerManager thermal telemetry",
      )

      // Sensors availability
      val sensorIdMap =
        mapOf(
          Sensor.TYPE_ACCELEROMETER to DiagnosticTestIds.SENSOR_ACCELEROMETER,
          Sensor.TYPE_GYROSCOPE to DiagnosticTestIds.SENSOR_GYROSCOPE,
          Sensor.TYPE_PROXIMITY to DiagnosticTestIds.SENSOR_PROXIMITY,
          Sensor.TYPE_LIGHT to DiagnosticTestIds.SENSOR_LIGHT,
          Sensor.TYPE_MAGNETIC_FIELD to DiagnosticTestIds.SENSOR_COMPASS,
        )
      sensors.forEach { info ->
        val testId = sensorIdMap[info.type] ?: return@forEach
        if (!info.isSupported) {
          upsert(testId, DiagnosticStatus.UNSUPPORTED, "Sensor hardware not present on this device")
        } else {
          upsert(
            testId,
            DiagnosticStatus.PASSED,
            "Detected: ${info.name}",
            "Vendor: ${info.vendor} • Range: ${info.maxRange} • Power: ${info.powerMa}mA",
          )
        }
      }

      // Connectivity
      upsert(
        id = DiagnosticTestIds.CONN_WIFI,
        status = if (conn.wifi.hardwareSupported) DiagnosticStatus.PASSED else DiagnosticStatus.UNSUPPORTED,
        summary =
          when {
            !conn.wifi.hardwareSupported -> "Wi-Fi hardware not present"
            conn.wifi.isConnected -> "Connected (${conn.wifi.linkSpeedMbps ?: "--"} Mbps)"
            conn.wifi.isEnabled -> "Enabled (Not connected)"
            else -> "Disabled in system settings"
          },
      )
      upsert(
        id = DiagnosticTestIds.CONN_BLUETOOTH,
        status =
          if (conn.bluetooth.hardwareSupported) DiagnosticStatus.PASSED else DiagnosticStatus.UNSUPPORTED,
        summary =
          when {
            !conn.bluetooth.hardwareSupported -> "Bluetooth hardware not present"
            conn.bluetooth.isEnabled -> "Enabled & ready"
            else -> "Hardware present (Currently off)"
          },
      )
      upsert(
        id = DiagnosticTestIds.CONN_MOBILE,
        status =
          if (conn.mobile.hasTelephonyHardware) DiagnosticStatus.PASSED else DiagnosticStatus.UNSUPPORTED,
        summary = "${conn.mobile.simStateLabel} • ${conn.mobile.operatorName}",
      )
      upsert(
        id = DiagnosticTestIds.CONN_GPS,
        status = if (conn.gps.hardwareSupported) DiagnosticStatus.PASSED else DiagnosticStatus.UNSUPPORTED,
        summary =
          when {
            !conn.gps.hardwareSupported -> "GPS receiver not detected"
            conn.gps.gpsProviderEnabled -> "GPS hardware ready & enabled"
            else -> "GPS hardware present (Location off)"
          },
      )

      // Vibration & Flashlight hardware presence
      if (!physicalHelpers.hasVibrator()) {
        upsert(DiagnosticTestIds.PHYS_VIBRATION, DiagnosticStatus.UNSUPPORTED, "No vibrator hardware detected")
      }
      if (physicalHelpers.findFlashCameraId() == null) {
        upsert(DiagnosticTestIds.PHYS_FLASHLIGHT, DiagnosticStatus.UNSUPPORTED, "No flash LED detected")
      }

      repository.saveDiagnosticResults(updates)
      _isQuickDiagRunning.value = false
    }
  }

  fun recordManualDiagnostic(testId: String, status: DiagnosticStatus, summary: String) {
    viewModelScope.launch {
      val current =
        diagnosticResults.value.firstOrNull { it.testId == testId }
          ?: defaultDiagnosticCatalog().first { it.testId == testId }
      repository.saveDiagnosticResult(
        current.copy(
          status = status,
          summary = summary,
          updatedAtMillis = System.currentTimeMillis(),
        )
      )
    }
  }

  fun runStorageSpeedTest() {
    viewModelScope.launch {
      _benchmarkState.value =
        _benchmarkState.value.copy(
          isRunning = true,
          currentPhase = "Testing Storage I/O (8 MB synced)...",
          progress = 0.5f,
        )
      val res = benchmarkEngine.runStorageIoTest()
      _benchmarkState.value =
        _benchmarkState.value.copy(
          isRunning = false,
          currentPhase = "Storage test complete",
          progress = 1f,
          storageWriteMb = res.writeMbPerSec,
          storageReadMb = res.readMbPerSec,
        )
      recordManualDiagnostic(
        DiagnosticTestIds.PERF_STORAGE_IO,
        if (res.readMbPerSec > 0f) DiagnosticStatus.PASSED else DiagnosticStatus.FAILED,
        "Write ${String.format(Locale.US, "%.1f", res.writeMbPerSec)} MB/s • Read ${
          String.format(Locale.US, "%.1f", res.readMbPerSec)
        } MB/s",
      )
    }
  }

  fun runFullBenchmark(window: Window?) {
    if (_benchmarkState.value.isRunning) return
    viewModelScope.launch {
      val startTemp = battery.value.temperatureC
      _benchmarkState.value =
        BenchmarkLiveState(
          isRunning = true,
          currentPhase = "Phase 1/4: Single-Core CPU Compute",
          progress = 0.05f,
        )

      val singleScore =
        benchmarkEngine.runSingleCoreCpuTest { p ->
          _benchmarkState.value = _benchmarkState.value.copy(progress = 0.05f + p * 0.22f)
        }
      _benchmarkState.value =
        _benchmarkState.value.copy(
          singleCoreScore = singleScore,
          currentPhase = "Phase 2/4: Multi-Core CPU Compute",
          progress = 0.30f,
        )

      val multiScore =
        benchmarkEngine.runMultiCoreCpuTest { p ->
          _benchmarkState.value = _benchmarkState.value.copy(progress = 0.30f + p * 0.25f)
        }
      _benchmarkState.value =
        _benchmarkState.value.copy(
          multiCoreScore = multiScore,
          currentPhase = "Phase 3/4: Storage Sequential I/O",
          progress = 0.58f,
        )

      val storageRes = benchmarkEngine.runStorageIoTest()
      _benchmarkState.value =
        _benchmarkState.value.copy(
          storageWriteMb = storageRes.writeMbPerSec,
          storageReadMb = storageRes.readMbPerSec,
          currentPhase = "Phase 4/4: Live Render FPS Stress (5s)",
          progress = 0.70f,
          isRenderStressActive = true,
        )

      // Measure real render FPS during 5-second stress canvas
      val prevWorkload = fpsTelemetry.value.workloadMode
      val wasMonitoring = fpsTelemetry.value.isMonitoring
      fpsEngine.setWorkloadMode(FpsWorkloadMode.HEAVY_LOAD)
      if (!wasMonitoring) {
        fpsEngine.applyPreferredRefreshRate(window, settings.value.preferHighRefreshRate)
        fpsEngine.start(window)
      }
      fpsEngine.resetStats()
      for (step in 1..25) {
        delay(200L)
        _benchmarkState.value =
          _benchmarkState.value.copy(progress = 0.70f + (step / 25f) * 0.28f)
      }
      val measuredFps =
        fpsTelemetry.value.avgFps.takeIf { it > 1f } ?: fpsTelemetry.value.currentFps.coerceAtLeast(30f)

      fpsEngine.setWorkloadMode(prevWorkload)
      if (!wasMonitoring) fpsEngine.stop()

      val endTemp = battery.value.temperatureC
      val thermalNow = hardwareProvider.readThermal()
      val composite =
        (singleScore * 0.3f +
            multiScore * 0.35f +
            measuredFps * 14f +
            (storageRes.readMbPerSec.coerceAtMost(2000f) * 0.5f))
          .roundToInt()

      _benchmarkState.value =
        BenchmarkLiveState(
          isRunning = false,
          currentPhase = "Benchmark Complete",
          progress = 1f,
          singleCoreScore = singleScore,
          multiCoreScore = multiScore,
          renderAvgFps = measuredFps,
          storageWriteMb = storageRes.writeMbPerSec,
          storageReadMb = storageRes.readMbPerSec,
          compositeScore = composite,
          isRenderStressActive = false,
        )

      recordManualDiagnostic(
        DiagnosticTestIds.PERF_STORAGE_IO,
        if (storageRes.readMbPerSec > 0f) DiagnosticStatus.PASSED else DiagnosticStatus.FAILED,
        "Write ${String.format(Locale.US, "%.1f", storageRes.writeMbPerSec)} MB/s • Read ${
          String.format(Locale.US, "%.1f", storageRes.readMbPerSec)
        } MB/s",
      )

      repository.saveBenchmarkRun(
        BenchmarkRunEntity(
          singleCoreScore = singleScore,
          multiCoreScore = multiScore,
          renderFpsScore = measuredFps,
          storageWriteMbPerSec = storageRes.writeMbPerSec,
          storageReadMbPerSec = storageRes.readMbPerSec,
          compositeScore = composite,
          peakThermalLabel = thermalNow.statusLabel,
          startBatteryTempC = startTemp,
          endBatteryTempC = endTemp,
        )
      )
    }
  }

  fun playSpeakerTone(channel: SpeakerChannel) {
    viewModelScope.launch { physicalHelpers.playSpeakerTestTone(channel) }
  }

  fun triggerVibration(): Boolean = physicalHelpers.triggerVibrationPattern()

  fun toggleTorch(): Boolean {
    val next = !_isTorchOn.value
    val success = physicalHelpers.setTorchEnabled(next)
    if (success) _isTorchOn.value = next
    return success
  }

  fun turnOffTorchIfOn() {
    if (_isTorchOn.value) {
      physicalHelpers.setTorchEnabled(false)
      _isTorchOn.value = false
    }
  }

  fun startMicMonitoring() {
    if (micJob?.isActive == true) return
    micJob =
      viewModelScope.launch {
        physicalHelpers.observeMicrophoneLevelDb().collectLatest { db -> _micLevelDb.value = db }
      }
  }

  fun stopMicMonitoring() {
    micJob?.cancel()
    micJob = null
    _micLevelDb.value = 0f
  }

  fun onHardwareVolumeKey(isVolumeUp: Boolean) {
    val cur = _buttonTestState.value
    _buttonTestState.value =
      if (isVolumeUp) cur.copy(volumeUpPressed = true) else cur.copy(volumeDownPressed = true)
  }

  fun armPowerButtonCheck() {
    _buttonTestState.value = _buttonTestState.value.copy(awaitingPowerCycle = true)
  }

  fun onAppBackgrounded() {
    if (_buttonTestState.value.awaitingPowerCycle) {
      _buttonTestState.value =
        _buttonTestState.value.copy(powerCycleObserved = true, awaitingPowerCycle = false)
    }
  }

  fun resetButtonTest() {
    _buttonTestState.value = PhysicalButtonTestState()
  }

  fun runGpsFixTest() {
    _gpsTestResult.value = "Requesting GPS/GNSS fix..."
    connectivityMonitor.requestSingleGpsFix { summary -> _gpsTestResult.value = summary }
  }

  fun setThemePreference(pref: ThemePreference) {
    viewModelScope.launch { prefsRepo.setThemePreference(pref) }
  }

  fun setFpsEngineMode(mode: FpsEngineMode) {
    viewModelScope.launch { prefsRepo.setFpsEngineMode(mode) }
  }

  fun setPreferHighRefreshRate(window: Window?, enabled: Boolean) {
    viewModelScope.launch {
      prefsRepo.setPreferHighRefreshRate(enabled)
      fpsEngine.applyPreferredRefreshRate(window, enabled)
    }
  }

  fun setOverlayActive(context: Context, enabled: Boolean) {
    viewModelScope.launch {
      prefsRepo.setOverlayEnabled(enabled)
      if (enabled) {
        FloatingFpsOverlayService.start(context)
      } else {
        FloatingFpsOverlayService.stop(context)
      }
    }
  }

  fun clearAllLocalData() {
    viewModelScope.launch {
      repository.clearAllLocalData()
      repository.saveDiagnosticResults(defaultDiagnosticCatalog())
    }
  }

  fun buildPlainTextReport(): String {
    val hw = hardware.value
    val batt = battery.value
    val summary = healthSummary.value
    val results = diagnosticResults.value
    val latestBench = benchmarkRuns.value.firstOrNull()
    val latestFps = fpsSessions.value.firstOrNull()
    val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())

    return buildString {
      appendLine("FPScope — Device Health & Diagnostic Report")
      appendLine("Generated: $dateStr")
      appendLine("============================================")
      if (hw != null) {
        appendLine("Device: ${hw.manufacturer} ${hw.model} (${hw.deviceCode})")
        appendLine("Android: ${hw.androidVersion} (API ${hw.sdkInt}) • Patch: ${hw.securityPatch}")
        appendLine("Processor: ${hw.socName} (${hw.cpuCores} cores)")
        appendLine("GPU: ${hw.gpuRenderer} (${hw.gpuVendor})")
        appendLine("RAM: ${hw.memory.totalMb} MB total / ${hw.memory.availableMb} MB available")
        appendLine(
          "Storage: ${String.format(Locale.US, "%.1f", hw.storage.availableGb)} GB free / ${
            String.format(Locale.US, "%.1f", hw.storage.totalGb)
          } GB total"
        )
        appendLine(
          "Display: ${hw.display.widthPx}x${hw.display.heightPx} • Current ${hw.display.currentRefreshRateHz.roundToInt()}Hz (Supported: ${
            hw.display.supportedRefreshRatesHz.joinToString("/") { "${it}Hz" }
          })"
        )
      }
      appendLine(
        "Battery: ${batt.levelPercent}% • Health: ${batt.healthLabel} • Temp: ${
          String.format(Locale.US, "%.1f", batt.temperatureC)
        }°C • Voltage: ${batt.voltageMv}mV"
      )
      appendLine()
      appendLine("Overall Condition: ${summary.conditionLabel} (${summary.scorePercent}%)")
      appendLine(
        "Passed: ${summary.passedCount} | Failed: ${summary.failedCount} | Unsupported: ${summary.unsupportedCount} | Untested: ${summary.untestedCount}"
      )
      appendLine()
      if (latestFps != null) {
        appendLine(
          "Latest FPS Session: Avg ${String.format(Locale.US, "%.1f", latestFps.avgFps)} FPS (Min ${
            String.format(Locale.US, "%.0f", latestFps.minFps)
          } / Max ${String.format(Locale.US, "%.0f", latestFps.maxFps)}) • Stability ${
            latestFps.stabilityPercent.roundToInt()
          }% @ ${latestFps.displayRefreshHz}Hz"
        )
      }
      if (latestBench != null) {
        appendLine(
          "Latest Benchmark: Composite ${latestBench.compositeScore} (1C: ${latestBench.singleCoreScore}, MC: ${latestBench.multiCoreScore}, Render: ${
            String.format(Locale.US, "%.1f", latestBench.renderFpsScore)
          } FPS, Read: ${String.format(Locale.US, "%.0f", latestBench.storageReadMbPerSec)} MB/s)"
        )
      }
      appendLine()
      appendLine("Diagnostic Details:")
      results.forEach { r ->
        appendLine("- [${r.status.name}] ${r.title}: ${r.summary}")
      }
      appendLine()
      appendLine(
        "Disclaimer: Software diagnostics cannot verify physical part authenticity (OEM vs aftermarket), detect hidden internal liquid/board damage, or measure true chemical battery capacity when Android does not expose it."
      )
    }
  }

  private fun computeHealthSummary(list: List<DiagnosticResultEntity>): HealthSummary {
    val passed = list.count { it.status == DiagnosticStatus.PASSED }
    val failed = list.count { it.status == DiagnosticStatus.FAILED }
    val unsupported = list.count { it.status == DiagnosticStatus.UNSUPPORTED }
    val untested = list.count { it.status == DiagnosticStatus.UNTESTED }
    val evaluated = passed + failed
    val score = if (evaluated > 0) ((passed * 100f) / evaluated).roundToInt() else 0
    val label =
      when {
        evaluated == 0 -> "Not Evaluated"
        failed == 0 && untested <= 3 -> "Excellent"
        failed == 0 -> "Healthy (${untested} Manual Left)"
        failed == 1 && score >= 85 -> "Good (1 Issue)"
        score >= 65 -> "Fair ($failed Issues)"
        else -> "Attention Needed"
      }
    return HealthSummary(
      conditionLabel = label,
      scorePercent = score,
      passedCount = passed,
      failedCount = failed,
      unsupportedCount = unsupported,
      untestedCount = untested,
      totalCount = list.size,
    )
  }

  override fun onCleared() {
    turnOffTorchIfOn()
    stopMicMonitoring()
    stopSensorMonitoring()
    fpsEngine.release()
    super.onCleared()
  }
}
