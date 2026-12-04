package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.example.data.local.BenchmarkRunEntity
import com.example.data.local.DiagnosticResultEntity
import com.example.data.local.DiagnosticStatus
import com.example.data.local.FpsSessionEntity
import com.example.diagnostics.BatteryTelemetry
import com.example.diagnostics.HardwareSnapshot
import com.example.ui.HealthSummary
import com.example.ui.components.HealthRingGauge
import com.example.ui.components.MetricBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryCard
import com.example.ui.screens.checker.InfoRow
import com.example.ui.theme.LocalSemanticColors
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ReportsScreen(
  healthSummary: HealthSummary,
  diagnostics: List<DiagnosticResultEntity>,
  hardware: HardwareSnapshot?,
  battery: BatteryTelemetry,
  latestFpsSession: FpsSessionEntity?,
  latestBenchmark: BenchmarkRunEntity?,
  onBuildShareText: () -> String,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val semantic = LocalSemanticColors.current
  var filter by remember { mutableStateOf<DiagnosticStatus?>(null) }

  val filteredDiagnostics =
    remember(diagnostics, filter) {
      if (filter == null) diagnostics else diagnostics.filter { it.status == filter }
    }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    // Overall Phone Health Card
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "SECOND-HAND HEALTH REPORT",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
          Button(
            onClick = {
              val reportText = onBuildShareText()
              val intent =
                Intent(Intent.ACTION_SEND).apply {
                  type = "text/plain"
                  putExtra(Intent.EXTRA_SUBJECT, "FPScope Device Health Report")
                  putExtra(Intent.EXTRA_TEXT, reportText)
                }
              context.startActivity(Intent.createChooser(intent, "Share Diagnostic Report"))
            },
            modifier = Modifier.testTag("share_report_button"),
          ) {
            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Export")
          }
        }
        Spacer(Modifier.height(10.dp))
        HealthRingGauge(
          scorePercent = healthSummary.scorePercent,
          conditionLabel = healthSummary.conditionLabel,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          MetricBadge("Passed", "${healthSummary.passedCount}", semantic.pass, Modifier.weight(1f))
          MetricBadge("Failed", "${healthSummary.failedCount}", semantic.fail, Modifier.weight(1f))
          MetricBadge("Untested", "${healthSummary.untestedCount}", semantic.warn, Modifier.weight(1f))
          MetricBadge("N/A", "${healthSummary.unsupportedCount}", semantic.muted, Modifier.weight(1f))
        }
      }
    }

    // Hardware & Performance Snapshot
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Text("Hardware, FPS & Performance Summary", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (hardware != null) {
          InfoRow("Model", "${hardware.manufacturer} ${hardware.model}")
          InfoRow("SoC / GPU", "${hardware.socName} • ${hardware.gpuRenderer}")
          InfoRow(
            "Memory / Disk",
            "${hardware.memory.totalMb} MB RAM • ${String.format(Locale.US, "%.1f", hardware.storage.totalGb)} GB",
          )
          InfoRow(
            "Display",
            "${hardware.display.widthPx}×${hardware.display.heightPx} • ${
              hardware.display.supportedRefreshRatesHz.joinToString("/") { "${it}Hz" }
            }",
          )
        }
        InfoRow(
          "Battery",
          "${battery.levelPercent}% • ${battery.healthLabel} • ${String.format(Locale.US, "%.1f", battery.temperatureC)}°C",
        )
        InfoRow(
          "Latest FPS Run",
          latestFpsSession?.let {
            "Avg ${String.format(Locale.US, "%.1f", it.avgFps)} FPS (${it.stabilityPercent.roundToInt()}% stable @ ${it.displayRefreshHz}Hz)"
          } ?: "No FPS session recorded yet",
        )
        InfoRow(
          "Latest Benchmark",
          latestBenchmark?.let {
            "Score ${it.compositeScore} (1C:${it.singleCoreScore} / MC:${it.multiCoreScore} / ${
              String.format(Locale.US, "%.1f", it.renderFpsScore)
            } FPS)"
          } ?: "No benchmark recorded yet",
        )
      }
    }

    // Accuracy & Limitation Disclaimer
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          verticalAlignment = Alignment.Top,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            Icons.Outlined.Info,
            contentDescription = "Disclaimer",
            tint = semantic.warn,
            modifier = Modifier.size(18.dp).padding(top = 2.dp),
          )
          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Buyer Verification Limitations",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text =
                "Software diagnostics verify functional hardware behavior observable through Android APIs. They cannot verify physical part authenticity (OEM vs aftermarket screen/battery), detect hidden internal moisture/board damage, or determine true chemical battery capacity when Android does not expose cycle count or mAh wear.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // Filter Chips
    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilterChip(
          selected = filter == null,
          onClick = { filter = null },
          label = { Text("All (${diagnostics.size})") },
        )
        FilterChip(
          selected = filter == DiagnosticStatus.PASSED,
          onClick = { filter = DiagnosticStatus.PASSED },
          label = { Text("Passed (${healthSummary.passedCount})") },
        )
        FilterChip(
          selected = filter == DiagnosticStatus.FAILED,
          onClick = { filter = DiagnosticStatus.FAILED },
          label = { Text("Failed (${healthSummary.failedCount})") },
        )
        FilterChip(
          selected = filter == DiagnosticStatus.UNSUPPORTED,
          onClick = { filter = DiagnosticStatus.UNSUPPORTED },
          label = { Text("Unsupported (${healthSummary.unsupportedCount})") },
        )
        FilterChip(
          selected = filter == DiagnosticStatus.UNTESTED,
          onClick = { filter = DiagnosticStatus.UNTESTED },
          label = { Text("Untested (${healthSummary.untestedCount})") },
        )
      }
    }

    items(filteredDiagnostics, key = { it.testId }) { item ->
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            Text(
              item.summary,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          StatusPill(item.status)
        }
      }
    }
  }
}
