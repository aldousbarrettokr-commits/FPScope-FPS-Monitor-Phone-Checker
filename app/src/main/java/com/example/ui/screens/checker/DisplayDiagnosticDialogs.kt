package com.example.ui.screens.checker

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.DiagnosticStatus
import com.example.ui.theme.LocalSemanticColors

@Composable
fun DeadPixelTestDialog(
  onComplete: (DiagnosticStatus, String) -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)

  val steps = remember {
    listOf(
      "Pure Red (Check subpixels)" to Color(0xFFFF0000),
      "Pure Green (Check subpixels)" to Color(0xFF00FF00),
      "Pure Blue (Check subpixels)" to Color(0xFF0000FF),
      "Pure Black (AMOLED burn-in / backlight bleed)" to Color(0xFF000000),
      "Pure White (Dead pixel / yellow tint)" to Color(0xFFFFFFFF),
      "50% Uniform Gray (OLED uniformity)" to Color(0xFF808080),
      "Color Gradient" to Color.Transparent,
    )
  }
  var index by remember { mutableIntStateOf(0) }
  var finishedCycle by remember { mutableStateOf(false) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    val current = steps[index]
    val bgModifier =
      if (current.second == Color.Transparent) {
        Modifier.background(
          Brush.verticalGradient(
            listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta)
          )
        )
      } else {
        Modifier.background(current.second)
      }

    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .then(bgModifier)
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) {
            if (index < steps.lastIndex) {
              index++
            } else {
              finishedCycle = true
            }
          }
    ) {
      if (!finishedCycle) {
        Surface(
          modifier =
            Modifier
              .align(Alignment.BottomCenter)
              .windowInsetsPadding(WindowInsets.safeDrawing)
              .padding(16.dp),
          shape = RoundedCornerShape(16.dp),
          color = Color(0xCC0B1017),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text(
              text = "${index + 1}/${steps.size}: ${current.first} • Tap screen to next",
              style = MaterialTheme.typography.bodyMedium,
              color = Color.White,
              modifier = Modifier.weight(1f),
            )
            OutlinedButton(onClick = onDismiss) {
              Text("Exit", color = Color.White)
            }
          }
        }
      } else {
        val semantic = LocalSemanticColors.current
        Surface(
          modifier =
            Modifier
              .align(Alignment.Center)
              .padding(24.dp),
          shape = RoundedCornerShape(22.dp),
          color = MaterialTheme.colorScheme.surface,
        ) {
          Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Text("Display Color Inspection", style = MaterialTheme.typography.titleLarge)
            Text(
              "Did all 7 color screens look uniform without dead pixels, dark spots, or burn-in?",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              Button(
                onClick = {
                  onComplete(DiagnosticStatus.PASSED, "Passed 7-stage RGB, black, white & uniformity check")
                },
                colors = ButtonDefaults.buttonColors(containerColor = semantic.pass),
                modifier = Modifier.weight(1f).testTag("dead_pixel_pass"),
              ) {
                Text("Pass")
              }
              Button(
                onClick = {
                  onComplete(DiagnosticStatus.FAILED, "User reported dead pixel, tint, or burn-in issue")
                },
                colors = ButtonDefaults.buttonColors(containerColor = semantic.fail),
                modifier = Modifier.weight(1f).testTag("dead_pixel_fail"),
              ) {
                Text("Fail")
              }
            }
            OutlinedButton(
              onClick = {
                index = 0
                finishedCycle = false
              },
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text("Replay Colors")
            }
          }
        }
      }
    }
  }
}

@Composable
fun MultiTouchTestDialog(
  onComplete: (DiagnosticStatus, String) -> Unit,
  onDismiss: () -> Unit,
) {
  BackHandler(onBack = onDismiss)

  val cols = 5
  val rows = 8
  val touchedCells = remember { mutableStateMapOf<Int, Boolean>() }
  val activePointers = remember { mutableStateListOf<Offset>() }
  var maxSimultaneous by remember { mutableIntStateOf(0) }
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val semantic = LocalSemanticColors.current

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(Color(0xFF070B10))
          .pointerInput(Unit) {
            awaitPointerEventScope {
              while (true) {
                val event = awaitPointerEvent()
                val pressed = event.changes.filter { it.pressed }
                activePointers.clear()
                pressed.forEach { change ->
                  activePointers.add(change.position)
                  val c = ((change.position.x / size.width) * cols).toInt().coerceIn(0, cols - 1)
                  val r = ((change.position.y / size.height) * rows).toInt().coerceIn(0, rows - 1)
                  touchedCells[r * cols + c] = true
                  change.consume()
                }
                if (pressed.size > maxSimultaneous) {
                  maxSimultaneous = pressed.size
                }
              }
            }
          }
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val cellW = size.width / cols
        val cellH = size.height / rows
        for (r in 0 until rows) {
          for (c in 0 until cols) {
            val id = r * cols + c
            val hit = touchedCells[id] == true
            val topLeft = Offset(c * cellW, r * cellH)
            if (hit) {
              drawRect(
                color = primary.copy(alpha = 0.30f),
                topLeft = topLeft,
                size = Size(cellW, cellH),
              )
            }
            drawRect(
              color = Color(0xFF233042),
              topLeft = topLeft,
              size = Size(cellW, cellH),
              style = Stroke(width = 1.dp.toPx()),
            )
          }
        }
        activePointers.forEach { pt ->
          drawCircle(color = secondary.copy(alpha = 0.35f), radius = 44.dp.toPx(), center = pt)
          drawCircle(color = secondary, radius = 16.dp.toPx(), center = pt)
        }
      }

      Surface(
        modifier =
          Modifier
            .align(Alignment.TopCenter)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(12.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xD90B1017),
      ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text =
              "Touch & Multi-Touch Test • Zones: ${touchedCells.size}/${cols * rows} • Peak Fingers: $maxSimultaneous",
            style = MaterialTheme.typography.titleMedium,
            color = Color.White,
          )
          Text(
            text = "Drag across all grid boxes and place multiple fingers simultaneously.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color(0xFF94A3B8),
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = {
                onComplete(
                  DiagnosticStatus.PASSED,
                  "Zones ${touchedCells.size}/${cols * rows} • Peak ${maxSimultaneous}-point multi-touch",
                )
              },
              colors = ButtonDefaults.buttonColors(containerColor = semantic.pass),
              modifier = Modifier.weight(1f).testTag("multitouch_pass"),
            ) {
              Text("Pass")
            }
            Button(
              onClick = {
                onComplete(
                  DiagnosticStatus.FAILED,
                  "Dead touch zone or multi-touch issue (Peak ${maxSimultaneous}pt)",
                )
              },
              colors = ButtonDefaults.buttonColors(containerColor = semantic.fail),
              modifier = Modifier.weight(1f).testTag("multitouch_fail"),
            ) {
              Text("Fail")
            }
            OutlinedButton(onClick = onDismiss) {
              Text("Cancel", color = Color.White)
            }
          }
        }
      }
    }
  }
}
