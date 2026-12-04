package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.DiagnosticResultEntity
import com.example.data.local.DiagnosticStatus
import com.example.diagnostics.BatteryTelemetry
import com.example.diagnostics.ConnectivitySnapshot
import com.example.diagnostics.HardwareSnapshot
import com.example.diagnostics.SensorHardwareInfo
import com.example.diagnostics.SensorLiveReadings
import com.example.diagnostics.SpeakerChannel
import com.example.ui.DiagnosticCategories
import com.example.ui.DiagnosticTestIds
import com.example.ui.PhysicalButtonTestState
import com.example.ui.components.StatusPill
import com.example.ui.components.TelemetryCard
import com.example.ui.screens.checker.BatteryDetailPanel
import com.example.ui.screens.checker.CameraXDiagnosticDialog
import com.example.ui.screens.checker.ConnectivityDetailPanel
import com.example.ui.screens.checker.DeadPixelTestDialog
import com.example.ui.screens.checker.HardwareDetailPanel
import com.example.ui.screens.checker.LiveSensorsPanel
import com.example.ui.screens.checker.MultiTouchTestDialog
import com.example.ui.screens.checker.PhysicalComponentsPanel

@Composable
fun PhoneCheckerScreen(
  diagnostics: List<DiagnosticResultEntity>,
  hardware: HardwareSnapshot?,
  battery: BatteryTelemetry,
  connectivity: ConnectivitySnapshot?,
  sensorInventory: List<SensorHardwareInfo>,
  sensorLive: SensorLiveReadings,
  gpsTestResult: String?,
  micLevelDb: Float,
  isTorchOn: Boolean,
  hasFlash: Boolean,
  hasVibrator: Boolean,
  buttonState: PhysicalButtonTestState,
  onRunQuickDiagnostic: () -> Unit,
  onRefreshSnapshots: () -> Unit,
  onStartSensors: () -> Unit,
  onStopSensors: () -> Unit,
  onRunGpsFix: () -> Unit,
  onPlaySpeaker: (SpeakerChannel) -> Unit,
  onStartMic: () -> Unit,
  onStopMic: () -> Unit,
  onTriggerVibration: () -> Unit,
  onToggleTorch: () -> Unit,
  onArmPowerButton: () -> Unit,
  onResetButtons: () -> Unit,
  onRecordResult: (String, DiagnosticStatus, String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tabs = remember {
    listOf(
      "All",
      DiagnosticCategories.DISPLAY,
      DiagnosticCategories.HARDWARE,
      DiagnosticCategories.BATTERY_THERMAL,
      DiagnosticCategories.SENSORS,
      DiagnosticCategories.CONNECTIVITY,
      DiagnosticCategories.PHYSICAL,
    )
  }
  var selectedTab by remember { mutableStateOf("All") }
  var showDeadPixelTest by remember { mutableStateOf(false) }
  var showMultiTouchTest by remember { mutableStateOf(false) }
  var showCameraTest by remember { mutableStateOf(false) }

  if (showDeadPixelTest) {
    DeadPixelTestDialog(
      onComplete = { status, summary ->
        onRecordResult(DiagnosticTestIds.DISPLAY_DEAD_PIXEL, status, summary)
        showDeadPixelTest = false
      },
      onDismiss = { showDeadPixelTest = false },
    )
  }

  if (showMultiTouchTest) {
    MultiTouchTestDialog(
      onComplete = { status, summary ->
        onRecordResult(DiagnosticTestIds.DISPLAY_MULTITOUCH, status, summary)
        showMultiTouchTest = false
      },
      onDismiss = { showMultiTouchTest = false },
    )
  }

  if (showCameraTest) {
    CameraXDiagnosticDialog(
      onComplete = { status, summary ->
        onRecordResult(DiagnosticTestIds.PHYS_CAMERA, status, summary)
        showCameraTest = false
      },
      onDismiss = { showCameraTest = false },
    )
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Phone Checker", style = MaterialTheme.typography.headlineMedium)
          Text(
            "Second-hand buyer inspection & hardware suite",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Button(
          onClick = onRunQuickDiagnostic,
          modifier = Modifier.testTag("checker_auto_scan_button"),
        ) {
          Icon(Icons.Outlined.VerifiedUser, contentDescription = null)
          Spacer(Modifier.width(6.dp))
          Text("Auto Scan")
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        tabs.forEach { tab ->
          FilterChip(
            selected = selectedTab == tab,
            onClick = { selectedTab = tab },
            label = { Text(tab) },
            modifier = Modifier.testTag("checker_tab_${tab.lowercase().replace(" ", "_")}"),
          )
        }
      }
    }

    // Interactive Display Tests Launcher
    if (selectedTab == "All" || selectedTab == DiagnosticCategories.DISPLAY) {
      item {
        TelemetryCard(modifier = Modifier.fillMaxWidth()) {
          Text("Interactive Display & Touch Tests", style = MaterialTheme.typography.titleMedium)
          Spacer(Modifier.height(10.dp))
          Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
              onClick = { showDeadPixelTest = true },
              modifier = Modifier.weight(1f).testTag("launch_dead_pixel_test"),
            ) {
              Icon(Icons.Outlined.Tv, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("Dead Pixel")
            }
            OutlinedButton(
              onClick = { showMultiTouchTest = true },
              modifier = Modifier.weight(1f).testTag("launch_multitouch_test"),
            ) {
              Icon(Icons.Outlined.TouchApp, contentDescription = null)
              Spacer(Modifier.width(6.dp))
              Text("Multi-Touch")
            }
          }
        }
      }
    }

    if (selectedTab == DiagnosticCategories.HARDWARE) {
      item { HardwareDetailPanel(hardware) }
    }

    if (selectedTab == DiagnosticCategories.BATTERY_THERMAL) {
      item { BatteryDetailPanel(battery) }
    }

    if (selectedTab == DiagnosticCategories.SENSORS) {
      item {
        LiveSensorsPanel(
          inventory = sensorInventory,
          live = sensorLive,
          onStartSensors = onStartSensors,
          onStopSensors = onStopSensors,
        )
      }
    }

    if (selectedTab == DiagnosticCategories.CONNECTIVITY) {
      item {
        ConnectivityDetailPanel(
          connectivity = connectivity,
          gpsTestResult = gpsTestResult,
          onRefresh = onRefreshSnapshots,
          onRunGpsFix = onRunGpsFix,
          onMarkStatus = onRecordResult,
        )
      }
    }

    if (selectedTab == DiagnosticCategories.PHYSICAL) {
      item {
        PhysicalComponentsPanel(
          micLevelDb = micLevelDb,
          isTorchOn = isTorchOn,
          hasFlash = hasFlash,
          hasVibrator = hasVibrator,
          buttonState = buttonState,
          onPlaySpeaker = onPlaySpeaker,
          onStartMic = onStartMic,
          onStopMic = onStopMic,
          onTriggerVibration = onTriggerVibration,
          onToggleTorch = onToggleTorch,
          onOpenCameraTest = { showCameraTest = true },
          onArmPowerButton = onArmPowerButton,
          onResetButtons = onResetButtons,
          onRecordResult = onRecordResult,
        )
      }
    }

    // Filtered Diagnostic Checklist Cards
    val visibleItems =
      if (selectedTab == "All") diagnostics
      else diagnostics.filter { it.category == selectedTab }

    items(visibleItems, key = { it.testId }) { item ->
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = item.category.uppercase(),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = item.title,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          StatusPill(status = item.status)
        }
        Spacer(Modifier.height(6.dp))
        Text(
          text = item.summary,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
