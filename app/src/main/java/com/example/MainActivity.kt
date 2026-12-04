package com.example

import android.app.Activity
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.MainViewModel
import com.example.ui.screens.BenchmarkScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FpsMonitorScreen
import com.example.ui.screens.PhoneCheckerScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.FPScopeTheme

object AppRoutes {
  const val DASHBOARD = "dashboard"
  const val FPS = "fps_monitor"
  const val CHECKER = "phone_checker"
  const val BENCHMARK = "benchmark"
  const val REPORTS = "reports"
  const val SETTINGS = "settings"
}

private data class NavDestinationItem(
  val route: String,
  val shortLabel: String,
  val fullLabel: String,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
)

private val navDestinations =
  listOf(
    NavDestinationItem(
      route = AppRoutes.DASHBOARD,
      shortLabel = "Home",
      fullLabel = "Dashboard",
      selectedIcon = Icons.Outlined.Dashboard,
      unselectedIcon = Icons.Outlined.Dashboard,
    ),
    NavDestinationItem(
      route = AppRoutes.FPS,
      shortLabel = "FPS",
      fullLabel = "FPS Monitor",
      selectedIcon = Icons.Outlined.Speed,
      unselectedIcon = Icons.Outlined.Speed,
    ),
    NavDestinationItem(
      route = AppRoutes.CHECKER,
      shortLabel = "Checker",
      fullLabel = "Phone Checker",
      selectedIcon = Icons.Outlined.Build,
      unselectedIcon = Icons.Outlined.Build,
    ),
    NavDestinationItem(
      route = AppRoutes.BENCHMARK,
      shortLabel = "Bench",
      fullLabel = "Benchmark",
      selectedIcon = Icons.Outlined.Bolt,
      unselectedIcon = Icons.Outlined.Bolt,
    ),
    NavDestinationItem(
      route = AppRoutes.REPORTS,
      shortLabel = "Reports",
      fullLabel = "Reports",
      selectedIcon = Icons.Outlined.Assessment,
      unselectedIcon = Icons.Outlined.Assessment,
    ),
    NavDestinationItem(
      route = AppRoutes.SETTINGS,
      shortLabel = "Settings",
      fullLabel = "Settings",
      selectedIcon = Icons.Outlined.Settings,
      unselectedIcon = Icons.Outlined.Settings,
    ),
  )

class MainActivity : ComponentActivity() {

  private val viewModel: MainViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val settings by viewModel.settings.collectAsStateWithLifecycle()
      FPScopeTheme(themePreference = settings.themePreference) {
        FPScopeAppShell(viewModel = viewModel)
      }
    }
  }

  override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
    when (keyCode) {
      KeyEvent.KEYCODE_VOLUME_UP -> viewModel.onHardwareVolumeKey(isVolumeUp = true)
      KeyEvent.KEYCODE_VOLUME_DOWN -> viewModel.onHardwareVolumeKey(isVolumeUp = false)
    }
    return super.onKeyDown(keyCode, event)
  }

  override fun onStop() {
    viewModel.onAppBackgrounded()
    super.onStop()
  }
}

@Composable
private fun FPScopeAppShell(viewModel: MainViewModel) {
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = backStackEntry?.destination
  val context = LocalContext.current
  val window = (context as? Activity)?.window

  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val fps by viewModel.fpsTelemetry.collectAsStateWithLifecycle()
  val hardware by viewModel.hardware.collectAsStateWithLifecycle()
  val battery by viewModel.battery.collectAsStateWithLifecycle()
  val connectivity by viewModel.connectivity.collectAsStateWithLifecycle()
  val sensorInventory by viewModel.sensorInventory.collectAsStateWithLifecycle()
  val sensorLive by viewModel.sensorLive.collectAsStateWithLifecycle()
  val gpsResult by viewModel.gpsTestResult.collectAsStateWithLifecycle()
  val quickDiagRunning by viewModel.isQuickDiagRunning.collectAsStateWithLifecycle()
  val diagnostics by viewModel.diagnosticResults.collectAsStateWithLifecycle()
  val healthSummary by viewModel.healthSummary.collectAsStateWithLifecycle()
  val fpsSessions by viewModel.fpsSessions.collectAsStateWithLifecycle()
  val benchmarkState by viewModel.benchmarkState.collectAsStateWithLifecycle()
  val benchmarkRuns by viewModel.benchmarkRuns.collectAsStateWithLifecycle()
  val overlayRunning by viewModel.overlayRunning.collectAsStateWithLifecycle()
  val micLevelDb by viewModel.micLevelDb.collectAsStateWithLifecycle()
  val isTorchOn by viewModel.isTorchOn.collectAsStateWithLifecycle()
  val buttonState by viewModel.buttonTestState.collectAsStateWithLifecycle()

  fun navigateTo(route: String) {
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      containerColor = MaterialTheme.colorScheme.background,
      bottomBar = {
        if (!useRail) {
          NavigationBar(
            windowInsets = WindowInsets.navigationBars,
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            navDestinations.forEach { dest ->
              val selected =
                currentDestination?.hierarchy?.any { it.route == dest.route } == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateTo(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.fullLabel,
                  )
                },
                label = {
                  Text(
                    text = dest.shortLabel,
                    fontSize = 10.sp,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Clip,
                  )
                },
                modifier = Modifier.testTag("nav_${dest.route}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail) {
          NavigationRail(
            modifier = Modifier.fillMaxHeight().windowInsetsPadding(WindowInsets.navigationBars),
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            navDestinations.forEach { dest ->
              val selected =
                currentDestination?.hierarchy?.any { it.route == dest.route } == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateTo(dest.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = dest.fullLabel,
                  )
                },
                label = { Text(dest.shortLabel) },
                modifier = Modifier.testTag("rail_${dest.route}"),
              )
            }
          }
        }

        Box(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          contentAlignment = Alignment.TopCenter,
        ) {
          NavHost(
            navController = navController,
            startDestination = AppRoutes.DASHBOARD,
            modifier = Modifier.widthIn(max = 840.dp).fillMaxSize(),
          ) {
            composable(AppRoutes.DASHBOARD) {
              DashboardScreen(
                hardware = hardware,
                battery = battery,
                fps = fps,
                healthSummary = healthSummary,
                isQuickDiagRunning = quickDiagRunning,
                onRunQuickDiagnostic = { viewModel.runQuickDiagnostic() },
                onToggleLiveFps = {
                  if (fps.isMonitoring) viewModel.stopFpsMonitoring()
                  else viewModel.startFpsMonitoring(window)
                },
                onNavigateFps = { navigateTo(AppRoutes.FPS) },
                onNavigateChecker = { navigateTo(AppRoutes.CHECKER) },
                onNavigateReports = { navigateTo(AppRoutes.REPORTS) },
              )
            }

            composable(AppRoutes.FPS) {
              FpsMonitorScreen(
                telemetry = fps,
                sessions = fpsSessions,
                overlayRunning = overlayRunning,
                onStartMonitoring = { viewModel.startFpsMonitoring(window) },
                onStopMonitoring = { viewModel.stopFpsMonitoring() },
                onResetStats = { viewModel.fpsEngine.resetStats() },
                onSelectWorkload = { viewModel.setWorkloadMode(it) },
                onToggleRecording = { viewModel.toggleFpsRecording() },
                onDeleteSession = { viewModel.deleteFpsSession(it) },
                onToggleOverlay = { enable -> viewModel.setOverlayActive(context, enable) },
              )
            }

            composable(AppRoutes.CHECKER) {
              PhoneCheckerScreen(
                diagnostics = diagnostics,
                hardware = hardware,
                battery = battery,
                connectivity = connectivity,
                sensorInventory = sensorInventory,
                sensorLive = sensorLive,
                gpsTestResult = gpsResult,
                micLevelDb = micLevelDb,
                isTorchOn = isTorchOn,
                hasFlash = viewModel.physicalHelpers.findFlashCameraId() != null,
                hasVibrator = viewModel.physicalHelpers.hasVibrator(),
                buttonState = buttonState,
                onRunQuickDiagnostic = { viewModel.runQuickDiagnostic() },
                onRefreshSnapshots = { viewModel.refreshSystemSnapshots() },
                onStartSensors = { viewModel.startSensorMonitoring() },
                onStopSensors = { viewModel.stopSensorMonitoring() },
                onRunGpsFix = { viewModel.runGpsFixTest() },
                onPlaySpeaker = { viewModel.playSpeakerTone(it) },
                onStartMic = { viewModel.startMicMonitoring() },
                onStopMic = { viewModel.stopMicMonitoring() },
                onTriggerVibration = { viewModel.triggerVibration() },
                onToggleTorch = { viewModel.toggleTorch() },
                onArmPowerButton = { viewModel.armPowerButtonCheck() },
                onResetButtons = { viewModel.resetButtonTest() },
                onRecordResult = { id, status, summary ->
                  viewModel.recordManualDiagnostic(id, status, summary)
                },
              )
            }

            composable(AppRoutes.BENCHMARK) {
              BenchmarkScreen(
                state = benchmarkState,
                hardware = hardware,
                battery = battery,
                history = benchmarkRuns,
                onRunFullBenchmark = { viewModel.runFullBenchmark(window) },
                onRunStorageOnly = { viewModel.runStorageSpeedTest() },
              )
            }

            composable(AppRoutes.REPORTS) {
              ReportsScreen(
                healthSummary = healthSummary,
                diagnostics = diagnostics,
                hardware = hardware,
                battery = battery,
                latestFpsSession = fpsSessions.firstOrNull(),
                latestBenchmark = benchmarkRuns.firstOrNull(),
                onBuildShareText = { viewModel.buildPlainTextReport() },
              )
            }

            composable(AppRoutes.SETTINGS) {
              SettingsScreen(
                settings = settings,
                onThemeChange = { viewModel.setThemePreference(it) },
                onEngineModeChange = { viewModel.setFpsEngineMode(it) },
                onHighRefreshChange = { viewModel.setPreferHighRefreshRate(window, it) },
                onClearLocalData = { viewModel.clearAllLocalData() },
              )
            }
          }
        }
      }
    }
  }
}
