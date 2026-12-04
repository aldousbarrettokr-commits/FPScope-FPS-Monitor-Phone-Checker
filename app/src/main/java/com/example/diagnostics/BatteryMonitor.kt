package com.example.diagnostics

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

data class BatteryTelemetry(
  val levelPercent: Int = 0,
  val temperatureC: Float = 0f,
  val voltageMv: Int = 0,
  val statusLabel: String = "Unknown",
  val isCharging: Boolean = false,
  val pluggedSource: String = "Unplugged",
  val healthLabel: String = "Unknown",
  val technology: String = "Unknown",
  val cycleCount: Int? = null,
  val chargeCounterMah: Int? = null,
  val currentNowMa: Int? = null,
)

class BatteryMonitor(private val context: Context) {

  fun observeBattery(): Flow<BatteryTelemetry> = callbackFlow {
    val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager

    fun parseIntent(intent: Intent?): BatteryTelemetry {
      if (intent == null) return BatteryTelemetry()
      val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
      val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
      val pct = if (level >= 0) ((level * 100f) / scale).toInt() else 0

      val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
      val tempC = tempTenths / 10f
      val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
      val tech = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty().ifBlank { "Unknown" }

      val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
      val statusLabel =
        when (status) {
          BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
          BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
          BatteryManager.BATTERY_STATUS_FULL -> "Full"
          BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging"
          else -> "Unknown"
        }
      val isCharging =
        status == BatteryManager.BATTERY_STATUS_CHARGING ||
          status == BatteryManager.BATTERY_STATUS_FULL

      val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
      val pluggedLabel =
        when (plugged) {
          BatteryManager.BATTERY_PLUGGED_AC -> "AC Charger"
          BatteryManager.BATTERY_PLUGGED_USB -> "USB"
          BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
          BatteryManager.BATTERY_PLUGGED_DOCK -> "Dock"
          else -> "On Battery"
        }

      val health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
      val healthLabel =
        when (health) {
          BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
          BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
          BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
          BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over Voltage"
          BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
          BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
          else -> "Unknown"
        }

      val cycleCount =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
          intent.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1).takeIf { it >= 0 }
        } else {
          null
        }

      val chargeCounterUah =
        runCatching { bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) }.getOrDefault(0)
      val chargeCounterMah = if (chargeCounterUah > 0) chargeCounterUah / 1000 else null

      val currentUa =
        runCatching { bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) }.getOrDefault(0)
      val currentMa =
        if (currentUa != 0 && currentUa != Int.MIN_VALUE) {
          // Some OEMs report mA directly if |val| < 10000, standard Android reports uA
          if (kotlin.math.abs(currentUa) > 10000) currentUa / 1000 else currentUa
        } else {
          null
        }

      return BatteryTelemetry(
        levelPercent = pct,
        temperatureC = tempC,
        voltageMv = voltageMv,
        statusLabel = statusLabel,
        isCharging = isCharging,
        pluggedSource = pluggedLabel,
        healthLabel = healthLabel,
        technology = tech,
        cycleCount = cycleCount,
        chargeCounterMah = chargeCounterMah,
        currentNowMa = currentMa,
      )
    }

    val receiver =
      object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
          trySend(parseIntent(intent))
        }
      }

    val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
    val initial = context.registerReceiver(receiver, filter)
    trySend(parseIntent(initial))

    awaitClose { runCatching { context.unregisterReceiver(receiver) } }
  }
}
