package com.example.ui.screens.checker

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.DiagnosticStatus
import com.example.diagnostics.SensorHardwareInfo
import com.example.diagnostics.SensorLiveReadings
import com.example.diagnostics.SpeakerChannel
import com.example.ui.DiagnosticTestIds
import com.example.ui.PhysicalButtonTestState
import com.example.ui.components.TelemetryCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoNumericStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun LiveSensorsPanel(
  inventory: List<SensorHardwareInfo>,
  live: SensorLiveReadings,
  onStartSensors: () -> Unit,
  onStopSensors: () -> Unit,
) {
  DisposableEffect(Unit) {
    onStartSensors()
    onDispose { onStopSensors() }
  }

  TelemetryCard(modifier = Modifier.fillMaxWidth()) {
    Text("Live Sensor Telemetry", style = MaterialTheme.typography.titleMedium)
    Text(
      text = "Move, cover the earpiece, shine light, and rotate phone to verify each sensor.",
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(12.dp))

    InfoRow(
      "Accelerometer",
      if (live.accelReceived) {
        String.format(Locale.US, "X:%.2f  Y:%.2f  Z:%.2f m/s²", live.accelX, live.accelY, live.accelZ)
      } else {
        inventory.firstOrNull { it.label == "Accelerometer" }?.let {
          if (it.isSupported) "Waiting for motion..." else "Unsupported"
        } ?: "Checking..."
      },
    )
    InfoRow(
      "Gyroscope",
      if (live.gyroReceived) {
        String.format(Locale.US, "X:%.2f  Y:%.2f  Z:%.2f rad/s", live.gyroX, live.gyroY, live.gyroZ)
      } else {
        inventory.firstOrNull { it.label == "Gyroscope" }?.let {
          if (it.isSupported) "Waiting for rotation..." else "Unsupported"
        } ?: "Checking..."
      },
    )
    InfoRow(
      "Proximity",
      if (live.proximityReceived) {
        val cm = live.proximityCm ?: 0f
        if (cm < live.proximityMaxRange) "NEAR (${cm} cm)" else "FAR (${cm} cm)"
      } else {
        inventory.firstOrNull { it.label.contains("Proximity") }?.let {
          if (it.isSupported) "Cover top bezel to trigger" else "Unsupported"
        } ?: "Checking..."
      },
    )
    InfoRow(
      "Ambient Light",
      if (live.lightReceived) "${live.lightLux?.toInt() ?: 0} lux"
      else {
        inventory.firstOrNull { it.label.contains("Light") }?.let {
          if (it.isSupported) "Waiting for light change..." else "Unsupported"
        } ?: "Checking..."
      },
    )

    Spacer(Modifier.height(10.dp))
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      CompassDial(azimuthDeg = live.compassAzimuthDeg)
      Column(modifier = Modifier.weight(1f)) {
        Text("Compass / Magnetometer", style = MaterialTheme.typography.titleMedium)
        Text(
          text =
            live.compassAzimuthDeg?.let { "$it° Heading" }
              ?: if (inventory.any { it.label.contains("Compass") && it.isSupported }) {
                "Rotate phone in a figure-8 to calibrate"
              } else {
                "Magnetometer not present"
              },
          style = MonoNumericStyle.copy(fontSize = 14.sp),
          color = MaterialTheme.colorScheme.primary,
        )
      }
    }
  }
}

@Composable
private fun CompassDial(azimuthDeg: Int?) {
  val primary = MaterialTheme.colorScheme.primary
  val outline = MaterialTheme.colorScheme.outline
  val fail = LocalSemanticColors.current.fail
  Box(modifier = Modifier.size(64.dp), contentAlignment = Alignment.Center) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(color = outline, style = Stroke(width = 2.dp.toPx()))
      val deg = (azimuthDeg ?: 0).toFloat()
      val rad = (deg - 90f) * (PI / 180.0)
      val c = Offset(size.width / 2f, size.height / 2f)
      val r = size.minDimension * 0.36f
      val tip = Offset(c.x + (cos(rad) * r).toFloat(), c.y + (sin(rad) * r).toFloat())
      drawLine(color = fail, start = c, end = tip, strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
      drawCircle(color = primary, radius = 3.dp.toPx(), center = c)
    }
  }
}

@Composable
fun PhysicalComponentsPanel(
  micLevelDb: Float,
  isTorchOn: Boolean,
  hasFlash: Boolean,
  hasVibrator: Boolean,
  buttonState: PhysicalButtonTestState,
  onPlaySpeaker: (SpeakerChannel) -> Unit,
  onStartMic: () -> Unit,
  onStopMic: () -> Unit,
  onTriggerVibration: () -> Unit,
  onToggleTorch: () -> Unit,
  onOpenCameraTest: () -> Unit,
  onArmPowerButton: () -> Unit,
  onResetButtons: () -> Unit,
  onRecordResult: (String, DiagnosticStatus, String) -> Unit,
) {
  val context = LocalContext.current
  val semantic = LocalSemanticColors.current
  var isMicActive by remember { mutableStateOf(false) }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        isMicActive = true
        onStartMic()
      }
    }

  val cameraPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) onOpenCameraTest()
    }

  DisposableEffect(Unit) {
    onDispose {
      if (isMicActive) onStopMic()
    }
  }

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    // Speaker Test
    TelemetryCard(modifier = Modifier.fillMaxWidth()) {
      Text("Speaker Channels Test", style = MaterialTheme.typography.titleMedium)
      Text(
        "Play Left, Right, or Both test chimes and verify clean audio without crackling.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(10.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = { onPlaySpeaker(SpeakerChannel.LEFT) },
          modifier = Modifier.weight(1f).testTag("speaker_left_btn"),
        ) { Text("Left") }
        OutlinedButton(
          onClick = { onPlaySpeaker(SpeakerChannel.RIGHT) },
          modifier = Modifier.weight(1f).testTag("speaker_right_btn"),
        ) { Text("Right") }
        OutlinedButton(
          onClick = { onPlaySpeaker(SpeakerChannel.BOTH) },
          modifier = Modifier.weight(1f).testTag("speaker_both_btn"),
        ) { Text("Stereo") }
      }
      Spacer(Modifier.height(8.dp))
      PassFailActionRow(
        onPass = { onRecordResult(DiagnosticTestIds.PHYS_SPEAKER, DiagnosticStatus.PASSED, "Stereo channels clear") },
        onFail = { onRecordResult(DiagnosticTestIds.PHYS_SPEAKER, DiagnosticStatus.FAILED, "Speaker distorted or silent") },
      )
    }

    // Microphone Test
    TelemetryCard(modifier = Modifier.fillMaxWidth()) {
      Text("Microphone Live Input", style = MaterialTheme.typography.titleMedium)
      Text(
        "Speak near the bottom microphone to verify decibel pickup (requires Microphone permission).",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(10.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (isMicActive) "${micLevelDb.toInt()} dB" else "Idle",
          style = MonoNumericStyle.copy(fontSize = 18.sp),
          color = MaterialTheme.colorScheme.primary,
        )
        Button(
          onClick = {
            if (isMicActive) {
              isMicActive = false
              onStopMic()
            } else {
              val granted =
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                  PackageManager.PERMISSION_GRANTED
              if (granted) {
                isMicActive = true
                onStartMic()
              } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              }
            }
          },
          modifier = Modifier.testTag("mic_toggle_button"),
        ) {
          Text(if (isMicActive) "Stop Mic" else "Test Mic")
        }
      }
      Spacer(Modifier.height(8.dp))
      LinearProgressIndicator(
        progress = { (micLevelDb / 90f).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
      )
      Spacer(Modifier.height(8.dp))
      PassFailActionRow(
        onPass = { onRecordResult(DiagnosticTestIds.PHYS_MICROPHONE, DiagnosticStatus.PASSED, "Microphone responsive (${micLevelDb.toInt()}dB peak)") },
        onFail = { onRecordResult(DiagnosticTestIds.PHYS_MICROPHONE, DiagnosticStatus.FAILED, "Microphone unresponsive or noisy") },
      )
    }

    // Vibration & Flashlight
    TelemetryCard(modifier = Modifier.fillMaxWidth()) {
      Text("Vibration & LED Flashlight", style = MaterialTheme.typography.titleMedium)
      Spacer(Modifier.height(10.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          onClick = onTriggerVibration,
          enabled = hasVibrator,
          modifier = Modifier.weight(1f).testTag("vibration_test_button"),
        ) {
          Text(if (hasVibrator) "Pulse Haptics" else "No Vibrator")
        }
        Button(
          onClick = onToggleTorch,
          enabled = hasFlash,
          modifier = Modifier.weight(1f).testTag("flashlight_test_button"),
        ) {
          Text(if (!hasFlash) "No Flash" else if (isTorchOn) "Turn Off LED" else "Flashlight On")
        }
      }
      Spacer(Modifier.height(8.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = { onRecordResult(DiagnosticTestIds.PHYS_VIBRATION, DiagnosticStatus.PASSED, "Haptic motor responsive") },
          enabled = hasVibrator,
          modifier = Modifier.weight(1f),
        ) { Text("Haptic Pass") }
        OutlinedButton(
          onClick = { onRecordResult(DiagnosticTestIds.PHYS_FLASHLIGHT, DiagnosticStatus.PASSED, "Rear LED flash verified") },
          enabled = hasFlash,
          modifier = Modifier.weight(1f),
        ) { Text("Flash Pass") }
      }
    }

    // Camera Test
    TelemetryCard(modifier = Modifier.fillMaxWidth()) {
      Text("Camera Lens & Focus Test", style = MaterialTheme.typography.titleMedium)
      Text(
        "Opens embedded CameraX preview for both rear and front cameras (requires Camera permission).",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(10.dp))
      Button(
        onClick = {
          val granted =
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
              PackageManager.PERMISSION_GRANTED
          if (granted) onOpenCameraTest()
          else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        },
        modifier = Modifier.fillMaxWidth().testTag("open_camera_test_button"),
      ) {
        Text("Launch Camera Preview")
      }
    }

    // Physical Buttons Test
    TelemetryCard(modifier = Modifier.fillMaxWidth()) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Physical Buttons Test", style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = onResetButtons) { Text("Reset") }
      }
      Text(
        "Press physical Volume Up & Volume Down keys now. To verify Power button, tap 'Arm Power Check', press Power to lock, then unlock.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(Modifier.height(10.dp))
      InfoRow("Volume Up", if (buttonState.volumeUpPressed) "Detected" else "Waiting for key press...")
      InfoRow("Volume Down", if (buttonState.volumeDownPressed) "Detected" else "Waiting for key press...")
      InfoRow(
        "Power / Lock",
        when {
          buttonState.powerCycleObserved -> "Lock/Wake cycle verified"
          buttonState.awaitingPowerCycle -> "Armed — Press Power button to lock & wake"
          else -> "Not tested"
        },
      )
      Spacer(Modifier.height(8.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = onArmPowerButton,
          modifier = Modifier.weight(1f).testTag("arm_power_button"),
        ) { Text("Arm Power Check") }
        Button(
          onClick = {
            val allOk = buttonState.volumeUpPressed && buttonState.volumeDownPressed
            onRecordResult(
              DiagnosticTestIds.PHYS_BUTTONS,
              if (allOk) DiagnosticStatus.PASSED else DiagnosticStatus.FAILED,
              "Vol+: ${buttonState.volumeUpPressed}, Vol-: ${buttonState.volumeDownPressed}, Power: ${buttonState.powerCycleObserved}",
            )
          },
          colors = ButtonDefaults.buttonColors(containerColor = semantic.pass),
          modifier = Modifier.weight(1f).testTag("buttons_save_result"),
        ) { Text("Save Result") }
      }
    }
  }
}

@Composable
private fun PassFailActionRow(onPass: () -> Unit, onFail: () -> Unit) {
  val semantic = LocalSemanticColors.current
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Button(
      onClick = onPass,
      colors = ButtonDefaults.buttonColors(containerColor = semantic.pass),
      modifier = Modifier.weight(1f),
    ) { Text("Mark Pass") }
    OutlinedButton(
      onClick = onFail,
      modifier = Modifier.weight(1f),
    ) { Text("Mark Fail", color = semantic.fail) }
  }
}

@Composable
fun CameraXDiagnosticDialog(
  onComplete: (DiagnosticStatus, String) -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var useFrontCamera by remember { mutableStateOf(false) }
  val semantic = LocalSemanticColors.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
      AndroidView(
        factory = { ctx -> PreviewView(ctx) },
        update = { previewView ->
          val providerFuture = ProcessCameraProvider.getInstance(context)
          providerFuture.addListener(
            {
              runCatching {
                val provider = providerFuture.get()
                val preview =
                  Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                  }
                val selector =
                  if (useFrontCamera) CameraSelector.DEFAULT_FRONT_CAMERA
                  else CameraSelector.DEFAULT_BACK_CAMERA
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview)
              }
            },
            ContextCompat.getMainExecutor(context),
          )
        },
        modifier = Modifier.fillMaxSize(),
      )

      Surface(
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(16.dp),
        shape = RoundedCornerShape(18.dp),
        color = Color(0xD90B1017),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = if (useFrontCamera) "Front Camera Active" else "Rear Camera Active",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
              onClick = { useFrontCamera = !useFrontCamera },
              modifier = Modifier.weight(1f),
            ) {
              Text("Switch Lens", color = Color.White)
            }
            Button(
              onClick = {
                onComplete(DiagnosticStatus.PASSED, "Front & rear camera preview verified")
              },
              colors = ButtonDefaults.buttonColors(containerColor = semantic.pass),
              modifier = Modifier.weight(1f),
            ) { Text("Pass") }
            Button(
              onClick = {
                onComplete(DiagnosticStatus.FAILED, "Camera lens defect or preview error")
              },
              colors = ButtonDefaults.buttonColors(containerColor = semantic.fail),
            ) { Text("Fail") }
          }
          OutlinedButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
            Text("Close", color = Color.White)
          }
        }
      }
    }
  }
}
