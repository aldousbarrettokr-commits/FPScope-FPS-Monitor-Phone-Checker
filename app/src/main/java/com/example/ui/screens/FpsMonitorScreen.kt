package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.FpsSessionEntity
import com.example.fps.FpsLiveTelemetry
import com.example.fps.FpsWorkloadMode
import com.example.ui.components.FpsParticleStressCanvas
import com.example.ui.components.FpsSpeedometerGauge
import com.example.ui.components.MetricBadge
import com.example.ui.components.RealtimeFpsChart
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoNumericStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun FpsMonitorScreen(
  telemetry: FpsLiveTelemetry,
  sessions: List<FpsSessionEntity>,
  overlayRunning: Boolean,
  onStartMonitoring: () -> Unit,
  onStopMonitoring: () -> Unit,
  onResetStats: () -> Unit,
  onSelectWorkload: (FpsWorkloadMode) -> Unit,
  onToggleRecording: () -> Unit,
  onDeleteSession: (Long) -> Unit,
  onToggleOverlay: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val semantic = LocalSemanticColors.current
  var showOverlayPermissionNote by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Primary FPS Gauge & Controls
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "FPS MONITOR",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = telemetry.engineMode.label,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
          ) {
            Text(
              text = "Panel ${telemetry.displayRefreshHz.roundToInt()} Hz",
              style = MonoNumericStyle.copy(fontSize = 12.sp),
              color = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }
        }

        Spacer(Modifier.height(12.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          FpsSpeedometerGauge(
            fps = telemetry.currentFps,
            maxScaleHz = telemetry.displayRefreshHz,
            isMonitoring = telemetry.isMonitoring,
            size = 126.dp,
          )
          Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              MetricBadge(
                label = "Avg FPS",
                value = if (telemetry.avgFps > 0f) String.format(Locale.US, "%.1f", telemetry.avgFps) else "--",
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
              )
              MetricBadge(
                label = "Stability",
                value = if (telemetry.isMonitoring) "${telemetry.stabilityPercent.roundToInt()}%" else "--",
                accent =
                  if (telemetry.stabilityPercent >= 85f) semantic.pass else semantic.warn,
                modifier = Modifier.weight(1f),
              )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              MetricBadge(
                label = "Min / Max",
                value =
                  if (telemetry.maxFps > 0f) {
                    "${telemetry.minFps.roundToInt()}/${telemetry.maxFps.roundToInt()}"
                  } else "--",
                accent = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              MetricBadge(
                label = "Frame Time",
                value =
                  if (telemetry.frameTimeMs > 0f) {
                    "${String.format(Locale.US, "%.1f", telemetry.frameTimeMs)}ms"
                  } else "--",
                accent = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        Spacer(Modifier.height(10.dp))
        Text(
          text =
            "Modes: ${
              telemetry.supportedRefreshRates.joinToString(" / ") { "${it}Hz" }
            } • Pipeline: ${
              if (telemetry.renderPipelineMs > 0f) "${String.format(Locale.US, "%.2f", telemetry.renderPipelineMs)}ms" else "--"
            } • Jank: ${telemetry.jankFramesCount}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = { if (telemetry.isMonitoring) onStopMonitoring() else onStartMonitoring() },
            modifier = Modifier.weight(1f).testTag("fps_monitor_start_stop"),
            colors =
              ButtonDefaults.buttonColors(
                containerColor =
                  if (telemetry.isMonitoring) semantic.fail else MaterialTheme.colorScheme.primary
              ),
          ) {
            Icon(
              imageVector = if (telemetry.isMonitoring) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(if (telemetry.isMonitoring) "Stop" else "Start")
          }

          OutlinedButton(
            onClick = onToggleRecording,
            enabled = telemetry.isMonitoring,
            modifier = Modifier.testTag("fps_record_session_button"),
            border =
              if (telemetry.isRecording) BorderStroke(1.dp, semantic.fail) else ButtonDefaults.outlinedButtonBorder(enabled = telemetry.isMonitoring),
          ) {
            Icon(
              imageVector = Icons.Outlined.FiberManualRecord,
              contentDescription = null,
              tint = if (telemetry.isRecording) semantic.fail else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
              if (telemetry.isRecording) "Save (${telemetry.recordingSeconds}s)" else "Record"
            )
          }

          IconButton(
            onClick = onResetStats,
            modifier = Modifier.testTag("fps_reset_button"),
          ) {
            Icon(Icons.Outlined.Refresh, contentDescription = "Reset FPS stats")
          }
        }
      }
    }

    // Real-time Graph Card
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        RealtimeFpsChart(
          samples = telemetry.history,
          refreshRateHz = telemetry.displayRefreshHz,
        )
      }
    }

    // In-App Workload Canvas Card
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "In-App Render Stress Test",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = telemetry.workloadMode.description,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FpsWorkloadMode.entries.forEach { mode ->
            FilterChip(
              selected = telemetry.workloadMode == mode,
              onClick = { onSelectWorkload(mode) },
              label = { Text(mode.label) },
              modifier = Modifier.testTag("workload_${mode.name.lowercase()}"),
            )
          }
        }
        Spacer(Modifier.height(8.dp))
        FpsParticleStressCanvas(
          entityCount = telemetry.workloadMode.entityCount,
          active = telemetry.isMonitoring,
        )
      }
    }

    // Floating Overlay & Measurement Limitations Card
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              Icons.Outlined.Layers,
              contentDescription = "Floating Overlay",
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(20.dp),
            )
            Column {
              Text(
                text = "Floating FPS Pill Overlay",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text =
                  if (Settings.canDrawOverlays(context)) {
                    "Overlay permission granted"
                  } else {
                    "Requires Display Over Other Apps permission"
                  },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          Switch(
            checked = overlayRunning,
            onCheckedChange = { enable ->
              if (enable && !Settings.canDrawOverlays(context)) {
                showOverlayPermissionNote = true
              } else {
                onToggleOverlay(enable)
              }
            },
            modifier = Modifier.testTag("floating_overlay_switch"),
          )
        }

        if (showOverlayPermissionNote && !Settings.canDrawOverlays(context)) {
          Spacer(Modifier.height(10.dp))
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, semantic.cardBorder),
          ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text =
                  "Why this permission is needed: Android requires 'Display over other apps' solely to render the draggable FPS & Hz pill while you switch apps. No screen content is ever read or captured.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Button(
                onClick = {
                  val intent =
                    Intent(
                      Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                      Uri.parse("package:${context.packageName}"),
                    )
                  context.startActivity(intent)
                },
                modifier = Modifier.testTag("grant_overlay_permission_button"),
              ) {
                Text("Open Overlay Settings")
              }
            }
          }
        }

        Spacer(Modifier.height(10.dp))
        Row(
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            Icons.Outlined.Info,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp).padding(top = 2.dp),
          )
          Text(
            text =
              "Note: Without root, Android isolates external app render buffers. FPScope measures true app frame timing via FrameMetrics & Choreographer inside our test workload, and reports active Display Refresh Rate (Hz) & overlay cadence when floating.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }

    // Recorded FPS Sessions History
    item {
      Text(
        text = "Recorded Sessions (${sessions.size})",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }

    if (sessions.isEmpty()) {
      item {
        TelemetryCard(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "No saved sessions yet. Start the monitor and tap Record to save a session report locally.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      items(sessions, key = { it.id }) { session ->
        val dateStr =
          remember(session.timestampMillis) {
            SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(session.timestampMillis))
          }
        TelemetryCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "${session.modeLabel} • ${session.durationSeconds}s",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "$dateStr • ${session.displayRefreshHz}Hz panel • ${session.engineLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            IconButton(onClick = { onDeleteSession(session.id) }) {
              Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete session")
            }
          }
          Spacer(Modifier.height(8.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricBadge(
              label = "Avg FPS",
              value = String.format(Locale.US, "%.1f", session.avgFps),
              accent = MaterialTheme.colorScheme.primary,
              modifier = Modifier.weight(1f),
            )
            MetricBadge(
              label = "Min/Max",
              value = "${session.minFps.roundToInt()}/${session.maxFps.roundToInt()}",
              accent = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            MetricBadge(
              label = "Stability",
              value = "${session.stabilityPercent.roundToInt()}%",
              accent =
                if (session.stabilityPercent >= 85f) semantic.pass else semantic.warn,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
  }
}
