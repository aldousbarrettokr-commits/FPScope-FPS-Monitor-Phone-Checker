package com.example.ui

import com.example.data.local.DiagnosticResultEntity
import com.example.data.local.DiagnosticStatus

object DiagnosticTestIds {
  const val DISPLAY_DEAD_PIXEL = "display_dead_pixel"
  const val DISPLAY_MULTITOUCH = "display_multitouch"
  const val DISPLAY_REFRESH_RATE = "display_refresh_rate"

  const val HARDWARE_PROCESSOR_GPU = "hardware_cpu_gpu"
  const val HARDWARE_MEMORY_STORAGE = "hardware_ram_storage"

  const val BATTERY_HEALTH = "battery_health"
  const val THERMAL_STATUS = "thermal_status"

  const val SENSOR_ACCELEROMETER = "sensor_accelerometer"
  const val SENSOR_GYROSCOPE = "sensor_gyroscope"
  const val SENSOR_PROXIMITY = "sensor_proximity"
  const val SENSOR_LIGHT = "sensor_light"
  const val SENSOR_COMPASS = "sensor_compass"

  const val CONN_WIFI = "conn_wifi"
  const val CONN_BLUETOOTH = "conn_bluetooth"
  const val CONN_MOBILE = "conn_mobile"
  const val CONN_GPS = "conn_gps"

  const val PHYS_SPEAKER = "phys_speaker"
  const val PHYS_MICROPHONE = "phys_microphone"
  const val PHYS_VIBRATION = "phys_vibration"
  const val PHYS_CAMERA = "phys_camera"
  const val PHYS_FLASHLIGHT = "phys_flashlight"
  const val PHYS_BUTTONS = "phys_buttons"

  const val PERF_STORAGE_IO = "perf_storage_io"
}

object DiagnosticCategories {
  const val DISPLAY = "Display"
  const val HARDWARE = "Hardware"
  const val BATTERY_THERMAL = "Battery & Thermal"
  const val SENSORS = "Sensors"
  const val CONNECTIVITY = "Connectivity"
  const val PHYSICAL = "Physical Components"
  const val PERFORMANCE = "Performance"
}

fun defaultDiagnosticCatalog(): List<DiagnosticResultEntity> =
  listOf(
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.DISPLAY_DEAD_PIXEL,
      category = DiagnosticCategories.DISPLAY,
      title = "Dead Pixel & Color Uniformity",
      status = DiagnosticStatus.UNTESTED,
      summary = "Run RGB, black & white screen inspection",
      details = "Inspect AMOLED/LCD panel for stuck pixels, burn-in, or tinting.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.DISPLAY_MULTITOUCH,
      category = DiagnosticCategories.DISPLAY,
      title = "Touchscreen & Multi-Touch",
      status = DiagnosticStatus.UNTESTED,
      summary = "Verify multi-finger touch & dead zones",
      details = "Tests simultaneous touch points and digitizer responsiveness.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.DISPLAY_REFRESH_RATE,
      category = DiagnosticCategories.DISPLAY,
      title = "Refresh Rate Detection",
      status = DiagnosticStatus.UNTESTED,
      summary = "Detects supported Hz modes (60/90/120/144Hz)",
      details = "Reads Display.supportedModes via DisplayManager.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.HARDWARE_PROCESSOR_GPU,
      category = DiagnosticCategories.HARDWARE,
      title = "Processor & GPU Verification",
      status = DiagnosticStatus.UNTESTED,
      summary = "Verify SoC, CPU cores & OpenGL ES renderer",
      details = "Confirms chipset and GPU hardware match listing.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.HARDWARE_MEMORY_STORAGE,
      category = DiagnosticCategories.HARDWARE,
      title = "RAM & Internal Storage",
      status = DiagnosticStatus.UNTESTED,
      summary = "Verify total RAM & flash capacity",
      details = "Checks physical memory and usable internal storage.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.BATTERY_HEALTH,
      category = DiagnosticCategories.BATTERY_THERMAL,
      title = "Battery Health & Charging",
      status = DiagnosticStatus.UNTESTED,
      summary = "Voltage, temperature & OS health status",
      details = "Inspects battery telemetry reported by Android BatteryManager.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.THERMAL_STATUS,
      category = DiagnosticCategories.BATTERY_THERMAL,
      title = "Thermal Status & Throttling",
      status = DiagnosticStatus.UNTESTED,
      summary = "Check thermal headroom & heat levels",
      details = "Queries PowerManager thermal status (Android 10+).",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.SENSOR_ACCELEROMETER,
      category = DiagnosticCategories.SENSORS,
      title = "Accelerometer",
      status = DiagnosticStatus.UNTESTED,
      summary = "3-axis tilt & motion sensor",
      details = "Verifies live X/Y/Z acceleration readings.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.SENSOR_GYROSCOPE,
      category = DiagnosticCategories.SENSORS,
      title = "Gyroscope",
      status = DiagnosticStatus.UNTESTED,
      summary = "3-axis rotational velocity sensor",
      details = "Critical for FPS gaming aim & AR orientation.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.SENSOR_PROXIMITY,
      category = DiagnosticCategories.SENSORS,
      title = "Proximity Sensor",
      status = DiagnosticStatus.UNTESTED,
      summary = "Near/far earpiece detection",
      details = "Verifies screen turns off properly during calls.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.SENSOR_LIGHT,
      category = DiagnosticCategories.SENSORS,
      title = "Ambient Light Sensor",
      status = DiagnosticStatus.UNTESTED,
      summary = "Auto-brightness lux sensor",
      details = "Checks live ambient illumination response.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.SENSOR_COMPASS,
      category = DiagnosticCategories.SENSORS,
      title = "Compass / Magnetometer",
      status = DiagnosticStatus.UNTESTED,
      summary = "3-axis magnetic field & heading",
      details = "Verifies navigation compass accuracy.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.CONN_WIFI,
      category = DiagnosticCategories.CONNECTIVITY,
      title = "Wi-Fi Hardware & Link",
      status = DiagnosticStatus.UNTESTED,
      summary = "Adapter state, band & link speed",
      details = "Checks Wi-Fi radio and active connection telemetry.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.CONN_BLUETOOTH,
      category = DiagnosticCategories.CONNECTIVITY,
      title = "Bluetooth Radio",
      status = DiagnosticStatus.UNTESTED,
      summary = "Bluetooth hardware & adapter status",
      details = "Verifies Bluetooth radio availability.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.CONN_MOBILE,
      category = DiagnosticCategories.CONNECTIVITY,
      title = "Mobile Network & SIM",
      status = DiagnosticStatus.UNTESTED,
      summary = "Telephony hardware & SIM readiness",
      details = "Checks SIM reader and cellular modem state.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.CONN_GPS,
      category = DiagnosticCategories.CONNECTIVITY,
      title = "GPS / GNSS Receiver",
      status = DiagnosticStatus.UNTESTED,
      summary = "Location hardware & provider status",
      details = "Verifies GPS module and optional satellite fix.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.PHYS_SPEAKER,
      category = DiagnosticCategories.PHYSICAL,
      title = "Stereo Speakers",
      status = DiagnosticStatus.UNTESTED,
      summary = "Left, right & dual audio channel test",
      details = "Plays clean synthesized tones to check distortion or dead channels.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.PHYS_MICROPHONE,
      category = DiagnosticCategories.PHYSICAL,
      title = "Microphone Input",
      status = DiagnosticStatus.UNTESTED,
      summary = "Live voice decibel & waveform capture",
      details = "Verifies primary microphone audio pickup.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.PHYS_VIBRATION,
      category = DiagnosticCategories.PHYSICAL,
      title = "Vibration / Haptics",
      status = DiagnosticStatus.UNTESTED,
      summary = "Haptic motor pulse verification",
      details = "Tests tactile motor strength and pattern response.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.PHYS_CAMERA,
      category = DiagnosticCategories.PHYSICAL,
      title = "Front & Rear Cameras",
      status = DiagnosticStatus.UNTESTED,
      summary = "Live viewfinder & lens switching",
      details = "Check focus, clarity, and dust spots on front & rear lenses.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.PHYS_FLASHLIGHT,
      category = DiagnosticCategories.PHYSICAL,
      title = "LED Flashlight / Torch",
      status = DiagnosticStatus.UNTESTED,
      summary = "Rear flash LED toggle check",
      details = "Verifies rear LED flash module turns on cleanly.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.PHYS_BUTTONS,
      category = DiagnosticCategories.PHYSICAL,
      title = "Physical Buttons",
      status = DiagnosticStatus.UNTESTED,
      summary = "Volume Up, Volume Down & Power check",
      details = "Detects hardware key presses and lock/wake response.",
    ),
    DiagnosticResultEntity(
      testId = DiagnosticTestIds.PERF_STORAGE_IO,
      category = DiagnosticCategories.PERFORMANCE,
      title = "Storage I/O Speed",
      status = DiagnosticStatus.UNTESTED,
      summary = "Sequential write & read throughput",
      details = "Measures real internal flash write/read speed in MB/s.",
    ),
  )
