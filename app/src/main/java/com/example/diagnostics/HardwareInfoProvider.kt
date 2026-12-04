package com.example.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.hardware.display.DisplayManager
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.util.DisplayMetrics
import android.view.Display
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.microedition.khronos.opengles.GL10
import kotlin.math.roundToInt

data class DisplayCapabilities(
  val currentRefreshRateHz: Float,
  val supportedRefreshRatesHz: List<Int>,
  val widthPx: Int,
  val heightPx: Int,
  val densityDpi: Int,
  val hdrSupported: Boolean,
)

data class CpuCoreFreq(
  val coreIndex: Int,
  val currentMhz: Int?,
  val maxMhz: Int?,
)

data class MemorySnapshot(
  val totalMb: Long,
  val availableMb: Long,
  val usedMb: Long,
  val usedPercent: Float,
  val isLowMemory: Boolean,
)

data class StorageSnapshot(
  val totalGb: Float,
  val availableGb: Float,
  val usedGb: Float,
  val usedPercent: Float,
)

data class ThermalSnapshot(
  val statusLabel: String,
  val statusLevel: Int,
  val headroom: Float?,
  val supported: Boolean,
)

data class HardwareSnapshot(
  val manufacturer: String,
  val model: String,
  val brand: String,
  val deviceCode: String,
  val androidVersion: String,
  val sdkInt: Int,
  val securityPatch: String,
  val socName: String,
  val hardwareBoard: String,
  val abis: String,
  val cpuCores: Int,
  val cpuCoreFreqs: List<CpuCoreFreq>,
  val gpuRenderer: String,
  val gpuVendor: String,
  val gpuVersion: String,
  val memory: MemorySnapshot,
  val storage: StorageSnapshot,
  val display: DisplayCapabilities,
  val thermal: ThermalSnapshot,
)

class HardwareInfoProvider(private val context: Context) {

  private var cachedGpuInfo: Triple<String, String, String>? = null

  suspend fun collectSnapshot(): HardwareSnapshot = withContext(Dispatchers.IO) {
    val gpu = cachedGpuInfo ?: probeGpuViaEgl().also { cachedGpuInfo = it }
    val memory = readMemory()
    val storage = readStorage()
    val display = readDisplayCapabilities()
    val thermal = readThermal()
    val coreCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
    val freqs = readCpuFrequencies(coreCount)

    val soc =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val mfg = Build.SOC_MANUFACTURER.takeIf { it != Build.UNKNOWN && it.isNotBlank() }
        val mod = Build.SOC_MODEL.takeIf { it != Build.UNKNOWN && it.isNotBlank() }
        listOfNotNull(mfg, mod).joinToString(" ").ifBlank { readCpuInfoHardware() ?: Build.HARDWARE }
      } else {
        readCpuInfoHardware() ?: Build.HARDWARE
      }

    HardwareSnapshot(
      manufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
      model = Build.MODEL,
      brand = Build.BRAND.replaceFirstChar { it.uppercase() },
      deviceCode = Build.DEVICE,
      androidVersion = Build.VERSION.RELEASE ?: "Unknown",
      sdkInt = Build.VERSION.SDK_INT,
      securityPatch = Build.VERSION.SECURITY_PATCH.ifBlank { "Unavailable" },
      socName = soc,
      hardwareBoard = "${Build.HARDWARE} / ${Build.BOARD}",
      abis = Build.SUPPORTED_ABIS.joinToString(", "),
      cpuCores = coreCount,
      cpuCoreFreqs = freqs,
      gpuRenderer = gpu.first,
      gpuVendor = gpu.second,
      gpuVersion = gpu.third,
      memory = memory,
      storage = storage,
      display = display,
      thermal = thermal,
    )
  }

  fun readMemory(): MemorySnapshot {
    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val info = ActivityManager.MemoryInfo()
    am.getMemoryInfo(info)
    val totalMb = info.totalMem / (1024L * 1024L)
    val availMb = info.availMem / (1024L * 1024L)
    val usedMb = (totalMb - availMb).coerceAtLeast(0L)
    val pct = if (totalMb > 0) (usedMb.toFloat() / totalMb.toFloat()) * 100f else 0f
    return MemorySnapshot(
      totalMb = totalMb,
      availableMb = availMb,
      usedMb = usedMb,
      usedPercent = pct,
      isLowMemory = info.lowMemory,
    )
  }

  fun readStorage(): StorageSnapshot {
    val stat = StatFs(Environment.getDataDirectory().path)
    val totalBytes = stat.totalBytes.toDouble()
    val availBytes = stat.availableBytes.toDouble()
    val usedBytes = (totalBytes - availBytes).coerceAtLeast(0.0)
    val gb = 1024.0 * 1024.0 * 1024.0
    val pct = if (totalBytes > 0) ((usedBytes / totalBytes) * 100.0).toFloat() else 0f
    return StorageSnapshot(
      totalGb = (totalBytes / gb).toFloat(),
      availableGb = (availBytes / gb).toFloat(),
      usedGb = (usedBytes / gb).toFloat(),
      usedPercent = pct,
    )
  }

  fun readDisplayCapabilities(): DisplayCapabilities {
    val dm = context.getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
    val display = dm.getDisplay(Display.DEFAULT_DISPLAY)
    val metrics = DisplayMetrics()
    @Suppress("DEPRECATION")
    display?.getRealMetrics(metrics)

    val currentHz = display?.mode?.refreshRate ?: display?.refreshRate ?: 60f
    val supportedRates =
      display?.supportedModes
        ?.map { it.refreshRate.roundToInt() }
        ?.distinct()
        ?.sorted()
        ?: listOf(currentHz.roundToInt())

    val width = display?.mode?.physicalWidth ?: metrics.widthPixels
    val height = display?.mode?.physicalHeight ?: metrics.heightPixels
    val hdr =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
        @Suppress("DEPRECATION")
        (display?.hdrCapabilities?.supportedHdrTypes?.isNotEmpty() == true)
      } else {
        false
      }

    return DisplayCapabilities(
      currentRefreshRateHz = currentHz,
      supportedRefreshRatesHz = supportedRates,
      widthPx = width,
      heightPx = height,
      densityDpi = metrics.densityDpi,
      hdrSupported = hdr,
    )
  }

  fun readThermal(): ThermalSnapshot {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
      return ThermalSnapshot(
        statusLabel = "Thermal API requires Android 10+",
        statusLevel = -1,
        headroom = null,
        supported = false,
      )
    }
    val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
    val status = pm.currentThermalStatus
    val label =
      when (status) {
        PowerManager.THERMAL_STATUS_NONE -> "Nominal (Cool)"
        PowerManager.THERMAL_STATUS_LIGHT -> "Light Warmth"
        PowerManager.THERMAL_STATUS_MODERATE -> "Moderate Load"
        PowerManager.THERMAL_STATUS_SEVERE -> "Severe Throttling"
        PowerManager.THERMAL_STATUS_CRITICAL -> "Critical Heat"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "Emergency"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "Thermal Shutdown"
        else -> "Unknown ($status)"
      }
    val headroom =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        runCatching { pm.getThermalHeadroom(10).takeIf { !it.isNaN() && it >= 0f } }.getOrNull()
      } else {
        null
      }
    return ThermalSnapshot(
      statusLabel = label,
      statusLevel = status,
      headroom = headroom,
      supported = true,
    )
  }

  fun readCpuFrequencies(coreCount: Int): List<CpuCoreFreq> {
    return (0 until coreCount).map { index ->
      val cur =
        runCatching {
            File("/sys/devices/system/cpu/cpu$index/cpufreq/scaling_cur_freq")
              .takeIf { it.canRead() }
              ?.readText()
              ?.trim()
              ?.toIntOrNull()
              ?.div(1000)
          }
          .getOrNull()
      val max =
        runCatching {
            File("/sys/devices/system/cpu/cpu$index/cpufreq/cpuinfo_max_freq")
              .takeIf { it.canRead() }
              ?.readText()
              ?.trim()
              ?.toIntOrNull()
              ?.div(1000)
          }
          .getOrNull()
      CpuCoreFreq(coreIndex = index, currentMhz = cur, maxMhz = max)
    }
  }

  private fun readCpuInfoHardware(): String? {
    return runCatching {
        val file = File("/proc/cpuinfo")
        if (!file.canRead()) return@runCatching null
        val lines = file.readLines()
        val hw =
          lines.firstOrNull { it.startsWith("Hardware", ignoreCase = true) }?.substringAfter(":")?.trim()
        val model =
          lines.firstOrNull { it.startsWith("model name", ignoreCase = true) }?.substringAfter(":")?.trim()
        hw ?: model
      }
      .getOrNull()
  }

  private fun probeGpuViaEgl(): Triple<String, String, String> {
    return runCatching {
        val dpy = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (dpy == EGL14.EGL_NO_DISPLAY) {
          return Triple("Unavailable", "Unavailable", "Unavailable")
        }
        val vers = IntArray(2)
        if (!EGL14.eglInitialize(dpy, vers, 0, vers, 1)) {
          return Triple("Unavailable", "Unavailable", "Unavailable")
        }
        val configAttrib =
          intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE,
            EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_SURFACE_TYPE,
            EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_NONE,
          )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfig = IntArray(1)
        EGL14.eglChooseConfig(dpy, configAttrib, 0, configs, 0, 1, numConfig, 0)
        val config = configs[0] ?: return Triple("Unavailable", "Unavailable", "Unavailable")

        val surfAttrib = intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE)
        val surf = EGL14.eglCreatePbufferSurface(dpy, config, surfAttrib, 0)
        val ctxAttrib = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
        val ctx = EGL14.eglCreateContext(dpy, config, EGL14.EGL_NO_CONTEXT, ctxAttrib, 0)

        EGL14.eglMakeCurrent(dpy, surf, surf, ctx)
        val renderer = GLES20.glGetString(GL10.GL_RENDERER) ?: "Unavailable"
        val vendor = GLES20.glGetString(GL10.GL_VENDOR) ?: "Unavailable"
        val version = GLES20.glGetString(GL10.GL_VERSION) ?: "Unavailable"

        EGL14.eglMakeCurrent(dpy, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        EGL14.eglDestroySurface(dpy, surf)
        EGL14.eglDestroyContext(dpy, ctx)
        EGL14.eglTerminate(dpy)
        Triple(renderer, vendor, version)
      }
      .getOrDefault(Triple("Unavailable on this device", "Unavailable", "Unavailable"))
  }
}
