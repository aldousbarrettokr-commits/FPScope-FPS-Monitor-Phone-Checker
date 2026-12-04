package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.diagnostics.BatteryTelemetry
import com.example.diagnostics.HardwareSnapshot
import com.example.fps.FpsLiveTelemetry
import com.example.ui.HealthSummary
import com.example.ui.components.HealthRingGauge
import com.example.ui.components.MetricBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoNumericStyle
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
  hardware: HardwareSnapshot?,
  battery: BatteryTelemetry,
  fps: FpsLiveTelemetry,
  healthSummary: HealthSummary,
  isQuickDiagRunning: Boolean,
  onRunQuickDiagnostic: () -> Unit,
  onToggleLiveFps: () -> Unit,
  onNavigateFps: () -> Unit,
  onNavigateChecker: () -> Unit,
  onNavigateReports: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val semantic = LocalSemanticColors.current

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Device Identity & Live FPS Bar
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "DEVICE OVERVIEW",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(2.dp))
            Text(
              text =
                hardware?.let { "${it.manufacturer} ${it.model}" } ?: "Detecting device...",
              style = MaterialTheme.typography.headlineMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                hardware?.let { "Android ${it.androidVersion} (API ${it.sdkInt}) • ${it.socName}" }
                  ?: "Loading hardware specs",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
          ) {
            Column(
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = "${fps.displayRefreshHz.roundToInt()} Hz",
                style = MonoNumericStyle.copy(fontSize = 15.sp),
                color = MaterialTheme.colorScheme.secondary,
              )
              Text(
                text = "DISPLAY",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Spacer(Modifier.height(12.dp))

        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, semantic.cardBorder),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (fps.isMonitoring) semantic.pass else semantic.muted)
              )
              Column {
                Text(
                  text =
                    if (fps.isMonitoring) {
                      "${fps.currentFps.roundToInt()} FPS • ${String.format(Locale.US, "%.1f", fps.frameTimeMs)} ms"
                    } else {
                      "FPS Monitor Idle"
                    },
                  style = MonoNumericStyle.copy(fontSize = 14.sp),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    if (fps.isMonitoring) fps.engineMode.label
                    else "Tap Start or open FPS tab to measure",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            OutlinedButton(
              onClick = onToggleLiveFps,
              modifier = Modifier.testTag("dashboard_toggle_fps_button"),
              contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
              Icon(
                imageVector = if (fps.isMonitoring) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                contentDescription = if (fps.isMonitoring) "Stop FPS" else "Start FPS",
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(4.dp))
              Text(if (fps.isMonitoring) "Stop" else "Start")
            }
          }
        }
      }
    }

    // Overall Phone Health & Quick Diagnostic
    item {
      TelemetryCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onNavigateReports,
      ) {
        HealthRingGauge(
          scorePercent = healthSummary.scorePercent,
          conditionLabel = healthSummary.conditionLabel,
        )
        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          MetricBadge(
            label = "Passed",
            value = "${healthSummary.passedCount}",
            accent = semantic.pass,
            modifier = Modifier.weight(1f),
          )
          MetricBadge(
            label = "Failed",
            value = "${healthSummary.failedCount}",
            accent = semantic.fail,
            modifier = Modifier.weight(1f),
          )
          MetricBadge(
            label = "Untested",
            value = "${healthSummary.untestedCount}",
            accent = semantic.warn,
            modifier = Modifier.weight(1f),
          )
          MetricBadge(
            label = "N/A",
            value = "${healthSummary.unsupportedCount}",
            accent = semantic.muted,
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = onRunQuickDiagnostic,
            enabled = !isQuickDiagRunning,
            modifier = Modifier.weight(1f).testTag("quick_diagnostic_button"),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
          ) {
            if (isQuickDiagRunning) {
              CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
              Spacer(Modifier.width(8.dp))
              Text("Scanning...")
            } else {
              Icon(Icons.Outlined.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("Quick Diagnostic", fontWeight = FontWeight.SemiBold)
            }
          }
          OutlinedButton(
            onClick = onNavigateChecker,
            modifier = Modifier.testTag("open_checker_button"),
          ) {
            Icon(Icons.Outlined.Checklist, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("All Tests")
          }
        }
      }
    }

    // CPU & RAM Information Card
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            Icons.Outlined.Memory,
            contentDescription = "CPU and RAM",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = "CPU, GPU & Memory",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        Spacer(Modifier.height(10.dp))
        if (hardware != null) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            MetricBadge(
              label = "CPU Cores",
              value = "${hardware.cpuCores} Cores",
              accent = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f),
            )
            MetricBadge(
              label = "Thermal",
              value = hardware.thermal.statusLabel.substringBefore(" "),
              accent =
                if (hardware.thermal.statusLevel >= 3) semantic.fail else MaterialTheme.colorScheme.secondary,
              modifier = Modifier.weight(1f),
            )
          }
          Spacer(Modifier.height(8.dp))
          Text(
            text = "GPU: ${hardware.gpuRenderer}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "RAM (${hardware.memory.usedMb} / ${hardware.memory.totalMb} MB)",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "${hardware.memory.usedPercent.roundToInt()}%",
              style = MonoNumericStyle.copy(fontSize = 12.sp),
              color = MaterialTheme.colorScheme.primary,
            )
          }
          Spacer(Modifier.height(5.dp))
          LinearProgressIndicator(
            progress = { (hardware.memory.usedPercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
          )
          Spacer(Modifier.height(10.dp))
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text =
                "Storage (${String.format(Locale.US, "%.1f", hardware.storage.availableGb)} GB free / ${
                  String.format(Locale.US, "%.1f", hardware.storage.totalGb)
                } GB)",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "${hardware.storage.usedPercent.roundToInt()}%",
              style = MonoNumericStyle.copy(fontSize = 12.sp),
              color = MaterialTheme.colorScheme.secondary,
            )
          }
          Spacer(Modifier.height(5.dp))
          LinearProgressIndicator(
            progress = { (hardware.storage.usedPercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.secondary,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
          )
        }
      }
    }

    // Battery Status Card
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector =
                if (battery.isCharging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd,
              contentDescription = "Battery",
              tint = if (battery.levelPercent <= 20) semantic.warn else semantic.pass,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = "Battery Status",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Text(
            text = "${battery.statusLabel} • ${battery.pluggedSource}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          MetricBadge(
            label = "Charge",
            value = "${battery.levelPercent}%",
            accent = if (battery.levelPercent <= 20) semantic.warn else semantic.pass,
            modifier = Modifier.weight(1f),
          )
          MetricBadge(
            label = "Temp",
            value = "${String.format(Locale.US, "%.1f", battery.temperatureC)}°C",
            accent = if (battery.temperatureC >= 42f) semantic.fail else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
          )
          MetricBadge(
            label = "Voltage",
            value = "${battery.voltageMv}mV",
            accent = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          MetricBadge(
            label = "Health",
            value = battery.healthLabel,
            accent = if (battery.healthLabel == "Good") semantic.pass else semantic.warn,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Quick Navigation to FPS Monitor
    item {
      OutlinedButton(
        onClick = onNavigateFps,
        modifier = Modifier.fillMaxWidth().testTag("dashboard_open_fps_monitor"),
      ) {
        Icon(Icons.Outlined.Speed, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Open FPS Monitor & Frame Graph")
      }
    }
  }
}
