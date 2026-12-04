package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.core.content.ContextCompat
import com.example.data.preferences.FpsEngineMode
import com.example.data.preferences.UserSettings
import com.example.ui.components.TelemetryCard
import com.example.ui.screens.checker.InfoRow
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.ThemePreference

@Composable
fun SettingsScreen(
  settings: UserSettings,
  onThemeChange: (ThemePreference) -> Unit,
  onEngineModeChange: (FpsEngineMode) -> Unit,
  onHighRefreshChange: (Boolean) -> Unit,
  onClearLocalData: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val semantic = LocalSemanticColors.current
  var showClearConfirm by remember { mutableStateOf(false) }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text("Clear Local Diagnostic Data?") },
      text = {
        Text(
          "This permanently removes saved FPS sessions, benchmark runs, and checklist results from this device."
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onClearLocalData()
            showClearConfirm = false
          }
        ) {
          Text("Clear All", color = semantic.fail)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
      },
    )
  }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Text("Settings", style = MaterialTheme.typography.headlineMedium)
      Text(
        "Appearance, FPS engine preferences, and local privacy controls",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    // Theme Selection
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Text("Appearance Theme", style = MaterialTheme.typography.titleMedium)
        Text(
          "AMOLED Dark is enabled by default for OLED power savings and glare-free inspection.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FilterChip(
            selected = settings.themePreference == ThemePreference.AMOLED_DARK,
            onClick = { onThemeChange(ThemePreference.AMOLED_DARK) },
            label = { Text("AMOLED Dark") },
            modifier = Modifier.testTag("theme_amoled_dark"),
          )
          FilterChip(
            selected = settings.themePreference == ThemePreference.LIGHT,
            onClick = { onThemeChange(ThemePreference.LIGHT) },
            label = { Text("Light") },
            modifier = Modifier.testTag("theme_light"),
          )
          FilterChip(
            selected = settings.themePreference == ThemePreference.SYSTEM,
            onClick = { onThemeChange(ThemePreference.SYSTEM) },
            label = { Text("System") },
            modifier = Modifier.testTag("theme_system"),
          )
        }
      }
    }

    // FPS Measurement Preferences
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Text("FPS Measurement Engine", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          FpsEngineMode.entries.forEach { mode ->
            FilterChip(
              selected = settings.fpsEngineMode == mode,
              onClick = { onEngineModeChange(mode) },
              label = { Text(mode.label) },
            )
          }
        }
        Spacer(Modifier.height(12.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Prefer Maximum Display Refresh Rate", style = MaterialTheme.typography.titleMedium)
            Text(
              "Requests 90Hz / 120Hz / 144Hz+ mode when supported by the panel",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = settings.preferHighRefreshRate,
            onCheckedChange = onHighRefreshChange,
            modifier = Modifier.testTag("prefer_high_refresh_switch"),
          )
        }
      }
    }

    // Privacy & Permissions Transparency
    item {
      fun hasPerm(p: String): String =
        if (ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED) {
          "Granted"
        } else {
          "Not Requested / Denied"
        }

      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Text("Privacy & On-Device Permissions", style = MaterialTheme.typography.titleMedium)
        Text(
          "No account required. No analytics, tracking, or cloud uploads. All diagnostics run locally on your phone.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        InfoRow("Camera (Lens Check)", hasPerm(Manifest.permission.CAMERA))
        InfoRow("Microphone (dB Check)", hasPerm(Manifest.permission.RECORD_AUDIO))
        InfoRow("Location (GPS Fix)", hasPerm(Manifest.permission.ACCESS_FINE_LOCATION))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          InfoRow("Bluetooth (Paired Info)", hasPerm(Manifest.permission.BLUETOOTH_CONNECT))
        }
        InfoRow(
          "Overlay (Floating Pill)",
          if (Settings.canDrawOverlays(context)) "Granted" else "Not Granted",
        )
      }
    }

    // Data Management
    item {
      TelemetryCard(modifier = Modifier.fillMaxWidth()) {
        Text("Local Storage", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        OutlinedButton(
          onClick = { showClearConfirm = true },
          colors = ButtonDefaults.outlinedButtonColors(contentColor = semantic.fail),
          modifier = Modifier.fillMaxWidth().testTag("clear_local_data_button"),
        ) {
          Text("Reset All Diagnostic Results & History")
        }
      }
    }
  }
}
