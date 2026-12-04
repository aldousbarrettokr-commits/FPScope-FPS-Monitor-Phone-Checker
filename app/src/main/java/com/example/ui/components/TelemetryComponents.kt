package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.DiagnosticStatus
import com.example.fps.FpsSample
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.theme.MonoNumericStyle
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun TelemetryCard(
  modifier: Modifier = Modifier,
  accentBorder: Color? = null,
  onClick: (() -> Unit)? = null,
  content: @Composable ColumnScope.() -> Unit,
) {
  val semantic = LocalSemanticColors.current
  val borderColor = accentBorder ?: semantic.cardBorder
  val shape = RoundedCornerShape(12.dp)
  if (onClick != null) {
    Surface(
      onClick = onClick,
      modifier = modifier,
      shape = shape,
      color = MaterialTheme.colorScheme.surfaceVariant,
      border = BorderStroke(1.dp, borderColor),
      tonalElevation = 0.dp,
      shadowElevation = 0.dp,
    ) {
      Column(modifier = Modifier.padding(14.dp), content = content)
    }
  } else {
    Surface(
      modifier = modifier,
      shape = shape,
      color = MaterialTheme.colorScheme.surfaceVariant,
      border = BorderStroke(1.dp, borderColor),
      tonalElevation = 0.dp,
      shadowElevation = 0.dp,
    ) {
      Column(modifier = Modifier.padding(14.dp), content = content)
    }
  }
}

@Composable
fun StatusPill(status: DiagnosticStatus, modifier: Modifier = Modifier) {
  val semantic = LocalSemanticColors.current
  val (label, color, icon) =
    when (status) {
      DiagnosticStatus.PASSED -> Triple("Passed", semantic.pass, Icons.Outlined.CheckCircle)
      DiagnosticStatus.FAILED -> Triple("Failed", semantic.fail, Icons.Outlined.ErrorOutline)
      DiagnosticStatus.UNSUPPORTED -> Triple("N/A", semantic.muted, Icons.Outlined.Block)
      DiagnosticStatus.UNTESTED -> Triple("Untested", semantic.warn, Icons.Outlined.Schedule)
    }
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(6.dp),
    color = color.copy(alpha = 0.10f),
    border = BorderStroke(1.dp, color.copy(alpha = 0.28f)),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = label,
        tint = color,
        modifier = Modifier.size(13.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontWeight = FontWeight.Medium,
      )
    }
  }
}

@Composable
fun MetricBadge(
  label: String,
  value: String,
  accent: Color = MaterialTheme.colorScheme.primary,
  modifier: Modifier = Modifier,
) {
  val border = LocalSemanticColors.current.cardBorder
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(8.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, border),
  ) {
    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
      )
      Spacer(Modifier.height(2.dp))
      Text(
        text = value,
        style = MonoNumericStyle.copy(fontSize = 14.sp),
        color = accent,
        maxLines = 1,
      )
    }
  }
}

@Composable
fun FpsSpeedometerGauge(
  fps: Float,
  maxScaleHz: Float,
  isMonitoring: Boolean,
  modifier: Modifier = Modifier,
  size: Dp = 126.dp,
) {
  val semantic = LocalSemanticColors.current
  val targetMax = maxScaleHz.coerceAtLeast(60f)
  val ratio = if (isMonitoring) (fps / targetMax).coerceIn(0f, 1.05f) else 0f
  val animatedRatio by animateFloatAsState(
    targetValue = ratio,
    animationSpec = tween(160),
    label = "fpsArc",
  )

  val arcColor =
    when {
      !isMonitoring -> semantic.muted
      fps >= targetMax * 0.85f -> semantic.pass
      fps >= targetMax * 0.55f -> semantic.warn
      else -> semantic.fail
    }

  Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    Canvas(modifier = Modifier.fillMaxSize()) {
      val strokePx = 6.dp.toPx()
      val pad = strokePx / 2f + 4.dp.toPx()
      val arcSize = Size(this.size.width - pad * 2, this.size.height - pad * 2)
      val topLeft = Offset(pad, pad)

      drawArc(
        color = trackColor,
        startAngle = 145f,
        sweepAngle = 250f,
        useCenter = false,
        topLeft = topLeft,
        size = arcSize,
        style = Stroke(width = strokePx, cap = StrokeCap.Round),
      )

      val sweep = (250f * animatedRatio).coerceIn(0f, 250f)
      if (sweep > 0.5f) {
        drawArc(
          color = arcColor,
          startAngle = 145f,
          sweepAngle = sweep,
          useCenter = false,
          topLeft = topLeft,
          size = arcSize,
          style = Stroke(width = strokePx, cap = StrokeCap.Round),
        )
      }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
      Text(
        text = if (isMonitoring) fps.roundToInt().toString() else "--",
        style = MonoNumericStyle.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
        color = if (isMonitoring) MaterialTheme.colorScheme.onSurface else semantic.muted,
      )
      Text(
        text = "FPS",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun RealtimeFpsChart(
  samples: List<FpsSample>,
  refreshRateHz: Float,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val jankColor = LocalSemanticColors.current.fail
  val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
  val borderColor = LocalSemanticColors.current.cardBorder
  val labelColor = MaterialTheme.colorScheme.onSurfaceVariant

  Column(modifier = modifier) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "FPS Timeline",
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(secondary))
        Text(
          text = "${refreshRateHz.roundToInt()}Hz Limit",
          style = MaterialTheme.typography.labelSmall,
          color = labelColor,
        )
      }
    }
    Spacer(Modifier.height(8.dp))

    Surface(
      modifier = Modifier.fillMaxWidth().height(132.dp),
      shape = RoundedCornerShape(8.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, borderColor),
    ) {
      Box(modifier = Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
        if (samples.size < 2) {
          Text(
            text = "Start monitoring to plot live frame cadence",
            style = MaterialTheme.typography.bodyMedium,
            color = labelColor,
          )
        } else {
          Canvas(modifier = Modifier.fillMaxSize()) {
            val maxY = maxOf(refreshRateHz * 1.1f, samples.maxOf { it.fps } * 1.1f, 65f)
            val w = size.width
            val h = size.height

            val refY = h - ((refreshRateHz / maxY).coerceIn(0f, 1f) * h)
            drawLine(
              color = secondary.copy(alpha = 0.6f),
              start = Offset(0f, refY),
              end = Offset(w, refY),
              strokeWidth = 1.dp.toPx(),
            )
            drawLine(
              color = gridColor,
              start = Offset(0f, h * 0.5f),
              end = Offset(w, h * 0.5f),
              strokeWidth = 0.75.dp.toPx(),
            )

            val stepX = w / (samples.size - 1).coerceAtLeast(1)
            val linePath = Path()

            samples.forEachIndexed { idx, s ->
              val x = idx * stepX
              val y = h - ((s.fps / maxY).coerceIn(0f, 1f) * h)
              if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
            }

            drawPath(
              path = linePath,
              color = primary,
              style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round),
            )

            samples.forEachIndexed { idx, s ->
              if (s.isJank) {
                val x = idx * stepX
                val y = h - ((s.fps / maxY).coerceIn(0f, 1f) * h)
                drawCircle(color = jankColor, radius = 2.5.dp.toPx(), center = Offset(x, y))
              }
            }
          }
        }
      }
    }
  }
}

private data class ParticleNode(
  val angleOffset: Float,
  val speed: Float,
  val orbitFraction: Float,
  val radiusDp: Float,
  val isSecondary: Boolean,
)

@Composable
fun FpsParticleStressCanvas(
  entityCount: Int,
  active: Boolean,
  modifier: Modifier = Modifier,
) {
  val primary = MaterialTheme.colorScheme.primary
  val secondary = MaterialTheme.colorScheme.secondary
  val borderColor = LocalSemanticColors.current.cardBorder

  val particles =
    remember(entityCount) {
      List(entityCount) { i ->
        ParticleNode(
          angleOffset = (i * 137.5f) % 360f,
          speed = 0.6f + ((i % 9) * 0.18f),
          orbitFraction = 0.16f + ((i % 23) / 26f) * 0.78f,
          radiusDp = 1.8f + (i % 3) * 0.8f,
          isSecondary = i % 4 == 0,
        )
      }
    }

  var frameNanos by remember { mutableLongStateOf(0L) }
  LaunchedEffect(active, entityCount) {
    if (!active || entityCount <= 0) return@LaunchedEffect
    while (true) {
      withFrameNanos { nanos -> frameNanos = nanos }
    }
  }

  Surface(
    modifier = modifier.fillMaxWidth().height(112.dp),
    shape = RoundedCornerShape(8.dp),
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, borderColor),
  ) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      if (!active || entityCount <= 0) {
        Text(
          text = "Passive UI Mode — Select a workload above to test rendering load",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(14.dp),
        )
      } else {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val tSec = (frameNanos / 1_000_000_000.0).toFloat()
          val cx = size.width / 2f
          val cy = size.height / 2f
          val maxRx = size.width * 0.44f
          val maxRy = size.height * 0.42f

          particles.forEach { p ->
            val theta = (p.angleOffset + tSec * 90f * p.speed) * (PI.toFloat() / 180f)
            val x = cx + cos(theta) * maxRx * p.orbitFraction
            val y = cy + sin(theta * 1.15f) * maxRy * p.orbitFraction
            val color = if (p.isSecondary) secondary else primary
            drawCircle(
              color = color.copy(alpha = 0.72f),
              radius = p.radiusDp.dp.toPx(),
              center = Offset(x, y),
            )
          }
        }
      }
    }
  }
}

@Composable
fun HealthRingGauge(
  scorePercent: Int,
  conditionLabel: String,
  modifier: Modifier = Modifier,
) {
  val semantic = LocalSemanticColors.current
  val ringColor =
    when {
      scorePercent == 0 -> semantic.muted
      scorePercent >= 85 -> semantic.pass
      scorePercent >= 65 -> semantic.warn
      else -> semantic.fail
    }
  val animScore by animateFloatAsState(
    targetValue = (scorePercent / 100f).coerceIn(0f, 1f),
    animationSpec = tween(250),
    label = "healthRing",
  )

  Row(
    modifier = modifier,
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Box(modifier = Modifier.size(60.dp), contentAlignment = Alignment.Center) {
      val track = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
      Canvas(modifier = Modifier.fillMaxSize()) {
        val stroke = 5.dp.toPx()
        drawArc(
          color = track,
          startAngle = -90f,
          sweepAngle = 360f,
          useCenter = false,
          style = Stroke(width = stroke, cap = StrokeCap.Round),
        )
        if (animScore > 0f) {
          drawArc(
            color = ringColor,
            startAngle = -90f,
            sweepAngle = 360f * animScore,
            useCenter = false,
            style = Stroke(width = stroke, cap = StrokeCap.Round),
          )
        }
      }
      Text(
        text = if (scorePercent > 0) "$scorePercent%" else "--",
        style = MonoNumericStyle.copy(fontSize = 14.sp),
        color = ringColor,
      )
    }

    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "Device Health",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = conditionLabel,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}
