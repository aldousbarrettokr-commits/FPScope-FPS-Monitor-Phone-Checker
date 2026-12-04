package com.example.ui.screens.checker

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.DiagnosticStatus
import com.example.diagnostics.BatteryTelemetry
import com.example.diagnostics.ConnectivitySnapshot
import com.example.diagnostics.HardwareSnapshot
import com.example.ui.DiagnosticTestIds
import com.example.ui.components.MetricBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoNumericStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HardwareDetailPanel(hardware: HardwareSnapshot?) {
  if (hardware == null) return
  TelemetryCard(modifier = Modifier.fillMaxWidth()) {
    Text("System & SoC Specifications", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(10.dp))
    InfoRow("Device", "${hardware.manufacturer} ${hardware.model} (${hardware.deviceCode})")
    InfoRow("OS / Patch", "Android ${hardware.androidVersion} (API ${hardware.sdkInt}) • ${hardware.securityPatch}")
    InfoRow("Processor / SoC", hardware.socName)
    InfoRow("Board / ABI", "${hardware.hardwareBoard} (${hardware.abis})")
    InfoRow("GPU Renderer", hardware.gpuRenderer)
    InfoRow("GPU Vendor", "${hardware.gpuVendor} • ${hardware.gpuVersion}")
    InfoRow(
      "Display",
      "${hardware.display.widthPx}×${hardware.display.heightPx} @ ${hardware.display.densityDpi}dpi • ${
        hardware.display.currentRefreshRateHz.roundToInt()
      }Hz (Modes: ${hardware.display.supportedRefreshRatesHz.joinToString("/") { "${it}Hz" }})",
    )
    InfoRow(
      "RAM",
      "${hardware.memory.totalMb} MB total • ${hardware.memory.availableMb} MB free",
    )
    InfoRow(
      "Internal Storage",
      "${String.format(Locale.US, "%.2f", hardware.storage.availableGb)} GB free / ${
        String.format(Locale.US, "%.2f", hardware.storage.totalGb)
      } GB total",
    )

    val readableFreqs = hardware.cpuCoreFreqs.filter { it.currentMhz != null || it.maxMhz != null }
    Spacer(Modifier.height(8.dp))
    if (readableFreqs.isNotEmpty()) {
      Text(
        text =
          "CPU Core Clocks: " +
            readableFreqs.joinToString(" • ") { f ->
              "C${f.coreIndex}:${f.currentMhz ?: "--"}/${f.maxMhz ?: "--"}MHz"
            },
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    } else {
      Text(
        text = "CPU per-core clock sysfs nodes are restricted on this Android build (non-root).",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun BatteryDetailPanel(battery: BatteryTelemetry) {
  val semantic = LocalSemanticColors.current
  TelemetryCard(modifier = Modifier.fillMaxWidth()) {
    Text("Battery Diagnostics", style = MaterialTheme.typography.titleMedium)
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      MetricBadge("Level", "${battery.levelPercent}%", semantic.pass, Modifier.weight(1f))
      MetricBadge(
        "Temp",
        "${String.format(Locale.US, "%.1f", battery.temperatureC)}°C",
        MaterialTheme.colorScheme.secondary,
        Modifier.weight(1f),
      )
      MetricBadge("Voltage", "${battery.voltageMv}mV", MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
    }
    Spacer(Modifier.height(10.dp))
    InfoRow("Status / Source", "${battery.statusLabel} (${battery.pluggedSource})")
    InfoRow("OS Health", battery.healthLabel)
    InfoRow("Chemistry", battery.technology)
    InfoRow(
      "Cycle Count",
      battery.cycleCount?.toString() ?: "Not exposed by device / Android < 14",
    )
    InfoRow(
      "Charge Counter",
      battery.chargeCounterMah?.let { "$it mAh (current charge)" } ?: "Not exposed by device",
    )
    InfoRow(
      "Current Flow",
      battery.currentNowMa?.let { "$it mA" } ?: "Unavailable",
    )
    Spacer(Modifier.height(6.dp))
    Text(
      text =
        "Note: Android does not expose true chemical battery wear or design mAh capacity on most devices without OEM service access.",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
fun ConnectivityDetailPanel(
  connectivity: ConnectivitySnapshot?,
  gpsTestResult: String?,
  onRefresh: () -> Unit,
  onRunGpsFix: () -> Unit,
  onMarkStatus: (String, DiagnosticStatus, String) -> Unit,
) {
  val btPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
      onRefresh()
    }
  val locationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
      val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
        result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
      if (granted) onRunGpsFix()
    }

  TelemetryCard(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text("Connectivity & Radios", style = MaterialTheme.typography.titleMedium)
      OutlinedButton(onClick = onRefresh) { Text("Refresh") }
    }
    if (connectivity != null) {
      Spacer(Modifier.height(8.dp))
      InfoRow(
        "Wi-Fi",
        buildString {
          append(
            when {
              !connectivity.wifi.hardwareSupported -> "Unsupported"
              connectivity.wifi.isConnected -> "Connected"
              connectivity.wifi.isEnabled -> "Enabled (Idle)"
              else -> "Disabled"
            }
          )
          connectivity.wifi.linkSpeedMbps?.let { append(" • ${it} Mbps") }
          connectivity.wifi.frequencyMhz?.let { append(" • ${it} MHz") }
          connectivity.wifi.rssiDbm?.let { append(" • ${it} dBm") }
          connectivity.wifi.wifiStandardLabel?.let { append(" • $it") }
        },
      )
      InfoRow(
        "Bluetooth",
        when {
          !connectivity.bluetooth.hardwareSupported -> "Unsupported"
          connectivity.bluetooth.isEnabled ->
            "Enabled" +
              (connectivity.bluetooth.bondedDevicesCount?.let { " • $it paired" } ?: "")
          else -> "Disabled"
        },
      )
      if (connectivity.bluetooth.permissionNeededForDetails && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        OutlinedButton(
          onClick = { btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) },
          modifier = Modifier.padding(vertical = 4.dp),
        ) {
          Text("Grant Nearby Devices Permission (Paired Count)")
        }
      }
      InfoRow(
        "Mobile / SIM",
        "${connectivity.mobile.simStateLabel} • Operator: ${connectivity.mobile.operatorName} • Data: ${
          if (connectivity.mobile.isCellularConnected) "Active" else "Inactive"
        }",
      )
      InfoRow(
        "GPS / GNSS",
        when {
          !connectivity.gps.hardwareSupported -> "Unsupported"
          connectivity.gps.gpsProviderEnabled -> "Provider Enabled"
          else -> "Provider Disabled"
        },
      )
      gpsTestResult?.let {
        Text(
          text = it,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.padding(top = 4.dp),
        )
      }
      Spacer(Modifier.height(8.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = {
            locationPermissionLauncher.launch(
              arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
              )
            )
          },
          modifier = Modifier.testTag("test_gps_fix_button"),
        ) {
          Text("Test GPS Fix")
        }
        OutlinedButton(
          onClick = {
            onMarkStatus(
              DiagnosticTestIds.CONN_GPS,
              if (connectivity.gps.hardwareSupported) DiagnosticStatus.PASSED else DiagnosticStatus.UNSUPPORTED,
              gpsTestResult ?: "GPS provider verified",
            )
          }
        ) {
          Text("Mark GPS Pass")
        }
      }
      Text(
        text = "Location permission is used solely on-device to test the GNSS receiver fix.",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp),
      )
    }
  }
}

@Composable
fun InfoRow(label: String, value: String) {
  Row(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.weight(0.38f),
    )
    Text(
      text = value,
      style = MonoNumericStyle.copy(fontSize = MaterialTheme.typography.bodyMedium.fontSize),
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.weight(0.62f),
    )
  }
}
