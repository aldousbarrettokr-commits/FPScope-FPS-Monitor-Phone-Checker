package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.SdStorage
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.BenchmarkRunEntity
import com.example.diagnostics.BatteryTelemetry
import com.example.diagnostics.HardwareSnapshot
import com.example.ui.BenchmarkLiveState
import com.example.ui.components.FpsParticleStressCanvas
import com.example.ui.components.MetricBadge
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoNumericStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun BenchmarkScreen(
  state: BenchmarkLiveState,
  hardware: HardwareSnapshot?,
  battery: BatteryTelemetry,
  history: List<BenchmarkRunEntity>,
  onRunFullBenchmark: () -> Unit,
  onRunStorageOnly: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val semantic = LocalSemanticColors.current

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Text(
          text = "PERFORMANCE BENCHMARK",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(4.dp))
        Text(
          text = "CPU, Render FPS & Storage Suite",
          style = MaterialTheme.typography.headlineMedium,
        )
        Text(
          text = "Runs genuine single-core compute, multi-core compute, synced 8MB storage I/O, and a 5-second live FPS render test.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))

        if (state.isRunning) {
          Text(
            text = state.currentPhase,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Spacer(Modifier.height(8.dp))
          LinearProgressIndicator(
            progress = { state.progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
          )
          if (state.isRenderStressActive) {
            Spacer(Modifier.height(12.dp))
            FpsParticleStressCanvas(entityCount = 650, active = true)
          }
          Spacer(Modifier.height(12.dp))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Button(
            onClick = onRunFullBenchmark,
            enabled = !state.isRunning,
            modifier = Modifier.weight(1f).testTag("run_full_benchmark_button"),
          ) {
            Icon(Icons.Outlined.Bolt, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(if (state.isRunning) "Running..." else "Full Benchmark")
          }
          OutlinedButton(
            onClick = onRunStorageOnly,
            enabled = !state.isRunning,
            modifier = Modifier.testTag("run_storage_test_button"),
          ) {
            Icon(Icons.Outlined.SdStorage, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text("Storage I/O")
          }
        }
      }
    }

    // Latest / Current Benchmark Scores
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Latest Results", style = MaterialTheme.typography.titleMedium)
          state.compositeScore?.let { score ->
            Text(
              text = "Score: $score",
              style = MonoNumericStyle.copy(fontSize = 18.sp),
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          MetricBadge(
            label = "Single-Core",
            value = state.singleCoreScore?.toString() ?: "--",
            accent = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
          )
          MetricBadge(
            label = "Multi-Core",
            value = state.multiCoreScore?.toString() ?: "--",
            accent = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
          )
          MetricBadge(
            label = "Render FPS",
            value = state.renderAvgFps?.let { String.format(Locale.US, "%.1f", it) } ?: "--",
            accent = semantic.pass,
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          MetricBadge(
            label = "Write Speed",
            value = state.storageWriteMb?.let { "${String.format(Locale.US, "%.1f", it)} MB/s" } ?: "--",
            accent = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
          MetricBadge(
            label = "Read Speed",
            value = state.storageReadMb?.let { "${String.format(Locale.US, "%.1f", it)} MB/s" } ?: "--",
            accent = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Live Thermal & RAM Guard Card
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Text("Thermal & Memory Load", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          MetricBadge(
            label = "Battery Temp",
            value = "${String.format(Locale.US, "%.1f", battery.temperatureC)}°C",
            accent = if (battery.temperatureC >= 42f) semantic.fail else MaterialTheme.colorScheme.secondary,
            modifier = Modifier.weight(1f),
          )
          MetricBadge(
            label = "Thermal API",
            value = hardware?.thermal?.statusLabel?.substringBefore(" ") ?: "--",
            accent =
              if ((hardware?.thermal?.statusLevel ?: 0) >= 3) semantic.fail else semantic.pass,
            modifier = Modifier.weight(1f),
          )
          MetricBadge(
            label = "RAM Used",
            value = hardware?.let { "${it.memory.usedPercent.roundToInt()}%" } ?: "--",
            accent = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
          )
        }
      }
    }

    // Saved History
    item {
      Text(
        text = "Benchmark History (${history.size})",
        style = MaterialTheme.typography.titleLarge,
      )
    }

    if (history.isEmpty()) {
      item {
        TelemetryCard(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = "No benchmark runs recorded yet. Tap Full Benchmark to establish a performance baseline.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else {
      items(history, key = { it.id }) { run ->
        val dateStr =
          remember(run.timestampMillis) {
            SimpleDateFormat("MMM dd, HH:mm", Locale.US).format(Date(run.timestampMillis))
          }
        TelemetryCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Composite ${run.compositeScore} pts",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = dateStr,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Spacer(Modifier.height(6.dp))
          Text(
            text =
              "1C: ${run.singleCoreScore} • MC: ${run.multiCoreScore} • Render: ${
                String.format(Locale.US, "%.1f", run.renderFpsScore)
              } FPS • Read: ${String.format(Locale.US, "%.0f", run.storageReadMbPerSec)} MB/s • Temp: ${
                String.format(Locale.US, "%.1f", run.startBatteryTempC)
              }→${String.format(Locale.US, "%.1f", run.endBatteryTempC)}°C",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}
