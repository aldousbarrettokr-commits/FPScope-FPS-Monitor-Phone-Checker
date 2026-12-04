package com.example.diagnostics

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Looper
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat

data class WifiDiagnosticInfo(
  val hardwareSupported: Boolean,
  val isEnabled: Boolean,
  val isConnected: Boolean,
  val linkSpeedMbps: Int?,
  val frequencyMhz: Int?,
  val rssiDbm: Int?,
  val wifiStandardLabel: String?,
)

data class BluetoothDiagnosticInfo(
  val hardwareSupported: Boolean,
  val isEnabled: Boolean,
  val bondedDevicesCount: Int?,
  val permissionNeededForDetails: Boolean,
)

data class MobileNetworkDiagnosticInfo(
  val hasTelephonyHardware: Boolean,
  val simStateLabel: String,
  val operatorName: String,
  val isCellularConnected: Boolean,
)

data class GpsDiagnosticInfo(
  val hardwareSupported: Boolean,
  val gpsProviderEnabled: Boolean,
  val networkProviderEnabled: Boolean,
  val lastFixSummary: String?,
)

data class ConnectivitySnapshot(
  val wifi: WifiDiagnosticInfo,
  val bluetooth: BluetoothDiagnosticInfo,
  val mobile: MobileNetworkDiagnosticInfo,
  val gps: GpsDiagnosticInfo,
)

class ConnectivityMonitor(private val context: Context) {

  fun inspectAll(): ConnectivitySnapshot {
    return ConnectivitySnapshot(
      wifi = inspectWifi(),
      bluetooth = inspectBluetooth(),
      mobile = inspectMobile(),
      gps = inspectGps(),
    )
  }

  @Suppress("DEPRECATION")
  private fun inspectWifi(): WifiDiagnosticInfo {
    val hasHardware = context.packageManager.hasSystemFeature(PackageManager.FEATURE_WIFI)
    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val activeCaps = cm?.getNetworkCapabilities(cm.activeNetwork)
    val wifiConnected = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

    val info = runCatching { wm?.connectionInfo }.getOrNull()
    val speed = info?.linkSpeed?.takeIf { it > 0 && wifiConnected }
    val freq = info?.frequency?.takeIf { it > 0 && wifiConnected }
    val rssi = info?.rssi?.takeIf { it > -120 && wifiConnected }
    val standard =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wifiConnected && info != null) {
        when (info.wifiStandard) {
          6 -> "Wi-Fi 6 (802.11ax)"
          7 -> "Wi-Fi 7 (802.11be)"
          5 -> "Wi-Fi 5 (802.11ac)"
          4 -> "Wi-Fi 4 (802.11n)"
          else -> null
        }
      } else {
        null
      }

    return WifiDiagnosticInfo(
      hardwareSupported = hasHardware,
      isEnabled = wm?.isWifiEnabled == true,
      isConnected = wifiConnected,
      linkSpeedMbps = speed,
      frequencyMhz = freq,
      rssiDbm = rssi,
      wifiStandardLabel = standard,
    )
  }

  private fun inspectBluetooth(): BluetoothDiagnosticInfo {
    val hasHardware = context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH)
    val bm = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    val adapter = bm?.adapter
    val hasConnectPerm =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
          PackageManager.PERMISSION_GRANTED
      } else {
        true
      }
    val bondedCount =
      if (hasConnectPerm && adapter?.isEnabled == true) {
        runCatching { adapter.bondedDevices?.size }.getOrNull()
      } else {
        null
      }
    return BluetoothDiagnosticInfo(
      hardwareSupported = hasHardware && adapter != null,
      isEnabled = adapter?.isEnabled == true,
      bondedDevicesCount = bondedCount,
      permissionNeededForDetails = !hasConnectPerm && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    )
  }

  private fun inspectMobile(): MobileNetworkDiagnosticInfo {
    val hasTelephony = context.packageManager.hasSystemFeature(PackageManager.FEATURE_TELEPHONY)
    val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    val activeCaps = cm?.getNetworkCapabilities(cm.activeNetwork)
    val cellularConnected = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true

    val simLabel =
      when (tm?.simState) {
        TelephonyManager.SIM_STATE_READY -> "SIM Ready"
        TelephonyManager.SIM_STATE_ABSENT -> "No SIM Inserted"
        TelephonyManager.SIM_STATE_PIN_REQUIRED,
        TelephonyManager.SIM_STATE_PUK_REQUIRED,
        TelephonyManager.SIM_STATE_NETWORK_LOCKED -> "SIM Locked"
        TelephonyManager.SIM_STATE_NOT_READY -> "SIM Not Ready"
        else -> if (hasTelephony) "Unknown" else "No Cellular Modem"
      }
    val operator =
      runCatching { tm?.networkOperatorName?.takeIf { it.isNotBlank() } }.getOrNull()
        ?: "Unavailable"

    return MobileNetworkDiagnosticInfo(
      hasTelephonyHardware = hasTelephony,
      simStateLabel = simLabel,
      operatorName = operator,
      isCellularConnected = cellularConnected,
    )
  }

  private fun inspectGps(): GpsDiagnosticInfo {
    val hasGps = context.packageManager.hasSystemFeature(PackageManager.FEATURE_LOCATION_GPS)
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    val gpsEnabled = runCatching { lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true }.getOrDefault(false)
    val netEnabled = runCatching { lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true }.getOrDefault(false)
    return GpsDiagnosticInfo(
      hardwareSupported = hasGps,
      gpsProviderEnabled = gpsEnabled,
      networkProviderEnabled = netEnabled,
      lastFixSummary = null,
    )
  }

  @Suppress("MissingPermission")
  fun requestSingleGpsFix(onResult: (String) -> Unit) {
    val hasFine =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    val hasCoarse =
      ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
        PackageManager.PERMISSION_GRANTED
    if (!hasFine && !hasCoarse) {
      onResult("Location permission not granted")
      return
    }
    val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    if (lm == null) {
      onResult("LocationManager unavailable")
      return
    }
    val provider =
      when {
        hasFine && lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
        lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
        else -> {
          onResult("Location provider is turned off in system settings")
          return
        }
      }
    val listener =
      object : LocationListener {
        override fun onLocationChanged(location: Location) {
          onResult(
            "Fix acquired via ${location.provider ?: provider} (±${location.accuracy.toInt()}m)"
          )
          runCatching { lm.removeUpdates(this) }
        }
      }
    runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        lm.getCurrentLocation(provider, null, context.mainExecutor) { loc ->
          if (loc != null) {
            onResult("Fix acquired via ${loc.provider ?: provider} (±${loc.accuracy.toInt()}m)")
          } else {
            onResult("No satellite fix yet (move near a window/outdoors)")
          }
        }
      } else {
        @Suppress("DEPRECATION")
        lm.requestSingleUpdate(provider, listener, Looper.getMainLooper())
      }
    }.onFailure {
      onResult("GPS test failed: ${it.localizedMessage ?: "Unknown error"}")
    }
  }
}
