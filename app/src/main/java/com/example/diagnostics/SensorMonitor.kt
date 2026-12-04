package com.example.diagnostics

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.roundToInt

data class SensorHardwareInfo(
  val type: Int,
  val label: String,
  val isSupported: Boolean,
  val name: String,
  val vendor: String,
  val maxRange: Float,
  val powerMa: Float,
)

data class SensorLiveReadings(
  val accelX: Float = 0f,
  val accelY: Float = 0f,
  val accelZ: Float = 0f,
  val accelReceived: Boolean = false,
  val gyroX: Float = 0f,
  val gyroY: Float = 0f,
  val gyroZ: Float = 0f,
  val gyroReceived: Boolean = false,
  val proximityCm: Float? = null,
  val proximityMaxRange: Float = 5f,
  val proximityReceived: Boolean = false,
  val lightLux: Float? = null,
  val lightReceived: Boolean = false,
  val magX: Float = 0f,
  val magY: Float = 0f,
  val magZ: Float = 0f,
  val magReceived: Boolean = false,
  val compassAzimuthDeg: Int? = null,
)

class SensorMonitor(private val context: Context) {

  private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager

  fun getHardwareInventory(): List<SensorHardwareInfo> {
    val specs =
      listOf(
        Sensor.TYPE_ACCELEROMETER to "Accelerometer",
        Sensor.TYPE_GYROSCOPE to "Gyroscope",
        Sensor.TYPE_PROXIMITY to "Proximity Sensor",
        Sensor.TYPE_LIGHT to "Ambient Light Sensor",
        Sensor.TYPE_MAGNETIC_FIELD to "Compass / Magnetometer",
      )
    return specs.map { (type, label) ->
      val sensor = sensorManager.getDefaultSensor(type)
      if (sensor != null) {
        SensorHardwareInfo(
          type = type,
          label = label,
          isSupported = true,
          name = sensor.name,
          vendor = sensor.vendor,
          maxRange = sensor.maximumRange,
          powerMa = sensor.power,
        )
      } else {
        SensorHardwareInfo(
          type = type,
          label = label,
          isSupported = false,
          name = "Not present",
          vendor = "N/A",
          maxRange = 0f,
          powerMa = 0f,
        )
      }
    }
  }

  fun observeSensors(): Flow<SensorLiveReadings> = callbackFlow {
    var current = SensorLiveReadings()
    val accelVec = FloatArray(3)
    val magVec = FloatArray(3)
    var hasAccel = false
    var hasMag = false
    val rotationMatrix = FloatArray(9)
    val orientation = FloatArray(3)

    val proximitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    if (proximitySensor != null) {
      current = current.copy(proximityMaxRange = proximitySensor.maximumRange)
    }

    val listener =
      object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
          when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
              System.arraycopy(event.values, 0, accelVec, 0, 3)
              hasAccel = true
              current =
                current.copy(
                  accelX = event.values[0],
                  accelY = event.values[1],
                  accelZ = event.values[2],
                  accelReceived = true,
                )
            }
            Sensor.TYPE_GYROSCOPE -> {
              current =
                current.copy(
                  gyroX = event.values[0],
                  gyroY = event.values[1],
                  gyroZ = event.values[2],
                  gyroReceived = true,
                )
            }
            Sensor.TYPE_PROXIMITY -> {
              current =
                current.copy(
                  proximityCm = event.values[0],
                  proximityReceived = true,
                )
            }
            Sensor.TYPE_LIGHT -> {
              current =
                current.copy(
                  lightLux = event.values[0],
                  lightReceived = true,
                )
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
              System.arraycopy(event.values, 0, magVec, 0, 3)
              hasMag = true
              current =
                current.copy(
                  magX = event.values[0],
                  magY = event.values[1],
                  magZ = event.values[2],
                  magReceived = true,
                )
            }
          }

          if (hasAccel && hasMag) {
            if (SensorManager.getRotationMatrix(rotationMatrix, null, accelVec, magVec)) {
              SensorManager.getOrientation(rotationMatrix, orientation)
              val deg = ((Math.toDegrees(orientation[0].toDouble()) + 360.0) % 360.0).roundToInt()
              current = current.copy(compassAzimuthDeg = deg)
            }
          }
          trySend(current)
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
      }

    val types =
      listOf(
        Sensor.TYPE_ACCELEROMETER,
        Sensor.TYPE_GYROSCOPE,
        Sensor.TYPE_PROXIMITY,
        Sensor.TYPE_LIGHT,
        Sensor.TYPE_MAGNETIC_FIELD,
      )
    types.forEach { type ->
      sensorManager.getDefaultSensor(type)?.let { sensor ->
        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
      }
    }

    trySend(current)
    awaitClose { sensorManager.unregisterListener(listener) }
  }
}
